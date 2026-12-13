package com.diego.linkjump;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.view.ContextThemeWrapper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/** The "open with" list: recommended apps first, then all apps. */
final class AppPicker {
    static final int THEME = android.R.style.Theme_DeviceDefault_Dialog_Alert;

    private final Activity activity;
    private final Consumer<String> onPick;
    private final Runnable onCancel;

    private AppPicker(Activity activity, Consumer<String> onPick, Runnable onCancel) {
        this.activity = activity;
        this.onPick = onPick;
        this.onCancel = onCancel;
    }

    /** Calls onPick with the chosen app's package name. */
    static void show(Activity activity, Uri uri, Consumer<String> onPick, Runnable onCancel) {
        new AppPicker(activity, onPick, onCancel).showRecommended(uri);
    }

    /** Apps that say they can open this link, default or not. Browsers go last. */
    private void showRecommended(Uri uri) {
        PackageManager pm = activity.getPackageManager();

        Set<String> browsers = new HashSet<>();
        for (ResolveInfo info : pm.queryIntentActivities(
                Links.view(Uri.parse("https://example.invalid")), PackageManager.MATCH_ALL)) {
            browsers.add(info.activityInfo.packageName);
        }

        List<Choice> apps = new ArrayList<>();
        List<Choice> webApps = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        seen.add(activity.getPackageName());
        for (ResolveInfo info : pm.queryIntentActivities(
                Links.view(uri), PackageManager.MATCH_ALL)) {
            String pkg = info.activityInfo.packageName;
            if (!info.activityInfo.exported || !seen.add(pkg)) continue;
            (browsers.contains(pkg) ? webApps : apps).add(new Choice(info, pm));
        }
        apps.addAll(webApps);

        if (apps.isEmpty()) {
            showAll();
        } else {
            showList("Open with (recommended)", apps, true);
        }
    }

    /** Every app on the home screen, for forcing a link into one. */
    private void showAll() {
        PackageManager pm = activity.getPackageManager();
        Intent launcher = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);

        List<Choice> apps = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        seen.add(activity.getPackageName());
        for (ResolveInfo info : pm.queryIntentActivities(launcher, 0)) {
            if (seen.add(info.activityInfo.packageName)) apps.add(new Choice(info, pm));
        }
        apps.sort((a, b) -> a.label.compareToIgnoreCase(b.label));
        showList("All apps", apps, false);
    }

    private void showList(String title, List<Choice> apps, boolean offerAll) {
        float dp = activity.getResources().getDisplayMetrics().density;
        ArrayAdapter<Choice> adapter = new ArrayAdapter<Choice>(
                new ContextThemeWrapper(activity, THEME),
                android.R.layout.simple_list_item_1, apps) {
            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                TextView row = (TextView) super.getView(position, convertView, parent);
                Drawable icon = getItem(position).info.loadIcon(activity.getPackageManager());
                icon.setBounds(0, 0, (int) (40 * dp), (int) (40 * dp));
                row.setCompoundDrawables(icon, null, null, null);
                row.setCompoundDrawablePadding((int) (16 * dp));
                row.setGravity(Gravity.CENTER_VERTICAL);
                return row;
            }
        };

        AlertDialog.Builder dialog = new AlertDialog.Builder(activity, THEME)
                .setTitle(title)
                .setAdapter(adapter, (d, which) ->
                        onPick.accept(apps.get(which).info.activityInfo.packageName))
                .setNegativeButton("Cancel", (d, which) -> onCancel.run())
                .setOnCancelListener(d -> onCancel.run());
        if (offerAll) {
            dialog.setNeutralButton("All apps", (d, which) -> showAll());
        }
        dialog.show();
    }

    private static final class Choice {
        final ResolveInfo info;
        final String label;

        Choice(ResolveInfo info, PackageManager pm) {
            this.info = info;
            this.label = info.loadLabel(pm).toString();
        }

        @Override
        public String toString() {
            return label;
        }
    }
}
