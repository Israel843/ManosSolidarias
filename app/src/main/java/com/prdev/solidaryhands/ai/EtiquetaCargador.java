package com.prdev.solidaryhands.ai;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class EtiquetaCargador {
    private static final Pattern NOMBRE = Pattern.compile("\\b(cargador|charger|adaptador de (corriente|alimentación)|ac[ /-]*dc (adapter|adaptor)|power (adapter|adaptor))\\b");
    private static final Pattern ENTRADA = Pattern.compile("\\b(input|entrada)\\b.{0,35}\\d\\s*v");
    private static final Pattern SALIDA_USB = Pattern.compile("\\b(output|salida)\\b.{0,35}\\b5(?:[.,]0)?\\s*v.{0,15}\\d\\s*a");

    private static final Pattern CALC_TOKENS = Pattern.compile(
            "\\b(mrc|m\\+|m-|ac|ce|del|sin|cos|tan|log|ln|sqrt|casio|scientific|calculator|calculadora|shift|alpha|ans|fx-\\d+)\\b");
    private static final Pattern PEN_BRANDS = Pattern.compile(
            "\\b(bic|pilot|faber[- ]?castell|paper ?mate|sharpie|stabilo|pelikan|uni-?ball|pentel|cristal|0\\.[57]\\s*mm|1\\.0\\s*mm)\\b");

    public static boolean reconoce(String texto) {
        String normal = texto.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
        return NOMBRE.matcher(normal).find()
                || (ENTRADA.matcher(normal).find() && SALIDA_USB.matcher(normal).find());
    }

    public static boolean reconoceCalculadora(String texto) {
        if (texto == null || texto.trim().isEmpty()) return false;
        String normal = texto.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
        if (normal.contains("calculator") || normal.contains("calculadora") || normal.contains("casio")) {
            return true;
        }
        Matcher m = CALC_TOKENS.matcher(normal);
        int hits = 0;
        while (m.find()) {
            hits++;
            if (hits >= 2) return true;
        }
        return false;
    }

    public static boolean reconoceBoligrafo(String texto) {
        if (texto == null || texto.trim().isEmpty()) return false;
        String normal = texto.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
        return PEN_BRANDS.matcher(normal).find();
    }
}
