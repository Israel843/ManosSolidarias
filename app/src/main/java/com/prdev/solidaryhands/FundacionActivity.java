package com.prdev.solidaryhands;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.bumptech.glide.Glide;
import com.prdev.solidaryhands.models.Fundacion;
import com.prdev.solidaryhands.network.SessionManager;

import java.util.List;

public class FundacionActivity extends AppCompatActivity {

    private static final int TAB_NOVEDADES = 0;
    private static final int TAB_TRABAJOS = 1;
    private static final int TAB_PERSONAS = 2;

    private int tabActual = TAB_NOVEDADES;

    // VISTAS PRINCIPALES
    private TextView txtNombreFundacion;
    private TextView txtTituloHeaderFundacion;
    private TextView txtDescripcionFundacion;
    private TextView txtDireccionFundacion;
    private TextView txtProgramasFundacion;
    private TextView badgeRolFundacion;
    private LinearLayout contenedorContenido;
    private LinearLayout bannerModoCreador;
    private ImageButton btnAdminFundacion;
    private Button btnAccionCreador;
    private Button btnNovedades, btnTrabajos, btnPersonas;
    private Button btnDonarFundacion;

    private String nombreFundacion;
    private Fundacion fundacionSeleccionada;
    private FundacionContenido.Contenido contenido;
    private SessionManager session;
    private boolean esCreador = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_fundacion);
        UiInsets.aplicar(this, R.id.fundacionHeader, R.id.fundacionBottomNav, true, true);

        session = SessionManager.getInstance(this);

        // CONECTAR ELEMENTOS XML
        txtNombreFundacion = findViewById(R.id.txtNombreFundacion);
        txtTituloHeaderFundacion = findViewById(R.id.txtTituloHeaderFundacion);
        txtDescripcionFundacion = findViewById(R.id.txtDescripcionFundacion);
        txtDireccionFundacion = findViewById(R.id.txtDireccionFundacion);
        txtProgramasFundacion = findViewById(R.id.txtProgramasFundacion);
        badgeRolFundacion = findViewById(R.id.badgeRolFundacion);
        contenedorContenido = findViewById(R.id.contenedorContenido);
        bannerModoCreador = findViewById(R.id.bannerModoCreador);
        btnAdminFundacion = findViewById(R.id.btnAdminFundacion);
        btnAccionCreador = findViewById(R.id.btnAccionCreador);
        btnDonarFundacion = findViewById(R.id.btnDonarFundacion);

        btnNovedades = findViewById(R.id.btnNovedades);
        btnTrabajos = findViewById(R.id.btnTrabajos);
        btnPersonas = findViewById(R.id.btnPersonas);

        // RECIBIR FUNDACION SELECCIONADA CON SOPORTE API 33+
        nombreFundacion = getIntent().getStringExtra("nombreFundacion");
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            fundacionSeleccionada = getIntent().getSerializableExtra("fundacionObjeto", Fundacion.class);
        } else {
            //noinspection deprecation
            fundacionSeleccionada = (Fundacion) getIntent().getSerializableExtra("fundacionObjeto");
        }

        if (fundacionSeleccionada == null && (nombreFundacion == null || nombreFundacion.trim().isEmpty())) {
            Toast.makeText(this, "No se recibió una fundación.", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        // CARGAR INFORMACION GENERAL
        cargarFundacion();

        // VALIDAR ROL: ¿EL USUARIO ES EL CREADOR / ADMINISTRADOR DE ESTA FUNDACIÓN?
        verificarRolCreador();

        // OBTENER CONTENIDO (Novedades / Trabajos / Personas)
        contenido = FundacionContenido.obtener(
                fundacionSeleccionada.getNombre(),
                fundacionSeleccionada.getProgramas());

        // ACCIONES DE BOTONES
        findViewById(R.id.btnVolverFundacion).setOnClickListener(v -> finish());

        btnDonarFundacion.setOnClickListener(v -> {
            Intent intent = new Intent(FundacionActivity.this, DonacionActivity.class);
            intent.putExtra("fundacionSugerida", fundacionSeleccionada.getNombre());
            if (fundacionSeleccionada.getId() != null) {
                intent.putExtra("fundacionIdSugerida", fundacionSeleccionada.getId());
            }
            startActivity(intent);
        });

        // NAVEGACIÓN ENTRE LAS 3 PESTAÑAS
        btnNovedades.setOnClickListener(v -> mostrarTab(TAB_NOVEDADES));
        btnTrabajos.setOnClickListener(v -> mostrarTab(TAB_TRABAJOS));
        btnPersonas.setOnClickListener(v -> mostrarTab(TAB_PERSONAS));

        // ACCIONES DEL CREADOR (AGREGAR / MODIFICAR CONTENIDO)
        if (btnAdminFundacion != null) {
            btnAdminFundacion.setOnClickListener(v -> mostrarDialogoGestionCreador());
        }
        if (btnAccionCreador != null) {
            btnAccionCreador.setOnClickListener(v -> mostrarDialogoGestionCreador());
        }

        // MOSTRAR PESTAÑA INICIAL (NOVEDADES)
        mostrarTab(TAB_NOVEDADES);
    }

    /**
     * Valida si el usuario actual es el Creador/Administrador de esta fundación.
     * Si es creador: muestra controles de edición.
     * Si es donante: solo lectura ("los donantes podrán solo ver el contenido").
     */
    private void verificarRolCreador() {
        if (session != null && session.isFoundation()) {
            String fNombreSesion = session.getFoundationName();
            long fIdSesion = session.getFoundationId();

            if ((fundacionSeleccionada.getId() != null && fundacionSeleccionada.getId() == fIdSesion)
                    || (fNombreSesion != null && fundacionSeleccionada.getNombre() != null
                    && fNombreSesion.equalsIgnoreCase(fundacionSeleccionada.getNombre()))) {
                esCreador = true;
            }
        }

        if (esCreador) {
            if (btnAdminFundacion != null) btnAdminFundacion.setVisibility(View.VISIBLE);
            if (bannerModoCreador != null) bannerModoCreador.setVisibility(View.VISIBLE);
            if (badgeRolFundacion != null) {
                badgeRolFundacion.setText("Tu Fundación");
                badgeRolFundacion.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#008080")));
                badgeRolFundacion.setTextColor(Color.WHITE);
            }
        } else {
            if (btnAdminFundacion != null) btnAdminFundacion.setVisibility(View.GONE);
            if (bannerModoCreador != null) bannerModoCreador.setVisibility(View.GONE);
        }
    }

    // =========================================================================
    //  GESTIÓN DE PESTAÑAS (NOVEDADES / TRABAJOS / PERSONAS)
    // =========================================================================
    private void mostrarTab(int tab) {
        tabActual = tab;
        actualizarBotonesTab();

        contenedorContenido.removeAllViews();

        if (tab == TAB_NOVEDADES) {
            renderizarNovedades();
        } else if (tab == TAB_TRABAJOS) {
            renderizarTrabajos();
        } else {
            renderizarPersonas();
        }
    }

    private void actualizarBotonesTab() {
        marcarBoton(btnNovedades, tabActual == TAB_NOVEDADES);
        marcarBoton(btnTrabajos, tabActual == TAB_TRABAJOS);
        marcarBoton(btnPersonas, tabActual == TAB_PERSONAS);
    }

    private void marcarBoton(Button boton, boolean activo) {
        if (boton == null) return;
        boton.setBackgroundTintList(ColorStateList.valueOf(
                Color.parseColor(activo ? "#E0F2F1" : "#FFFFFF")));
        boton.setTextColor(Color.parseColor(activo ? "#008080" : "#607D8B"));
    }

    // =========================================================================
    //  TAB 1: NOVEDADES (Banner voluntariado, noticias y campañas)
    // =========================================================================
    private void renderizarNovedades() {
        LayoutInflater inflater = LayoutInflater.from(this);

        // 1. Banner Principal de Convocatoria / Voluntariado (Inspirado en la imagen de referencia)
        View banner = inflater.inflate(R.layout.item_novedades, contenedorContenido, false);
        ImageView imgBanner = banner.findViewById(R.id.imgNovedad);
        TextView catBanner = banner.findViewById(R.id.txtCategoriaNovedad);
        TextView titBanner = banner.findViewById(R.id.txtTituloNovedad);
        TextView fecBanner = banner.findViewById(R.id.txtFechaNovedad);
        TextView desBanner = banner.findViewById(R.id.txtDescripcionNovedad);
        Button btnBanner = banner.findViewById(R.id.btnDetalleNovedad);

        catBanner.setText("CAMPAÑA DESTACADA");
        titBanner.setText("¡Sé parte del cambio con " + fundacionSeleccionada.getNombre() + "!");
        fecBanner.setText("Campaña abierta para voluntarios y donantes");
        desBanner.setText("Participa en nuestras jornadas solidarias comunitarias. Cada aporte o tiempo compartido transforma familias.");
        String fn = fundacionSeleccionada.getNombre().toLowerCase();
        imgBanner.clearColorFilter();
        imgBanner.setBackgroundColor(Color.WHITE);
        imgBanner.setScaleType(ImageView.ScaleType.FIT_CENTER);
        imgBanner.setPadding(20, 20, 20, 20);

        if (fn.contains("alalay")) {
            imgBanner.setImageResource(R.drawable.logo_alalay);
        } else if (fn.contains("pallini") || fn.contains("palliri")) {
            imgBanner.setImageResource(R.drawable.logo_palliri);
        } else {
            imgBanner.setImageResource(R.drawable.logo_alalay);
        }

        btnBanner.setText("Sumarse como Voluntario");
        btnBanner.setOnClickListener(v -> Toast.makeText(this, "Gracias por tu interés en sumarte a " + fundacionSeleccionada.getNombre(), Toast.LENGTH_SHORT).show());
        contenedorContenido.addView(banner);

        // 2. Título de sección
        TextView subtitulo = new TextView(this);
        subtitulo.setText("Últimas Novedades y Actividades");
        subtitulo.setTextSize(17f);
        subtitulo.setTypeface(null, android.graphics.Typeface.BOLD);
        subtitulo.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
        subtitulo.setPadding(0, 16, 0, 16);
        contenedorContenido.addView(subtitulo);

        // 3. Listado de novedades dinámicas
        if (contenido.novedades.isEmpty()) {
            mostrarMensajeVacio("No hay novedades publicadas recientemente.");
            return;
        }

        for (FundacionContenido.Entrada entrada : contenido.novedades) {
            View tarjeta = inflater.inflate(R.layout.item_novedades, contenedorContenido, false);
            llenarTarjetaNovedad(tarjeta, entrada);
            contenedorContenido.addView(tarjeta);
        }
    }

    private void llenarTarjetaNovedad(View tarjeta, FundacionContenido.Entrada entrada) {
        ImageView img = tarjeta.findViewById(R.id.imgNovedad);
        TextView categoria = tarjeta.findViewById(R.id.txtCategoriaNovedad);
        TextView titulo = tarjeta.findViewById(R.id.txtTituloNovedad);
        TextView fecha = tarjeta.findViewById(R.id.txtFechaNovedad);
        TextView descripcion = tarjeta.findViewById(R.id.txtDescripcionNovedad);
        Button btnVideo = tarjeta.findViewById(R.id.btnDetalleNovedad);

        categoria.setText(entrada.categoria);
        titulo.setText(entrada.titulo);
        descripcion.setText(entrada.descripcion);

        if (entrada.fecha == null || entrada.fecha.isEmpty()) {
            fecha.setVisibility(View.GONE);
        } else {
            fecha.setVisibility(View.VISIBLE);
            fecha.setText(entrada.fecha);
        }

        if (entrada.tieneVideo()) {
            img.setVisibility(View.VISIBLE);
            img.setScaleType(ImageView.ScaleType.CENTER_CROP);
            Glide.with(this)
                    .load(FundacionContenido.miniaturaYoutube(entrada.videoUrl))
                    .placeholder(android.R.drawable.ic_menu_gallery)
                    .error(android.R.drawable.ic_menu_gallery)
                    .into(img);

            btnVideo.setVisibility(View.VISIBLE);
            btnVideo.setText("▶ Ver video informativo");
            View.OnClickListener abrir = v -> abrirVideo(entrada.videoUrl);
            btnVideo.setOnClickListener(abrir);
            img.setOnClickListener(abrir);
        } else {
            img.setVisibility(View.GONE);
            btnVideo.setVisibility(View.GONE);
        }
    }

    // =========================================================================
    //  TAB 2: TRABAJOS (Métricas de impacto, avance y proyectos en curso)
    // =========================================================================
    private void renderizarTrabajos() {
        LayoutInflater inflater = LayoutInflater.from(this);

        // 1. Tarjeta de Métricas e Impacto (Inspirado en la pantalla de Analytics/Trabajos)
        View metricsCard = inflater.inflate(R.layout.item_fundacion_trabajo, contenedorContenido, false);
        ImageView imgIcon = metricsCard.findViewById(R.id.imgTrabajoIcono);
        TextView txtTit = metricsCard.findViewById(R.id.txtTituloTrabajo);
        TextView txtCat = metricsCard.findViewById(R.id.txtCategoriaTrabajo);
        TextView txtDes = metricsCard.findViewById(R.id.txtDescripcionTrabajo);
        TextView txtEst = metricsCard.findViewById(R.id.txtEstadoTrabajo);
        TextView txtMet = metricsCard.findViewById(R.id.txtMetricaTrabajo);

        imgIcon.setImageResource(android.R.drawable.ic_menu_sort_by_size);
        txtTit.setText("Impacto Comunitario y Metas 2026");
        txtCat.setText("AVANCE GENERAL");
        txtDes.setText("Meta anual de asistencia: 85% completado. Gracias a donaciones continuas se mantienen comedores y centros activos.");
        txtEst.setText("85% Logrado");
        txtMet.setText("18K+ Beneficiados");
        contenedorContenido.addView(metricsCard);

        // 2. Título de sección
        TextView subtitulo = new TextView(this);
        subtitulo.setText("Proyectos y Trabajos en Curso");
        subtitulo.setTextSize(17f);
        subtitulo.setTypeface(null, android.graphics.Typeface.BOLD);
        subtitulo.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
        subtitulo.setPadding(0, 16, 0, 14);
        contenedorContenido.addView(subtitulo);

        // 3. Lista de trabajos / proyectos
        if (contenido.trabajos.isEmpty()) {
            mostrarMensajeVacio("No hay proyectos registrados actualmente.");
            return;
        }

        for (FundacionContenido.Entrada trabajo : contenido.trabajos) {
            View view = inflater.inflate(R.layout.item_fundacion_trabajo, contenedorContenido, false);
            TextView tTit = view.findViewById(R.id.txtTituloTrabajo);
            TextView tCat = view.findViewById(R.id.txtCategoriaTrabajo);
            TextView tDes = view.findViewById(R.id.txtDescripcionTrabajo);
            TextView tEst = view.findViewById(R.id.txtEstadoTrabajo);
            TextView tMet = view.findViewById(R.id.txtMetricaTrabajo);

            tTit.setText(trabajo.titulo);
            tCat.setText(trabajo.categoria);
            tDes.setText(trabajo.descripcion);
            tEst.setText(trabajo.fecha.isEmpty() ? "En Marcha" : trabajo.fecha);
            tMet.setText(trabajo.extraInfo.isEmpty() ? "Activo" : trabajo.extraInfo);

            contenedorContenido.addView(view);
        }
    }

    // =========================================================================
    //  TAB 3: PERSONAS (Equipo directivo, voluntarios y beneficiarios)
    // =========================================================================
    private void renderizarPersonas() {
        LayoutInflater inflater = LayoutInflater.from(this);

        // 1. Tarjeta resumen de la comunidad
        View summaryCard = inflater.inflate(R.layout.item_fundacion_persona, contenedorContenido, false);
        TextView init = summaryCard.findViewById(R.id.txtInicialPersona);
        TextView nom = summaryCard.findViewById(R.id.txtNombrePersona);
        TextView car = summaryCard.findViewById(R.id.txtCargoPersona);
        TextView det = summaryCard.findViewById(R.id.txtDetallePersona);
        TextView bad = summaryCard.findViewById(R.id.txtRolBadgePersona);

        init.setText("👥");
        nom.setText("Comunidad y Voluntariado Activo");
        car.setText("Más de 120 personas comprometidas");
        det.setText("Equipo técnico, voluntarios permanentes y familias líderes.");
        bad.setText("Comunidad");
        contenedorContenido.addView(summaryCard);

        // 2. Título de sección
        TextView subtitulo = new TextView(this);
        subtitulo.setText("Equipo y Personas Destacadas");
        subtitulo.setTextSize(17f);
        subtitulo.setTypeface(null, android.graphics.Typeface.BOLD);
        subtitulo.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
        subtitulo.setPadding(0, 16, 0, 14);
        contenedorContenido.addView(subtitulo);

        // 3. Lista de personas
        if (contenido.personas.isEmpty()) {
            mostrarMensajeVacio("Aún no se han registrado integrantes en esta sección.");
            return;
        }

        for (FundacionContenido.Entrada persona : contenido.personas) {
            View view = inflater.inflate(R.layout.item_fundacion_persona, contenedorContenido, false);
            TextView txtInit = view.findViewById(R.id.txtInicialPersona);
            TextView txtNom = view.findViewById(R.id.txtNombrePersona);
            TextView txtCar = view.findViewById(R.id.txtCargoPersona);
            TextView txtDet = view.findViewById(R.id.txtDetallePersona);
            TextView txtBad = view.findViewById(R.id.txtRolBadgePersona);

            txtNom.setText(persona.titulo);
            txtCar.setText(persona.categoria);
            txtDet.setText(persona.fecha.isEmpty() ? persona.descripcion : (persona.fecha + " • " + persona.descripcion));
            txtBad.setText(persona.extraInfo.isEmpty() ? "Miembro" : persona.extraInfo);

            if (persona.titulo != null && !persona.titulo.isEmpty()) {
                txtInit.setText(String.valueOf(persona.titulo.charAt(0)).toUpperCase());
            }

            contenedorContenido.addView(view);
        }
    }

    private void mostrarMensajeVacio(String mensaje) {
        TextView vacio = new TextView(this);
        vacio.setText(mensaje);
        vacio.setTextColor(Color.parseColor("#607D8B"));
        vacio.setTextSize(14f);
        vacio.setPadding(0, 40, 0, 20);
        vacio.setGravity(android.view.Gravity.CENTER);
        contenedorContenido.addView(vacio);
    }

    // =========================================================================
    //  DIALOGO DE GESTIÓN EXCLUSIVO PARA EL CREADOR / ADMINISTRADOR
    // =========================================================================
    private void mostrarDialogoGestionCreador() {
        String[] opciones = new String[]{
                "📢 Publicar Nueva Novedad / Actividad",
                "💼 Registrar Nuevo Trabajo / Proyecto",
                "👤 Agregar Integrante o Voluntario",
                "📊 Ir al Panel de Donaciones y Necesidades"
        };

        new AlertDialog.Builder(this)
                .setTitle("Gestión de " + fundacionSeleccionada.getNombre())
                .setItems(opciones, (dialog, which) -> {
                    if (which == 0) {
                        mostrarDialogoAgregarElemento(TAB_NOVEDADES, "Publicar Novedad", "Título de la noticia", "Categoría (ej: VOLUNTARIADO)");
                    } else if (which == 1) {
                        mostrarDialogoAgregarElemento(TAB_TRABAJOS, "Nuevo Proyecto o Trabajo", "Nombre del Proyecto", "Área (ej: NUTRICIÓN)");
                    } else if (which == 2) {
                        mostrarDialogoAgregarElemento(TAB_PERSONAS, "Agregar Persona / Voluntario", "Nombre completo", "Cargo / Rol (ej: Coordinador)");
                    } else if (which == 3) {
                        startActivity(new Intent(FundacionActivity.this, PanelFundacionActivity.class));
                    }
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private void mostrarDialogoAgregarElemento(int tabDestino, String tituloDialogo, String hintTitulo, String hintCategoria) {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(50, 20, 50, 10);

        final EditText edtTitulo = new EditText(this);
        edtTitulo.setHint(hintTitulo);
        layout.addView(edtTitulo);

        final EditText edtCategoria = new EditText(this);
        edtCategoria.setHint(hintCategoria);
        layout.addView(edtCategoria);

        final EditText edtDescripcion = new EditText(this);
        edtDescripcion.setHint("Descripción o detalles");
        layout.addView(edtDescripcion);

        final EditText edtExtra = new EditText(this);
        edtExtra.setHint(tabDestino == TAB_NOVEDADES ? "Link de YouTube (opcional)" : "Métrica o Rol (ej: 250 beneficiarios)");
        layout.addView(edtExtra);

        new AlertDialog.Builder(this)
                .setTitle(tituloDialogo)
                .setView(layout)
                .setPositiveButton("Guardar y Publicar", (dialog, which) -> {
                    String tit = edtTitulo.getText().toString().trim();
                    String cat = edtCategoria.getText().toString().trim();
                    String des = edtDescripcion.getText().toString().trim();
                    String ext = edtExtra.getText().toString().trim();

                    if (tit.isEmpty()) {
                        Toast.makeText(this, "El título es obligatorio.", Toast.LENGTH_SHORT).show();
                        return;
                    }

                    FundacionContenido.Entrada nuevaEntrada;
                    if (tabDestino == TAB_NOVEDADES) {
                        nuevaEntrada = new FundacionContenido.Entrada(tit, cat.isEmpty() ? "NOVEDAD" : cat.toUpperCase(), "Hoy", des, ext, "Publicado");
                        contenido.novedades.add(0, nuevaEntrada);
                    } else if (tabDestino == TAB_TRABAJOS) {
                        nuevaEntrada = new FundacionContenido.Entrada(tit, cat.isEmpty() ? "PROYECTO" : cat.toUpperCase(), "En Ejecución", des, "", ext.isEmpty() ? "Activo" : ext);
                        contenido.trabajos.add(0, nuevaEntrada);
                    } else {
                        nuevaEntrada = new FundacionContenido.Entrada(tit, cat.isEmpty() ? "Equipo" : cat, "Desde 2026", des, "", ext.isEmpty() ? "Voluntario" : ext);
                        contenido.personas.add(0, nuevaEntrada);
                    }

                    Toast.makeText(this, "¡Contenido publicado correctamente!", Toast.LENGTH_SHORT).show();
                    mostrarTab(tabDestino);
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private void abrirVideo(String url) {
        String videoId = FundacionContenido.extraerIdYoutube(url);
        if (videoId == null) {
            Toast.makeText(this, "El enlace del video no es válido.", Toast.LENGTH_SHORT).show();
            return;
        }

        // Crear contenedor e inyectar el reproductor WebView dentro de la aplicación
        android.widget.FrameLayout layout = new android.widget.FrameLayout(this);
        layout.setLayoutParams(new android.view.ViewGroup.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.ViewGroup.LayoutParams.WRAP_CONTENT
        ));

        android.webkit.WebView webView = new android.webkit.WebView(this);
        int altura = (int) (220 * getResources().getDisplayMetrics().density);
        layout.addView(webView, new android.widget.FrameLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                altura
        ));

        webView.getSettings().setJavaScriptEnabled(true);
        webView.getSettings().setDomStorageEnabled(true);
        webView.setWebChromeClient(new android.webkit.WebChromeClient());
        webView.setWebViewClient(new android.webkit.WebViewClient());

        String html = "<html><body style=\"margin:0;padding:0;background:#000000;\">"
                + "<iframe width=\"100%\" height=\"100%\" src=\"https://www.youtube.com/embed/"
                + videoId + "?autoplay=1&modestbranding=1\" frameborder=\"0\" allow=\"autoplay; encrypted-media\" allowfullscreen></iframe>"
                + "</body></html>";

        webView.loadDataWithBaseURL("https://www.youtube.com", html, "text/html", "utf-8", null);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("▶ Reproductor de Video")
                .setView(layout)
                .setPositiveButton("Cerrar", (d, which) -> d.dismiss())
                .create();

        dialog.setOnDismissListener(d -> {
            webView.loadUrl("about:blank");
            webView.destroy();
        });

        dialog.show();
    }

    // =========================================================================
    //  INFORMACIÓN GENERAL DE LA FUNDACIÓN
    // =========================================================================
    private void cargarFundacion() {
        if (fundacionSeleccionada != null) {
            mostrarInformacion();
            return;
        }

        switch (nombreFundacion) {
            case "Fundación Alalay":
                fundacionSeleccionada = new Fundacion(
                        1L,
                        "Fundación Alalay",
                        "Organización que trabaja por el bienestar, la protección y el desarrollo integral de niños, adolescentes y familias.",
                        "Bolivia (La Paz, Cochabamba, Santa Cruz)",
                        "Protección infantil, desarrollo integral, nutrición y fortalecimiento familiar.",
                        null, null, null
                );
                break;

            case "Fundación Pallini":
                fundacionSeleccionada = new Fundacion(
                        2L,
                        "Fundación Pallini",
                        "Fundación orientada al apoyo social, educativo y comunitario mediante proyectos transformadores.",
                        "Bolivia",
                        "Educación integral, talleres deportivos, apoyo escolar y acompañamiento comunitario.",
                        null, null, null
                );
                break;

            case "World Vision Bolivia":
                fundacionSeleccionada = new Fundacion(
                        3L,
                        "World Vision Bolivia",
                        "Organización global que promueve los derechos, la salud, el agua segura y la protección integral de la niñez.",
                        "Bolivia",
                        "Salud comunitaria, agua potable, educación de calidad y protección frente a la violencia.",
                        null, null, null
                );
                break;

            default:
                fundacionSeleccionada = new Fundacion(
                        nombreFundacion,
                        "Fundación aliada comprometida con el desarrollo social y comunitario.",
                        "Bolivia",
                        "Programas integrales de apoyo y donaciones directas."
                );
                break;
        }

        mostrarInformacion();
    }

    private void mostrarInformacion() {
        if (fundacionSeleccionada == null) return;
        txtNombreFundacion.setText(fundacionSeleccionada.getNombre());
        if (txtTituloHeaderFundacion != null) {
            txtTituloHeaderFundacion.setText(fundacionSeleccionada.getNombre());
        }
        txtDescripcionFundacion.setText(fundacionSeleccionada.getDescripcion());
        txtDireccionFundacion.setText("Ubicación: " + fundacionSeleccionada.getDireccion());
        txtProgramasFundacion.setText("Programas: " + fundacionSeleccionada.getProgramas());

        ImageView imgLogo = findViewById(R.id.imgLogoHeaderFundacion);
        if (imgLogo != null) {
            String nombreMinuscula = fundacionSeleccionada.getNombre().toLowerCase();
            if (nombreMinuscula.contains("alalay")) {
                imgLogo.setImageResource(R.drawable.logo_alalay);
                imgLogo.setImageTintList(null);
                imgLogo.setPadding(0, 0, 0, 0);
            } else if (nombreMinuscula.contains("pallini") || nombreMinuscula.contains("palliri")) {
                imgLogo.setImageResource(R.drawable.logo_palliri);
                imgLogo.setImageTintList(null);
                imgLogo.setPadding(0, 0, 0, 0);
            }
        }
    }
}
