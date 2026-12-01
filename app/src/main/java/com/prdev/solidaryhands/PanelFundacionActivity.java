package com.prdev.solidaryhands;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;
import com.google.android.material.chip.ChipGroup;
import com.prdev.solidaryhands.models.Donacion;
import com.prdev.solidaryhands.models.DonacionSupabase;
import com.prdev.solidaryhands.models.EstadoDonacion;
import com.prdev.solidaryhands.models.Fundacion;
import com.prdev.solidaryhands.models.Necesidad;
import com.prdev.solidaryhands.network.SessionManager;
import com.prdev.solidaryhands.network.SupabaseClient;
import com.prdev.solidaryhands.util.FotosDonacionVista;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class PanelFundacionActivity extends AppCompatActivity {
    private SessionManager session;
    private LinearLayout contenedorNecesidades;
    private LinearLayout contenedorSolicitudes;
    private TextView resumen;
    private TextView totalNecesidades;
    private TextView totalSolicitudes;
    private TextView nombreFundacion;
    private ImageView imagenFundacion;
    private Button btnNuevaNecesidad;
    private View btnMiFundacion;
    private ChipGroup filtrosSolicitudes;
    private Call<List<Fundacion>> consultaFundacion;
    private Call<List<DonacionSupabase>> consultaSolicitudes;
    private List<Donacion> solicitudes = Collections.emptyList();
    private boolean solicitudesCargadas;
    private long fundacionId = -1L;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_panel_fundacion);
        UiInsets.aplicar(this, R.id.panelFundacionHeader, R.id.panelFundacionScroll, false, true);

        session = SessionManager.getInstance(this);
        contenedorNecesidades = findViewById(R.id.contenedorNecesidadesFundacion);
        contenedorSolicitudes = findViewById(R.id.contenedorSolicitudesFundacion);
        resumen = findViewById(R.id.txtResumenPanelFundacion);
        totalNecesidades = findViewById(R.id.txtTotalNecesidadesPanel);
        totalSolicitudes = findViewById(R.id.txtTotalSolicitudesPanel);
        nombreFundacion = findViewById(R.id.txtNombrePanelFundacion);
        imagenFundacion = findViewById(R.id.imgPanelFundacion);
        btnNuevaNecesidad = findViewById(R.id.btnNuevaNecesidad);
        btnMiFundacion = findViewById(R.id.btnMiFundacion);
        filtrosSolicitudes = findViewById(R.id.filtrosSolicitudesDonaciones);
        filtrosSolicitudes.setOnCheckedStateChangeListener((grupo, seleccionados) -> aplicarFiltroSolicitudes());
        findViewById(R.id.btnActualizarSolicitudes).setOnClickListener(v -> {
            if (fundacionId > 0) cargarSolicitudesFundacion();
            else resolverFundacion();
        });
        habilitarGestion(false);
        btnMiFundacion.setOnClickListener(v -> {
            if (fundacionId <= 0) return;
            startActivity(new Intent(this, FundacionActivity.class)
                    .putExtra(FundacionActivity.EXTRA_FUNDACION_ID, fundacionId));
        });
        mostrarIdentidadFundacion(session.getFoundationName(), null);
        btnNuevaNecesidad.setOnClickListener(v -> mostrarDialogoNecesidad());
        findViewById(R.id.btnPerfilPanelFundacion).setOnClickListener(v ->
                startActivity(new Intent(this, PerfilActivity.class)));
    }

    @Override
    protected void onResume() {
        super.onResume();
        resolverFundacion();
    }

    private void resolverFundacion() {
        if (consultaFundacion != null) consultaFundacion.cancel();
        if (consultaSolicitudes != null) consultaSolicitudes.cancel();
        solicitudesCargadas = false;
        fundacionId = -1L;
        session.updateFoundationId(-1L);
        resumen.setVisibility(View.GONE);
        totalNecesidades.setText(R.string.panel_total_pendiente);
        totalSolicitudes.setText(R.string.panel_total_pendiente);
        actualizarEtiqueta(R.id.txtEtiquetaNecesidadesPanel, R.plurals.panel_etiqueta_necesidades, 0);
        actualizarEtiqueta(R.id.txtEtiquetaSolicitudesPanel, R.plurals.panel_etiqueta_solicitudes, 0);
        contenedorNecesidades.removeAllViews();
        contenedorNecesidades.addView(texto("Cargando tus necesidades...", 14, "#586A6E", false));
        contenedorSolicitudes.removeAllViews();
        contenedorSolicitudes.addView(texto("Cargando donaciones recibidas...", 14, "#586A6E", false));
        habilitarGestion(false);

        String usuarioId = session.getUserId();
        if (usuarioId == null || usuarioId.isEmpty() || "demo_user".equals(usuarioId)) {
            mostrarErrorFundacion("Esta función necesita una sesión real de Supabase.");
            return;
        }

        consultaFundacion = SupabaseClient.getInstance(this).getDbService()
                .getFundacionPorUsuario("eq." + usuarioId, "*");
        consultaFundacion.enqueue(new Callback<List<Fundacion>>() {
                    @Override
                    public void onResponse(Call<List<Fundacion>> call,
                                           Response<List<Fundacion>> response) {
                        if (call.isCanceled() || isFinishing() || isDestroyed()) return;
                        if (!response.isSuccessful() || response.body() == null
                                || response.body().size() != 1) {
                            mostrarErrorFundacion("Esta cuenta necesita una fundación vinculada para gestionar el panel.");
                            return;
                        }
                        Fundacion fundacion = response.body().get(0);
                        if (!fundacion.perteneceA(session.getUserId())) {
                            mostrarErrorFundacion("La fundación no está vinculada a tu cuenta.");
                            return;
                        }
                        fundacionId = fundacion.getId();
                        session.updateFoundationId(fundacionId);
                        session.updateFoundationName(fundacion.getNombre());
                        mostrarIdentidadFundacion(fundacion.getNombre(), fundacion.getImagenUrl());
                        habilitarGestion(true);
                        cargarNecesidadesPropias();
                        cargarSolicitudesFundacion();
                    }

                    @Override
                    public void onFailure(Call<List<Fundacion>> call, Throwable throwable) {
                        if (!call.isCanceled() && !isFinishing() && !isDestroyed()) {
                            mostrarErrorFundacion("No se pudo conectar con Supabase. Revisa tu conexión.");
                        }
                    }
                });
    }

    private void habilitarGestion(boolean habilitado) {
        btnNuevaNecesidad.setEnabled(habilitado);
        btnMiFundacion.setEnabled(habilitado);
        btnMiFundacion.setAlpha(habilitado ? 1f : 0.55f);
    }

    private void actualizarEtiqueta(int etiquetaId, int plural, int cantidad) {
        TextView etiqueta = findViewById(etiquetaId);
        etiqueta.setText(getResources().getQuantityText(plural, cantidad));
    }

    private void mostrarIdentidadFundacion(String nombre, String imagenUrl) {
        nombreFundacion.setText(nombre);
        String normalizado = nombre == null ? "" : nombre.toLowerCase(Locale.ROOT);
        int logo = R.drawable.ic_home_community;
        if (normalizado.contains("alalay")) {
            logo = R.drawable.logo_alalay;
        } else if (normalizado.contains("pallini") || normalizado.contains("palliri")) {
            logo = R.drawable.logo_palliri;
        }
        if (imagenUrl == null || imagenUrl.trim().isEmpty()) {
            Glide.with(this).clear(imagenFundacion);
            imagenFundacion.setImageResource(logo);
        } else {
            Glide.with(this).load(imagenUrl).placeholder(logo).error(logo)
                    .fitCenter().into(imagenFundacion);
        }
    }

    private void cargarNecesidadesPropias() {
        SupabaseClient.getInstance(this).getDbService()
                .getNecesidadesDeFundacion("*,fundacion:fundaciones(nombre)",
                        "eq." + fundacionId, "fecha_publicacion.desc")
                .enqueue(new Callback<List<Necesidad>>() {
                    @Override
                    public void onResponse(Call<List<Necesidad>> call,
                                           Response<List<Necesidad>> response) {
                        if (!response.isSuccessful() || response.body() == null) {
                            contenedorNecesidades.removeAllViews();
                            contenedorNecesidades.addView(texto(
                                    "No pudimos cargar tus necesidades.", 14, "#C53030", false));
                            return;
                        }
                        List<Necesidad> necesidades = response.body();
                        totalNecesidades.setText(String.valueOf(necesidades.size()));
                        actualizarEtiqueta(R.id.txtEtiquetaNecesidadesPanel, R.plurals.panel_etiqueta_necesidades,
                                necesidades.size());
                        mostrarNecesidades(necesidades);
                    }

                    @Override
                    public void onFailure(Call<List<Necesidad>> call, Throwable throwable) {
                        contenedorNecesidades.removeAllViews();
                        contenedorNecesidades.addView(texto(
                                "Sin conexión. No pudimos actualizar tus necesidades.",
                                14, "#C53030", false));
                    }
                });
    }

    private void mostrarErrorFundacion(String mensaje) {
        resumen.setText(mensaje);
        resumen.setVisibility(View.VISIBLE);
        contenedorNecesidades.removeAllViews();
        contenedorSolicitudes.removeAllViews();
        habilitarGestion(false);
    }

    private void mostrarNecesidades(List<Necesidad> necesidades) {
        contenedorNecesidades.removeAllViews();
        if (necesidades.isEmpty()) {
            contenedorNecesidades.addView(texto(
                    "Todavía no publicaste necesidades. Pulsa el botón superior para crear la primera.",
                    14, "#586A6E", false));
            return;
        }
        for (Necesidad necesidad : necesidades) {
            String categoria = necesidad.getCategoria();
            View card = tarjeta(contenedorNecesidades,
                    categoria.isEmpty() ? getString(R.string.necesidades_categoria_general) : categoria,
                    getString(R.string.necesidades_meta, necesidad.getCantidad()), categoria);
            String descripcion = necesidad.getDescripcion();
            if (!descripcion.trim().isEmpty()) {
                TextView detalle = card.findViewById(R.id.panelTarjetaDescripcion);
                detalle.setText(descripcion);
                detalle.setVisibility(View.VISIBLE);
            }
            TextView urgencia = card.findViewById(R.id.panelTarjetaUrgencia);
            urgencia.setVisibility(View.VISIBLE);
            switch (necesidad.getUrgencia().toUpperCase(Locale.ROOT)) {
                case "ALTA":
                    etiqueta(urgencia, getString(R.string.necesidades_urgencia_alta), R.color.home_peach, R.color.home_rust);
                    break;
                case "MEDIA":
                    etiqueta(urgencia, getString(R.string.necesidades_urgencia_media), R.color.badge_pending, R.color.badge_pending_text);
                    break;
                default:
                    etiqueta(urgencia, getString(R.string.necesidades_urgencia_baja), R.color.surface_muted, R.color.text_secondary);
                    break;
            }
            boolean activa = necesidad.isActiva();
            etiqueta(card.findViewById(R.id.panelTarjetaEstado), getString(activa ? R.string.panel_activa : R.string.panel_cubierta),
                    activa ? R.color.home_mint : R.color.surface_muted,
                    activa ? R.color.home_petrol : R.color.text_secondary);
            Button estado = card.findViewById(R.id.panelTarjetaCambiarNecesidad);
            estado.setVisibility(View.VISIBLE);
            estado.setText(activa ? R.string.panel_marcar_cubierta : R.string.panel_reactivar);
            estado.setOnClickListener(v -> cambiarEstadoNecesidad(necesidad, estado));
            contenedorNecesidades.addView(card);
        }
    }

    private void cambiarEstadoNecesidad(Necesidad necesidad, Button botonEstado) {
        if (necesidad.getId() == null) return;
        String estadoNuevo = necesidad.isActiva() ? "CUBIERTA" : "ACTIVA";
        botonEstado.setEnabled(false);
        Map<String, String> cambios = new HashMap<>();
        cambios.put("estado", estadoNuevo);
        SupabaseClient.getInstance(this).getDbService()
                .updateEstadoNecesidad("eq." + necesidad.getId(), cambios)
                .enqueue(new Callback<Void>() {
                    @Override
                    public void onResponse(Call<Void> call, Response<Void> response) {
                        if (response.isSuccessful()) {
                            Toast.makeText(PanelFundacionActivity.this,
                                    "Necesidad actualizada a " + estadoNuevo + ".",
                                    Toast.LENGTH_SHORT).show();
                            cargarNecesidadesPropias();
                        } else {
                            botonEstado.setEnabled(true);
                            Toast.makeText(PanelFundacionActivity.this,
                                    "No se pudo actualizar la necesidad.", Toast.LENGTH_LONG).show();
                        }
                    }

                    @Override
                    public void onFailure(Call<Void> call, Throwable throwable) {
                        botonEstado.setEnabled(true);
                        Toast.makeText(PanelFundacionActivity.this,
                                "Sin conexión. Intenta nuevamente.", Toast.LENGTH_LONG).show();
                    }
                });
    }

    private void cargarSolicitudesFundacion() {
        if (consultaSolicitudes != null) consultaSolicitudes.cancel();
        solicitudesCargadas = false;
        contenedorSolicitudes.removeAllViews();
        contenedorSolicitudes.addView(texto("Cargando donaciones recibidas...",
                14, "#586A6E", false));
        consultaSolicitudes = SupabaseClient.getInstance(this).getDbService()
                .getDonacionesFundacion(DonacionSupabase.CAMPOS_CON_PORTADA,
                        "eq." + fundacionId, "fecha_registro.desc,id.desc");
        consultaSolicitudes.enqueue(new Callback<List<DonacionSupabase>>() {
                    @Override
                    public void onResponse(Call<List<DonacionSupabase>> call,
                                           Response<List<DonacionSupabase>> response) {
                        if (call.isCanceled() || isFinishing() || isDestroyed()) return;
                        if (!response.isSuccessful() || response.body() == null) {
                            contenedorSolicitudes.removeAllViews();
                            contenedorSolicitudes.addView(texto(
                                    "No pudimos cargar las donaciones recibidas.",
                                    14, "#C53030", false));
                            return;
                        }
                        List<Donacion> donaciones = new ArrayList<>();
                        int solicitudesPendientes = 0;
                        for (DonacionSupabase item : response.body()) {
                            Donacion donacion = item.toDonacion();
                            donaciones.add(donacion);
                            if (EstadoDonacion.pendiente(donacion.getEstado())) {
                                solicitudesPendientes++;
                            }
                        }
                        totalSolicitudes.setText(String.valueOf(solicitudesPendientes));
                        actualizarEtiqueta(R.id.txtEtiquetaSolicitudesPanel, R.plurals.panel_etiqueta_solicitudes,
                                solicitudesPendientes);
                        solicitudes = donaciones;
                        solicitudesCargadas = true;
                        aplicarFiltroSolicitudes();
                    }

                    @Override
                    public void onFailure(Call<List<DonacionSupabase>> call, Throwable throwable) {
                        if (call.isCanceled() || isFinishing() || isDestroyed()) return;
                        contenedorSolicitudes.removeAllViews();
                        contenedorSolicitudes.addView(texto(
                                "Sin conexión. No pudimos actualizar las donaciones.",
                                14, "#C53030", false));
                    }
                });
    }

    private void aplicarFiltroSolicitudes() {
        if (!solicitudesCargadas) return;
        int filtro = filtrosSolicitudes.getCheckedChipId();
        List<Donacion> visibles = new ArrayList<>();
        for (Donacion solicitud : solicitudes) {
            String estado = solicitud.getEstado();
            if (filtro == R.id.solicitudesPorRecibir ? EstadoDonacion.ACEPTADA.equals(estado)
                    : filtro == R.id.solicitudesFinalizadas ? EstadoDonacion.finalizada(estado)
                    : EstadoDonacion.pendiente(estado)) {
                visibles.add(solicitud);
            }
        }
        mostrarSolicitudes(visibles);
    }

    private void mostrarSolicitudes(List<Donacion> solicitudes) {
        contenedorSolicitudes.removeAllViews();
        if (solicitudes.isEmpty()) {
            contenedorSolicitudes.addView(texto(
                    getString(R.string.seguimiento_sin_filtro),
                    14, "#586A6E", false));
            return;
        }
        for (Donacion donacion : solicitudes) {
            View card = tarjeta(contenedorSolicitudes, donacion.getTipo(),
                    getString(R.string.panel_solicitud_detalle, donacion.getCantidad(), donacion.getUnidad(),
                            donacion.getCategoria()), donacion.getCategoria());
            ImageView portada = card.findViewById(R.id.panelTarjetaFoto);
            FotosDonacionVista.mostrarPortada(portada, card.findViewById(R.id.panelTarjetaIcono),
                    donacion, true);
            portada.setOnClickListener(v -> abrirSolicitud(donacion, null));
            if (donacion.getId() != null) {
                TextView metadatos = card.findViewById(R.id.panelTarjetaDescripcion);
                String entrega = donacion.getEntrega().trim();
                metadatos.setText(entrega.isEmpty()
                        ? getString(R.string.seguimiento_referencia, donacion.getId())
                        : getString(R.string.seguimiento_solicitud_metadatos, donacion.getId(), entrega));
                metadatos.setVisibility(View.VISIBLE);
            }
            String estado = donacion.getEstado();
            boolean aceptada = EstadoDonacion.ACEPTADA.equals(estado);
            boolean rechazada = EstadoDonacion.RECHAZADA.equals(estado);
            TextView etiquetaEstado = card.findViewById(R.id.panelTarjetaEstado);
            if (aceptada || EstadoDonacion.RECIBIDA.equals(estado)) {
                etiqueta(etiquetaEstado, estado, R.color.home_mint, R.color.home_petrol);
            } else if (EstadoDonacion.EN_REVISION.equals(estado)) {
                etiqueta(etiquetaEstado, estado, R.color.badge_pending, R.color.badge_pending_text);
            } else {
                etiqueta(etiquetaEstado, estado, R.color.home_peach, R.color.home_rust);
            }

            boolean pendiente = EstadoDonacion.pendiente(estado);
            card.findViewById(R.id.panelTarjetaAccionesDonacion).setVisibility(View.VISIBLE);
            Button revisar = card.findViewById(R.id.panelTarjetaRevisar);
            revisar.setText(pendiente ? R.string.panel_revisar : R.string.solicitud_ver_detalle);
            revisar.setOnClickListener(v -> abrirSolicitud(donacion, null));
            View aceptar = card.findViewById(R.id.panelTarjetaAceptar);
            View rechazar = card.findViewById(R.id.panelTarjetaRechazar);
            aceptar.setVisibility(pendiente ? View.VISIBLE : View.GONE);
            rechazar.setVisibility(pendiente ? View.VISIBLE : View.GONE);
            aceptar.setOnClickListener(v -> abrirSolicitud(donacion, EstadoDonacion.ACEPTADA));
            rechazar.setOnClickListener(v -> abrirSolicitud(donacion, EstadoDonacion.RECHAZADA));
            contenedorSolicitudes.addView(card);
        }
    }

    private void mostrarDialogoNecesidad() {
        if (fundacionId < 0) {
            Toast.makeText(this, "Espera mientras cargamos tu fundación.", Toast.LENGTH_SHORT).show();
            return;
        }

        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(20), dp(6), dp(20), 0);

        Spinner categoria = spinner(new String[]{"Ropa y calzado", "Alimentos", "Muebles",
                "Electrodomésticos", "Material escolar", "Juguetes",
                "Higiene y limpieza", "Otros"});
        Spinner urgencia = spinner(new String[]{"ALTA", "MEDIA", "BAJA"});
        EditText cantidad = campo("Cantidad requerida (ej. 30)");
        cantidad.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        Spinner unidad = spinner(new String[]{"unidades", "kilogramos", "litros", "paquetes",
                "cajas", "docenas", "prendas", "kits"});
        EditText descripcion = campo("Describe claramente qué necesitan");
        descripcion.setMinLines(3);
        descripcion.setGravity(Gravity.TOP);
        descripcion.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        form.addView(categoria);
        form.addView(urgencia);
        form.addView(cantidad);
        form.addView(unidad);
        form.addView(descripcion);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Publicar necesidad")
                .setMessage("El donante la verá inmediatamente en Necesidades activas.")
                .setView(form)
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Publicar", null)
                .create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    String cantidadValor = cantidad.getText().toString().trim();
                    String descripcionValor = descripcion.getText().toString().trim();
                    if (cantidadValor.isEmpty() || descripcionValor.isEmpty()) {
                        Toast.makeText(this, "Completa cantidad y descripción.", Toast.LENGTH_SHORT).show();
                        return;
                    }

                    double cantidadNumero;
                    try {
                        cantidadNumero = Double.parseDouble(cantidadValor);
                    } catch (NumberFormatException exception) {
                        cantidad.setError("Ingresa una cantidad válida");
                        return;
                    }
                    if (cantidadNumero <= 0) {
                        cantidad.setError("La cantidad debe ser mayor a cero");
                        return;
                    }

                    Button publicar = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
                    publicar.setEnabled(false);
                    publicar.setText("Publicando...");
                    Necesidad necesidad = new Necesidad(fundacionId,
                            String.valueOf(categoria.getSelectedItem()), descripcionValor,
                            cantidadNumero, String.valueOf(unidad.getSelectedItem()),
                            String.valueOf(urgencia.getSelectedItem()));

                    SupabaseClient.getInstance(this).getDbService()
                            .insertNecesidad("return=representation", necesidad)
                            .enqueue(new Callback<List<Necesidad>>() {
                                @Override
                                public void onResponse(Call<List<Necesidad>> call,
                                                       Response<List<Necesidad>> response) {
                                    if (response.isSuccessful()) {
                                        dialog.dismiss();
                                        Toast.makeText(PanelFundacionActivity.this,
                                                "Necesidad publicada. Ya está visible para los donantes.",
                                                Toast.LENGTH_LONG).show();
                                        cargarNecesidadesPropias();
                                    } else {
                                        publicar.setEnabled(true);
                                        publicar.setText("Publicar");
                                        Toast.makeText(PanelFundacionActivity.this,
                                                "Supabase rechazó la publicación. Revisa las políticas del esquema.",
                                                Toast.LENGTH_LONG).show();
                                    }
                                }

                                @Override
                                public void onFailure(Call<List<Necesidad>> call, Throwable throwable) {
                                    publicar.setEnabled(true);
                                    publicar.setText("Publicar");
                                    Toast.makeText(PanelFundacionActivity.this,
                                            "Sin conexión. La necesidad no fue publicada.",
                                            Toast.LENGTH_LONG).show();
                                }
                            });
                }));
        dialog.show();
    }

    private void abrirSolicitud(Donacion donacion, String accion) {
        if (donacion.getId() == null) return;
        startActivity(new Intent(this, DetalleDonacionActivity.class)
                .putExtra(DetalleDonacionActivity.EXTRA_ID, donacion.getId())
                .putExtra(DetalleDonacionActivity.EXTRA_ACCION, accion)
                .putExtra(DetalleDonacionActivity.EXTRA_GESTION, true));
    }

    private View tarjeta(LinearLayout contenedor, String titulo, String detalle, String categoria) {
        View card = getLayoutInflater().inflate(R.layout.item_panel_fundacion, contenedor, false);
        ((TextView) card.findViewById(R.id.panelTarjetaTitulo)).setText(titulo);
        ((TextView) card.findViewById(R.id.panelTarjetaDetalle)).setText(detalle);
        ImageView icono = card.findViewById(R.id.panelTarjetaIcono);
        switch (categoria.trim().toLowerCase(Locale.ROOT)) {
            case "ropa y calzado":
                icono.setImageResource(R.drawable.ic_historial_ropa);
                break;
            case "material escolar":
                icono.setImageResource(R.drawable.ic_historial_escolar);
                break;
            case "tecnología":
                icono.setImageResource(R.drawable.ic_historial_cargador);
                break;
            default:
                icono.setImageResource(R.drawable.ic_historial_caja);
        }
        return card;
    }

    private void etiqueta(TextView vista, String texto, int fondo, int colorTexto) {
        vista.setText(texto);
        vista.setTextColor(getColor(colorTexto));
        vista.setBackgroundTintList(ColorStateList.valueOf(getColor(fondo)));
    }

    private TextView texto(String valor, int size, String color, boolean bold) {
        TextView text = new TextView(this);
        text.setText(valor);
        text.setTextSize(size);
        text.setTextColor(Color.parseColor(color));
        if (bold) text.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(5);
        text.setLayoutParams(params);
        return text;
    }

    private Spinner spinner(String[] opciones) {
        Spinner spinner = new Spinner(this);
        spinner.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, opciones));
        spinner.setBackgroundResource(R.drawable.bg_input);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, dp(52));
        params.bottomMargin = dp(10);
        spinner.setLayoutParams(params);
        spinner.setPadding(dp(10), 0, dp(10), 0);
        return spinner;
    }

    private EditText campo(String hint) {
        EditText editText = new EditText(this);
        editText.setHint(hint);
        editText.setTextColor(Color.parseColor("#102B32"));
        editText.setHintTextColor(Color.parseColor("#78909C"));
        editText.setBackgroundResource(R.drawable.bg_input);
        editText.setPadding(dp(12), dp(10), dp(12), dp(10));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.bottomMargin = dp(10);
        editText.setLayoutParams(params);
        return editText;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onDestroy() {
        if (consultaFundacion != null) consultaFundacion.cancel();
        if (consultaSolicitudes != null) consultaSolicitudes.cancel();
        super.onDestroy();
    }
}
