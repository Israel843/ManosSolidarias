package com.prdev.solidaryhands.ai;

import android.graphics.Bitmap;
import android.graphics.Color;

import androidx.palette.graphics.Palette;

/**
 * Extrae el color predominante del objeto en espanol usando muestreo central + AndroidX Palette.
 * 100% local, sin internet ni API.
 */
public final class ColorExtractor {

    private ColorExtractor() {}

    public static String extractDominantColorName(Bitmap bitmap) {
        if (bitmap == null) {
            return "Negro";
        }
        int w = bitmap.getWidth();
        int h = bitmap.getHeight();
        // Recortamos la region central (50%x50%) para evitar el fondo de mesa/pared
        int startX = w / 4;
        int startY = h / 4;
        int cropW = Math.max(1, w / 2);
        int cropH = Math.max(1, h / 2);
        Bitmap centerCrop = Bitmap.createBitmap(bitmap, startX, startY, cropW, cropH);

        Palette palette = Palette.from(centerCrop).generate();
        int rgb = palette.getDominantColor(Color.DKGRAY);
        Palette.Swatch vibrant = palette.getVibrantSwatch();
        if (vibrant != null && vibrant.getPopulation() > 30) {
            rgb = vibrant.getRgb();
        }
        return mapRgbToSpanishColor(rgb);
    }

    private static String mapRgbToSpanishColor(int rgb) {
        float[] hsv = new float[3];
        Color.colorToHSV(rgb, hsv);
        float hue = hsv[0];
        float sat = hsv[1];
        float val = hsv[2];

        if (val < 0.18f) {
            return "Negro";
        }
        if (sat < 0.16f) {
            if (val > 0.80f) {
                return "Blanco";
            }
            return "Gris";
        }
        if (hue < 15f || hue >= 340f) {
            return (sat < 0.45f && val > 0.7f) ? "Rosado" : "Rojo";
        }
        if (hue < 38f) {
            return (val < 0.50f) ? "Café" : "Naranja";
        }
        if (hue < 68f) {
            return "Amarillo";
        }
        if (hue < 165f) {
            return "Verde";
        }
        if (hue < 255f) {
            return "Azul";
        }
        if (hue < 305f) {
            return "Morado";
        }
        return "Rosado";
    }
}
