package com.diego.linkjump;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.ArrayAdapter;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MainActivity extends Activity {
    private static final Pattern LINK =
            Pattern.compile("https?://\\S+", Pattern.CASE_INSENSITIVE);
    private static final int THEME = android.R.style.Theme_DeviceDefault_Dialog_Alert;

    private boolean done;

    // Android only allows clipboard reads once the app has focus.
    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (!hasFocus || done) return;
        done = true;

        // Close any keyboard left open by the previous app.
        getSystemService(InputMethodManager.class)
                .hideSoftInputFromWindow(getWindow().getDecorView().getWindowToken(), 0);

        boolean shared = Intent.ACTION_SEND.equals(getIntent().getAction());
        String link = shared
                ? findLink(getIntent().getCharSequenceExtra(Intent.EXTRA_TEXT))
                : findLink(copiedText());
        if (link == null) {
            toast(shared ? "No link in what was shared" : "No link copied");
            finish();
        } else {
            open(Uri.parse(link).normalizeScheme());
        }
    }

    // Don't leave a hidden picker behind if you switch away.
    @Override
    protected void onStop() {
        super.onStop();
        if (!isChangingConfigurations()) finish();
    }

    private CharSequence copiedText() {
        ClipData clip = getSystemService(ClipboardManager.class).getPrimaryClip();
        if (clip == null || clip.getItemCount() == 0) return null;
        return clip.getItemAt(0).coerceToText(this);
    }

    private static String findLink(CharSequence text) {
        if (text == null) return null;
        Matcher m = LINK.matcher(text);
        return m.find() ? m.group() : null;
    }

    private static Intent view(Uri uri) {
        return new Intent(Intent.ACTION_VIEW, uri)
                .addCategory(Intent.CATEGORY_BROWSABLE)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    }

    private void open(Uri uri) {
        try {
            // Use the default app if there is one, skipping browsers.
            startActivity(view(uri).addFlags(Intent.FLAG_ACTIVITY_REQUIRE_NON_BROWSER));
            finish();
        } catch (ActivityNotFoundException noDefaultApp) {
            showRecommended(uri);
        }
    }

    /** Apps that say they can open this link, default or not. Browsers go last. */
    private void showRecommended(Uri uri) {
        PackageManager pm = getPackageManager();

        Set<String> browsers = new HashSet<>();
        for (ResolveInfo info : pm.queryIntentActivities(
                view(Uri.parse("https://example.invalid")), PackageManager.MATCH_ALL)) {
            browsers.add(info.activityInfo.packageName);
        }

        List<Choice> apps = new ArrayList<>();
        List<Choice> webApps = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        seen.add(getPackageName());
        for (ResolveInfo info : pm.queryIntentActivities(view(uri), PackageManager.MATCH_ALL)) {
            String pkg = info.activityInfo.packageName;
            if (!info.activityInfo.exported || !seen.add(pkg)) continue;
            Choice choice = new Choice(info, pm,
                    new ComponentName(pkg, info.activityInfo.name));
            (browsers.contains(pkg) ? webApps : apps).add(choice);
        }
        apps.addAll(webApps);

        if (apps.isEmpty()) {
            showAll(uri);
        } else {
            showPicker("Open with (recommended)", apps, uri, true);
        }
    }

    /** Every app on the home screen, for forcing a link into one. */
    private void showAll(Uri uri) {
        PackageManager pm = getPackageManager();
        Intent launcher = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);

        List<Choice> apps = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        seen.add(getPackageName());
        for (ResolveInfo info : pm.queryIntentActivities(launcher, 0)) {
            if (seen.add(info.activityInfo.packageName)) {
                apps.add(new Choice(info, pm, null));
            }
        }
        apps.sort((a, b) -> a.label.compareToIgnoreCase(b.label));
        showPicker("All apps", apps, uri, false);
    }

    private void showPicker(String title, List<Choice> apps, Uri uri, boolean offerAll) {
        float dp = getResources().getDisplayMetrics().density;
        ArrayAdapter<Choice> adapter = new ArrayAdapter<Choice>(
                new android.view.ContextThemeWrapper(this, THEME),
                android.R.layout.simple_list_item_1, apps) {
            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                TextView row = (TextView) super.getView(position, convertView, parent);
                Drawable icon = getItem(position).info.loadIcon(getPackageManager());
                icon.setBounds(0, 0, (int) (40 * dp), (int) (40 * dp));
                row.setCompoundDrawables(icon, null, null, null);
                row.setCompoundDrawablePadding((int) (16 * dp));
                row.setGravity(Gravity.CENTER_VERTICAL);
                return row;
            }
        };

        AlertDialog.Builder dialog = new AlertDialog.Builder(this, THEME)
                .setTitle(title)
                .setAdapter(adapter, (d, which) -> launch(apps.get(which), uri))
                .setNegativeButton("Cancel", (d, which) -> finish())
                .setOnCancelListener(d -> finish());
        if (offerAll) {
            dialog.setNeutralButton("All apps", (d, which) -> showAll(uri));
        }
        dialog.show();
    }

    private void launch(Choice choice, Uri uri) {
        String pkg = choice.info.activityInfo.packageName;
        if (choice.component != null) {
            // Naming the exact screen bypasses Android's default-app rules.
            if (!tryStart(view(uri).setComponent(choice.component))) {
                toast("Couldn't open " + choice.label);
            }
        } else if (!tryStart(view(uri).setPackage(pkg))
                && !tryStart(new Intent(Intent.ACTION_SEND)
                        .setType("text/plain")
                        .putExtra(Intent.EXTRA_TEXT, uri.toString())
                        .setPackage(pkg)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))) {
            // The app takes no links at all: copy it and just open the app.
            getSystemService(ClipboardManager.class)
                    .setPrimaryClip(ClipData.newPlainText("link", uri.toString()));
            Intent home = getPackageManager().getLaunchIntentForPackage(pkg);
            if (home != null && tryStart(home)) {
                toast(choice.label + " can't take links. Link copied.");
            } else {
                toast("Couldn't open " + choice.label);
            }
        }
        finish();
    }

    private boolean tryStart(Intent intent) {
        try {
            startActivity(intent);
            return true;
        } catch (ActivityNotFoundException | SecurityException e) {
            return false;
        }
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    private static final class Choice {
        final ResolveInfo info;
        final String label;
        final ComponentName component;

        Choice(ResolveInfo info, PackageManager pm, ComponentName component) {
            this.info = info;
            this.label = info.loadLabel(pm).toString();
            this.component = component;
        }

        @Override
        public String toString() {
            return label;
        }
    }
}
