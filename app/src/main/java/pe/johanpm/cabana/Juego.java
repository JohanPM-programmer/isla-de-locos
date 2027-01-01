package pe.johanpm.cabana;

import android.Manifest;
import android.app.Activity;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.View;
import android.view.WindowManager;
import android.webkit.*;

/** Abre el juego a pantalla completa y echado. Los archivos van dentro de la app, así que funciona sin internet. */
public class Juego extends Activity {
    // No cambiar: la partida guardada queda ligada a esta dirección interna.
    private static final String BASE = "https://cabana.local/";
    private WebView web;
    private Actualizador act;
    private SharedPreferences prefs;
    private long revisado;
    private PermissionRequest pideMicro; // el juego pidió el micrófono y falta que la persona responda

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        prefs = getSharedPreferences("app", MODE_PRIVATE);
        web = new WebView(this);
        act = new Actualizador(this, this::js);
        web.setBackgroundColor(Color.rgb(246, 169, 135));
        web.setOverScrollMode(View.OVER_SCROLL_NEVER);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setTextZoom(100);
        s.setMediaPlaybackRequiresUserGesture(false);
        web.addJavascriptInterface(new Puente(), "Android");
        web.setWebViewClient(new WebViewClient() {
            @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                if (!r.getUrl().toString().startsWith(BASE)) return null;
                String f = r.getUrl().getLastPathSegment();
                if (f == null || f.isEmpty()) f = "index.html";
                String m = f.endsWith(".js") ? "text/javascript" : f.endsWith(".woff2") ? "font/woff2" : f.endsWith(".ogg") ? "audio/ogg" : "text/html";
                try {
                    return new WebResourceResponse(m, "utf-8", getAssets().open("web/" + f));
                } catch (Exception e) {
                    return new WebResourceResponse("text/plain", "utf-8", 404, "No existe", null, null);
                }
            }
            // Dentro de la app solo se abre el juego
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                return !r.getUrl().toString().startsWith(BASE);
            }
            @Override public void onPageFinished(WebView v, String u) { revisar(); }
        });
        // Voz: solo el juego puede pedir el micrófono, y Android le pregunta a la persona la primera vez
        web.setWebChromeClient(new WebChromeClient() {
            @Override public void onPermissionRequest(PermissionRequest r) {
                runOnUiThread(() -> {
                    boolean audio = r.getResources().length == 1 && PermissionRequest.RESOURCE_AUDIO_CAPTURE.equals(r.getResources()[0]);
                    if (!audio || !"cabana.local".equals(r.getOrigin().getHost())) { r.deny(); return; }
                    if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) { r.grant(r.getResources()); return; }
                    if (pideMicro != null) pideMicro.deny();
                    pideMicro = r;
                    requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 7);
                });
            }
            @Override public void onPermissionRequestCanceled(PermissionRequest r) { if (pideMicro == r) pideMicro = null; }
        });
        if (prefs.getInt("version", -1) != BuildConfig.VERSION_CODE) {
            web.clearCache(true); // no toca la partida guardada
            prefs.edit().putInt("version", BuildConfig.VERSION_CODE).apply();
        }
        setContentView(web);
        web.loadUrl(BASE + "index.html");
    }

    @Override public void onRequestPermissionsResult(int n, String[] p, int[] g) {
        super.onRequestPermissionsResult(n, p, g);
        PermissionRequest r = pideMicro;
        pideMicro = null;
        if (n != 7 || r == null) return;
        if (g.length > 0 && g[0] == PackageManager.PERMISSION_GRANTED) r.grant(r.getResources()); else r.deny();
    }

    private void js(String codigo) { runOnUiThread(() -> { if (!isDestroyed()) web.evaluateJavascript(codigo, null); }); }

    private void revisar() {
        revisado = SystemClock.elapsedRealtime();
        act.revisar(prefs.getBoolean("prueba", false), false);
    }

    @SuppressWarnings("deprecation")
    private void completa() {
        web.setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
            | View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
    }

    @Override public void onWindowFocusChanged(boolean f) { super.onWindowFocusChanged(f); if (f) completa(); }
    @Override protected void onPause() { super.onPause(); web.onPause(); }
    @Override protected void onResume() {
        super.onResume();
        web.onResume();
        completa();
        if (revisado > 0 && SystemClock.elapsedRealtime() - revisado > 3600000L) revisar();
    }
    @Override protected void onDestroy() { web.destroy(); super.onDestroy(); }
    @SuppressWarnings("deprecation")
    @Override public void onBackPressed() {
        // El juego decide: cierra lo que esté abierto o pregunta si quieren salir. Si aún no cargó, solo se minimiza.
        web.evaluateJavascript("window.atras?(atras(),1):0", v -> { if (!"1".equals(v)) moveTaskToBack(true); });
    }

    /** Lo único que el juego puede pedirle al celular. */
    private class Puente {
        @JavascriptInterface public String version() { return BuildConfig.VERSION_NAME; }
        @JavascriptInterface public boolean esPrueba() { return prefs.getBoolean("prueba", false); }
        @JavascriptInterface public void modoPrueba(boolean on) { prefs.edit().putBoolean("prueba", on).apply(); act.revisar(on, false); }
        @JavascriptInterface public void revisar() { act.revisar(esPrueba(), true); }
        @JavascriptInterface public void salir() { runOnUiThread(Juego.this::finishAndRemoveTask); }
        @JavascriptInterface public void actualizar() { runOnUiThread(act::descargar); }
    }
}
