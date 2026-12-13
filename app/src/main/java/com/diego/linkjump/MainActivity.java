package com.diego.linkjump;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.net.Uri;
import android.view.inputmethod.InputMethodManager;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MainActivity extends Activity {
    private static final Pattern LINK =
            Pattern.compile("https?://\\S+", Pattern.CASE_INSENSITIVE);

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
            Links.toast(this, shared ? "No link in what was shared" : "No link copied");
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

    private void open(Uri uri) {
        String site = Rules.site(uri);
        String saved = Rules.get(this, site);
        if (saved != null) {
            Links.openIn(this, saved, uri);
            finish();
            return;
        }
        try {
            // Use the default app if there is one, skipping browsers.
            startActivity(Links.view(uri).addFlags(Intent.FLAG_ACTIVITY_REQUIRE_NON_BROWSER));
            finish();
        } catch (ActivityNotFoundException noDefaultApp) {
            AppPicker.show(this, uri, pkg -> {
                Rules.save(this, site, pkg);
                Links.openIn(this, pkg, uri);
                finish();
            }, this::finish);
        }
    }
}
