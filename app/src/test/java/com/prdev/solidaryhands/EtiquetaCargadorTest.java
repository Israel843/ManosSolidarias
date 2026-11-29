package com.prdev.solidaryhands;

import com.prdev.solidaryhands.ai.EtiquetaCargador;
import com.prdev.solidaryhands.ai.ScoreResult;
import org.junit.Test;
import static org.junit.Assert.*;

public class EtiquetaCargadorTest {
    @Test public void identificaEtiquetaDeAlimentacion() {
        assertTrue(EtiquetaCargador.reconoce("USB CHARGER"));
        assertTrue(EtiquetaCargador.reconoce("INPUT 100-240V ~ 50Hz\nOUTPUT: 5V 3A"));
        assertFalse(EtiquetaCargador.reconoce("120W"));
        assertFalse(EtiquetaCargador.reconoce("Carton"));
    }

    @Test public void etiquetaGenericaNoCompletaLaDonacion() {
        ScoreResult resultado = new ScoreResult();
        resultado.objetoDetectado = "Carton";
        resultado.categoriaDetectada = "Objetos Varios";
        resultado.confianzaObjeto = 0.95f;
        assertFalse(resultado.puedeSugerir());
    }

    @Test public void sugerenciaModeradaRequiereDosVistasCoincidentes() {
        ScoreResult resultado = new ScoreResult();
        resultado.objetoDetectado = "Laptop";
        resultado.categoriaDetectada = "Tecnología";
        resultado.confianzaObjeto = 0.36f;
        resultado.vistasCoincidentes = 1;
        assertFalse(resultado.puedeSugerir());
        resultado.vistasCoincidentes = 2;
        assertTrue(resultado.puedeSugerir());
    }
}
