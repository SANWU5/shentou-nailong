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
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.json.JSONException;

/**
 * Finds installed apps that are on the shared list, and opens the system's own uninstall window for the calling app.
 * {@link #scan} needs no root. {@link #scanWithRoot} also asks root and the LSPosed framework, which finds hidden apps and
 * tells whether a listed app is an active module. No network, nothing is recorded or sent, and nothing about apps that are
 * not on the list is returned. It shows no window itself: the calling app must inform the user first.
 */
public final class OriginCheck {
    private static final String LIST = "origin-check/list.json";

    private OriginCheck() { }

    /** An installed app that is on the list. */
    public static final class Match {
        public final String packageName;
        /** What the list says about it, in the user's language where available. */
        public final String text;
        /** Installed for this user. False when only the framework still lists it. */
        public final boolean installed;
        /** Hidden from normal queries: only root saw it. */
        public final boolean hidden;
        /** On the framework's module list, and switched on there. Always false after {@link OriginCheck#scan}. */
        public final boolean module, moduleEnabled;
        Match(String packageName, String text) { this(packageName, text, true, false, false, false); }
        Match(String packageName, String text, boolean installed, boolean hidden, boolean module, boolean moduleEnabled) {
            this.packageName = packageName; this.text = text; this.installed = installed; this.hidden = hidden;
            this.module = module; this.moduleEnabled = moduleEnabled;
        }
    }

    /** How a source answered. An empty result only means "nothing found" where the source says READ. */
    public enum Status { READ, NO_ROOT, NOT_FOUND, FAILED }

    /** The answer of {@link OriginCheck#scanWithRoot}. */
    public static final class Report {
        public final List<Match> matches;
        /** The package list read with root. */
        public final Status root;
        /** The module list of LSPosed or Vector. NOT_FOUND: no such framework on this phone. */
        public final Status framework;
        Report(List<Match> matches, Status root, Status framework) { this.matches = matches; this.root = root; this.framework = framework; }
    }

    /** Listed apps installed for this user. Empty when there are none or the list cannot be read. Call it off the main thread. */
    public static List<Match> scan(Context context) {
        List<Match> found = new ArrayList<>(), listed = listed(context);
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
     * Like {@link #scan}, and asks root and the framework too. The root manager may ask the user, so explain first and call it
     * only after the user agreed. It can take a while: never call it on the main thread. Without root it still returns what
     * the normal way found.
     */
    public static Report scanWithRoot(Context context) {
        List<Match> listed = listed(context), plain = scan(context);
        if (!RootCheck.granted()) return new Report(plain, Status.NO_ROOT, Status.NO_ROOT);
        Set<String> packages = RootCheck.packages();
        Map<String, Boolean> modules = null;
        Status framework = Status.NOT_FOUND;
        if (RootCheck.hasFramework()) {
            modules = RootCheck.modules(context);
            framework = modules == null ? Status.FAILED : Status.READ;
        }
        Set<String> seen = new HashSet<>();
        for (Match app : plain) seen.add(app.packageName);
        return new Report(merge(listed, seen, packages, modules, context.getPackageName()),
                packages == null ? Status.FAILED : Status.READ, framework);
    }

    /** {@code packages} and {@code modules} are null when that source could not be read. */
    static List<Match> merge(List<Match> listed, Set<String> plain, Set<String> packages, Map<String, Boolean> modules, String self) {
        List<Match> found = new ArrayList<>();
        for (Match app : listed) {
            String name = app.packageName;
            if (name.equals(self)) continue;
            boolean seen = plain.contains(name), rooted = packages != null && packages.contains(name);
            Boolean enabled = modules == null ? null : modules.get(name);
            if (!seen && !rooted && enabled == null) continue;
            found.add(new Match(name, app.text, seen || rooted, rooted && !seen, enabled != null, enabled != null && enabled));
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

    private static List<Match> listed(Context context) {
        try {
            return OriginList.parse(read(context), "zh".equals(Locale.getDefault().getLanguage()));
        } catch (IOException | JSONException unreadable) {
            return new ArrayList<>();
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
