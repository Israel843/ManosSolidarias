package com.prdev.solidaryhands;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.text.TextUtils;
import android.text.format.DateUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;
import com.google.android.material.badge.BadgeDrawable;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.tabs.TabLayout;
import com.prdev.solidaryhands.models.FotoDonacion;
import com.prdev.solidaryhands.models.Fundacion;
import com.prdev.solidaryhands.models.Necesidad;
import com.prdev.solidaryhands.models.Perfil;
import com.prdev.solidaryhands.models.SolicitudDonacion;
import com.prdev.solidaryhands.network.SessionManager;
import com.prdev.solidaryhands.network.SupabaseClient;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Panel de la fundación.
 *
 * Pestaña "Solicitudes": donaciones que llegan, con las fotos que subió el donante,
 * filtros por estado y acciones claras (Aceptar / Rechazar / En revisión).
 * Pestaña "Mis necesidades": lo que la fundación publicó y cuántas donaciones recibió.
 * Se actualiza sola cada 20 segundos y al deslizar hacia abajo.
 */
public class PanelFundacionActivity extends AppCompatActivity {

    private static final long INTERVALO_ACTUALIZACION_MS = 20_000L;
    private static final long UMBRAL_FOTOS_EN_CAMINO_MS = 2 * 60_000L;
    private static final String PREFS_VISTAS = "PanelFundacionVistas";

    private static final int TAB_SOLICITUDES = 0;
    private static final int TAB_NECESIDADES = 1;

    private static final int FILTRO_PENDIENTES = 0;
    private static final int FILTRO_ACEPTADAS = 1;
    private static final int FILTRO_RECHAZADAS = 2;
    private static final int FILTRO_TODAS = 3;

    private SessionManager session;

    // Vistas
    private ScrollView scroll;
    private TabLayout tabs;
    private ChipGroup chips;
    private Chip chipPendientes;
    private Chip chipAceptadas;
    private Chip chipRechazadas;
    private Chip chipTodas;
    private View seccionSolicitudes;
    private LinearLayout contenedorNecesidades;
    private LinearLayout contenedorSolicitudes;
    private TextView nombreFundacion;
    private TextView txtActualizado;
    private TextView numPendientes;
    private TextView numAceptadas;
    private TextView numNecesidades;
    private Button btnNuevaNecesidad;

    // Datos
    private long fundacionId = -1L;
    private int filtroActual = FILTRO_PENDIENTES;
    private final List<SolicitudDonacion> donaciones = new ArrayList<>();
    private final List<Necesidad> necesidades = new ArrayList<>();
    private final Map<String, Perfil> donantes = new HashMap<>();
    private final Set<String> donantesSolicitados = new HashSet<>();

    // Control de "nuevas" y de carga
    private final Set<Long> idsVistos = new HashSet<>();   // ya revisadas en visitas anteriores
    private final Set<Long> idsSesion = new HashSet<>();   // conocidas desde que se abrió el panel
    private boolean solicitudesCargadas;
    private boolean necesidadesCargadas;
    private boolean cargandoSolicitudes;
    private boolean cargandoNecesidades;
    private String firmaSolicitudes = "";
    private String firmaNecesidades = "";
    private long ultimaActualizacionMs;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable tareaActualizar = new Runnable() {
        @Override
        public void run() {
            if (fundacionId >= 0) refrescar();
            handler.postDelayed(this, INTERVALO_ACTUALIZACION_MS);
        }
    };

