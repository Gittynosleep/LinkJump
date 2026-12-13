package com.diego.linkjump;

import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.widget.Toast;

/** Sends links to apps. */
final class Links {
    static Intent view(Uri uri) {
        return new Intent(Intent.ACTION_VIEW, uri)
                .addCategory(Intent.CATEGORY_BROWSABLE)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    }

    /** Forces the link into one app, even if Android wouldn't pick it. */
    static void openIn(Context context, String pkg, Uri uri) {
        PackageManager pm = context.getPackageManager();
        for (ResolveInfo info : pm.queryIntentActivities(
                view(uri).setPackage(pkg), PackageManager.MATCH_ALL)) {
            // Naming the exact screen bypasses Android's default-app rules.
            if (info.activityInfo.exported
                    && tryStart(context, view(uri).setClassName(pkg, info.activityInfo.name))) {
                return;
            }
        }
        if (tryStart(context, view(uri).setPackage(pkg))) return;
        Intent send = new Intent(Intent.ACTION_SEND)
                .setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, uri.toString())
                .setPackage(pkg)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (tryStart(context, send)) return;

        // The app takes no links at all: copy it and just open the app.
        context.getSystemService(ClipboardManager.class)
                .setPrimaryClip(ClipData.newPlainText("link", uri.toString()));
        Intent home = pm.getLaunchIntentForPackage(pkg);
        boolean opened = home != null && tryStart(context, home);
        toast(context, opened ? "This app can't take links. Link copied."
                : "Couldn't open that app");
    }

    static boolean tryStart(Context context, Intent intent) {
        try {
            context.startActivity(intent);
            return true;
        } catch (ActivityNotFoundException | SecurityException e) {
            return false;
        }
    }

    static void toast(Context context, String message) {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show();
    }
}
