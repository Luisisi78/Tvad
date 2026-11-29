package com.tvadblock;

import android.content.Context;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

final class AdBlocker {
  static final AtomicInteger blocked = new AtomicInteger();
  private static final String LIST = "https://pgl.yoyo.org/adservers/serverlist.php?hostformat=hosts&showintro=0&mimetype=plaintext";
  private static volatile Set<String> hosts = new HashSet<>();

  static boolean isBlocked(String host) {
    Set<String> s = hosts;
    host = host.toLowerCase();
    while (true) {
      if (s.contains(host)) return true;
      int i = host.indexOf('.');
      if (i < 0 || host.indexOf('.', i + 1) < 0 && !s.contains(host.substring(i + 1))) return false;
      host = host.substring(i + 1);
    }
  }

  static void load(Context c) {
    final File f = new File(c.getFilesDir(), "hosts.txt");
    Set<String> s = new HashSet<>();
    try { read(c.getAssets().open("blocklist.txt"), s); } catch (IOException ignored) {}
    if (f.exists()) try { read(new FileInputStream(f), s); } catch (IOException ignored) {}
    hosts = s;
    if (f.exists() && System.currentTimeMillis() - f.lastModified() < 7 * 86400000L) return;
    new Thread(() -> {
      try {
        HttpURLConnection h = (HttpURLConnection) new URL(LIST).openConnection();
        h.setConnectTimeout(10000); h.setReadTimeout(20000);
        File t = new File(f.getPath() + ".tmp");
        try (InputStream in = h.getInputStream(); OutputStream o = new FileOutputStream(t)) {
          byte[] b = new byte[8192]; int r;
          while ((r = in.read(b)) > 0) o.write(b, 0, r);
        }
        if (t.length() > 1000 && t.renameTo(f)) {
          Set<String> n = new HashSet<>(hosts);
          read(new FileInputStream(f), n);
          hosts = n;
        }
      } catch (Exception ignored) {}
    }).start();
  }

  private static void read(InputStream in, Set<String> out) throws IOException {
    try (BufferedReader br = new BufferedReader(new InputStreamReader(in))) {
      String l;
      while ((l = br.readLine()) != null) {
        l = l.trim();
        if (l.isEmpty() || l.startsWith("#")) continue;
        String[] p = l.split("\\s+");
        String h = p[p.length - 1].toLowerCase();
        if (h.indexOf('.') > 0 && !h.equals("0.0.0.0") && !h.equals("127.0.0.1")) out.add(h);
      }
    }
  }
}
