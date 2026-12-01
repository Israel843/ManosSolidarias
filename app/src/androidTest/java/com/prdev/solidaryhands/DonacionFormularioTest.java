package com.prdev.solidaryhands;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.SystemClock;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.io.File;
import java.io.FileOutputStream;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class DonacionFormularioTest {
    @Test
    public void donacionDesdeNecesidadPuedeReemplazarSoloLaFotoDañadaYContinuar() throws Exception {
        Instrumentation test = InstrumentationRegistry.getInstrumentation();
        File cache = test.getTargetContext().getCacheDir();
        File foto = File.createTempFile("foto-donacion-prueba", ".jpg", cache);
        File dañada = File.createTempFile("foto-corrupta-prueba", ".jpg", cache);
        Bitmap bitmap = Bitmap.createBitmap(640, 480, Bitmap.Config.ARGB_8888);
        try (FileOutputStream salida = new FileOutputStream(foto)) {
            int[] pixeles = new int[640 * 480];
            for (int i = 0; i < pixeles.length; i++) {
                pixeles[i] = ((i % 640 / 16) + (i / 640 / 16)) % 2 == 0
                        ? 0xff404040 : 0xffd8d8d8;
            }
            bitmap.setPixels(pixeles, 0, 640, 0, 0, 640, 480);
            assertTrue(bitmap.compress(Bitmap.CompressFormat.JPEG, 90, salida));
        } finally {
            bitmap.recycle();
        }
        Intent abrir = new Intent(test.getTargetContext(), DonacionActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra("categoriaSugerida", "Ropa y calzado")
                .putExtra("fundacionSugerida", "Fundación de prueba")
                .putExtra("fundacionIdSugerida", 42L)
                .putExtra("necesidadIdSugerida", 15L);
        DonacionActivity pantalla = (DonacionActivity) test.startActivitySync(abrir);
        try {
            test.runOnMainSync(() -> {
                ((EditText) pantalla.findViewById(R.id.edtTipoObjeto)).setText("Bufanda");
                ((EditText) pantalla.findViewById(R.id.edtDescripcion)).setText("Bufanda gris");
                ((EditText) pantalla.findViewById(R.id.edtCantidad)).setText("1");
                ((Spinner) pantalla.findViewById(R.id.spnCondicion)).setSelection(1);
                recibirFoto(pantalla, 0, foto);
                recibirFoto(pantalla, 1, dañada);
                recibirFoto(pantalla, 2, foto);
                pantalla.findViewById(R.id.btnSiguiente2).performClick();
            });
            esperar(test, () -> ((TextView) pantalla.findViewById(R.id.resumenIA))
                    .getText().toString().contains("No se pudo abrir «Fotografía trasera»"));
            test.runOnMainSync(() -> {
                assertEquals("Bufanda", ((EditText) pantalla.findViewById(R.id.edtTipoObjeto)).getText().toString());
                assertEquals("Ropa y calzado", ((Spinner) pantalla.findViewById(R.id.spnCategoria)).getSelectedItem());
                assertTrue(pantalla.findViewById(R.id.contextoNecesidad).isShown());
                recibirFoto(pantalla, 1, foto);
                pantalla.findViewById(R.id.btnSiguiente2).performClick();
            });
            esperar(test, () -> ((TextView) pantalla.findViewById(R.id.resumenIA))
                    .getText().toString().contains(" · Fotos "));
            test.runOnMainSync(() -> pantalla.findViewById(R.id.btnSiguiente1).performClick());
            esperar(test, () -> pantalla.findViewById(R.id.seccionDestino).isShown());
        } finally {
            test.runOnMainSync(pantalla::finish);
            foto.delete();
            dañada.delete();
        }
    }

    private static void recibirFoto(DonacionActivity pantalla, int indice, File foto) {
        pantalla.onActivityResult(200 + indice, Activity.RESULT_OK,
                new Intent().putExtra(ScannerActivity.EXTRA_RUTA_FOTO, foto.getAbsolutePath()));
    }

    private static void esperar(Instrumentation test, BooleanSupplier condicion) {
        AtomicBoolean listo = new AtomicBoolean();
        long limite = SystemClock.elapsedRealtime() + 45_000;
        do {
            test.runOnMainSync(() -> listo.set(condicion.getAsBoolean()));
            if (listo.get()) return;
            SystemClock.sleep(100);
        } while (SystemClock.elapsedRealtime() < limite);
        fail("No se alcanzó el estado esperado de la donación");
    }

    @Test
    public void pedirFotosConservaElBorradorEnLaMismaPantalla() {
        Instrumentation test = InstrumentationRegistry.getInstrumentation();
        Intent abrir = new Intent(test.getTargetContext(), DonacionActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        Activity pantalla = test.startActivitySync(abrir);
        try {
            test.runOnMainSync(() -> {
                EditText tipo = pantalla.findViewById(R.id.edtTipoObjeto);
                tipo.setText("Mochila azul");
                assertTrue(pantalla.findViewById(R.id.btnFrente).isShown());
                pantalla.findViewById(R.id.btnSiguiente1).performClick();
                TextView resumen = pantalla.findViewById(R.id.resumenIA);
                assertTrue(resumen.getText().toString().contains("fotografías"));
                assertEquals("Mochila azul", tipo.getText().toString());
            });
        } finally {
            test.runOnMainSync(pantalla::finish);
        }
    }
}
