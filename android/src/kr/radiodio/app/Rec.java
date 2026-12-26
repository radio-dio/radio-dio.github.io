package kr.radiodio.app;

import android.content.Context;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** 재생 기록. 폰 안에만 두고, Report를 누르면 복사된다. 곡 제목은 남기지 않는다 */
final class Rec {
    private static File file;

    static synchronized void init(Context c) { if (file == null) file = new File(c.getApplicationContext().getFilesDir(), "rec.txt"); }

    static synchronized void add(String s) {
        if (file == null) return;
        try {
            if (file.length() > 60000) { String t = all(); write(t.substring(t.indexOf('\n', t.length() / 2) + 1), false); }
            write(new SimpleDateFormat("MM-dd HH:mm:ss", Locale.US).format(new Date()) + " " + s + "\n", true);
        } catch (Exception ignored) { }
    }

    private static void write(String s, boolean more) throws Exception {
        FileOutputStream o = new FileOutputStream(file, more);
        try { o.write(s.getBytes("UTF-8")); } finally { o.close(); }
    }

    static synchronized String all() {
        try {
            FileInputStream i = new FileInputStream(file);
            try { return new String(Net.read(i), "UTF-8"); } finally { i.close(); }
        } catch (Exception e) { return ""; }
    }
}
