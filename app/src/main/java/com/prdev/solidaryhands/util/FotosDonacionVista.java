package com.prdev.solidaryhands.util;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.widget.ImageView;

import com.bumptech.glide.Glide;
import com.bumptech.glide.RequestBuilder;
import com.bumptech.glide.load.DataSource;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.bumptech.glide.load.engine.GlideException;
import com.bumptech.glide.load.model.GlideUrl;
import com.bumptech.glide.load.model.LazyHeaders;
import com.bumptech.glide.request.RequestListener;
import com.bumptech.glide.request.target.Target;
import com.prdev.solidaryhands.models.Donacion;
import com.prdev.solidaryhands.network.SessionManager;
import com.prdev.solidaryhands.network.SupabaseConfig;

import java.io.File;

/** Carga fotos remotas con la sesión actual y usa la portada local cuando está disponible. */
public final class FotosDonacionVista {
    private FotosDonacionVista() {}

    public static RequestBuilder<Drawable> cargarRemota(View vista, String url) {
        if (url == null || !url.startsWith("https://")) return Glide.with(vista).load((String) null);
        if (!url.startsWith(FotosDonacionServicio.prefijoFotosPrivadas())) return Glide.with(vista).load(url);
        String token = SessionManager.getInstance(vista.getContext()).getAccessToken();
        if (token == null || token.isEmpty()) return Glide.with(vista).load((String) null);
        GlideUrl privada = new GlideUrl(url, new LazyHeaders.Builder()
                .addHeader("apikey", SupabaseConfig.SUPABASE_ANON_KEY)
                .addHeader("Authorization", "Bearer " + token)
                .build());
        return Glide.with(vista).load(privada).diskCacheStrategy(DiskCacheStrategy.NONE).skipMemoryCache(true);
    }

    public static void mostrarPortada(ImageView portada, View icono, Donacion donacion, boolean miniatura) {
        Glide.with(portada).clear(portada);
        portada.setVisibility(View.GONE);
        icono.setVisibility(View.VISIBLE);

        Context contexto = portada.getContext();
        File archivo = FotosDonacion.obtener(contexto, donacion, SessionManager.getInstance(contexto).getUserId());
        String url = donacion.getUrlPortada();
        if (archivo == null && url == null) return;

        RequestListener<Drawable> mostrarFoto = new RequestListener<Drawable>() {
            @Override
            public boolean onLoadFailed(GlideException error, Object modelo,
                                        Target<Drawable> destino, boolean primero) {
                return false;
            }

            @Override
            public boolean onResourceReady(Drawable imagen, Object modelo, Target<Drawable> destino,
                                           DataSource origen, boolean primero) {
                portada.setVisibility(View.VISIBLE);
                icono.setVisibility(View.GONE);
                return false;
            }
        };
        RequestBuilder<Drawable> local = archivo == null ? null
                : preparar(Glide.with(portada).load(archivo), miniatura).listener(mostrarFoto);
        RequestBuilder<Drawable> solicitud = local;
        if (url != null) {
            solicitud = preparar(cargarRemota(portada, url), miniatura).listener(mostrarFoto);
            if (local != null) solicitud.error(local);
        }
        solicitud.into(portada);
    }

    private static RequestBuilder<Drawable> preparar(RequestBuilder<Drawable> solicitud, boolean miniatura) {
        return miniatura ? solicitud.override(176, 176).centerCrop() : solicitud.override(1000).fitCenter();
    }
}
