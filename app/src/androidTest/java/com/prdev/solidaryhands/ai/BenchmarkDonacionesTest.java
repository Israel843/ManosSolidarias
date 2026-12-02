package com.prdev.solidaryhands.ai;

import android.content.Context;
import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.SystemClock;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.prdev.solidaryhands.util.ImagenUtil;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Assume;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertTrue;

@RunWith(AndroidJUnit4.class)
public class BenchmarkDonacionesTest {
    private static final String MANIFIESTO = "benchmark.json";

    @Test
    public void mideElReconocimientoActualConFotosEtiquetadas() throws Exception {
        Context aplicacion = InstrumentationRegistry.getInstrumentation().getTargetContext();
        AssetManager assets = InstrumentationRegistry.getInstrumentation().getContext().getAssets();
        JSONArray casos = leerCasos(assets);
        JSONArray detalle = new JSONArray();
        int sugerencias = 0;
        int objetosCorrectos = 0;
        int ambosCorrectos = 0;
        int erroresMotor = 0;
        long tiempoTotalMs = 0;

        DonationScorer motor = new DonationScorer(aplicacion);
        try {
            for (int i = 0; i < casos.length(); i++) {
                JSONObject caso = casos.getJSONObject(i);
                if (!"test".equals(caso.getString("split"))) continue;
                long inicio = SystemClock.elapsedRealtime();
                ScoreResult resultado = analizar(motor, aplicacion, assets, caso.getJSONArray("photos"));
                long tiempoMs = SystemClock.elapsedRealtime() - inicio;
                tiempoTotalMs += tiempoMs;
                if ("Error".equals(resultado.motor)) erroresMotor++;

                boolean sugerida = resultado.puedeSugerir();
                boolean objetoCorrecto = sugerida && coinciden(caso.getString("label"), resultado.objetoDetectado);
                boolean ambos = objetoCorrecto && coinciden(caso.getString("category"), resultado.categoriaDetectada);
                if (sugerida) sugerencias++;
                if (objetoCorrecto) objetosCorrectos++;
                if (ambos) ambosCorrectos++;

                detalle.put(new JSONObject()
                        .put("id", caso.getString("id"))
                        .put("esperado", caso.getString("label"))
                        .put("categoria_esperada", caso.getString("category"))
                        .put("sugerencia", sugerida ? resultado.objetoDetectado : JSONObject.NULL)
                        .put("categoria_sugerida", sugerida ? resultado.categoriaDetectada : JSONObject.NULL)
                        .put("modelo", resultado.motor)
                        .put("ms", tiempoMs));
            }
        } finally {
            motor.close();
        }

        int total = detalle.length();
        assertTrue("El manifiesto necesita al menos un caso con split=test.", total > 0);
        JSONObject informe = new JSONObject()
                .put("casos", total)
                .put("sugerencias", sugerencias)
                .put("abstenciones", total - sugerencias - erroresMotor)
                .put("errores_motor", erroresMotor)
                .put("cobertura", (double) sugerencias / total)
                .put("precision_objeto", sugerencias == 0 ? JSONObject.NULL : (double) objetosCorrectos / sugerencias)
                .put("precision_objeto_y_categoria", sugerencias == 0 ? JSONObject.NULL : (double) ambosCorrectos / sugerencias)
                .put("promedio_ms", (double) tiempoTotalMs / total)
                .put("resultados", detalle);
        try (FileOutputStream archivo = aplicacion.openFileOutput("benchmark-ia.json", Context.MODE_PRIVATE)) {
            archivo.write(informe.toString(2).getBytes(StandardCharsets.UTF_8));
        }
        assertTrue("El motor falló en algunos casos. Revisa benchmark-ia.json.", erroresMotor == 0);
    }

    private static JSONArray leerCasos(AssetManager assets) throws Exception {
        InputStream manifiesto;
        try {
            manifiesto = assets.open(MANIFIESTO);
        } catch (IOException error) {
            Assume.assumeNoException("Configura -PfotosBenchmark con el conjunto privado.", error);
            return new JSONArray();
        }
        try (InputStream entrada = manifiesto; ByteArrayOutputStream salida = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096];
            int leidos;
            while ((leidos = entrada.read(buffer)) != -1) salida.write(buffer, 0, leidos);
            return new JSONArray(salida.toString(StandardCharsets.UTF_8.name()));
        }
    }

    private static ScoreResult analizar(DonationScorer motor, Context aplicacion,
                                       AssetManager assets, JSONArray rutas) throws Exception {
        List<Bitmap> fotos = new ArrayList<>();
        try {
            for (int i = 0; i < rutas.length(); i++) {
                File temporal = File.createTempFile("benchmark-", ".jpg", aplicacion.getCacheDir());
                try {
                    try (InputStream imagen = assets.open(rutas.getString(i));
                         FileOutputStream copia = new FileOutputStream(temporal)) {
                        byte[] buffer = new byte[8192];
                        int leidos;
                        while ((leidos = imagen.read(buffer)) != -1) copia.write(buffer, 0, leidos);
                    }
                    fotos.add(ImagenUtil.cargarBitmap(aplicacion, Uri.fromFile(temporal), 960));
                } finally {
                    temporal.delete();
                }
            }
        } catch (Exception | AssertionError error) {
            for (Bitmap foto : fotos) foto.recycle();
            throw error;
        }

        AtomicReference<ScoreResult> resultado = new AtomicReference<>();
        CountDownLatch listo = new CountDownLatch(1);
        motor.evaluate(fotos, null, null, valor -> {
            resultado.set(valor);
            for (Bitmap foto : fotos) {
                if (!foto.isRecycled()) foto.recycle();
            }
            listo.countDown();
        });
        assertTrue("Se agotó el tiempo de análisis.", listo.await(90, TimeUnit.SECONDS));
        return resultado.get();
    }

    private static boolean coinciden(String esperado, String obtenido) {
        return obtenido != null && normalizar(esperado).equals(normalizar(obtenido));
    }

    private static String normalizar(String valor) {
        return Normalizer.normalize(valor.trim().toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
    }
}
