package com.prdev.solidaryhands.util;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ImageDecoder;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.Build;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;

/**
 * Carga imágenes (cámara o galería) reducidas y con la orientación correcta.
 */
public final class ImagenUtil {

    private ImagenUtil() {}

    public static Bitmap cargarBitmap(Context context, Uri uri, int maxLado) throws Exception {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                ImageDecoder.Source fuente = "file".equals(uri.getScheme())
                        ? ImageDecoder.createSource(new File(uri.getPath()))
                        : ImageDecoder.createSource(context.getContentResolver(), uri);
                Bitmap bitmap = ImageDecoder.decodeBitmap(fuente, (decoder, info, origen) -> {
                    decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                    int ancho = info.getSize().getWidth();
                    int alto = info.getSize().getHeight();
                    int lado = Math.max(ancho, alto);
                    if (lado > maxLado) {
                        float escala = (float) maxLado / lado;
                        decoder.setTargetSize(Math.max(1, Math.round(ancho * escala)),
                                Math.max(1, Math.round(alto * escala)));
                    }
                });
                return convertirArgb(bitmap);
            } catch (IOException | IllegalArgumentException error) {
                // Algunos formatos o proveedores solo funcionan con BitmapFactory.
            }
        }
        return cargarConBitmapFactory(context, uri, maxLado);
    }

    private static Bitmap cargarConBitmapFactory(Context context, Uri uri, int maxLado) throws IOException {
        // 1) Medir
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream in = context.getContentResolver().openInputStream(uri)) {
            BitmapFactory.decodeStream(in, null, bounds);
        }
        int sample = 1;
        int lado = Math.max(bounds.outWidth, bounds.outHeight);
        while (lado / (sample * 2) >= maxLado) {
            sample *= 2;
        }

        // 2) Decodificar
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = sample;
        opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
        Bitmap bitmap;
        try (InputStream in = context.getContentResolver().openInputStream(uri)) {
            bitmap = BitmapFactory.decodeStream(in, null, opts);
        }
        if (bitmap == null) {
            throw new IOException("No se pudo decodificar la imagen");
        }

        // 3) Orientación EXIF
        int rotacion = 0;
        try (InputStream in = context.getContentResolver().openInputStream(uri)) {
            if (in != null) {
                ExifInterface exif = new ExifInterface(in);
                int o = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
                if (o == ExifInterface.ORIENTATION_ROTATE_90) rotacion = 90;
                else if (o == ExifInterface.ORIENTATION_ROTATE_180) rotacion = 180;
                else if (o == ExifInterface.ORIENTATION_ROTATE_270) rotacion = 270;
            }
        } catch (Exception ignored) {
        }
        if (rotacion != 0) {
            Matrix m = new Matrix();
            m.postRotate(rotacion);
            Bitmap orientado = Bitmap.createBitmap(bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(), m, true);
            if (orientado != bitmap) bitmap.recycle();
            bitmap = orientado;
        }

        int ladoDecodificado = Math.max(bitmap.getWidth(), bitmap.getHeight());
        if (ladoDecodificado > maxLado) {
            float escala = (float) maxLado / ladoDecodificado;
            Bitmap reducido = Bitmap.createScaledBitmap(bitmap,
                    Math.max(1, Math.round(bitmap.getWidth() * escala)),
                    Math.max(1, Math.round(bitmap.getHeight() * escala)), true);
            if (reducido != bitmap) bitmap.recycle();
            bitmap = reducido;
        }
        return convertirArgb(bitmap);
    }

    private static Bitmap convertirArgb(Bitmap bitmap) throws IOException {
        if (bitmap.getConfig() != Bitmap.Config.ARGB_8888) {
            Bitmap compatible = bitmap.copy(Bitmap.Config.ARGB_8888, false);
            bitmap.recycle();
            if (compatible == null) throw new IOException("No se pudo convertir la imagen");
            return compatible;
        }
        return bitmap;
    }
}
