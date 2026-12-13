package com.diego.linkjump;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Remembers which app was picked for each website. */
final class Rules {
    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences("rules", Context.MODE_PRIVATE);
    }

    /** "https://www.Example.com/a?b" becomes "example.com". */
    static String site(Uri uri) {
        String host = uri.getHost();
        if (host == null) return null;
        host = host.toLowerCase(Locale.ROOT);
        return host.startsWith("www.") ? host.substring(4) : host;
    }

    /** The saved app's package, or null. Forgets apps that were uninstalled. */
    static String get(Context context, String site) {
        if (site == null) return null;
        String pkg = prefs(context).getString(site, null);
        if (pkg == null) return null;
        try {
            context.getPackageManager().getPackageInfo(pkg, 0);
            return pkg;
        } catch (PackageManager.NameNotFoundException gone) {
            delete(context, site);
            return null;
        }
    }

    static void save(Context context, String site, String pkg) {
        if (site != null) prefs(context).edit().putString(site, pkg).apply();
    }

    static void delete(Context context, String site) {
        prefs(context).edit().remove(site).apply();
    }

    static List<String> sites(Context context) {
        List<String> sites = new ArrayList<>(prefs(context).getAll().keySet());
        Collections.sort(sites);
        return sites;
    }
}
