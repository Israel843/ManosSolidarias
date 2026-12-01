package com.prdev.solidaryhands;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.prdev.solidaryhands.models.Donacion;
import com.prdev.solidaryhands.models.Necesidad;
import com.prdev.solidaryhands.network.SupabaseClient;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class NecesidadesActivity extends AppCompatActivity {
    private LinearLayout contenedor;
    private LinearLayout contenedorEstado;
    private TextView resumen;
    private TextView txtEstado;
    private ProgressBar progreso;
    private Button btnReintentar;
    private View btnDonarDesdeEstado;
    private Chip filtroTodas;
    private Chip filtroUrgentes;
    private Chip filtroCoinciden;
    private List<Necesidad> necesidadesActivas = Collections.emptyList();
    private String categoriaReferencia = "";
    private boolean cargando;
    private Call<List<Necesidad>> consultaNecesidades;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_necesidades);
        UiInsets.aplicar(this, R.id.necesidadesHeader, R.id.necesidadesScroll, false, true);

        contenedor = findViewById(R.id.contenedorNecesidadesActivas);
        contenedorEstado = findViewById(R.id.contenedorEstadoNecesidades);
        resumen = findViewById(R.id.txtResumenCoincidencias);
        txtEstado = findViewById(R.id.txtEstadoNecesidades);
        progreso = findViewById(R.id.progresoNecesidades);
        btnReintentar = findViewById(R.id.btnReintentarNecesidades);
        btnDonarDesdeEstado = findViewById(R.id.btnDonarDesdeEstado);
        filtroTodas = findViewById(R.id.filtroTodas);
        filtroUrgentes = findViewById(R.id.filtroUrgentes);
        filtroCoinciden = findViewById(R.id.filtroCoinciden);
        findViewById(R.id.btnVolverNecesidades).setOnClickListener(v -> finish());
        findViewById(R.id.btnActualizarNecesidades).setOnClickListener(v -> cargarNecesidades());
        btnReintentar.setOnClickListener(v -> cargarNecesidades());
        btnDonarDesdeEstado.setOnClickListener(v ->
                startActivity(new Intent(this, DonacionActivity.class)));

        filtroTodas.setOnClickListener(v -> cambiarFiltro());
        filtroUrgentes.setOnClickListener(v -> cambiarFiltro());
        filtroCoinciden.setOnClickListener(v -> cambiarFiltro());

        List<Donacion> donaciones = DonacionesRepositorio.obtenerTodas(this);
        if (!donaciones.isEmpty()) categoriaReferencia = donaciones.get(0).getCategoria();
        filtroCoinciden.setVisibility(categoriaReferencia.isEmpty() ? View.GONE : View.VISIBLE);
    }

    @Override
    protected void onResume() {
        super.onResume();
        cargarNecesidades();
    }

    private void cargarNecesidades() {
        if (cargando) return;
        cargando = true;
        progreso.setVisibility(View.VISIBLE);
        contenedorEstado.setVisibility(View.GONE);
        if (necesidadesActivas.isEmpty()) {
            contenedor.removeAllViews();
            resumen.setText("Buscando las necesidades publicadas por las fundaciones...");
        } else {
            resumen.setText("Actualizando necesidades...");
        }

        consultaNecesidades = SupabaseClient.getInstance(this).getDbService()
                .getNecesidadesActivas("*,fundacion:fundaciones(nombre)", "eq.ACTIVA");
        consultaNecesidades.enqueue(new Callback<List<Necesidad>>() {
                    @Override
                    public void onResponse(Call<List<Necesidad>> call,
                                           Response<List<Necesidad>> response) {
                        if (isFinishing() || isDestroyed()) return;
                        cargando = false;
                        progreso.setVisibility(View.GONE);
                        if (!response.isSuccessful() || response.body() == null) {
                            manejarErrorCarga("No pudimos cargar las necesidades. Inténtalo de nuevo en un momento.");
                            return;
                        }
                        necesidadesActivas = NecesidadesRepositorio.ordenar(
                                response.body(), categoriaReferencia);
                        aplicarFiltro();
                    }

                    @Override
                    public void onFailure(Call<List<Necesidad>> call, Throwable throwable) {
                        if (call.isCanceled() || isFinishing() || isDestroyed()) return;
                        cargando = false;
                        progreso.setVisibility(View.GONE);
                        manejarErrorCarga("Revisa tu conexión a internet e inténtalo de nuevo.");
                    }
                });
    }

    private void mostrarNecesidades(List<Necesidad> necesidades) {
        if (necesidades == null) necesidades = Collections.emptyList();
        contenedor.removeAllViews();

        int total = necesidades.size();
        String conteo = getResources().getQuantityString(R.plurals.necesidades_resultados, total, total);
        resumen.setText(filtroCoinciden.isChecked()
                ? getString(R.string.necesidades_resultados_categoria, conteo, categoriaReferencia)
                : conteo);

        if (necesidades.isEmpty()) {
            boolean hayFiltro = !filtroTodas.isChecked() && !necesidadesActivas.isEmpty();
            txtEstado.setText(hayFiltro
                    ? "No hay necesidades en este filtro. Prueba viendo todas las necesidades activas."
                    : "Todavía no hay necesidades activas. También puedes iniciar una donación y elegir la fundación al final.");
            btnReintentar.setText(hayFiltro ? "Ver todas" : "Actualizar");
            btnReintentar.setOnClickListener(v -> {
                if (hayFiltro) {
                    filtroTodas.setChecked(true);
                    aplicarFiltro();
                } else {
                    cargarNecesidades();
                }
            });
            btnDonarDesdeEstado.setVisibility(hayFiltro ? View.GONE : View.VISIBLE);
            contenedorEstado.setVisibility(View.VISIBLE);
            return;
        }

        contenedorEstado.setVisibility(View.GONE);
        for (Necesidad necesidad : necesidades) {
            contenedor.addView(crearTarjeta(necesidad));
        }
    }

    private void mostrarError(String mensaje) {
        resumen.setText("No se pudieron actualizar las necesidades.");
        txtEstado.setText(mensaje);
        btnReintentar.setText("Volver a intentar");
        btnReintentar.setOnClickListener(v -> cargarNecesidades());
        btnDonarDesdeEstado.setVisibility(View.GONE);
        contenedorEstado.setVisibility(View.VISIBLE);
    }

    private void manejarErrorCarga(String mensaje) {
        if (necesidadesActivas.isEmpty()) {
            mostrarError(mensaje);
            return;
        }
        aplicarFiltro();
        resumen.append(" · No se pudo actualizar.");
        android.widget.Toast.makeText(this,
                "Mostramos la última información disponible.",
                android.widget.Toast.LENGTH_LONG).show();
    }

    private void cambiarFiltro() {
        findViewById(R.id.necesidadesScroll).scrollTo(0, 0);
        if (!necesidadesActivas.isEmpty()) aplicarFiltro();
    }

    private void aplicarFiltro() {
        List<Necesidad> filtradas = new ArrayList<>();
        for (Necesidad necesidad : necesidadesActivas) {
            if (filtroUrgentes.isChecked()
                    && !"ALTA".equalsIgnoreCase(necesidad.getUrgencia())) continue;
            if (filtroCoinciden.isChecked()
                    && !NecesidadesRepositorio.coincide(necesidad, categoriaReferencia)) continue;
            filtradas.add(necesidad);
        }
        mostrarNecesidades(filtradas);
    }

    private View crearTarjeta(Necesidad necesidad) {
        View card = getLayoutInflater().inflate(R.layout.item_necesidad_activa, contenedor, false);
        TextView categoria = card.findViewById(R.id.necesidadCategoria);
        String nombreCategoria = necesidad.getCategoria().trim();
        categoria.setText(nombreCategoria.isEmpty()
                ? getString(R.string.necesidades_categoria_general) : nombreCategoria);
        TextView fundacion = card.findViewById(R.id.necesidadFundacion);
        fundacion.setText(necesidad.getFundacion());
        ImageView icono = card.findViewById(R.id.necesidadIcono);
        icono.setImageResource(iconoCategoria(necesidad.getCategoria()));
        TextView cantidad = card.findViewById(R.id.necesidadCantidad);
        cantidad.setText(getString(R.string.necesidades_meta, necesidad.getCantidad()));
        TextView descripcion = card.findViewById(R.id.necesidadDescripcion);
        descripcion.setText(necesidad.getDescripcion().trim());
        descripcion.setVisibility(descripcion.length() == 0 ? View.GONE : View.VISIBLE);
        TextView urgencia = card.findViewById(R.id.necesidadUrgencia);
        mostrarUrgencia(urgencia, necesidad.getUrgencia());

        MaterialButton donar = card.findViewById(R.id.necesidadDonar);
        donar.setContentDescription(getString(R.string.necesidades_donar_a,
                categoria.getText(), necesidad.getFundacion()));
        donar.setOnClickListener(v -> {
            Intent intent = new Intent(this, DonacionActivity.class);
            intent.putExtra("categoriaSugerida", necesidad.getCategoria());
            intent.putExtra("fundacionSugerida", necesidad.getFundacion());
            intent.putExtra("cantidadNecesidad", necesidad.getCantidad());
            if (necesidad.getFundacionId() != null) {
                intent.putExtra("fundacionIdSugerida", necesidad.getFundacionId());
            }
            if (necesidad.getId() != null) {
                intent.putExtra("necesidadIdSugerida", necesidad.getId());
            }
            startActivity(intent);
        });
        return card;
    }

    @Override
    protected void onDestroy() {
        if (consultaNecesidades != null) consultaNecesidades.cancel();
        super.onDestroy();
    }

    private void mostrarUrgencia(TextView etiqueta, String urgencia) {
        int texto = R.string.necesidades_urgencia_baja;
        int fondo = R.color.surface_muted;
        int color = R.color.text_secondary;
        if ("ALTA".equalsIgnoreCase(urgencia)) {
            texto = R.string.necesidades_urgencia_alta;
            fondo = R.color.home_peach;
            color = R.color.home_rust;
        } else if ("MEDIA".equalsIgnoreCase(urgencia)) {
            texto = R.string.necesidades_urgencia_media;
            fondo = R.color.badge_pending;
            color = R.color.badge_pending_text;
        }
        etiqueta.setText(texto);
        etiqueta.setTextColor(getColor(color));
        etiqueta.setBackgroundTintList(ColorStateList.valueOf(getColor(fondo)));
    }

    private int iconoCategoria(String categoria) {
        switch (categoria.trim().toLowerCase(Locale.ROOT)) {
            case "ropa y calzado": return R.drawable.ic_historial_ropa;
            case "material escolar": return R.drawable.ic_historial_escolar;
            case "tecnología": return R.drawable.ic_historial_cargador;
            default: return R.drawable.ic_historial_caja;
        }
    }
}
