package io.github.origincheck;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.Process;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** The two sources that need root. Everything here only reads; nothing outside this app's own cache is written. */
final class RootCheck {
    /** LSPosed and Vector keep their modules here. */
    private static final String MODULES = "/data/adb/lspd/config/modules_config.db";
    /** Long enough for the user to answer the root manager. */
    private static final long WAIT_MS = 30_000;
    private static final int MAX_BYTES = 64 * 1024 * 1024;
    /** Newer frameworks keep the switch per user in its own table, older ones in the module's row. */
    static final String NEW_LAYOUT = "SELECT m.module_pkg_name, COALESCE(MAX(s.enabled), 0) FROM modules m"
            + " LEFT JOIN modules_state s ON s.module_pkg_name = m.module_pkg_name GROUP BY m.module_pkg_name";
    static final String OLD_LAYOUT = "SELECT module_pkg_name, enabled FROM modules";

    private RootCheck() { }

    static boolean granted() {
        byte[] id = run("id -u");
        return id != null && "0".equals(text(id).trim());
    }

    /** Packages as the system lists them to root, so an app hidden from normal apps still shows. Null when it failed. */
    static Set<String> packages() {
        byte[] out = run("pm list packages --user " + Process.myUid() / 100_000);
        return out == null ? null : parsePackages(text(out));
    }

    static Set<String> parsePackages(String lines) {
        Set<String> all = new HashSet<>();
        for (String line : lines.split("\\r?\\n")) if (line.startsWith("package:")) all.add(line.substring(8).trim());
        return all;
    }

    static boolean hasFramework() { return run("test -f " + MODULES) != null; }

    /** Module package name to whether it is switched on for any user. Null when the list could not be read. */
    static Map<String, Boolean> modules(Context context) {
        // A copy: the framework's own file is never opened or changed. Its newest rows may still be in the -wal file.
        File copy = new File(context.getCacheDir(), "origin-check-" + UUID.randomUUID() + ".db"), wal = new File(copy.getPath() + "-wal");
        try {
            byte[] main = run("cat " + MODULES);
            if (main == null || main.length == 0) return null;
            write(copy, main);
            byte[] rest = run("cat " + MODULES + "-wal");
            if (rest != null && rest.length > 0) write(wal, rest);
            Map<String, Boolean> all = new HashMap<>();
            SQLiteDatabase db = SQLiteDatabase.openDatabase(copy.getPath(), null, SQLiteDatabase.OPEN_READWRITE | SQLiteDatabase.NO_LOCALIZED_COLLATORS);
            try {
                boolean separate;
                try (Cursor table = db.rawQuery("SELECT 1 FROM sqlite_master WHERE type='table' AND name='modules_state'", null)) {
                    separate = table.moveToFirst();
                }
                try (Cursor row = db.rawQuery(separate ? NEW_LAYOUT : OLD_LAYOUT, null)) {
                    while (row.moveToNext()) all.put(row.getString(0), row.getInt(1) != 0);
                }
            } finally { db.close(); }
            return all;
        } catch (IOException | RuntimeException unreadable) {
            return null;
        } finally {
            SQLiteDatabase.deleteDatabase(copy);
        }
    }

    private static void write(File file, byte[] data) throws IOException {
        try (FileOutputStream out = new FileOutputStream(file)) { out.write(data); }
    }

    private static String text(byte[] data) { return new String(data, java.nio.charset.StandardCharsets.UTF_8); }

    /** What the command printed, or null when root is missing, refused, too slow, or the command failed. */
    private static byte[] run(String command) {
        final java.lang.Process su;
        try {
            su = Runtime.getRuntime().exec(new String[] {"su", "-c", command + " 2>/dev/null"});
        } catch (IOException noRoot) {
            return null;
        }
        Thread limit = new Thread(new Runnable() {
            @Override public void run() {
                try { Thread.sleep(WAIT_MS); su.destroy(); } catch (InterruptedException finished) { /* in time */ }
            }
        }, "origin-check-limit");
        limit.setDaemon(true);
        limit.start();
        try {
            su.getOutputStream().close();
            InputStream in = su.getInputStream();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] part = new byte[16384];
            for (int n; (n = in.read(part)) > 0; ) {
                if (out.size() + n > MAX_BYTES) return null;
                out.write(part, 0, n);
            }
            return su.waitFor() == 0 ? out.toByteArray() : null;
        } catch (IOException broken) {
            return null;
        } catch (InterruptedException stopped) {
            Thread.currentThread().interrupt();
            return null;
        } finally {
            limit.interrupt();
            su.destroy();
        }
    }
}
