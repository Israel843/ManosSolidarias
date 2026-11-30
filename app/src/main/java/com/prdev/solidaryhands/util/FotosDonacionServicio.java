package com.prdev.solidaryhands.util;

import android.content.Context;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import com.google.gson.Gson;
import com.prdev.solidaryhands.models.FotoDonacion;
import com.prdev.solidaryhands.network.SessionManager;
import com.prdev.solidaryhands.network.SupabaseConfig;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

/**
 * OPCIONAL (lo usará quien trabaje el formulario de donación).
 * Sube las fotos de una donación al bucket "fotos-donaciones" y las registra en
 * fotos_donacion, que es lo que lee el panel de la fundación.
 *
 * Uso, justo después de crear la donación (cuando ya se conoce su id):
 *   FotosDonacionServicio.subir(this, userId, donacionId, fotos, (subidas, total) -> { ... });
 */
public final class FotosDonacionServicio {

    public interface Listener {
        /** Se ejecuta en el hilo principal. */
        void alTerminar(int subidas, int total);
    }

    private static final String BUCKET = "fotos-donaciones";
    private static final String[] TIPOS = {
            FotoDonacion.FRONTAL, FotoDonacion.TRASERA, FotoDonacion.DETALLE, FotoDonacion.EXTRA
    };
    private static final OkHttpClient CLIENTE = new OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .build();

    private FotosDonacionServicio() {}

    public static void subir(Context context, String usuarioId, long donacionId,
                             Uri[] fotos, Listener listener) {
        final Context app = context.getApplicationContext();
        final Handler principal = new Handler(Looper.getMainLooper());

        new Thread(() -> {
            int total = 0;
            List<FotoDonacion> registros = new ArrayList<>();
            String token = SessionManager.getInstance(app).getAccessToken();

            for (int i = 0; i < fotos.length && i < TIPOS.length; i++) {
                if (fotos[i] == null) continue;
                total++;
                try {
                    byte[] jpg = comprimir(app, fotos[i]);
                    String ruta = usuarioId + "/" + donacionId + "/"
                            + TIPOS[i].toLowerCase(Locale.ROOT) + ".jpg";
                    if (subirArchivo(ruta, jpg, token)) {
                        registros.add(new FotoDonacion(donacionId, urlPublica(ruta), TIPOS[i]));
                    }
                } catch (Exception ignorada) {
                    // Si una foto falla seguimos con las demás.
                }
            }

            final int subidas = !registros.isEmpty() && registrar(registros, token) ? registros.size() : 0;
            final int totalFinal = total;
            principal.post(() -> {
                if (listener != null) listener.alTerminar(subidas, totalFinal);
            });
        }).start();
    }

    private static byte[] comprimir(Context context, Uri uri) throws Exception {
        Bitmap bitmap = ImagenUtil.cargarBitmap(context, uri, 1280);
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        bitmap.compress(Bitmap.CompressFormat.JPEG, 82, salida);
        return salida.toByteArray();
    }

    private static Request.Builder conCredenciales(Request.Builder b, String token) {
        b.header("apikey", SupabaseConfig.SUPABASE_ANON_KEY);
        if (token != null && !token.isEmpty()) b.header("Authorization", "Bearer " + token);
        return b;
    }

    private static boolean subirArchivo(String ruta, byte[] contenido, String token) {
        Request peticion = conCredenciales(new Request.Builder()
                .url(SupabaseConfig.SUPABASE_URL + "storage/v1/object/" + BUCKET + "/" + ruta), token)
                .post(RequestBody.create(contenido, MediaType.parse("image/jpeg")))
                .build();
        try (Response r = CLIENTE.newCall(peticion).execute()) {
            return r.isSuccessful();
        } catch (Exception e) {
            return false;
        }
    }

    private static boolean registrar(List<FotoDonacion> registros, String token) {
        Request peticion = conCredenciales(new Request.Builder()
                .url(SupabaseConfig.SUPABASE_URL + "rest/v1/fotos_donacion"), token)
                .header("Prefer", "return=minimal")
                .post(RequestBody.create(new Gson().toJson(registros),
                        MediaType.parse("application/json")))
                .build();
        try (Response r = CLIENTE.newCall(peticion).execute()) {
            return r.isSuccessful();
        } catch (Exception e) {
            return false;
        }
    }

    private static String urlPublica(String ruta) {
        return SupabaseConfig.SUPABASE_URL + "storage/v1/object/public/" + BUCKET + "/" + ruta;
    }
}
