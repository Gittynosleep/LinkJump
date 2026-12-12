package com.diego.linkjump;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.net.Uri;
import android.view.inputmethod.InputMethodManager;
import android.widget.Toast;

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

        String link = copiedLink();
        if (link == null) {
            toast("No link copied");
        } else {
            open(Uri.parse(link).normalizeScheme());
        }
        finish();
    }

    private String copiedLink() {
        ClipData clip = getSystemService(ClipboardManager.class).getPrimaryClip();
        if (clip == null || clip.getItemCount() == 0) return null;
        CharSequence text = clip.getItemAt(0).coerceToText(this);
        if (text == null) return null;
        Matcher m = LINK.matcher(text);
        return m.find() ? m.group() : null;
    }

    private void open(Uri uri) {
        Intent intent = new Intent(Intent.ACTION_VIEW, uri)
                .addCategory(Intent.CATEGORY_BROWSABLE)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            // First try a real app, skipping browsers.
            startActivity(new Intent(intent)
                    .addFlags(Intent.FLAG_ACTIVITY_REQUIRE_NON_BROWSER));
        } catch (ActivityNotFoundException noApp) {
            try {
                startActivity(intent);
            } catch (ActivityNotFoundException noBrowser) {
                toast("Nothing can open this link");
            }
        }
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }
}
