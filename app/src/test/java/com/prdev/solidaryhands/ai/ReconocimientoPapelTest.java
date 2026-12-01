package com.prdev.solidaryhands.ai;

import org.junit.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class ReconocimientoPapelTest {
    @Test
    public void ambosModelosClasificanToiletTissueComoHigiene() {
        MlKitFallbackAnalyzer.RecognizedItem papel =
                MlKitFallbackAnalyzer.mapLabel("Toilet Tissue", 0.89f);
        assertEquals("Papel higiénico", papel.objectName);
        assertEquals("Higiene y limpieza", papel.formCategory);
        assertEquals("Papel higiénico", TfliteDonationClassifier.limpiarEtiqueta("Toilet Tissue"));
        assertEquals("Higiene y limpieza",
                TfliteDonationClassifier.categoriaFormularioDeEtiqueta("Toilet Tissue"));
        assertEquals("Otros", TfliteDonationClassifier.categoriaFormularioDeEtiqueta("Taza"));
    }

    @Test
    public void evidenciaDePapelYTazaNoAutorrellenaElFormulario() {
        ScoreResult resultado = taza();
        Map<String, Float> etiquetas = new HashMap<>();
        etiquetas.put("Tableware", 0.91f);
        etiquetas.put("Cup", 0.90f);
        etiquetas.put("V2:Toilet Tissue", 0.89f);
        etiquetas.put("Shoe", 0.66f);

        DonationScorer.resolverAmbiguedadPapelYTaza(resultado, etiquetas);

        assertTrue(resultado.reconocimientoAmbiguo);
        assertFalse(resultado.puedeSugerir());
        assertNull(resultado.categoriaDetectada);
    }

    @Test
    public void conservaUnaTazaCuandoLaPistaDePapelEsDebil() {
        ScoreResult resultado = taza();
        Map<String, Float> etiquetas = new HashMap<>();
        etiquetas.put("Cup", 0.90f);
        etiquetas.put("V2:Papel higiénico", 0.12f);

        DonationScorer.resolverAmbiguedadPapelYTaza(resultado, etiquetas);

        assertTrue(resultado.puedeSugerir());
        assertEquals("Taza", resultado.objetoDetectado);
    }

    private static ScoreResult taza() {
        ScoreResult resultado = new ScoreResult();
        resultado.objetoDetectado = "Taza";
        resultado.categoriaDetectada = "Otros";
        resultado.confianzaObjeto = 0.83f;
        return resultado;
    }
}
