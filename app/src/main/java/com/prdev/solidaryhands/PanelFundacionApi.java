package com.prdev.solidaryhands;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.prdev.solidaryhands.models.Perfil;
import com.prdev.solidaryhands.models.SolicitudDonacion;
import com.prdev.solidaryhands.network.SessionManager;
import com.prdev.solidaryhands.network.SupabaseConfig;

import java.io.IOException;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.TimeUnit;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.HttpUrl;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

/**
 * Consultas de Supabase que usa solo el panel de la fundación: solicitudes con fotos,
 * datos de los donantes y cambio de estado. Todas devuelven el resultado en el hilo principal.
 */
final class PanelFundacionApi {

    interface Resultado<T> {
        void ok(T datos);

        void error();
    }

    private static final Gson GSON = new Gson();
    private static final Handler PRINCIPAL = new Handler(Looper.getMainLooper());
    private static final OkHttpClient CLIENTE = new OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build();

    private PanelFundacionApi() {}

    static void solicitudes(Context context, long fundacionId,
                            Resultado<List<SolicitudDonacion>> resultado) {
        HttpUrl url = HttpUrl.get(SupabaseConfig.SUPABASE_URL + "rest/v1/donaciones").newBuilder()
                .addQueryParameter("select", "*,fotos:fotos_donacion(id,url_foto,tipo_foto)")
                .addQueryParameter("fundacion_id", "eq." + fundacionId)
                .addQueryParameter("order", "fecha_registro.desc")
                .build();
        Request peticion = base(context, url).get().build();
        enviar(peticion, new TypeToken<List<SolicitudDonacion>>() {}.getType(), resultado);
    }

    static void donantes(Context context, Collection<String> ids,
                         Resultado<List<Perfil>> resultado) {
        StringBuilder lista = new StringBuilder();
        for (String id : ids) {
            if (lista.length() > 0) lista.append(',');
            lista.append(id);
        }
        HttpUrl url = HttpUrl.get(SupabaseConfig.SUPABASE_URL + "rest/v1/perfiles").newBuilder()
                .addQueryParameter("select", "id,nombre,apellido_paterno,apellido_materno,telefono")
                .addQueryParameter("id", "in.(" + lista + ")")
                .build();
        Request peticion = base(context, url).get().build();
        enviar(peticion, new TypeToken<List<Perfil>>() {}.getType(), resultado);
    }

    /** Cambia el estado. Falla si la base de datos no actualizó ninguna fila. */
    static void cambiarEstado(Context context, long donacionId, String codigoEstado,
                              Resultado<Boolean> resultado) {
        HttpUrl url = HttpUrl.get(SupabaseConfig.SUPABASE_URL + "rest/v1/donaciones").newBuilder()
                .addQueryParameter("id", "eq." + donacionId)
                .build();
        RequestBody cuerpo = RequestBody.create("{\"estado\":\"" + codigoEstado + "\"}",
                MediaType.parse("application/json"));
        Request peticion = base(context, url)
                .header("Prefer", "return=representation")
                .patch(cuerpo)
                .build();
        enviar(peticion, new TypeToken<List<SolicitudDonacion>>() {}.getType(),
                new Resultado<List<SolicitudDonacion>>() {
                    @Override
                    public void ok(List<SolicitudDonacion> filas) {
                        if (filas != null && !filas.isEmpty()) resultado.ok(true);
                        else resultado.error(); // la política de seguridad no permitió el cambio
                    }

                    @Override
                    public void error() {
                        resultado.error();
                    }
                });
    }

    private static Request.Builder base(Context context, HttpUrl url) {
        String token = SessionManager.getInstance(context).getAccessToken();
        Request.Builder builder = new Request.Builder()
                .url(url)
                .header("apikey", SupabaseConfig.SUPABASE_ANON_KEY)
                .header("Content-Type", "application/json");
        if (token != null && !token.isEmpty() && !"token_demo".equals(token)) {
            builder.header("Authorization", "Bearer " + token);
        }
        return builder;
    }

    private static <T> void enviar(Request peticion, java.lang.reflect.Type tipo,
                                   Resultado<T> resultado) {
        CLIENTE.newCall(peticion).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                PRINCIPAL.post(resultado::error);
            }

            @Override
            public void onResponse(Call call, Response respuesta) {
                try (Response r = respuesta) {
                    if (!r.isSuccessful() || r.body() == null) {
                        PRINCIPAL.post(resultado::error);
                        return;
                    }
                    final T datos = GSON.fromJson(r.body().string(), tipo);
                    PRINCIPAL.post(() -> resultado.ok(datos));
                } catch (Exception e) {
                    PRINCIPAL.post(resultado::error);
                }
            }
        });
    }
}
