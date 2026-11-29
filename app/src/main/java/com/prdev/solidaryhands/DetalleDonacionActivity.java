package com.prdev.solidaryhands;

import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.IntentCompat;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.DataSource;
import com.bumptech.glide.load.engine.GlideException;
import com.bumptech.glide.request.RequestListener;
import com.bumptech.glide.request.target.Target;
import com.prdev.solidaryhands.models.Donacion;
import com.prdev.solidaryhands.network.SessionManager;
import com.prdev.solidaryhands.util.FotosDonacion;

import java.io.File;

public class DetalleDonacionActivity extends AppCompatActivity {
    static final String EXTRA_DONACION = "donacion";
    private boolean analisisAbierto;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Donacion donacion = IntentCompat.getSerializableExtra(getIntent(), EXTRA_DONACION, Donacion.class);
        if (donacion == null) {
            finish();
            return;
        }

        setContentView(R.layout.activity_historial_detalle);
        UiInsets.aplicar(this, R.id.historialCabecera, R.id.historialScreen, false, true);
        findViewById(R.id.btnVolverHistorial).setOnClickListener(v -> finish());
        ponerTexto(R.id.historialTitulo, getString(R.string.historial_detalle));
        HistorialFormato.enlazarResumen(findViewById(R.id.historialScreen), donacion);
        mostrarPortada(donacion);

        String cantidad = (donacion.getCantidad() + " " + donacion.getUnidad()).trim();
        ponerTexto(R.id.historialCantidad, getString(R.string.historial_unir,
                HistorialFormato.texto(this, cantidad), HistorialFormato.texto(this, donacion.getCategoria())));
        ponerTexto(R.id.historialFundacion, HistorialFormato.texto(this, donacion.getFundacion()));
        ponerTexto(R.id.historialEntrega, HistorialFormato.texto(this, donacion.getEntrega()));
        ponerTexto(R.id.historialFecha, HistorialFormato.texto(this, HistorialFormato.fecha(donacion.getFecha(), true)));
        ponerTexto(R.id.historialCondicion, HistorialFormato.texto(this, donacion.getCondicion()));
        String descripcion = HistorialFormato.descripcion(donacion.getDescripcion());
        ponerTexto(R.id.historialDescripcion, descripcion.isEmpty()
                ? getString(R.string.historial_sin_descripcion) : descripcion);

        String analisis = HistorialFormato.analisis(donacion.getDescripcion());
        if (!analisis.isEmpty()) {
            findViewById(R.id.historialAnalisis).setVisibility(View.VISIBLE);
            ponerTexto(R.id.historialAnalisisTexto, getString(R.string.historial_puntaje_ia, analisis));
            mostrarAnalisis(savedInstanceState != null && savedInstanceState.getBoolean("analisisAbierto"));
            findViewById(R.id.historialVerAnalisis).setOnClickListener(v -> mostrarAnalisis(!analisisAbierto));
        }
    }

    private void mostrarPortada(Donacion donacion) {
        String usuario = SessionManager.getInstance(this).getUserId();
        File archivo = FotosDonacion.obtener(this, donacion, usuario);
        if (archivo == null) return;

        ImageView portada = findViewById(R.id.historialPortada);
        View icono = findViewById(R.id.historialIcono);
        Glide.with(this).load(archivo).override(1000).fitCenter()
                .listener(new RequestListener<Drawable>() {
                    @Override
                    public boolean onLoadFailed(GlideException error, Object modelo,
                                                Target<Drawable> destino, boolean primero) {
                        return false;
                    }

                    @Override
                    public boolean onResourceReady(Drawable imagen, Object modelo,
                                                   Target<Drawable> destino,
                                                   DataSource origen, boolean primero) {
                        portada.setVisibility(View.VISIBLE);
                        icono.setVisibility(View.GONE);
                        return false;
                    }
                }).into(portada);
    }

    private void ponerTexto(int id, String valor) {
        TextView texto = findViewById(id);
        texto.setText(valor);
    }

    private void mostrarAnalisis(boolean abierto) {
        analisisAbierto = abierto;
        findViewById(R.id.historialAnalisisTexto).setVisibility(abierto ? View.VISIBLE : View.GONE);
        Button boton = findViewById(R.id.historialVerAnalisis);
        boton.setText(abierto ? R.string.historial_ocultar_analisis : R.string.historial_ver_analisis);
    }

    @Override
    protected void onSaveInstanceState(Bundle estado) {
        super.onSaveInstanceState(estado);
        estado.putBoolean("analisisAbierto", analisisAbierto);
    }
}
