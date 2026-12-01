package com.prdev.solidaryhands;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.IntentCompat;

import com.google.android.material.chip.ChipGroup;
import com.prdev.solidaryhands.models.Donacion;
import com.prdev.solidaryhands.models.DonacionSupabase;
import com.prdev.solidaryhands.models.EstadoDonacion;
import com.prdev.solidaryhands.network.SessionManager;
import com.prdev.solidaryhands.network.SupabaseClient;
import com.prdev.solidaryhands.network.SupabaseConfig;
import com.prdev.solidaryhands.util.FotosDonacionVista;
import com.prdev.solidaryhands.util.FotosDonacionServicio;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class HistorialActivity extends AppCompatActivity {

    static final String EXTRA_DONACION_RECIENTE = "donacionReciente";

    private LinearLayout contenedorDonaciones;
    private Donacion reciente;
    private Call<List<DonacionSupabase>> consulta;
    private ChipGroup filtros;
    private List<Donacion> datos = Collections.emptyList();
    private boolean cargando;
    private boolean errorCarga;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_historial);
        UiInsets.aplicar(this, R.id.historialCabecera, R.id.historialScreen, false, true);

        contenedorDonaciones = findViewById(R.id.contenedorDonaciones);
        TextView titulo = findViewById(R.id.historialTitulo);
        titulo.setText(R.string.historial_titulo);
        findViewById(R.id.btnVolverHistorial).setOnClickListener(v -> finish());
        View actualizar = findViewById(R.id.btnActualizarHistorial);
        actualizar.setVisibility(View.VISIBLE);
        actualizar.setOnClickListener(v -> cargarDonaciones());
        filtros = findViewById(R.id.filtrosHistorialDonaciones);
        filtros.setOnCheckedStateChangeListener((grupo, seleccionados) -> aplicarFiltro());

        reciente = IntentCompat.getSerializableExtra(getIntent(), EXTRA_DONACION_RECIENTE, Donacion.class);
        if (reciente != null) mostrarConfirmacion();
    }

    @Override
    protected void onResume() {
        super.onResume();
        cargarDonaciones();
    }

    private void mostrarConfirmacion() {
        boolean local = EstadoDonacion.GUARDADA_LOCAL.equals(reciente.getEstado());
        View aviso = findViewById(R.id.historialConfirmacion);
        aviso.setBackgroundResource(local ? R.drawable.bg_coral_soft : R.drawable.bg_surface_soft);
        ImageView icono = aviso.findViewById(R.id.historialConfirmacionIcono);
        icono.setImageResource(local ? R.drawable.ic_home_clock : R.drawable.ic_historial_check);
        TextView titulo = aviso.findViewById(R.id.historialConfirmacionTitulo);
        titulo.setText(local ? R.string.historial_local : R.string.historial_enviada);
        TextView mensaje = aviso.findViewById(R.id.historialConfirmacionMensaje);
        mensaje.setText(local ? getString(R.string.historial_local_mensaje)
                : getString(R.string.historial_enviada_mensaje, reciente.getFundacion()));
        aviso.setVisibility(View.VISIBLE);
    }

    private void cargarDonaciones() {
        if (consulta != null) consulta.cancel();
        String userId = SessionManager.getInstance(this).getUserId();
        List<Donacion> locales = DonacionesRepositorio.obtenerTodas(this);
        locales.removeIf(donacion -> !Objects.equals(userId, donacion.getUserId()));

        boolean consultarServidor = userId != null && !userId.isEmpty() && !"demo_user".equals(userId)
                && !SupabaseConfig.SUPABASE_URL.contains("TU_PROYECTO");
        mostrarLista(locales, consultarServidor, false);
        if (!consultarServidor) return;
        FotosDonacionServicio.programar(this);

        consulta = SupabaseClient.getInstance(this).getDbService()
                .getDonacionesDonante(DonacionSupabase.CAMPOS_CON_PORTADA, "eq." + userId, "fecha_registro.desc");
        consulta.enqueue(new Callback<List<DonacionSupabase>>() {
            @Override
            public void onResponse(Call<List<DonacionSupabase>> call, Response<List<DonacionSupabase>> response) {
                if (call.isCanceled() || isFinishing() || isDestroyed()) return;
                if (!response.isSuccessful() || response.body() == null) {
                    mostrarLista(locales, false, true);
                    return;
                }

                List<Donacion> lista = new ArrayList<>();
                List<Donacion> sinFrontal = new ArrayList<>();
                for (DonacionSupabase item : response.body()) {
                    Donacion donacion = item.toDonacion();
                    lista.add(donacion);
                    if (!item.tieneFotoFrontal()) sinFrontal.add(donacion);
                }
                FotosDonacionServicio.recuperarPortadas(HistorialActivity.this, sinFrontal);
                lista.addAll(locales);
                mostrarLista(lista, false, false);
            }

            @Override
            public void onFailure(Call<List<DonacionSupabase>> call, Throwable error) {
                if (!call.isCanceled() && !isFinishing() && !isDestroyed()) {
                    mostrarLista(locales, false, true);
                }
            }
        });
    }

    @Override
    protected void onDestroy() {
        if (consulta != null) consulta.cancel();
        super.onDestroy();
    }

    private boolean mismosDatos(Donacion primera, Donacion segunda) {
        return primera.getFecha().equals(segunda.getFecha())
                && primera.getTipo().equals(segunda.getTipo())
                && primera.getFundacion().equals(segunda.getFundacion());
    }

    private void priorizarReciente(List<Donacion> lista) {
        if (reciente == null) return;
        boolean recienteLocal = EstadoDonacion.GUARDADA_LOCAL.equals(reciente.getEstado());
        for (int indice = 0; indice < lista.size(); indice++) {
            Donacion donacion = lista.get(indice);
            boolean filaLocal = EstadoDonacion.GUARDADA_LOCAL.equals(donacion.getEstado());
            boolean coincide = reciente.getId() != null
                    ? reciente.getId().equals(donacion.getId()) : mismosDatos(donacion, reciente);
            if (recienteLocal == filaLocal && coincide) {
                lista.add(0, lista.remove(indice));
                return;
            }
        }
        lista.add(0, reciente);
    }

    private void mostrarLista(List<Donacion> datos, boolean cargando, boolean error) {
        this.datos = datos;
        this.cargando = cargando;
        this.errorCarga = error;
        aplicarFiltro();
    }

    private void aplicarFiltro() {
        List<Donacion> lista = new ArrayList<>(datos);
        lista.sort(Comparator.comparingLong((Donacion d) -> HistorialFormato.instante(d.getFecha())).reversed());
        priorizarReciente(lista);
        int filtro = filtros.getCheckedChipId();
        if (filtro == R.id.historialEnCurso) {
            lista.removeIf(d -> !EstadoDonacion.pendiente(d.getEstado())
                    && !EstadoDonacion.ACEPTADA.equals(d.getEstado()));
        } else if (filtro == R.id.historialFinalizadas) {
            lista.removeIf(d -> !EstadoDonacion.finalizada(d.getEstado()));
        }
        contenedorDonaciones.removeAllViews();

        TextView contador = findViewById(R.id.txtTotalDonaciones);
        contador.setText(getResources().getQuantityString(
                R.plurals.historial_contador, lista.size(), lista.size()));
        contador.setContentDescription(getString(R.string.historial_total, lista.size()));
        contador.setVisibility(cargando ? View.GONE : View.VISIBLE);
        findViewById(R.id.historialCargando).setVisibility(cargando ? View.VISIBLE : View.GONE);
        TextView vacio = findViewById(R.id.contenedorVacio);
        vacio.setVisibility(!cargando && (lista.isEmpty() || errorCarga) ? View.VISIBLE : View.GONE);
        vacio.setText(errorCarga ? R.string.historial_error
                : filtro == R.id.historialTodas ? R.string.historial_vacio : R.string.seguimiento_sin_filtro);

        Map<String, List<Donacion>> porDia = new LinkedHashMap<>();
        for (Donacion donacion : lista) {
            String dia = HistorialFormato.dia(donacion.getFecha());
            porDia.computeIfAbsent(dia, clave -> new ArrayList<>()).add(donacion);
        }
        for (Map.Entry<String, List<Donacion>> grupo : porDia.entrySet()) {
            mostrarGrupo(grupo.getKey(), grupo.getValue());
        }
    }

    private void mostrarGrupo(String dia, List<Donacion> donaciones) {
        View seccion = getLayoutInflater().inflate(R.layout.grupo_historial_dia, contenedorDonaciones, false);
        TextView titulo = seccion.findViewById(R.id.historialDia);
        titulo.setText(dia.isEmpty() ? getString(R.string.historial_sin_fecha)
                : HistorialFormato.encabezadoDia(dia));
        LinearLayout filas = seccion.findViewById(R.id.historialFilas);
        for (Donacion donacion : donaciones) {
            if (filas.getChildCount() > 0) {
                getLayoutInflater().inflate(R.layout.separador_historial_donacion, filas, true);
            }
            crearFila(filas, donacion);
        }
        contenedorDonaciones.addView(seccion);
    }

    private void crearFila(LinearLayout filas, Donacion donacion) {
        View tarjeta = getLayoutInflater().inflate(R.layout.item_historial_donacion, filas, false);
        HistorialFormato.enlazarResumen(tarjeta, donacion);
        FotosDonacionVista.mostrarPortada(tarjeta.findViewById(R.id.historialMiniatura),
                tarjeta.findViewById(R.id.historialIcono), donacion, true);
        TextView fundacion = tarjeta.findViewById(R.id.historialFundacion);
        String nombre = HistorialFormato.texto(this, donacion.getFundacion());
        boolean delServidor = donacion.getId() != null
                && !EstadoDonacion.GUARDADA_LOCAL.equals(donacion.getEstado());
        fundacion.setText(delServidor ? getString(R.string.historial_unir, nombre,
                getString(R.string.seguimiento_referencia, donacion.getId())) : nombre);
        TextView fecha = tarjeta.findViewById(R.id.historialFecha);
        String hora = HistorialFormato.hora(donacion.getFecha());
        fecha.setText(hora);
        fecha.setVisibility(hora.isEmpty() ? View.GONE : View.VISIBLE);
        TextView entrega = tarjeta.findViewById(R.id.historialEntrega);
        entrega.setText(donacion.getEntrega());
        entrega.setVisibility(donacion.getEntrega().isEmpty() ? View.GONE : View.VISIBLE);
        tarjeta.setOnClickListener(v -> startActivity(new Intent(this, DetalleDonacionActivity.class)
                .putExtra(DetalleDonacionActivity.EXTRA_DONACION, donacion)));
        filas.addView(tarjeta);
    }
}