    // ---------------------------------------------------------------- ciclo de vida

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_panel_fundacion);
        UiInsets.aplicar(this, R.id.panelFundacionHeader, R.id.panelFundacionScroll, false, true);

        session = SessionManager.getInstance(this);

        scroll = findViewById(R.id.panelFundacionScroll);
        tabs = findViewById(R.id.tabsPanelFundacion);
        chips = findViewById(R.id.chipsFiltroSolicitudes);
        chipPendientes = findViewById(R.id.chipPendientes);
        chipAceptadas = findViewById(R.id.chipAceptadas);
        chipRechazadas = findViewById(R.id.chipRechazadas);
        chipTodas = findViewById(R.id.chipTodas);
        seccionSolicitudes = findViewById(R.id.seccionSolicitudes);
        contenedorNecesidades = findViewById(R.id.contenedorNecesidadesFundacion);
        contenedorSolicitudes = findViewById(R.id.contenedorSolicitudesFundacion);
        nombreFundacion = findViewById(R.id.txtNombrePanelFundacion);
        txtActualizado = findViewById(R.id.txtActualizadoPanel);
        numPendientes = findViewById(R.id.txtNumPendientes);
        numAceptadas = findViewById(R.id.txtNumAceptadas);
        numNecesidades = findViewById(R.id.txtNumNecesidades);
        btnNuevaNecesidad = findViewById(R.id.btnNuevaNecesidad);
        nombreFundacion.setText(session.getFoundationName());

        txtActualizado.setOnClickListener(v -> refrescar());

        configurarPestanas();
        configurarFiltros();

        findViewById(R.id.cardPendientes).setOnClickListener(v -> {
            seleccionarPestana(TAB_SOLICITUDES);
            irAFiltro(FILTRO_PENDIENTES);
        });
        findViewById(R.id.cardAceptadas).setOnClickListener(v -> {
            seleccionarPestana(TAB_SOLICITUDES);
            irAFiltro(FILTRO_ACEPTADAS);
        });
        findViewById(R.id.cardNecesidades).setOnClickListener(v ->
                seleccionarPestana(TAB_NECESIDADES));

        btnNuevaNecesidad.setEnabled(false);
        btnNuevaNecesidad.setOnClickListener(v -> mostrarDialogoNecesidad());
        findViewById(R.id.btnPerfilPanelFundacion).setOnClickListener(v ->
                startActivity(new Intent(this, PerfilActivity.class)));
        findViewById(R.id.btnCerrarSesionFundacion).setOnClickListener(v -> confirmarCerrarSesion());

        mostrarCargando(contenedorSolicitudes, "Cargando solicitudes...");
        mostrarCargando(contenedorNecesidades, "Cargando tus necesidades...");
        renderResumen();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (fundacionId < 0) {
            resolverFundacion();
        } else {
            refrescar();
        }
        handler.removeCallbacks(tareaActualizar);
        handler.postDelayed(tareaActualizar, INTERVALO_ACTUALIZACION_MS);
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(tareaActualizar);
        guardarVistos();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacksAndMessages(null);
    }

    // ---------------------------------------------------------------- pestañas y filtros

    private void configurarPestanas() {
        tabs.addTab(tabs.newTab().setText("Solicitudes"));
        tabs.addTab(tabs.newTab().setText("Mis necesidades"));
        tabs.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                boolean verSolicitudes = tab.getPosition() == TAB_SOLICITUDES;
                seccionSolicitudes.setVisibility(verSolicitudes ? View.VISIBLE : View.GONE);
                contenedorNecesidades.setVisibility(verSolicitudes ? View.GONE : View.VISIBLE);
            }

            @Override
            public void onTabUnselected(TabLayout.Tab tab) {
            }

            @Override
            public void onTabReselected(TabLayout.Tab tab) {
            }
        });
    }

    private void seleccionarPestana(int posicion) {
        TabLayout.Tab tab = tabs.getTabAt(posicion);
        if (tab != null) tab.select();
    }

    private void configurarFiltros() {
        chips.setOnCheckedStateChangeListener((grupo, ids) -> {
            if (ids.isEmpty()) return;
            int id = ids.get(0);
            if (id == R.id.chipAceptadas) filtroActual = FILTRO_ACEPTADAS;
            else if (id == R.id.chipRechazadas) filtroActual = FILTRO_RECHAZADAS;
            else if (id == R.id.chipTodas) filtroActual = FILTRO_TODAS;
            else filtroActual = FILTRO_PENDIENTES;
            renderSolicitudes();
        });
    }

    private void irAFiltro(int filtro) {
        if (filtro == FILTRO_ACEPTADAS) chips.check(R.id.chipAceptadas);
        else if (filtro == FILTRO_RECHAZADAS) chips.check(R.id.chipRechazadas);
        else if (filtro == FILTRO_TODAS) chips.check(R.id.chipTodas);
        else chips.check(R.id.chipPendientes);
    }

    private void mostrarPendientes() {
        seleccionarPestana(TAB_SOLICITUDES);
        irAFiltro(FILTRO_PENDIENTES);
        scroll.smoothScrollTo(0, 0);
    }

    // ---------------------------------------------------------------- carga de datos

    private void resolverFundacion() {
        btnNuevaNecesidad.setEnabled(false);

        String usuarioId = session.getUserId();
        if (usuarioId == null || usuarioId.isEmpty() || "demo_user".equals(usuarioId)) {
            mostrarErrorFundacion("Esta función necesita una sesión real de Supabase.");
            return;
        }

        SupabaseClient.getInstance(this).getDbService()
                .getFundacionPorUsuario("eq." + usuarioId)
                .enqueue(new Callback<List<Fundacion>>() {
                    @Override
                    public void onResponse(Call<List<Fundacion>> call,
                                           Response<List<Fundacion>> response) {
                        if (isFinishing() || isDestroyed()) return;
                        if (!response.isSuccessful() || response.body() == null
                                || response.body().isEmpty()) {
                            mostrarErrorFundacion("No encontramos la fundación asociada a esta cuenta. Ejecuta el esquema SQL y vuelve a iniciar sesión.");
                            return;
                        }
                        Fundacion fundacion = response.body().get(0);
                        if (fundacion.getId() == null) {
                            mostrarErrorFundacion("La fundación no tiene un identificador válido.");
                            return;
                        }
                        fundacionId = fundacion.getId();
                        session.updateFoundationId(fundacionId);
                        session.updateFoundationName(fundacion.getNombre());
                        nombreFundacion.setText(fundacion.getNombre());
                        btnNuevaNecesidad.setEnabled(true);
                        cargarVistos();
                        refrescar();
                    }

                    @Override
                    public void onFailure(Call<List<Fundacion>> call, Throwable throwable) {
                        if (isFinishing() || isDestroyed()) return;
                        mostrarErrorFundacion("No se pudo conectar con Supabase. Revisa tu conexión.");
                    }
                });
    }

    private void refrescar() {
        if (fundacionId < 0) return;
        cargarNecesidades();
        cargarSolicitudes();
    }

    private void cargarNecesidades() {
        if (cargandoNecesidades) return;
        cargandoNecesidades = true;
        SupabaseClient.getInstance(this).getDbService()
                .getNecesidadesDeFundacion("*,fundacion:fundaciones(nombre)",
                        "eq." + fundacionId, "fecha_publicacion.desc")
                .enqueue(new Callback<List<Necesidad>>() {
                    @Override
                    public void onResponse(Call<List<Necesidad>> call,
                                           Response<List<Necesidad>> response) {
                        cargandoNecesidades = false;
                        if (isFinishing() || isDestroyed()) return;
                        if (!response.isSuccessful() || response.body() == null) {
                            if (!necesidadesCargadas) {
                                mostrarError(contenedorNecesidades,
                                        "No pudimos cargar tus necesidades. Toca «Actualizar» para reintentar.");
                            }
                            return;
                        }
                        necesidades.clear();
                        necesidades.addAll(response.body());
                        boolean primera = !necesidadesCargadas;
                        necesidadesCargadas = true;
                        String firma = firmarNecesidades();
                        if (primera || !firma.equals(firmaNecesidades)) {
                            firmaNecesidades = firma;
                            renderNecesidades();
                            renderSolicitudes(); // cada solicitud muestra a qué necesidad responde
                        }
                        renderResumen();
                    }

                    @Override
                    public void onFailure(Call<List<Necesidad>> call, Throwable throwable) {
                        cargandoNecesidades = false;
                        if (isFinishing() || isDestroyed()) return;
                        if (!necesidadesCargadas) {
                            mostrarError(contenedorNecesidades,
                                    "Sin conexión. Toca «Actualizar» para reintentar.");
                        }
                    }
                });
    }

    private void cargarSolicitudes() {
        if (cargandoSolicitudes) return;
        cargandoSolicitudes = true;
        // Una sola consulta trae la donación y las fotos que subió el donante.
        PanelFundacionApi.solicitudes(this, fundacionId,
                new PanelFundacionApi.Resultado<List<SolicitudDonacion>>() {
                    @Override
                    public void ok(List<SolicitudDonacion> lista) {
                        cargandoSolicitudes = false;
                        if (isFinishing() || isDestroyed()) return;
                        procesarSolicitudes(lista != null ? lista : new ArrayList<>());
                    }

                    @Override
                    public void error() {
                        cargandoSolicitudes = false;
                        if (isFinishing() || isDestroyed()) return;
                        if (!solicitudesCargadas) {
                            mostrarError(contenedorSolicitudes,
                                    "No pudimos cargar las solicitudes. Toca «Actualizar» para reintentar.");
                        }
                    }
                });
    }

    private void procesarSolicitudes(List<SolicitudDonacion> lista) {
        // ¿Llegó algo nuevo mientras el panel estaba abierto?
        List<SolicitudDonacion> llegadas = new ArrayList<>();
        for (SolicitudDonacion donacion : lista) {
            if (donacion.getId() == null) continue;
            boolean esNueva = idsSesion.add(donacion.getId());
            if (esNueva && solicitudesCargadas
                    && SolicitudDonacion.ENVIADA.equals(donacion.getEstadoCodigo())) {
                llegadas.add(donacion);
            }
        }

        donaciones.clear();
        donaciones.addAll(lista);
        boolean primera = !solicitudesCargadas;
        solicitudesCargadas = true;
        ultimaActualizacionMs = System.currentTimeMillis();

        String firma = firmarSolicitudes();
        if (primera || !firma.equals(firmaSolicitudes)) {
            firmaSolicitudes = firma;
            renderSolicitudes();
            renderNecesidades(); // los contadores de cada necesidad dependen de las solicitudes
        }
        renderResumen();
        cargarDonantesFaltantes();

        if (!llegadas.isEmpty()) avisarNuevas(llegadas);
    }

    private void cargarDonantesFaltantes() {
        final Set<String> faltantes = new LinkedHashSet<>();
        for (SolicitudDonacion donacion : donaciones) {
            String id = donacion.getDonanteId();
            if (id != null && !donantes.containsKey(id) && !donantesSolicitados.contains(id)) {
                faltantes.add(id);
            }
        }
        if (faltantes.isEmpty()) return;
        donantesSolicitados.addAll(faltantes);

        PanelFundacionApi.donantes(this, faltantes, new PanelFundacionApi.Resultado<List<Perfil>>() {
            @Override
            public void ok(List<Perfil> perfiles) {
                if (isFinishing() || isDestroyed() || perfiles == null) return;
                for (Perfil perfil : perfiles) {
                    if (perfil.getId() != null) donantes.put(perfil.getId(), perfil);
                }
                renderSolicitudes();
            }

            @Override
            public void error() {
                donantesSolicitados.removeAll(faltantes); // se reintenta en la próxima carga
            }
        });
    }

    private String firmarSolicitudes() {
        StringBuilder sb = new StringBuilder();
        for (SolicitudDonacion d : donaciones) {
            sb.append(d.getId()).append(':').append(d.getEstadoCodigo()).append(':')
                    .append(d.getFotosOrdenadas().size()).append(';');
        }
        return sb.toString();
    }

    private String firmarNecesidades() {
        StringBuilder sb = new StringBuilder();
        for (Necesidad n : necesidades) {
            sb.append(n.getId()).append(':').append(n.getEstado()).append(';');
        }
        return sb.toString();
    }

    // ---------------------------------------------------------------- "nuevas" solicitudes

    private void cargarVistos() {
        idsVistos.clear();
        Set<String> guardados = getSharedPreferences(PREFS_VISTAS, MODE_PRIVATE)
                .getStringSet("fundacion_" + fundacionId, new HashSet<>());
        for (String texto : guardados) {
            try {
                idsVistos.add(Long.parseLong(texto));
            } catch (NumberFormatException ignorada) {
                // dato inválido: se ignora
            }
        }
    }

    private void guardarVistos() {
        if (fundacionId < 0 || !solicitudesCargadas) return;
        for (SolicitudDonacion donacion : donaciones) {
            if (donacion.getId() != null) idsVistos.add(donacion.getId());
        }
        Set<String> copia = new HashSet<>();
        for (Long id : idsVistos) copia.add(String.valueOf(id));
        getSharedPreferences(PREFS_VISTAS, MODE_PRIVATE).edit()
                .putStringSet("fundacion_" + fundacionId, copia).apply();
    }

    private void avisarNuevas(List<SolicitudDonacion> nuevas) {
        String mensaje;
        if (nuevas.size() == 1) {
            SolicitudDonacion d = nuevas.get(0);
            mensaje = "📬 Nueva donación: " + d.getTipoObjeto() + " · " + d.getCantidadTexto();
        } else {
            mensaje = "📬 Llegaron " + nuevas.size() + " solicitudes de donación nuevas";
        }
        Snackbar.make(findViewById(android.R.id.content), mensaje, Snackbar.LENGTH_LONG)
                .setAction("Ver", v -> mostrarPendientes())
                .show();
    }

    // ---------------------------------------------------------------- dibujo: resumen

    private void renderResumen() {
        int pendientes = 0;
        int aceptadas = 0;
        int rechazadas = 0;
        for (SolicitudDonacion d : donaciones) {
            String codigo = d.getEstadoCodigo();
            if (esPendiente(codigo)) pendientes++;
            else if (SolicitudDonacion.ACEPTADA.equals(codigo)) aceptadas++;
            else if (SolicitudDonacion.RECHAZADA.equals(codigo)) rechazadas++;
        }
        int activas = 0;
        for (Necesidad n : necesidades) if (n.isActiva()) activas++;

        numPendientes.setText(String.valueOf(pendientes));
        numAceptadas.setText(String.valueOf(aceptadas));
        numNecesidades.setText(String.valueOf(activas));

        chipPendientes.setText("Por revisar (" + pendientes + ")");
        chipAceptadas.setText("Aceptadas (" + aceptadas + ")");
        chipRechazadas.setText("Rechazadas (" + rechazadas + ")");
        chipTodas.setText("Todas (" + donaciones.size() + ")");

        TabLayout.Tab tabSolicitudes = tabs.getTabAt(TAB_SOLICITUDES);
        if (tabSolicitudes != null) {
            if (pendientes > 0) {
                BadgeDrawable insignia = tabSolicitudes.getOrCreateBadge();
                insignia.setNumber(pendientes);
                insignia.setBackgroundColor(Color.parseColor("#F45A3A"));
                insignia.setBadgeTextColor(Color.WHITE);
                insignia.setVisible(true);
            } else {
                tabSolicitudes.removeBadge();
            }
        }

        if (ultimaActualizacionMs == 0) {
            txtActualizado.setText("Actualizando...");
        } else {
            long diferencia = System.currentTimeMillis() - ultimaActualizacionMs;
            txtActualizado.setText(diferencia < 60_000L
                    ? "Actualizado ahora · toca para actualizar"
                    : "Actualizado " + DateUtils.getRelativeTimeSpanString(ultimaActualizacionMs,
                    System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS,
                    DateUtils.FORMAT_ABBREV_RELATIVE).toString().toLowerCase(Locale.getDefault())
                    + " · toca para actualizar");
        }
    }

    // ---------------------------------------------------------------- dibujo: solicitudes

    private boolean esPendiente(String codigo) {
        return SolicitudDonacion.ENVIADA.equals(codigo)
                || SolicitudDonacion.EN_REVISION.equals(codigo);
    }

    private boolean coincideConFiltro(SolicitudDonacion donacion) {
        String codigo = donacion.getEstadoCodigo();
        switch (filtroActual) {
            case FILTRO_PENDIENTES:
                return esPendiente(codigo);
            case FILTRO_ACEPTADAS:
                return SolicitudDonacion.ACEPTADA.equals(codigo);
            case FILTRO_RECHAZADAS:
                return SolicitudDonacion.RECHAZADA.equals(codigo);
            default:
                return true;
        }
    }

    private void renderSolicitudes() {
        if (!solicitudesCargadas) return;
        contenedorSolicitudes.removeAllViews();

        int mostradas = 0;
        for (SolicitudDonacion donacion : donaciones) {
            if (!coincideConFiltro(donacion)) continue;
            contenedorSolicitudes.addView(crearTarjetaSolicitud(donacion));
            mostradas++;
        }
        if (mostradas > 0) return;

        switch (filtroActual) {
            case FILTRO_PENDIENTES:
                contenedorSolicitudes.addView(estadoVacio("🎉", "Todo al día",
                        "No tienes solicitudes por revisar. Cuando un donante te envíe algo aparecerá aquí con sus fotos."));
                break;
            case FILTRO_ACEPTADAS:
                contenedorSolicitudes.addView(estadoVacio("🤝", "Aún no aceptaste donaciones",
                        "Las donaciones que aceptes aparecerán aquí para que coordines la entrega."));
                break;
            case FILTRO_RECHAZADAS:
                contenedorSolicitudes.addView(estadoVacio("📭", "Sin donaciones rechazadas",
                        "Aquí verás las donaciones que rechazaste."));
                break;
            default:
                contenedorSolicitudes.addView(estadoVacio("📦", "Todavía no recibiste donaciones",
                        "Publica una necesidad para que los donantes sepan qué ayuda requieres."));
                break;
        }
    }

    private View crearTarjetaSolicitud(SolicitudDonacion donacion) {
        final View tarjeta = getLayoutInflater()
                .inflate(R.layout.item_solicitud_donacion, contenedorSolicitudes, false);
        final String codigo = donacion.getEstadoCodigo();
        final long ahora = System.currentTimeMillis();
        final long registrada = parsearFecha(donacion.getFechaRegistro());

        // Título + estado
        ((TextView) tarjeta.findViewById(R.id.txtTituloSolicitud))
                .setText(donacion.getTipoObjeto() + " · " + donacion.getCantidadTexto());
        pintarEstado((TextView) tarjeta.findViewById(R.id.txtEstadoSolicitud), codigo);

        TextView nueva = tarjeta.findViewById(R.id.txtNueva);
        boolean esNueva = SolicitudDonacion.ENVIADA.equals(codigo)
                && donacion.getId() != null && !idsVistos.contains(donacion.getId());
        if (esNueva) {
            pintarInsignia(nueva, "NUEVA", "#F45A3A", "#FFFFFF");
            nueva.setVisibility(View.VISIBLE);
        }

        // Donante y hora
        Perfil donante = donacion.getDonanteId() != null ? donantes.get(donacion.getDonanteId()) : null;
        String nombre = donante != null && !donante.getNombreCompleto().isEmpty()
                ? donante.getNombreCompleto() : "Donante";
        String cuando = registrada > 0 ? tiempoRelativo(registrada, ahora) : "";
        ((TextView) tarjeta.findViewById(R.id.txtDonante))
                .setText("De: " + nombre + (cuando.isEmpty() ? "" : " · " + cuando));

        // Fotos
        boolean fotosEnCamino = registrada > 0 && ahora - registrada < UMBRAL_FOTOS_EN_CAMINO_MS;
        llenarFotos(tarjeta, donacion, fotosEnCamino);

        // Detalles
        List<String> detalles = new ArrayList<>();
        if (!donacion.getCategoria().isEmpty()) detalles.add(donacion.getCategoria());
        if (!donacion.getCondicion().isEmpty()) detalles.add("Condición: " + donacion.getCondicion());
        if (!donacion.getTipoEntrega().isEmpty()) detalles.add("Entrega: " + donacion.getTipoEntrega());
        TextView txtDetalles = tarjeta.findViewById(R.id.txtDetalles);
        txtDetalles.setText(TextUtils.join(" · ", detalles));
        txtDetalles.setVisibility(detalles.isEmpty() ? View.GONE : View.VISIBLE);

        // Evaluación de la IA
        TextView txtIa = tarjeta.findViewById(R.id.txtPuntajeIa);
        if (donacion.getPuntajeIa() != null) {
            double puntaje = donacion.getPuntajeIa();
            String fondo = puntaje >= 7 ? "#DDF2EE" : puntaje >= 4 ? "#FEF3C7" : "#FEE2E2";
            String texto = puntaje >= 7 ? "#075D5B" : puntaje >= 4 ? "#B45309" : "#B91C1C";
            pintarInsignia(txtIa, String.format(Locale.getDefault(),
                    "Evaluación de las fotos (IA): %.1f/10", puntaje), fondo, texto);
            txtIa.setVisibility(View.VISIBLE);
        }

        // Descripción (se expande al tocarla)
        final TextView txtDescripcion = tarjeta.findViewById(R.id.txtDescripcionSolicitud);
        String descripcion = donacion.getDescripcionLimpia();
        if (descripcion.isEmpty()) {
            txtDescripcion.setVisibility(View.GONE);
        } else {
            txtDescripcion.setText(descripcion);
            txtDescripcion.setOnClickListener(v -> {
                boolean contraida = txtDescripcion.getMaxLines() == 3;
                txtDescripcion.setMaxLines(contraida ? Integer.MAX_VALUE : 3);
            });
        }

        // Necesidad a la que responde
        Necesidad vinculada = buscarNecesidad(donacion.getNecesidadId());
        if (vinculada != null) {
            TextView txtVinculada = tarjeta.findViewById(R.id.txtNecesidadVinculada);
            txtVinculada.setText("Responde a tu necesidad: " + vinculada.getCategoria()
                    + " (" + vinculada.getCantidad() + ")");
            txtVinculada.setVisibility(View.VISIBLE);
        }

        // Acciones según el estado
        boolean puedeResolver = esPendiente(codigo);
        tarjeta.findViewById(R.id.filaAcciones).setVisibility(puedeResolver ? View.VISIBLE : View.GONE);
        tarjeta.findViewById(R.id.btnEnRevision).setVisibility(
                SolicitudDonacion.ENVIADA.equals(codigo) ? View.VISIBLE : View.GONE);

        tarjeta.findViewById(R.id.btnAceptar).setOnClickListener(v -> confirmar(
                "¿Aceptar esta donación?",
                "Vas a aceptar " + donacion.getTipoObjeto() + " (" + donacion.getCantidadTexto()
                        + ").",
                "Sí, aceptar",
                () -> cambiarEstadoDonacion(donacion, SolicitudDonacion.ACEPTADA, tarjeta)));
        tarjeta.findViewById(R.id.btnRechazar).setOnClickListener(v -> confirmar(
                "¿Rechazar esta donación?",
                "El donante verá que su donación fue rechazada.",
                "Sí, rechazar",
                () -> cambiarEstadoDonacion(donacion, SolicitudDonacion.RECHAZADA, tarjeta)));
        tarjeta.findViewById(R.id.btnEnRevision).setOnClickListener(v ->
                cambiarEstadoDonacion(donacion, SolicitudDonacion.EN_REVISION, tarjeta));

        return tarjeta;
    }

    private void llenarFotos(View tarjeta, SolicitudDonacion donacion, boolean fotosEnCamino) {
        HorizontalScrollView scrollFotos = tarjeta.findViewById(R.id.scrollFotos);
        LinearLayout fila = tarjeta.findViewById(R.id.contenedorFotos);
        TextView sinFotos = tarjeta.findViewById(R.id.txtSinFotos);
        final List<FotoDonacion> fotos = donacion.getFotosOrdenadas();

        fila.removeAllViews();
        if (fotos.isEmpty()) {
            scrollFotos.setVisibility(View.GONE);
            sinFotos.setVisibility(View.VISIBLE);
            sinFotos.setText(fotosEnCamino ? "Cargando fotografías..." : "Sin fotografías adjuntas");
            return;
        }
        scrollFotos.setVisibility(View.VISIBLE);
        sinFotos.setVisibility(View.GONE);

        for (int i = 0; i < fotos.size(); i++) {
            final int posicion = i;
            FotoDonacion foto = fotos.get(i);

            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setGravity(Gravity.CENTER_HORIZONTAL);
            LinearLayout.LayoutParams paramsItem = new LinearLayout.LayoutParams(-2, -2);
            paramsItem.setMarginEnd(dp(8));
            item.setLayoutParams(paramsItem);

            ImageView miniatura = new ImageView(this);
            miniatura.setLayoutParams(new LinearLayout.LayoutParams(dp(92), dp(92)));
            miniatura.setScaleType(ImageView.ScaleType.CENTER_CROP);
            miniatura.setBackgroundResource(R.drawable.bg_thumb);
            miniatura.setClipToOutline(true);
            miniatura.setContentDescription("Foto " + foto.getEtiqueta());
            Glide.with(this)
                    .load(foto.getUrlFoto())
                    .centerCrop()
                    .placeholder(android.R.drawable.ic_menu_gallery)
                    .error(android.R.drawable.ic_menu_report_image)
                    .into(miniatura);
            miniatura.setOnClickListener(v -> VisorFotos.mostrar(this, fotos, posicion));

            TextView etiqueta = new TextView(this);
            etiqueta.setText(foto.getEtiqueta());
            etiqueta.setTextSize(11);
            etiqueta.setTextColor(Color.parseColor("#586A6E"));
            etiqueta.setGravity(Gravity.CENTER);

            item.addView(miniatura);
            item.addView(etiqueta);
            fila.addView(item);
        }
    }

    private void cambiarEstadoDonacion(SolicitudDonacion donacion, String codigoNuevo, View tarjeta) {
        if (donacion.getId() == null) return;
        habilitarAcciones(tarjeta, false);

        PanelFundacionApi.cambiarEstado(this, donacion.getId(), codigoNuevo,
                new PanelFundacionApi.Resultado<Boolean>() {
                    @Override
                    public void ok(Boolean listo) {
                        if (isFinishing() || isDestroyed()) return;
                        donacion.setEstadoLocal(codigoNuevo);
                        idsVistos.add(donacion.getId());
                        firmaSolicitudes = firmarSolicitudes();
                        renderSolicitudes();
                        renderNecesidades();
                        renderResumen();
                        avisarResultado(donacion, codigoNuevo);
                    }

                    @Override
                    public void error() {
                        if (isFinishing() || isDestroyed()) return;
                        habilitarAcciones(tarjeta, true);
                        Toast.makeText(PanelFundacionActivity.this,
                                "No se pudo cambiar el estado. Revisa tu conexión o los permisos en Supabase.",
                                Toast.LENGTH_LONG).show();
                    }
                });
    }

    private void avisarResultado(SolicitudDonacion donacion, String codigoNuevo) {
        View raiz = findViewById(android.R.id.content);
        if (SolicitudDonacion.ACEPTADA.equals(codigoNuevo)) {
            Necesidad vinculada = buscarNecesidad(donacion.getNecesidadId());
            if (vinculada != null && vinculada.isActiva()) {
                new AlertDialog.Builder(this)
                        .setTitle("Donación aceptada")
                        .setMessage("Esta donación respondía a tu necesidad de «"
                                + vinculada.getCategoria() + "». ¿Ya quedó cubierta?")
                        .setPositiveButton("Sí, marcar como cubierta",
                                (d, w) -> cambiarEstadoNecesidad(vinculada, null))
                        .setNegativeButton("Todavía no", null)
                        .show();
            }
            Snackbar.make(raiz, "Donación aceptada.",
                            Snackbar.LENGTH_LONG)
                    .setAction("Ver", v -> {
                        seleccionarPestana(TAB_SOLICITUDES);
                        irAFiltro(FILTRO_ACEPTADAS);
                    })
                    .show();
        } else if (SolicitudDonacion.RECHAZADA.equals(codigoNuevo)) {
            Snackbar.make(raiz, "Donación rechazada.", Snackbar.LENGTH_SHORT).show();
        } else {
            Toast.makeText(this, "Marcada como en revisión.", Toast.LENGTH_SHORT).show();
        }
    }

    private void habilitarAcciones(View tarjeta, boolean habilitar) {
        tarjeta.findViewById(R.id.btnAceptar).setEnabled(habilitar);
        tarjeta.findViewById(R.id.btnRechazar).setEnabled(habilitar);
        tarjeta.findViewById(R.id.btnEnRevision).setEnabled(habilitar);
    }

    // ---------------------------------------------------------------- dibujo: necesidades

    private void renderNecesidades() {
        if (!necesidadesCargadas) return;
        contenedorNecesidades.removeAllViews();

        if (necesidades.isEmpty()) {
            contenedorNecesidades.addView(estadoVacio("📝", "Aún no publicaste necesidades",
                    "Pulsa «Publicar una necesidad» para que los donantes sepan qué ayuda requieres."));
            return;
        }

        // Primero las activas, después las ya cubiertas.
        List<Necesidad> ordenadas = new ArrayList<>();
        for (Necesidad n : necesidades) if (n.isActiva()) ordenadas.add(n);
        for (Necesidad n : necesidades) if (!n.isActiva()) ordenadas.add(n);

        for (Necesidad necesidad : ordenadas) {
            contenedorNecesidades.addView(crearTarjetaNecesidad(necesidad));
        }
    }

    private View crearTarjetaNecesidad(Necesidad necesidad) {
        View tarjeta = getLayoutInflater()
                .inflate(R.layout.item_necesidad_panel, contenedorNecesidades, false);

        ((TextView) tarjeta.findViewById(R.id.txtCategoriaNecesidad)).setText(necesidad.getCategoria());
        ((TextView) tarjeta.findViewById(R.id.txtDescripcionNecesidad)).setText(necesidad.getDescripcion());
        ((TextView) tarjeta.findViewById(R.id.txtCantidadNecesidad))
                .setText("Necesitas: " + necesidad.getCantidad());

        String urgencia = necesidad.getUrgencia().toUpperCase(Locale.ROOT);
        TextView txtUrgencia = tarjeta.findViewById(R.id.txtUrgenciaNecesidad);
        if ("ALTA".equals(urgencia)) {
            pintarInsignia(txtUrgencia, "Urgencia alta", "#FEE2E2", "#B91C1C");
        } else if ("BAJA".equals(urgencia)) {
            pintarInsignia(txtUrgencia, "Urgencia baja", "#DDF2EE", "#075D5B");
        } else {
            pintarInsignia(txtUrgencia, "Urgencia media", "#FEF3C7", "#B45309");
        }

        TextView txtEstado = tarjeta.findViewById(R.id.txtEstadoNecesidad);
        if (necesidad.isActiva()) {
            pintarInsignia(txtEstado, "Activa", "#DDF2EE", "#075D5B");
        } else {
            pintarInsignia(txtEstado, "Cubierta", "#E6E8E4", "#586A6E");
            tarjeta.setAlpha(0.75f);
        }

        int total = 0;
        int porRevisar = 0;
        for (SolicitudDonacion d : donaciones) {
            if (necesidad.getId() != null && necesidad.getId().equals(d.getNecesidadId())) {
                total++;
                if (esPendiente(d.getEstadoCodigo())) porRevisar++;
            }
        }
        TextView txtSolicitudes = tarjeta.findViewById(R.id.txtSolicitudesNecesidad);
        if (total == 0) {
            txtSolicitudes.setText("Aún sin donaciones para esta necesidad");
        } else {
            txtSolicitudes.setText(total + (total == 1 ? " donación recibida" : " donaciones recibidas")
                    + (porRevisar > 0 ? " · " + porRevisar + " por revisar" : ""));
        }

        Button btnEstado = tarjeta.findViewById(R.id.btnEstadoNecesidad);
        btnEstado.setText(necesidad.isActiva() ? "Marcar como cubierta" : "Volver a activar");
        btnEstado.setOnClickListener(v -> {
            if (necesidad.isActiva()) {
                confirmar("¿Marcar como cubierta?",
                        "Los donantes dejarán de ver esta necesidad en «Necesidades activas».",
                        "Sí, marcar", () -> cambiarEstadoNecesidad(necesidad, btnEstado));
            } else {
                cambiarEstadoNecesidad(necesidad, btnEstado);
            }
        });
        return tarjeta;
    }

    private void cambiarEstadoNecesidad(Necesidad necesidad, Button botonEstado) {
        if (necesidad.getId() == null) return;
        final String estadoNuevo = necesidad.isActiva() ? "CUBIERTA" : "ACTIVA";
        if (botonEstado != null) botonEstado.setEnabled(false);
        Map<String, String> cambios = new HashMap<>();
        cambios.put("estado", estadoNuevo);
        SupabaseClient.getInstance(this).getDbService()
                .updateEstadoNecesidad("eq." + necesidad.getId(), cambios)
                .enqueue(new Callback<Void>() {
                    @Override
                    public void onResponse(Call<Void> call, Response<Void> response) {
                        if (isFinishing() || isDestroyed()) return;
                        if (response.isSuccessful()) {
                            necesidad.setEstado(estadoNuevo);
                            firmaNecesidades = firmarNecesidades();
                            renderNecesidades();
                            renderResumen();
                            Toast.makeText(PanelFundacionActivity.this,
                                    "ACTIVA".equals(estadoNuevo)
                                            ? "Necesidad activada de nuevo."
                                            : "Necesidad marcada como cubierta.",
                                    Toast.LENGTH_SHORT).show();
                        } else {
                            if (botonEstado != null) botonEstado.setEnabled(true);
                            Toast.makeText(PanelFundacionActivity.this,
                                    "No se pudo actualizar la necesidad.", Toast.LENGTH_LONG).show();
                        }
                    }

                    @Override
                    public void onFailure(Call<Void> call, Throwable throwable) {
                        if (isFinishing() || isDestroyed()) return;
                        if (botonEstado != null) botonEstado.setEnabled(true);
                        Toast.makeText(PanelFundacionActivity.this,
                                "Sin conexión. Intenta nuevamente.", Toast.LENGTH_LONG).show();
                    }
                });
    }

    private Necesidad buscarNecesidad(Long id) {
        if (id == null) return null;
        for (Necesidad n : necesidades) {
            if (id.equals(n.getId())) return n;
        }
        return null;
    }

    // ---------------------------------------------------------------- publicar necesidad

    private void mostrarDialogoNecesidad() {
        if (fundacionId < 0) {
            Toast.makeText(this, "Espera mientras cargamos tu fundación.", Toast.LENGTH_SHORT).show();
            return;
        }

        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(20), dp(6), dp(20), 0);

        Spinner categoria = spinner(new String[]{"Ropa y calzado", "Alimentos", "Muebles",
                "Electrodomésticos", "Tecnología", "Material escolar", "Juguetes",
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
                                        seleccionarPestana(TAB_NECESIDADES);
                                        cargarNecesidades();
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

    // ---------------------------------------------------------------- sesión

    private void confirmarCerrarSesion() {
        confirmar("Cerrar sesión", "¿Estás seguro de que deseas cerrar sesión?",
                "Sí, salir", this::cerrarSesion);
    }

    private void cerrarSesion() {
        session.clearSession();
        Intent intent = new Intent(this, MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    // ---------------------------------------------------------------- utilidades de interfaz

    private void confirmar(String titulo, String mensaje, String textoAceptar, Runnable accion) {
        new AlertDialog.Builder(this)
                .setTitle(titulo)
                .setMessage(mensaje)
                .setPositiveButton(textoAceptar, (dialogo, cual) -> accion.run())
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private void mostrarCargando(LinearLayout contenedor, String mensaje) {
        contenedor.removeAllViews();
        contenedor.addView(estadoVacio("⏳", mensaje, ""));
    }

    private void mostrarError(LinearLayout contenedor, String mensaje) {
        contenedor.removeAllViews();
        contenedor.addView(estadoVacio("⚠️", "Ups", mensaje));
    }

    private void mostrarErrorFundacion(String mensaje) {
        btnNuevaNecesidad.setEnabled(false);
        mostrarError(contenedorSolicitudes, mensaje);
        mostrarError(contenedorNecesidades, mensaje);
    }

    private View estadoVacio(String icono, String titulo, String mensaje) {
        View vista = getLayoutInflater().inflate(R.layout.item_estado_vacio, null, false);
        ((TextView) vista.findViewById(R.id.txtIconoVacio)).setText(icono);
        ((TextView) vista.findViewById(R.id.txtTituloVacio)).setText(titulo);
        TextView txtMensaje = vista.findViewById(R.id.txtMensajeVacio);
        txtMensaje.setText(mensaje);
        txtMensaje.setVisibility(mensaje.isEmpty() ? View.GONE : View.VISIBLE);
        return vista;
    }

    private void pintarInsignia(TextView vista, String texto, String fondo, String colorTexto) {
        GradientDrawable forma = new GradientDrawable();
        forma.setColor(Color.parseColor(fondo));
        forma.setCornerRadius(dp(50));
        vista.setBackground(forma);
        vista.setText(texto);
        vista.setTextColor(Color.parseColor(colorTexto));
    }

    private void pintarEstado(TextView vista, String codigo) {
        switch (codigo) {
            case SolicitudDonacion.ACEPTADA:
                pintarInsignia(vista, "Aceptada", "#DDF2EE", "#075D5B");
                break;
            case SolicitudDonacion.RECHAZADA:
                pintarInsignia(vista, "Rechazada", "#FEE2E2", "#B91C1C");
                break;
            case SolicitudDonacion.EN_REVISION:
                pintarInsignia(vista, "En revisión", "#E0F2FE", "#0369A1");
                break;
            default:
                pintarInsignia(vista, "Pendiente", "#FEF3C7", "#B45309");
                break;
        }
    }

    // ---------------------------------------------------------------- fechas

    private long parsearFecha(String iso) {
        if (iso == null || iso.length() < 19) return 0L;
        try {
            SimpleDateFormat formato = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US);
            formato.setTimeZone(TimeZone.getTimeZone("UTC"));
            Date fecha = formato.parse(iso.substring(0, 19));
            return fecha != null ? fecha.getTime() : 0L;
        } catch (ParseException e) {
            return 0L;
        }
    }

    private String tiempoRelativo(long momento, long ahora) {
        long limite = Math.min(momento, ahora);
        return DateUtils.getRelativeTimeSpanString(limite, ahora, DateUtils.MINUTE_IN_MILLIS,
                DateUtils.FORMAT_ABBREV_RELATIVE).toString();
    }

    // ---------------------------------------------------------------- campos del diálogo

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
}
