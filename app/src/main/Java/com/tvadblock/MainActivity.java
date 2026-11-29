package com.tvadblock;

import android.app.Activity;
import android.content.Context;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.webkit.*;
import android.widget.*;
import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;
import java.io.*;
import java.util.Collections;

public class MainActivity extends Activity {
  static final String HOME = "https://duckduckgo.com";
  WebView web; FrameLayout root; Cursor cursor; LinearLayout bar; EditText url; TextView info;
  View custom; WebChromeClient.CustomViewCallback customCb; WebChromeClient chrome;
  float x, y; String js; boolean docStart;

  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    final File cf = new File(getFilesDir(), "crash.txt");
    if (cf.exists()) {
      StringBuilder sb = new StringBuilder();
      try (BufferedReader r = new BufferedReader(new FileReader(cf))) {
        String l; while ((l = r.readLine()) != null) sb.append(l).append('\n');
      } catch (IOException ignored) {}
      cf.delete();
      TextView tv = new TextView(this);
      tv.setText("ERROR - haz una captura y envíala:\n\n" + sb);
      tv.setTextSize(11); tv.setTextColor(Color.WHITE); tv.setPadding(24, 80, 24, 24);
      ScrollView sv = new ScrollView(this); sv.setBackgroundColor(Color.BLACK); sv.addView(tv);
      setContentView(sv);
      return;
    }
    final Thread.UncaughtExceptionHandler old = Thread.getDefaultUncaughtExceptionHandler();
    Thread.setDefaultUncaughtExceptionHandler((th, ex) -> {
      try (PrintWriter pw = new PrintWriter(cf)) { ex.printStackTrace(pw); } catch (Exception ignored) {}
      if (old != null) old.uncaughtException(th, ex);
    });
    AdBlocker.load(this);
    js = asset("early.js");
    root = new FrameLayout(this); root.setBackgroundColor(Color.BLACK);
    web = new WebView(this);
    root.addView(web, new FrameLayout.LayoutParams(-1, -1));
    setupWeb();
    cursor = new Cursor(this);
    root.addView(cursor, new FrameLayout.LayoutParams(-1, -1));
    buildBar();
    setContentView(root);
    DisplayMetrics m = getResources().getDisplayMetrics();
    x = m.widthPixels / 2f; y = m.heightPixels / 2f; cursor.set(x, y);
    Uri d = getIntent().getData();
    web.loadUrl(d != null ? d.toString() : HOME);
  }

  @Override protected void onNewIntent(android.content.Intent i) {
    super.onNewIntent(i);
    if (web != null && i.getData() != null) web.loadUrl(i.getData().toString());
  }

  void setupWeb() {
    WebSettings s = web.getSettings();
    s.setJavaScriptEnabled(true); s.setDomStorageEnabled(true);
    s.setMediaPlaybackRequiresUserGesture(false);
    s.setJavaScriptCanOpenWindowsAutomatically(false);
    s.setSupportMultipleWindows(true);
    s.setAllowFileAccess(false); s.setAllowContentAccess(false); s.setGeolocationEnabled(false);
    s.setUseWideViewPort(true); s.setLoadWithOverviewMode(true);
    s.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
    s.setUserAgentString(s.getUserAgentString().replace("; wv", "").replace(" Version/4.0", "").replace(" Mobile", ""));
    CookieManager.getInstance().setAcceptThirdPartyCookies(web, true);
    docStart = WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT);
    if (docStart) WebViewCompat.addDocumentStartJavaScript(web, js, Collections.singleton("*"));

    web.setWebViewClient(new WebViewClient() {
      @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
        String h = r.getUrl().getHost();
        if (h != null && AdBlocker.isBlocked(h)) {
          AdBlocker.blocked.incrementAndGet();
          return new WebResourceResponse("text/plain", "utf-8", new ByteArrayInputStream(new byte[0]));
        }
        return null;
      }
      @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
        Uri u = r.getUrl(); String sc = u.getScheme(), h = u.getHost();
        if (!"http".equals(sc) && !"https".equals(sc)) return true;
        if (h != null && AdBlocker.isBlocked(h)) return true;
        if (r.isForMainFrame() && !r.hasGesture() && v.getProgress() == 100 && v.getUrl() != null) {
          String cur = Uri.parse(v.getUrl()).getHost();
          if (cur != null && h != null && !cur.equals(h)) return true;
        }
        return false;
      }
      @Override public void onPageStarted(WebView v, String u, Bitmap f) {
        if (!docStart) v.evaluateJavascript(js, null);
      }
    });
    chrome = new WebChromeClient() {
      @Override public boolean onCreateWindow(WebView v, boolean d, boolean g, Message m) { return false; }
      @Override public void onShowCustomView(View v, CustomViewCallback cb) {
        if (custom != null) { cb.onCustomViewHidden(); return; }
        custom = v; customCb = cb;
        root.addView(v, root.indexOfChild(cursor), new FrameLayout.LayoutParams(-1, -1));
      }
      @Override public void onHideCustomView() {
        if (custom == null) return;
        root.removeView(custom); custom = null; customCb.onCustomViewHidden();
      }
    };
    web.setWebChromeClient(chrome);
  }

  void buildBar() {
    bar = new LinearLayout(this); bar.setBackgroundColor(0xEE202020);
    int p = dp(12); bar.setPadding(p, p, p, p); bar.setGravity(Gravity.CENTER_VERTICAL);
    add("Atras", v -> web.goBack()); add("Adelante", v -> web.goForward());
    add("Recargar", v -> { web.reload(); hideBar(); }); add("Inicio", v -> { web.loadUrl(HOME); hideBar(); });
    url = new EditText(this); url.setSingleLine(true); url.setTextColor(Color.WHITE);
    url.setImeOptions(EditorInfo.IME_ACTION_GO);
    url.setOnEditorActionListener((t, a, e) -> { go(url.getText().toString()); hideBar(); return true; });
    bar.addView(url, new LinearLayout.LayoutParams(0, -2, 1));
    info = new TextView(this); info.setTextColor(0xFF90CAF9); info.setPadding(p, 0, p, 0);
    bar.addView(info);
    root.addView(bar, new FrameLayout.LayoutParams(-1, -2, Gravity.TOP));
    bar.setVisibility(View.GONE);
  }

  void add(String t, View.OnClickListener l) {
    Button b = new Button(this); b.setText(t); b.setOnClickListener(l); bar.addView(b);
  }

  void go(String s) {
    s = s.trim(); if (s.isEmpty()) return;
    if (s.contains(" ") || !s.contains(".")) s = "https://duckduckgo.com/?q=" + Uri.encode(s);
    else if (!s.startsWith("http")) s = "https://" + s;
    web.loadUrl(s);
  }

  void showBar() {
    bar.setVisibility(View.VISIBLE); cursor.setVisibility(View.GONE);
    url.setText(web.getUrl()); info.setText("Bloqueados: " + AdBlocker.blocked.get());
    bar.getChildAt(0).requestFocus();
  }
  void hideBar() { bar.setVisibility(View.GONE); cursor.setVisibility(View.VISIBLE); web.requestFocus(); }

  @Override public boolean dispatchKeyEvent(KeyEvent e) {
    if (bar == null) return super.dispatchKeyEvent(e);
    if (bar.getVisibility() == View.VISIBLE) return super.dispatchKeyEvent(e);
    int k = e.getKeyCode(); boolean down = e.getAction() == KeyEvent.ACTION_DOWN;
    if (k == KeyEvent.KEYCODE_MENU) { if (down) showBar(); return true; }
    if (k == KeyEvent.KEYCODE_DPAD_UP || k == KeyEvent.KEYCODE_DPAD_DOWN
        || k == KeyEvent.KEYCODE_DPAD_LEFT || k == KeyEvent.KEYCODE_DPAD_RIGHT) {
      if (down) move(k, e.getRepeatCount()); return true;
    }
    if (k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER) {
      if (!down) tap(); return true;
    }
    return super.dispatchKeyEvent(e);
  }

  void move(int k, int rep) {
    float st = dp(10) * (1 + Math.min(rep, 12) * 0.5f), dx = 0, dy = 0;
    if (k == KeyEvent.KEYCODE_DPAD_UP) dy = -st; else if (k == KeyEvent.KEYCODE_DPAD_DOWN) dy = st;
    else if (k == KeyEvent.KEYCODE_DPAD_LEFT) dx = -st; else dx = st;
    float nx = x + dx, ny = y + dy, w = root.getWidth() - 1, h = root.getHeight() - 1;
    boolean edge = nx < 0 || nx > w || ny < 0 || ny > h;
    x = Math.max(0, Math.min(w, nx)); y = Math.max(0, Math.min(h, ny));
    if (edge && custom == null) {
      if (ny < 0 && web.getScrollY() == 0) { if (rep == 0) showBar(); }
      else web.scrollBy((int) (dx * 2), (int) (dy * 2));
    }
    cursor.set(x, y);
  }

  void tap() {
    final View t = custom != null ? custom : web;
    long n = SystemClock.uptimeMillis();
    MotionEvent d = MotionEvent.obtain(n, n, MotionEvent.ACTION_DOWN, x, y, 0);
    t.dispatchTouchEvent(d); d.recycle();
    final float fx = x, fy = y;
    t.postDelayed(() -> {
      long m = SystemClock.uptimeMillis();
      MotionEvent u = MotionEvent.obtain(m, m, MotionEvent.ACTION_UP, fx, fy, 0);
      t.dispatchTouchEvent(u); u.recycle();
    }, 50);
  }

  @Override public void onBackPressed() {
    if (bar == null) { super.onBackPressed(); return; }
    if (bar.getVisibility() == View.VISIBLE) hideBar();
    else if (custom != null) chrome.onHideCustomView();
    else if (web.canGoBack()) web.goBack();
    else super.onBackPressed();
  }

  @Override public void onWindowFocusChanged(boolean f) {
    super.onWindowFocusChanged(f);
    if (f) getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_FULLSCREEN
        | View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
  }
  @Override protected void onPause() { super.onPause(); if (web != null) web.onPause(); }
  @Override protected void onResume() { super.onResume(); if (web != null) web.onResume(); }
  @Override protected void onDestroy() { if (web != null) { root.removeAllViews(); web.destroy(); } super.onDestroy(); }

  int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

  String asset(String n) {
    try (InputStream in = getAssets().open(n); ByteArrayOutputStream o = new ByteArrayOutputStream()) {
      byte[] b = new byte[4096]; int r;
      while ((r = in.read(b)) > 0) o.write(b, 0, r);
      return o.toString("UTF-8");
    } catch (IOException e) { return ""; }
  }

  static class Cursor extends View {
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); float cx, cy, r;
    Cursor(Context c) { super(c); r = c.getResources().getDisplayMetrics().density * 9; }
    void set(float x, float y) { cx = x; cy = y; invalidate(); }
    @Override protected void onDraw(Canvas c) {
      p.setStyle(Paint.Style.FILL); p.setColor(0xCCFFFFFF); c.drawCircle(cx, cy, r, p);
      p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3); p.setColor(Color.BLACK); c.drawCircle(cx, cy, r, p);
    }
  }
}
