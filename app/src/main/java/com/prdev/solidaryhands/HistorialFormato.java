package com.prdev.solidaryhands;

import android.content.Context;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import com.prdev.solidaryhands.models.Donacion;
import com.prdev.solidaryhands.models.EstadoDonacion;

import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Calendar;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class HistorialFormato {
    private static final Pattern ANALISIS_FINAL = Pattern.compile(
            "\\R\\[Puntuación IA: ([^\\r\\n]*)\\]\\s*$");
    private static final Pattern FRACCION_SEGUNDOS = Pattern.compile("\\.(\\d+)");

    private HistorialFormato() {}

    static String texto(Context context, String valor) {
        return valor.trim().isEmpty() ? context.getString(R.string.historial_no_disponible) : valor;
    }

    static String descripcion(String valor) {
        return ANALISIS_FINAL.matcher(valor).replaceFirst("").trim();
    }

    static String analisis(String valor) {
        Matcher coincidencia = ANALISIS_FINAL.matcher(valor);
        return coincidencia.find() ? coincidencia.group(1) : "";
    }

    static long instante(String valor) {
        Date fecha = parsearFecha(valor);
        return fecha == null ? Long.MIN_VALUE : fecha.getTime();
    }

    static String fecha(String valor, boolean conHora) {
        Date fecha = parsearFecha(valor);
        if (fecha == null) return valor;
        String patron = conHora && !soloDia(valor) ? "dd/MM/yyyy · HH:mm" : "dd/MM/yyyy";
        return new SimpleDateFormat(patron, Locale.getDefault()).format(fecha);
    }

    static String dia(String valor) {
        Date fecha = parsearFecha(valor);
        if (fecha == null) return "";
        return new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(fecha);
    }

    static String encabezadoDia(String dia) {
        Date fecha = parsearFecha(dia);
        if (fecha == null) return "";
        Calendar calendario = Calendar.getInstance();
        int anioActual = calendario.get(Calendar.YEAR);
        calendario.setTime(fecha);
        String patron = calendario.get(Calendar.YEAR) == anioActual ? "d MMM" : "d MMM yyyy";
        return new SimpleDateFormat(patron, Locale.getDefault()).format(fecha);
    }

    static String hora(String valor) {
        if (soloDia(valor)) return "";
        Date fecha = parsearFecha(valor);
        return fecha == null ? "" : new SimpleDateFormat("HH:mm", Locale.getDefault()).format(fecha);
    }

    private static boolean soloDia(String valor) {
        return valor.length() == 10;
    }

    private static Date parsearFecha(String valor) {
        if (valor.isEmpty()) return null;
        String patron = "dd/MM/yyyy HH:mm";
        String normalizada = valor;
        if (soloDia(valor)) {
            patron = valor.charAt(4) == '-' ? "yyyy-MM-dd" : "dd/MM/yyyy";
        } else if (valor.contains("T")) {
            normalizada = valor.replaceFirst("([+-]\\d{2})$", "$1:00");
            patron = "yyyy-MM-dd'T'HH:mm:ssXXX";
            Matcher fraccion = FRACCION_SEGUNDOS.matcher(normalizada);
            if (fraccion.find()) {
                String milisegundos = (fraccion.group(1) + "00").substring(0, 3);
                normalizada = fraccion.replaceFirst("." + milisegundos);
                patron = "yyyy-MM-dd'T'HH:mm:ss.SSSXXX";
            }
        }
        SimpleDateFormat formato = new SimpleDateFormat(patron, Locale.ROOT);
        formato.setLenient(false);
        ParsePosition posicion = new ParsePosition(0);
        Date fecha = formato.parse(normalizada, posicion);
        return posicion.getIndex() == normalizada.length() ? fecha : null;
    }

    static void enlazarResumen(View vista, Donacion donacion) {
        TextView titulo = vista.findViewById(R.id.historialObjeto);
        titulo.setText(donacion.getTipo().trim().isEmpty()
                ? vista.getContext().getString(R.string.historial_objeto) : donacion.getTipo());
        TextView estado = vista.findViewById(R.id.historialEstado);
        estado.setText(donacion.getEstado());
        boolean atencion = EstadoDonacion.RECHAZADA.equals(donacion.getEstado())
                || EstadoDonacion.EN_REVISION.equals(donacion.getEstado())
                || EstadoDonacion.GUARDADA_LOCAL.equals(donacion.getEstado());
        estado.setBackgroundResource(atencion ? R.drawable.bg_coral_soft : R.drawable.bg_historial_estado);
        estado.setTextColor(vista.getContext().getColor(atencion ? R.color.home_rust : R.color.home_petrol));

        ImageView icono = vista.findViewById(R.id.historialIcono);
        String tipo = donacion.getTipo().trim().toLowerCase(Locale.ROOT);
        if (tipo.startsWith("zapatilla") || tipo.startsWith("zapato")) {
            icono.setImageResource(R.drawable.ic_historial_zapatilla);
            return;
        }
        if (tipo.startsWith("cargador")) {
            icono.setBackgroundResource(R.drawable.bg_coral_soft);
            icono.setImageResource(R.drawable.ic_historial_cargador);
            return;
        }
        switch (donacion.getCategoria().trim()) {
            case "Ropa y calzado":
                icono.setImageResource(R.drawable.ic_historial_ropa);
                break;
            case "Material escolar":
                icono.setBackgroundResource(R.drawable.bg_coral_soft);
                icono.setImageResource(R.drawable.ic_historial_escolar);
                break;
            default:
                icono.setImageResource(R.drawable.ic_historial_caja);
        }
    }
}
