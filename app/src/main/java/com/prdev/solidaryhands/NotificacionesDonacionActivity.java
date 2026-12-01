package com.prdev.solidaryhands;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.prdev.solidaryhands.models.NotificacionDonacion;
import com.prdev.solidaryhands.network.SessionManager;
import com.prdev.solidaryhands.network.SupabaseClient;

import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class NotificacionesDonacionActivity extends AppCompatActivity {
    private static final int PAGINA = 30;
    private TextView estado;
    private LinearLayout lista;
    private Button mas;
    private Call<List<NotificacionDonacion>> consulta;

    @Override
    protected void onCreate(Bundle estadoGuardado) {
        super.onCreate(estadoGuardado);
        setContentView(R.layout.activity_notificaciones_donacion);
        UiInsets.aplicar(this, R.id.historialCabecera, R.id.historialScreen, false, true);
        ((TextView) findViewById(R.id.historialTitulo)).setText(R.string.avisos_donacion_titulo);
        findViewById(R.id.btnVolverHistorial).setOnClickListener(v -> finish());
        estado = findViewById(R.id.avisosDonacionEstado);
        lista = findViewById(R.id.avisosDonacionLista);
        mas = findViewById(R.id.avisosDonacionMas);
    }

    @Override
    protected void onResume() {
        super.onResume();
        cargar(null);
    }

    private void cargar(String antesDe) {
        if (consulta != null) consulta.cancel();
        if (antesDe == null) lista.removeAllViews();
        mas.setVisibility(View.GONE);
        estado.setVisibility(View.VISIBLE);
        String usuario = SessionManager.getInstance(this).getUserId();
        if (usuario == null || usuario.isEmpty() || "demo_user".equals(usuario)) {
            estado.setText(R.string.avisos_donacion_vacio);
            return;
        }
        estado.setText(R.string.avisos_donacion_cargando);
        consulta = SupabaseClient.getInstance(this).getDbService().getNotificacionesDonacion(PAGINA, antesDe);
        consulta.enqueue(new Callback<List<NotificacionDonacion>>() {
            @Override
            public void onResponse(Call<List<NotificacionDonacion>> call, Response<List<NotificacionDonacion>> response) {
                if (call.isCanceled() || isFinishing() || isDestroyed()) return;
                if (!response.isSuccessful() || response.body() == null) {
                    mostrarError(antesDe);
                    return;
                }
                List<NotificacionDonacion> avisos = response.body();
                for (NotificacionDonacion aviso : avisos) mostrarAviso(aviso);
                estado.setText(R.string.avisos_donacion_vacio);
                estado.setVisibility(lista.getChildCount() == 0 ? View.VISIBLE : View.GONE);
                if (avisos.size() == PAGINA) {
                    long ultimo = avisos.get(avisos.size() - 1).getId();
                    mas.setText(R.string.avisos_donacion_mas);
                    mas.setOnClickListener(v -> cargar("lt." + ultimo));
                    mas.setVisibility(View.VISIBLE);
                }
            }

            @Override
            public void onFailure(Call<List<NotificacionDonacion>> call, Throwable error) {
                if (!call.isCanceled() && !isFinishing() && !isDestroyed()) mostrarError(antesDe);
            }
        });
    }

    private void mostrarError(String antesDe) {
        estado.setText(R.string.avisos_donacion_error);
        mas.setText(R.string.destino_reintentar);
        mas.setOnClickListener(v -> cargar(antesDe));
        mas.setVisibility(View.VISIBLE);
    }

    private void mostrarAviso(NotificacionDonacion aviso) {
        View fila = getLayoutInflater().inflate(R.layout.item_notificacion_donacion, lista, false);
        ((TextView) fila.findViewById(R.id.avisoDonacionTitulo)).setText(titulo(aviso.getEvento()));
        String fecha = HistorialFormato.fecha(aviso.getFecha(), true);
        String dato = aviso.getObjeto().isEmpty() ? fecha : getString(R.string.historial_unir, aviso.getObjeto(), fecha);
        ((TextView) fila.findViewById(R.id.avisoDonacionFecha)).setText(aviso.isLeida()
                ? dato : getString(R.string.avisos_donacion_nuevo, dato));
        if (!aviso.isLeida()) fila.setBackgroundResource(R.drawable.bg_surface_soft);
        fila.setOnClickListener(v -> startActivity(new Intent(this, DetalleDonacionActivity.class)
                .putExtra(DetalleDonacionActivity.EXTRA_ID, aviso.getDonacionId())
                .putExtra(DetalleDonacionActivity.EXTRA_NOTIFICACION, aviso.isLeida() ? -1L : aviso.getId())));
        lista.addView(fila);
    }

    private int titulo(String evento) {
        if (evento == null) return R.string.avisos_donacion_actualizada;
        switch (evento) {
            case "EN_REVISION": return R.string.avisos_donacion_revision;
            case "ACEPTADA": return R.string.avisos_donacion_aceptada;
            case "REPROGRAMADA": return R.string.avisos_donacion_reprogramada;
            case "RECHAZADA": return R.string.avisos_donacion_rechazada;
            case "RECIBIDA": return R.string.avisos_donacion_recibida;
            default: return R.string.avisos_donacion_actualizada;
        }
    }

    @Override
    protected void onDestroy() {
        if (consulta != null) consulta.cancel();
        super.onDestroy();
    }
}
