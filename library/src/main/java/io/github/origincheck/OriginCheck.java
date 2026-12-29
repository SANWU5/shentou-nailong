package io.github.origincheck;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.json.JSONException;

/**
 * Finds installed apps that are on the shared list, and opens the system's own uninstall window for the calling app.
 * No network, no root, nothing is recorded or sent. It shows no window itself: the calling app must inform the user first.
 */
public final class OriginCheck {
    private static final String LIST = "origin-check/list.json";

    private OriginCheck() { }

    /** An installed app that is on the list. */
    public static final class Match {
        public final String packageName;
        /** What the list says about it, in the user's language where available. */
        public final String text;
        Match(String packageName, String text) { this.packageName = packageName; this.text = text; }
    }

    /** Listed apps installed for this user. Empty when there are none or the list cannot be read. Call it off the main thread. */
    public static List<Match> scan(Context context) {
        List<Match> found = new ArrayList<>();
        List<Match> listed;
        try {
            listed = OriginList.parse(read(context), "zh".equals(Locale.getDefault().getLanguage()));
        } catch (IOException | JSONException unreadable) {
            return found;
        }
        PackageManager packages = context.getPackageManager();
        for (Match app : listed) {
            if (app.packageName.equals(context.getPackageName())) continue;
            try {
                packages.getPackageInfo(app.packageName, 0);
                found.add(app);
            } catch (PackageManager.NameNotFoundException absent) {
                // not installed
            }
        }
        return found;
    }

    /**
     * Opens the system's uninstall window for the CALLING app, never for another one. The user decides there.
     * Call it only after the user chose this in your own window. Returns false when the window cannot be opened.
     */
    public static boolean uninstallSelf(Activity activity) {
        try {
            activity.startActivity(new Intent(Intent.ACTION_DELETE, Uri.fromParts("package", activity.getPackageName(), null)));
            return true;
        } catch (ActivityNotFoundException | SecurityException unavailable) {
            return false;
        }
    }

    private static String read(Context context) throws IOException {
        try (InputStream in = context.getAssets().open(LIST)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] part = new byte[8192];
            for (int n; (n = in.read(part)) > 0; ) out.write(part, 0, n);
            return out.toString("UTF-8");
        }
    }
}
