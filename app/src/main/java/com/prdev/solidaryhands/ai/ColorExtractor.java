package com.prdev.solidaryhands.ai;

import android.graphics.Bitmap;
import android.graphics.Color;

import androidx.palette.graphics.Palette;

import java.util.Locale;

/**
 * Extrae el color predominante del objeto en español usando muestreo central + AndroidX Palette,
 * y formatea descripciones naturales con concordancia de género y número (ej. "Licuadora blanca").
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
        // Recortamos la región central (50%x50%) para evitar el fondo de mesa/pared
        int startX = w / 4;
        int startY = h / 4;
        int cropW = Math.max(1, w / 2);
        int cropH = Math.max(1, h / 2);
        Bitmap centerCrop = Bitmap.createBitmap(bitmap, startX, startY, cropW, cropH);

        Palette palette = Palette.from(centerCrop).generate();
        if (centerCrop != bitmap && !centerCrop.isRecycled()) {
            centerCrop.recycle();
        }

        Palette.Swatch dominant = palette.getDominantSwatch();
        int rgb = dominant != null ? dominant.getRgb() : palette.getDominantColor(Color.DKGRAY);

        Palette.Swatch vibrant = palette.getVibrantSwatch();
        if (vibrant != null && (dominant == null || vibrant.getPopulation() >= dominant.getPopulation() * 0.45f)) {
            rgb = vibrant.getRgb();
        }
        return mapRgbToSpanishColor(rgb);
    }

    /**
     * Combina el objeto detectado y su color predominante con concordancia en español.
     * Ejemplos: "Licuadora" + "Blanco" -> "Licuadora blanca",
     *           "Televisor" + "Negro" -> "Televisor negro",
     *           "Zapatillas" + "Azul" -> "Zapatillas azules".
     */
    public static String formatObjectWithColor(String objectName, String colorName) {
        if (objectName == null || objectName.trim().isEmpty()) {
            return "";
        }
        String obj = objectName.trim();
        if (colorName == null || colorName.trim().isEmpty()) {
            return obj;
        }

        String lowerObj = obj.toLowerCase(Locale.ROOT);
        String firstWord = lowerObj.split("\\s+")[0];

        boolean isPlural = isPluralWord(firstWord);
        boolean isFeminine = isFeminineWord(firstWord, isPlural);

        String adj = inflectColor(colorName.trim().toLowerCase(Locale.ROOT), isFeminine, isPlural);
        return obj + " " + adj;
    }

    private static boolean isPluralWord(String word) {
        // Excepciones singulares terminadas en -s
        if (word.equals("rompecabezas") || word.equals("paraguas")
                || word.equals("microondas") || word.equals("lavavajillas")
                || word.equals("tenis") || word.equals("tórax")) {
            return false;
        }
        return word.endsWith("s") && word.length() > 3;
    }

    private static boolean isFeminineWord(String word, boolean isPlural) {
        String base = word;
        if (isPlural && word.endsWith("es") && !word.endsWith("tes") && !word.endsWith("les")) {
            base = word.substring(0, word.length() - 2);
        } else if (isPlural && word.endsWith("s")) {
            base = word.substring(0, word.length() - 1);
        }

        // Excepciones masculinas terminadas en -a
        if (base.equals("sofá") || base.equals("sofa") || base.equals("pijama")
                || base.equals("paraguas") || base.equals("rompecabezas")
                || base.equals("microondas") || base.equals("lavavajillas")) {
            return false;
        }
        // Excepciones femeninas no terminadas en -a
        if (base.equals("llave") || base.equals("televisión") || base.equals("television")
                || base.equals("leche") || base.equals("sartén") || base.equals("sarten")) {
            return true;
        }
        return base.endsWith("a")
                || base.endsWith("ción") || base.endsWith("cion")
                || base.endsWith("sión") || base.endsWith("sion")
                || base.endsWith("dad") || base.endsWith("tad");
    }

    private static String inflectColor(String color, boolean feminine, boolean plural) {
        switch (color) {
            case "blanco":
            case "negro":
            case "rojo":
            case "amarillo":
            case "morado":
            case "rosado": {
                String stem = color.substring(0, color.length() - 1);
                String genderEnd = feminine ? "a" : "o";
                return stem + genderEnd + (plural ? "s" : "");
            }
            case "verde":
                return plural ? "verdes" : "verde";
            case "azul":
                return plural ? "azules" : "azul";
            case "gris":
                return plural ? "grises" : "gris";
            case "multicolor":
                return plural ? "multicolores" : "multicolor";
            case "café":
            case "cafe":
                return plural ? "cafés" : "café";
            case "naranja":
                return "naranja";
            default:
                return color;
        }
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
