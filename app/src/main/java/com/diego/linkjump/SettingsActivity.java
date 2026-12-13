package com.diego.linkjump;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.util.List;

/** Saved websites and their apps. Tap one to change or delete it. */
public class SettingsActivity extends Activity {
    private ListView list;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);

        TextView title = new TextView(this);
        title.setText("Saved links");
        title.setTextSize(24);
        title.setPadding(pad, pad, pad, pad);

        TextView empty = new TextView(this);
        empty.setText("Nothing saved yet. When LinkJump asks which app to use, "
                + "your choice shows up here.");
        empty.setPadding(pad, 0, pad, pad);

        list = new ListView(this);
        list.setEmptyView(empty);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setFitsSystemWindows(true); // keeps clear of the status and nav bars
        root.addView(title);
        root.addView(empty);
        root.addView(list);
        setContentView(root);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    private void refresh() {
        List<String> sites = Rules.sites(this);
        // Drop entries whose app was uninstalled.
        sites.removeIf(site -> Rules.get(this, site) == null);

        list.setAdapter(new ArrayAdapter<String>(this,
                android.R.layout.simple_list_item_2, android.R.id.text1, sites) {
            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                View row = super.getView(position, convertView, parent);
                String site = getItem(position);
                ((TextView) row.findViewById(android.R.id.text1)).setText("https://" + site);
                ((TextView) row.findViewById(android.R.id.text2))
                        .setText("Opens with " + appName(Rules.get(SettingsActivity.this, site)));
                return row;
            }
        });
        list.setOnItemClickListener((parent, view, position, id) -> edit(sites.get(position)));
    }

    private String appName(String pkg) {
        PackageManager pm = getPackageManager();
        try {
            return pm.getApplicationInfo(pkg, 0).loadLabel(pm).toString();
        } catch (PackageManager.NameNotFoundException e) {
            return pkg;
        }
    }

    private void edit(String site) {
        new AlertDialog.Builder(this, AppPicker.THEME)
                .setTitle("https://" + site)
                .setItems(new String[] {"Change app", "Delete"}, (d, which) -> {
                    if (which == 0) {
                        AppPicker.show(this, Uri.parse("https://" + site + "/"), pkg -> {
                            Rules.save(this, site, pkg);
                            refresh();
                        }, () -> { });
                    } else {
                        Rules.delete(this, site);
                        refresh();
                    }
                })
                .show();
    }
}
