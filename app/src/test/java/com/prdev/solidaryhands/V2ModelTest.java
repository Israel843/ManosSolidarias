package com.prdev.solidaryhands;

import org.junit.Test;

import java.io.File;
import java.nio.file.Files;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class V2ModelTest {

    @Test
    public void testV2AssetsExistAndHaveThousandClasses() throws Exception {
        File assetsDir = new File("src/main/assets");
        File tfliteFile = new File(assetsDir, "object_classifier_v2.tflite");
        File labelsFile = new File(assetsDir, "labels_v2_es.txt");

        assertTrue("object_classifier_v2.tflite debe existir en assets", tfliteFile.exists());
        assertTrue("El modelo V2 debe pesar mas de 2MB", tfliteFile.length() > 2 * 1024 * 1024);

        assertTrue("labels_v2_es.txt debe existir en assets", labelsFile.exists());
        List<String> lines = Files.readAllLines(labelsFile.toPath());
        assertEquals(1000, lines.size());

        // Verificar que contenga los articulos clave solicitados por el usuario
        boolean hasCelular = lines.stream().anyMatch(l -> l.contains("Celular"));
        boolean hasMonitor = lines.stream().anyMatch(l -> l.contains("Monitor"));
        boolean hasPolera = lines.stream().anyMatch(l -> l.contains("Polera"));
        boolean hasChamarra = lines.stream().anyMatch(l -> l.contains("Chamarra"));
        boolean hasLicuadora = lines.stream().anyMatch(l -> l.contains("Licuadora"));
        boolean hasMotor = lines.stream().anyMatch(l -> l.contains("Motor") || l.contains("auto"));

        assertTrue("Debe incluir Celular", hasCelular);
        assertTrue("Debe incluir Monitor", hasMonitor);
        assertTrue("Debe incluir Polera", hasPolera);
        assertTrue("Debe incluir Chamarra", hasChamarra);
        assertTrue("Debe incluir Licuadora", hasLicuadora);
        assertTrue("Debe incluir Motor / Auto", hasMotor);
    }
}
