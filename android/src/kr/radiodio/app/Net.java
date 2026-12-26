package kr.radiodio.app;

import android.content.Context;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

final class Net {
    static byte[] read(InputStream i) throws IOException {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        byte[] b = new byte[16384];
        for (int n; (n = i.read(b)) > 0; ) o.write(b, 0, n);
        return o.toByteArray();
    }

    private static HttpURLConnection open(String u) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(u).openConnection();
        c.setConnectTimeout(8000); c.setReadTimeout(15000); c.setUseCaches(false);
        return c;
    }

    /** 없는 것(404)은 null */
    static String text(String u) throws IOException { return get(u + "?t=" + System.currentTimeMillis() / 60000); }

    static String get(String u) throws IOException {
        HttpURLConnection c = open(u);
        try {
            int s = c.getResponseCode();
            if (s == 404) return null;
            if (s != 200) throw new IOException("HTTP " + s);
            return new String(read(c.getInputStream()), "UTF-8");
        } finally { c.disconnect(); }
    }

    static final class Status extends IOException {
        final int code; final boolean badKey;
        Status(int c, boolean b) { super("HTTP " + c); code = c; badKey = b; }
    }

    static String gemini(String model, String key, String body) throws IOException {
        HttpURLConnection c = open("https://generativelanguage.googleapis.com/v1beta/models/" + model + ":generateContent");
        try {
            c.setReadTimeout(90000); c.setRequestMethod("POST"); c.setDoOutput(true);
            c.setRequestProperty("Content-Type", "application/json"); c.setRequestProperty("x-goog-api-key", key);
            c.getOutputStream().write(body.getBytes("UTF-8"));
            int s = c.getResponseCode();
            if (s != 200) { InputStream e = c.getErrorStream(); String t = e == null ? "" : new String(read(e), "UTF-8"); throw new Status(s, t.contains("API_KEY_INVALID") || t.contains("API key not valid")); }
            return new String(read(c.getInputStream()), "UTF-8");
        } finally { c.disconnect(); }
    }

    /** 목소리 파일을 폰에 받아 둔다. 이미 있으면 그대로 */
    static synchronized File voice(Context c, String u) throws IOException {
        File dir = new File(c.getCacheDir(), "voice");
        dir.mkdirs();
        File f = new File(dir, u.substring(u.lastIndexOf('/') + 1).replaceAll("[^A-Za-z0-9._-]", "_"));
        if (f.length() > 1000) { f.setLastModified(System.currentTimeMillis()); return f; }
        File[] old = dir.listFiles();
        if (old != null) for (File x : old) if (System.currentTimeMillis() - x.lastModified() > 4 * 86400000L) x.delete();
        File part = new File(dir, "part");
        HttpURLConnection h = open(u);
        try {
            if (h.getResponseCode() != 200) throw new IOException("HTTP " + h.getResponseCode());
            long want = h.getContentLength(), got = 0;
            InputStream i = h.getInputStream();
            FileOutputStream o = new FileOutputStream(part);
            try {
                byte[] b = new byte[32768];
                for (int n; (n = i.read(b)) > 0; got += n) o.write(b, 0, n);
            } finally { o.close(); }
            if (want > 0 && got != want) throw new IOException("받다 끊김 " + got + "/" + want);
            if (!part.renameTo(f)) throw new IOException("저장하지 못함");
            return f;
        } finally { h.disconnect(); }
    }
}
