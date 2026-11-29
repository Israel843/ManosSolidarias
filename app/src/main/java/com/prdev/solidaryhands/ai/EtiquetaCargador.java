package com.prdev.solidaryhands.ai;

import java.util.Locale;
import java.util.regex.Pattern;

public final class EtiquetaCargador {
    private static final Pattern NOMBRE = Pattern.compile("\\b(cargador|charger|adaptador de (corriente|alimentación)|ac[ /-]*dc (adapter|adaptor)|power (adapter|adaptor))\\b");
    private static final Pattern ENTRADA = Pattern.compile("\\b(input|entrada)\\b.{0,35}\\d\\s*v");
    private static final Pattern SALIDA_USB = Pattern.compile("\\b(output|salida)\\b.{0,35}\\b5(?:[.,]0)?\\s*v.{0,15}\\d\\s*a");

    public static boolean reconoce(String texto) {
        String normal = texto.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
        return NOMBRE.matcher(normal).find()
                || (ENTRADA.matcher(normal).find() && SALIDA_USB.matcher(normal).find());
    }
}
