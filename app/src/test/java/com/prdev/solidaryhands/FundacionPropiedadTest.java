package com.prdev.solidaryhands;

import com.prdev.solidaryhands.models.Fundacion;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class FundacionPropiedadTest {
    @Test
    public void soloLaCuentaVinculadaPuedeGestionarLaFundacion() {
        Fundacion fundacion = new Fundacion();
        fundacion.setId(22L);
        fundacion.setNombre("Fundación Alalay");
        assertFalse(fundacion.perteneceA(null));
        assertFalse(fundacion.perteneceA("fundador"));

        fundacion.setUsuarioId("fundador");
        assertTrue(fundacion.perteneceA("fundador"));
        assertFalse(fundacion.perteneceA("otro-usuario"));

        fundacion.setId(null);
        assertFalse(fundacion.perteneceA("fundador"));
    }
}
