package com.primeraapp.contactos;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private static final String PREFIJO = "https://script.google.com/";

    private WebView web;
    private SharedPreferences ajustes;
    private final ExecutorService red = Executors.newSingleThreadExecutor();

    @Override
    protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        ajustes = getSharedPreferences("conexion", MODE_PRIVATE);
        web = new WebView(this);
        web.setFitsSystemWindows(true);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        web.setWebChromeClient(new WebChromeClient());
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                // Llamadas, WhatsApp y cualquier enlace se abren fuera de la app.
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, r.getUrl()));
                } catch (ActivityNotFoundException e) {
                    Toast.makeText(MainActivity.this, "No hay una app para abrir esto", Toast.LENGTH_SHORT).show();
                }
                return true;
            }
        });
        web.addJavascriptInterface(new Puente(), "Android");
        setContentView(web);
        web.loadUrl("file:///android_asset/index.html");
        if (ajustes.getString("url", "").isEmpty()) pedirConexion();
    }

    @Override
    protected void onDestroy() {
        red.shutdown();
        web.destroy();
        super.onDestroy();
    }

    private void pedirConexion() {
        final EditText url = new EditText(this);
        url.setHint("URL que termina en /exec");
        url.setInputType(InputType.TYPE_TEXT_VARIATION_URI | InputType.TYPE_CLASS_TEXT);
        url.setText(ajustes.getString("url", ""));
        final EditText clave = new EditText(this);
        clave.setHint("Clave de la app");
        clave.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        clave.setText(ajustes.getString("clave", ""));

        LinearLayout caja = new LinearLayout(this);
        caja.setOrientation(LinearLayout.VERTICAL);
        int margen = (int) (20 * getResources().getDisplayMetrics().density);
        caja.setPadding(margen, 0, margen, 0);
        caja.addView(url);
        caja.addView(clave);

        new AlertDialog.Builder(this)
                .setTitle("Conectar con tu hoja")
                .setView(caja)
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Guardar", (d, w) -> {
                    String u = url.getText().toString().trim();
                    if (!u.startsWith(PREFIJO) || !u.endsWith("/exec")) {
                        Toast.makeText(this, "La URL debe empezar por " + PREFIJO + " y terminar en /exec",
                                Toast.LENGTH_LONG).show();
                        pedirConexion();
                        return;
                    }
                    ajustes.edit().putString("url", u).putString("clave", clave.getText().toString().trim()).apply();
                    web.reload();
                })
                .show();
    }

    private class Puente {
        @JavascriptInterface
        public void configurar() {
            runOnUiThread(MainActivity.this::pedirConexion);
        }

        @JavascriptInterface
        public void llamar(final int id, final String funcion, final String datoJson) {
            red.execute(() -> {
                String respuesta;
                try {
                    respuesta = enviar(funcion, datoJson);
                } catch (IOException | JSONException e) {
                    respuesta = "{\"error\":\"Sin conexión con la hoja. Revisa tu internet y la URL.\"}";
                }
                final String js = "respuestaAndroid(" + id + "," + JSONObject.quote(respuesta) + ")";
                runOnUiThread(() -> {
                    if (!isDestroyed()) web.evaluateJavascript(js, null);
                });
            });
        }
    }

    private String enviar(String funcion, String datoJson) throws IOException, JSONException {
        String url = ajustes.getString("url", "");
        if (url.isEmpty()) return "{\"error\":\"Toca ⚙ para conectar tu hoja.\"}";
        JSONObject pedido = new JSONObject();
        pedido.put("clave", ajustes.getString("clave", ""));
        pedido.put("funcion", funcion);
        pedido.put("dato", new JSONObject(datoJson).get("dato"));

        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(20000);
        c.setReadTimeout(90000);
        c.setDoOutput(true);
        c.setRequestMethod("POST");
        c.setRequestProperty("Content-Type", "text/plain;charset=utf-8");
        try (OutputStream o = c.getOutputStream()) {
            o.write(pedido.toString().getBytes(StandardCharsets.UTF_8));
        }
        // Apps Script responde con una redirección, que HttpURLConnection sigue como GET.
        try (InputStream in = c.getInputStream()) {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            for (int n; (n = in.read(buf)) > 0; ) b.write(buf, 0, n);
            return new String(b.toByteArray(), StandardCharsets.UTF_8);
        } finally {
            c.disconnect();
        }
    }
}
