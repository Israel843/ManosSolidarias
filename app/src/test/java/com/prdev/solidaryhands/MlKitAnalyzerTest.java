package com.prdev.solidaryhands;

import com.prdev.solidaryhands.ai.ColorExtractor;
import com.prdev.solidaryhands.ai.MlKitFallbackAnalyzer;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class MlKitAnalyzerTest {

    @Test
    public void testObjectAndCategoryMapping() {
        MlKitFallbackAnalyzer.RecognizedItem blender = MlKitFallbackAnalyzer.mapLabel("Blender", 0.85f);
        assertNotNull(blender);
        assertEquals("Licuadora", blender.objectName);
        assertEquals("Electrodomésticos", blender.formCategory);
        assertFalse(blender.isGeneric);

        MlKitFallbackAnalyzer.RecognizedItem tv = MlKitFallbackAnalyzer.mapLabel("Television", 0.90f);
        assertNotNull(tv);
        assertEquals("Televisor", tv.objectName);
        assertEquals("Tecnología", tv.formCategory);
        assertFalse(tv.isGeneric);

        MlKitFallbackAnalyzer.RecognizedItem puzzle = MlKitFallbackAnalyzer.mapLabel("Jigsaw puzzle", 0.78f);
        assertNotNull(puzzle);
        assertEquals("Rompecabezas", puzzle.objectName);
        assertEquals("Juguetes", puzzle.formCategory);
        assertFalse(puzzle.isGeneric);

        MlKitFallbackAnalyzer.RecognizedItem broom = MlKitFallbackAnalyzer.mapLabel("Broom", 0.80f);
        assertNotNull(broom);
        assertEquals("Escoba", broom.objectName);
        assertEquals("Higiene y limpieza", broom.formCategory);
        assertFalse(broom.isGeneric);

        MlKitFallbackAnalyzer.RecognizedItem detergent = MlKitFallbackAnalyzer.mapLabel("Detergent", 0.75f);
        assertNotNull(detergent);
        assertEquals("Detergente", detergent.objectName);
        assertEquals("Higiene y limpieza", detergent.formCategory);
        assertFalse(detergent.isGeneric);
    }

    @Test
    public void testGenericAndAbstractLabels() {
        MlKitFallbackAnalyzer.RecognizedItem generic = MlKitFallbackAnalyzer.mapLabel("Home appliance", 0.88f);
        assertNotNull(generic);
        assertEquals("Electrodomésticos", generic.formCategory);
        assertTrue(generic.isGeneric);

        assertNull(MlKitFallbackAnalyzer.mapLabel("Product", 0.95f));
        assertNull(MlKitFallbackAnalyzer.mapLabel("Plastic", 0.90f));
    }

    @Test
    public void testSpanishColorFormatting() {
        assertEquals("Licuadora blanca", ColorExtractor.formatObjectWithColor("Licuadora", "Blanco"));
        assertEquals("Televisor negro", ColorExtractor.formatObjectWithColor("Televisor", "Negro"));
        assertEquals("Rompecabezas blanco", ColorExtractor.formatObjectWithColor("Rompecabezas", "Blanco"));
        assertEquals("Zapatillas azules", ColorExtractor.formatObjectWithColor("Zapatillas", "Azul"));
        assertEquals("Escoba roja", ColorExtractor.formatObjectWithColor("Escoba", "Rojo"));
        assertEquals("Silla café", ColorExtractor.formatObjectWithColor("Silla", "Café"));
    }
}
