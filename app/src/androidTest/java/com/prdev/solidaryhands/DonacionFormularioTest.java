package com.prdev.solidaryhands;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Intent;
import android.widget.EditText;
import android.widget.TextView;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class DonacionFormularioTest {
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
