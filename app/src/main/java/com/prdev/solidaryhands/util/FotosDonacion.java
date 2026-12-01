package com.prdev.solidaryhands.util;

import android.content.Context;
import android.graphics.Bitmap;
import android.net.Uri;
import android.util.AtomicFile;
import android.util.Base64;
import android.util.Log;

import com.prdev.solidaryhands.models.Donacion;
import com.prdev.solidaryhands.models.EstadoDonacion;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

/** Guarda únicamente la portada, en el espacio privado del teléfono y sin copia en la nube. */
public final class FotosDonacion {
    private FotosDonacion() {}

    public static void guardar(Context context, Donacion donacion, Uri origen) {
        File destino = archivo(context, donacion);
        if (origen == null || destino == null) return;
        guardarJpeg(context, origen, destino, 1000);
    }

    static boolean guardarJpeg(Context context, Uri origen, File destino, int maxLado) {
        File carpeta = destino.getParentFile();
        if (!carpeta.isDirectory() && !carpeta.mkdirs() && !carpeta.isDirectory()) return false;

        AtomicFile foto = new AtomicFile(destino);
        FileOutputStream salida = null;
        Bitmap bitmap = null;
        try {
            bitmap = ImagenUtil.cargarBitmap(context, origen, maxLado);
            salida = foto.startWrite();
            if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 85, salida)) {
                throw new IOException("No se pudo comprimir la portada de la donación.");
            }
            foto.finishWrite(salida);
            return true;
        } catch (Exception error) {
            if (salida != null) foto.failWrite(salida);
            Log.w("FotosDonacion", "No se pudo guardar la portada");
            return false;
        } finally {
            if (bitmap != null) bitmap.recycle();
        }
    }

    public static File obtener(Context context, Donacion donacion, String usuarioActual) {
        if (!Objects.equals(usuarioActual, donacion.getUserId())) return null;
        File foto = archivo(context, donacion);
        return foto != null && foto.isFile() ? foto : null;
    }

    private static File archivo(Context context, Donacion donacion) {
        Long id = donacion.getId();
        if (id == null) return null;
        String usuario = donacion.getUserId();
        String cuenta = usuario == null || usuario.isEmpty()
                ? "sin_cuenta" : Base64.encodeToString(usuario.getBytes(StandardCharsets.UTF_8),
                        Base64.URL_SAFE | Base64.NO_WRAP | Base64.NO_PADDING);
        String prefijo = EstadoDonacion.GUARDADA_LOCAL.equals(donacion.getEstado()) ? "local-" : "servidor-";
        File carpeta = new File(new File(context.getNoBackupFilesDir(), "fotos_donaciones"), cuenta);
        return new File(carpeta, prefijo + id + ".jpg");
    }
}
