package pe.johanpm.cabana;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.provider.Settings;
import androidx.core.content.FileProvider;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Busca versiones nuevas en GitHub, descarga el APK y abre el instalador.
 * La app oficial solo mira la última publicación oficial (v1.0.N). La de prueba solo mira las suyas (prueba-N).
 * Android rechaza cualquier APK que no venga firmado con la misma llave que la app instalada.
 */
class Actualizador {
    private static final String REPO = "JohanPM-programmer/isla-de-locos";
    private static final String API = "https://api.github.com/repos/" + REPO + "/releases";
    private static final String DESCARGAS = "https://github.com/" + REPO + "/releases/download/";

    interface Js { void llamar(String codigo); }

    private final Activity act;
    private final Js js;
    private volatile String apkUrl, bajado;
    private volatile boolean ocupado;

    Actualizador(Activity act, Js js) { this.act = act; this.js = js; }

    void revisar(boolean prueba, boolean avisar) {
        new Thread(() -> {
            try {
                HttpURLConnection c = (HttpURLConnection) new URL(API + (prueba ? "?per_page=100" : "/latest")).openConnection();
                c.setRequestProperty("Accept", "application/vnd.github+json");
                c.setConnectTimeout(10000);
                c.setReadTimeout(10000);
                if (c.getResponseCode() != 200) throw new IOException("HTTP " + c.getResponseCode());
                String r = texto(c.getInputStream()), archivo = prueba ? "/IslaDeLocosPrueba.apk" : "/IslaDeLocos.apk";
                JSONArray l = prueba ? new JSONArray(r) : new JSONArray().put(new JSONObject(r));
                int mejor = BuildConfig.VERSION_CODE;
                String url = null;
                for (int i = 0; i < l.length(); i++) {
                    JSONObject o = l.getJSONObject(i);
                    String t = o.optString("tag_name");
                    if (o.optBoolean("draft") || o.optBoolean("prerelease") != prueba || !t.startsWith(prueba ? "prueba-" : "v1.0.")) continue;
                    int n;
                    try { n = Integer.parseInt(t.substring(t.lastIndexOf(prueba ? '-' : '.') + 1)); } catch (NumberFormatException e) { continue; }
                    if (n <= mejor) continue;
                    JSONArray a = o.optJSONArray("assets");
                    for (int k = 0; a != null && k < a.length(); k++) {
                        String u = a.getJSONObject(k).optString("browser_download_url");
                        if (u.startsWith(DESCARGAS) && u.endsWith(archivo)) { mejor = n; url = u; }
                    }
                }
                if (url != null) {
                    apkUrl = url;
                    js.llamar("window.cabana&&cabana.hayVersion(" + JSONObject.quote("1.0." + mejor) + "," + prueba + ")");
                } else if (avisar) js.llamar("window.cabana&&cabana.alDia()");
            } catch (Exception e) {
                if (avisar) js.llamar("window.cabana&&cabana.sinRed()");
            }
        }).start();
    }

    void descargar() {
        final String url = apkUrl;
        if (url == null || ocupado) return;
        if (!act.getPackageManager().canRequestPackageInstalls()) {
            js.llamar("window.cabana&&cabana.pideOrigen()");
            act.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + act.getPackageName())));
            return;
        }
        final File dir = new File(act.getCacheDir(), "actualizaciones"), apk = new File(dir, "Cabana.apk");
        if (url.equals(bajado) && apk.exists()) { instalar(apk); return; }
        ocupado = true;
        new Thread(() -> {
            boolean ok = false;
            for (int i = 1; i <= 3 && !ok; i++) {
                try { bajar(url, dir, apk); ok = true; }
                catch (Exception e) { try { Thread.sleep(1500L * i); } catch (InterruptedException x) { break; } }
            }
            ocupado = false;
            if (!ok) { js.llamar("window.cabana&&cabana.errorDescarga()"); return; }
            bajado = url;
            js.llamar("window.cabana&&cabana.progreso(100)");
            act.runOnUiThread(() -> instalar(apk));
        }).start();
    }

    private void bajar(String url, File dir, File apk) throws IOException {
        dir.mkdirs();
        File parte = new File(dir, "Cabana.apk.parte");
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(20000);
        c.setReadTimeout(45000);
        if (c.getResponseCode() != 200) throw new IOException("HTTP " + c.getResponseCode());
        long total = c.getContentLengthLong(), hecho = 0;
        int ultimo = -1, n;
        byte[] b = new byte[65536];
        try (InputStream in = c.getInputStream(); OutputStream out = new FileOutputStream(parte)) {
            while ((n = in.read(b)) >= 0) {
                out.write(b, 0, n);
                hecho += n;
                int p = total > 0 ? (int) Math.min(99, hecho * 100 / total) : 0;
                if (p != ultimo) { ultimo = p; js.llamar("window.cabana&&cabana.progreso(" + p + ")"); }
            }
        }
        if (hecho < 100000 || (total > 0 && hecho != total)) throw new IOException("incompleto");
        apk.delete();
        if (!parte.renameTo(apk)) throw new IOException("no se pudo guardar");
    }

    private void instalar(File f) {
        Uri u = FileProvider.getUriForFile(act, act.getPackageName() + ".archivos", f);
        act.startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(u, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK));
    }

    private static String texto(InputStream in) throws IOException {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        byte[] b = new byte[16384];
        int n;
        while ((n = in.read(b)) >= 0) o.write(b, 0, n);
        return o.toString("UTF-8");
    }
}
