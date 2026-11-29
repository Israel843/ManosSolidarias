package com.prdev.solidaryhands;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class HistorialFormatoTest {
    @Test
    public void separaAnalisisSinPerderLaDescripcion() {
        String texto = "Ropa\nCuatro prendas.\n[Puntuación IA: 4,1/10 · Detectado: Silla]";
        assertEquals("Ropa\nCuatro prendas.", HistorialFormato.descripcion(texto));
        assertEquals("4,1/10 · Detectado: Silla", HistorialFormato.analisis(texto));
    }

    @Test
    public void conservaDescripcionSinAnalisisAdjunto() {
        String texto = "Información [Puntuación IA: ejemplo] que escribió el donante.";
        assertEquals(texto, HistorialFormato.descripcion(texto));
        assertEquals("", HistorialFormato.analisis(texto));
    }

    @Test
    public void reconoceFechasLocalesYDeServidor() {
        assertTrue(HistorialFormato.instante("15/11/2026 19:26") > 0);
        assertEquals(123, HistorialFormato.instante("1970-01-01T00:00:00.123456+00:00"));
    }

    @Test
    public void agrupaElMismoDiaYConservaLasHorasDeCadaRegistro() {
        String tarde = "29/11/2026 19:26";
        String temprano = "29/11/2026 08:05";
        assertEquals("2026-11-29", HistorialFormato.dia(tarde));
        assertEquals(HistorialFormato.dia(tarde), HistorialFormato.dia(temprano));
        assertEquals("19:26", HistorialFormato.hora(tarde));
        assertEquals("08:05", HistorialFormato.hora(temprano));
        assertEquals("", HistorialFormato.hora("29/11/2026"));
        assertEquals("", HistorialFormato.dia("Sin fecha"));
    }
}
