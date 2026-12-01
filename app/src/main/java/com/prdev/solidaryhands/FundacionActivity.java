package com.prdev.solidaryhands;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.bumptech.glide.Glide;
import com.prdev.solidaryhands.models.Fundacion;
import com.prdev.solidaryhands.network.SessionManager;
import com.prdev.solidaryhands.network.SupabaseClient;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class FundacionActivity extends AppCompatActivity {
    public static final String EXTRA_FUNDACION_ID = "fundacionIdFicha";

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
    private boolean guardando;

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

        long id = getIntent().getLongExtra(EXTRA_FUNDACION_ID, -1L);
        if (id <= 0 && fundacionSeleccionada != null && fundacionSeleccionada.tieneFundador()
                && fundacionSeleccionada.getId() != null) {
            id = fundacionSeleccionada.getId();
        }
        if (id <= 0 && fundacionSeleccionada == null
                && (nombreFundacion == null || nombreFundacion.trim().isEmpty())) {
            Toast.makeText(this, "No se recibió una fundación.", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        // ACCIONES DE BOTONES
        findViewById(R.id.btnVolverFundacion).setOnClickListener(v -> finish());

        btnDonarFundacion.setOnClickListener(v -> {
            if (contenido == null || esCreador) return;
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

        if (id > 0) {
            cargarFicha(id);
        } else {
            cargarFundacion();
            mostrarFicha(fundacionSeleccionada);
        }
    }

    private void cargarFicha(long id) {
        btnDonarFundacion.setEnabled(false);
        contenedorContenido.removeAllViews();
        mostrarMensajeVacio("Cargando ficha de la fundación…");
        SupabaseClient.getInstance(this).getDbService().getFichaFundacion("eq." + id)
                .enqueue(new Callback<List<Fundacion>>() {
                    @Override
                    public void onResponse(Call<List<Fundacion>> call, Response<List<Fundacion>> response) {
                        if (isFinishing() || isDestroyed()) return;
                        if (response.isSuccessful() && response.body() != null
                                && response.body().size() == 1) {
                            mostrarFicha(response.body().get(0));
                        } else {
                            errorCargarFicha(id);
                        }
                    }

                    @Override
                    public void onFailure(Call<List<Fundacion>> call, Throwable error) {
                        if (!isFinishing() && !isDestroyed()) errorCargarFicha(id);
                    }
                });
    }

    private void errorCargarFicha(long id) {
        contenedorContenido.removeAllViews();
        mostrarMensajeVacio("No se pudo cargar la ficha de la fundación.");
        Button reintentar = new Button(this);
        reintentar.setText("Reintentar");
        reintentar.setOnClickListener(v -> cargarFicha(id));
        contenedorContenido.addView(reintentar);
    }

    private void mostrarFicha(Fundacion fundacion) {
        fundacionSeleccionada = fundacion;
        contenido = fundacion.getContenido();
        if (contenido == null) {
            contenido = FundacionContenido.obtener(fundacion.getNombre(), fundacion.getProgramas(),
                    !fundacion.tieneFundador());
        }
        mostrarInformacion();
        verificarRolCreador();
        mostrarTab(tabActual);
    }

    /**
     * Valida si el usuario actual es el Creador/Administrador de esta fundación.
     * Si es creador: muestra controles de edición.
     * Si es donante: solo lectura ("los donantes podrán solo ver el contenido").
     */
    private void verificarRolCreador() {
        esCreador = session != null && session.isLoggedIn()
                && fundacionSeleccionada.perteneceA(session.getUserId());
        btnDonarFundacion.setEnabled(!esCreador);
        btnDonarFundacion.setVisibility(esCreador ? View.GONE : View.VISIBLE);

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
        if (contenido == null) return;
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
            agregarAccionEdicion(TAB_NOVEDADES, entrada);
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
            agregarAccionEdicion(TAB_TRABAJOS, trabajo);
        }
    }

    // =========================================================================
    //  TAB 3: PERSONAS (Equipo directivo, voluntarios y beneficiarios)
    // =========================================================================
    private void renderizarPersonas() {
        LayoutInflater inflater = LayoutInflater.from(this);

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
            agregarAccionEdicion(TAB_PERSONAS, persona);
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
    private boolean puedeEditarFicha() {
        return esCreador && !guardando && fundacionSeleccionada.perteneceA(session.getUserId());
    }

    private void mostrarDialogoGestionCreador() {
        if (!puedeEditarFicha()) return;
        new AlertDialog.Builder(this)
                .setTitle("Gestionar ficha pública")
                .setItems(new String[]{"Editar información general", "Agregar novedad",
                        "Agregar proyecto", "Agregar persona"}, (dialog, opcion) -> {
                    if (opcion == 0) {
                        mostrarEditorGeneral();
                    } else {
                        mostrarEditorEntrada(opcion - 1, null);
                    }
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private void mostrarEditorGeneral() {
        LinearLayout form = nuevoFormulario();
        EditText nombre = campoFicha(form, "Nombre", fundacionSeleccionada.getNombre(), InputType.TYPE_CLASS_TEXT);
        EditText descripcion = campoFicha(form, "Descripción", fundacionSeleccionada.getDescripcion(),
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        EditText direccion = campoFicha(form, "Dirección", fundacionSeleccionada.getDireccion(), InputType.TYPE_CLASS_TEXT);
        EditText ciudad = campoFicha(form, "Ciudad", fundacionSeleccionada.getCiudad(), InputType.TYPE_CLASS_TEXT);
        EditText programas = campoFicha(form, "Programas", fundacionSeleccionada.getProgramas(),
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        EditText telefono = campoFicha(form, "Teléfono público", fundacionSeleccionada.getTelefono(), InputType.TYPE_CLASS_PHONE);
        EditText correo = campoFicha(form, "Correo público", fundacionSeleccionada.getEmail(),
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        CheckBox publicarContacto = new CheckBox(this);
        publicarContacto.setText("Mostrar el teléfono y correo en la ficha pública");
        publicarContacto.setChecked(fundacionSeleccionada.muestraContacto());
        form.addView(publicarContacto);

        AlertDialog dialog = dialogoFicha("Información general", form).create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (valor(nombre).isEmpty()) {
                nombre.setError("Ingresa el nombre de la fundación");
                return;
            }
            Map<String, Object> cambios = new HashMap<>();
            cambios.put("nombre", valor(nombre));
            cambios.put("descripcion", valor(descripcion));
            cambios.put("direccion", valor(direccion));
            cambios.put("ciudad", valor(ciudad));
            cambios.put("programas", valor(programas));
            cambios.put("telefono", valor(telefono));
            cambios.put("correo", valor(correo));
            cambios.put("mostrar_contacto", publicarContacto.isChecked());
            if (fundacionSeleccionada.getContenido() == null
                    && !valor(nombre).equals(fundacionSeleccionada.getNombre())) {
                cambios.put("contenido", contenido);
            }
            guardarFicha(dialog, cambios, tabActual);
        }));
        dialog.show();
    }

    private void agregarAccionEdicion(int tab, FundacionContenido.Entrada entrada) {
        if (!esCreador) return;
        Button editar = new Button(this);
        editar.setText("Editar");
        editar.setAllCaps(false);
        editar.setContentDescription("Editar " + entrada.titulo);
        editar.setOnClickListener(v -> mostrarEditorEntrada(tab, entrada));
        contenedorContenido.addView(editar);
    }

    private List<FundacionContenido.Entrada> entradasDe(FundacionContenido.Contenido ficha, int tab) {
        if (tab == TAB_NOVEDADES) return ficha.novedades;
        if (tab == TAB_TRABAJOS) return ficha.trabajos;
        return ficha.personas;
    }

    private void mostrarEditorEntrada(int tab, FundacionContenido.Entrada entrada) {
        if (!puedeEditarFicha()) return;
        String[] tipo = {"novedad", "proyecto", "persona"};
        boolean esNueva = entrada == null;
        LinearLayout form = nuevoFormulario();
        EditText titulo = campoFicha(form, tab == TAB_PERSONAS ? "Nombre" : "Título",
                esNueva ? "" : entrada.titulo, InputType.TYPE_CLASS_TEXT);
        EditText categoria = campoFicha(form, tab == TAB_PERSONAS ? "Cargo" : "Categoría",
                esNueva ? "" : entrada.categoria, InputType.TYPE_CLASS_TEXT);
        EditText fecha = campoFicha(form, tab == TAB_TRABAJOS ? "Estado del proyecto" : "Fecha o periodo",
                esNueva ? "" : entrada.fecha, InputType.TYPE_CLASS_TEXT);
        EditText descripcion = campoFicha(form, "Descripción",
                esNueva ? "" : entrada.descripcion, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        EditText extra = campoFicha(form, tab == TAB_TRABAJOS ? "Avance o impacto" : "Etiqueta",
                esNueva ? "" : entrada.extraInfo, InputType.TYPE_CLASS_TEXT);
        EditText video = tab == TAB_NOVEDADES ? campoFicha(form, "Enlace de YouTube",
                esNueva || !entrada.tieneVideo() ? "" : "https://www.youtube.com/watch?v="
                        + FundacionContenido.extraerIdYoutube(entrada.videoUrl),
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI) : null;

        AlertDialog.Builder builder = dialogoFicha((esNueva ? "Agregar " : "Editar ") + tipo[tab], form);
        if (!esNueva) {
            builder.setNeutralButton("Eliminar", (dialog, which) -> confirmarEliminar(tab, entrada));
        }
        AlertDialog dialog = builder.create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (valor(titulo).isEmpty()) {
                titulo.setError("Este campo es obligatorio");
                return;
            }
            String enlace = video == null ? "" : valor(video);
            String videoId = FundacionContenido.extraerIdYoutube(enlace);
            if (!enlace.isEmpty() && videoId == null) {
                video.setError("Ingresa un enlace válido de YouTube");
                return;
            }
            FundacionContenido.Contenido cambios = contenido.copiar();
            List<FundacionContenido.Entrada> lista = entradasDe(cambios, tab);
            FundacionContenido.Entrada actualizada = new FundacionContenido.Entrada(
                    valor(titulo), valor(categoria), valor(fecha), valor(descripcion),
                    videoId == null ? "" : "https://www.youtube.com/watch?v=" + videoId, valor(extra));
            if (esNueva) {
                lista.add(0, actualizada);
            } else {
                lista.set(lista.indexOf(entrada), actualizada);
            }
            guardarFicha(dialog, Collections.singletonMap("contenido", cambios), tab);
        }));
        dialog.show();
    }

    private void confirmarEliminar(int tab, FundacionContenido.Entrada entrada) {
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Eliminar de la ficha pública")
                .setMessage("Se quitará «" + entrada.titulo + "» de la ficha de la fundación.")
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Eliminar", null)
                .create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            FundacionContenido.Contenido cambios = contenido.copiar();
            entradasDe(cambios, tab).remove(entrada);
            guardarFicha(dialog, Collections.singletonMap("contenido", cambios), tab);
        }));
        dialog.show();
    }

    private LinearLayout nuevoFormulario() {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        int margen = Math.round(24 * getResources().getDisplayMetrics().density);
        form.setPadding(margen, 0, margen, margen / 2);
        return form;
    }

    private EditText campoFicha(LinearLayout form, String etiqueta, String valor, int inputType) {
        TextView label = new TextView(this);
        label.setText(etiqueta);
        EditText campo = new EditText(this);
        campo.setId(View.generateViewId());
        label.setLabelFor(campo.getId());
        campo.setInputType(inputType);
        campo.setText(valor);
        form.addView(label);
        form.addView(campo);
        return campo;
    }

    private AlertDialog.Builder dialogoFicha(String titulo, LinearLayout formulario) {
        ScrollView scroll = new ScrollView(this);
        scroll.addView(formulario);
        return new AlertDialog.Builder(this).setTitle(titulo).setView(scroll)
                .setNegativeButton("Cancelar", null).setPositiveButton("Guardar", null);
    }

    private String valor(EditText campo) {
        return campo.getText().toString().trim();
    }

    private void guardarFicha(AlertDialog dialog, Map<String, Object> cambios, int tab) {
        if (!puedeEditarFicha()) return;
        Long revision = fundacionSeleccionada.getRevisionFicha();
        if (revision == null) {
            Toast.makeText(this, "Actualiza el esquema de Supabase para guardar la ficha.",
                    Toast.LENGTH_LONG).show();
            return;
        }
        guardando = true;
        dialog.setCancelable(false);
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setEnabled(false);
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setEnabled(false);
        SupabaseClient.getInstance(this).getDbService()
                .updateFichaFundacion("return=representation", "eq." + fundacionSeleccionada.getId(),
                        "eq." + session.getUserId(), "eq." + revision, cambios)
                .enqueue(new Callback<List<Fundacion>>() {
                    @Override
                    public void onResponse(Call<List<Fundacion>> call, Response<List<Fundacion>> response) {
                        if (isFinishing() || isDestroyed()) return;
                        if (!response.isSuccessful() || response.body() == null) {
                            errorGuardarFicha(dialog, "Supabase no pudo guardar la ficha. Intenta nuevamente.");
                        } else if (response.body().size() != 1) {
                            errorGuardarFicha(dialog, "La ficha cambió o ya no tienes acceso. Vuelve a abrirla antes de guardar.");
                        } else {
                            guardando = false;
                            dialog.dismiss();
                            tabActual = tab;
                            mostrarFicha(response.body().get(0));
                            Toast.makeText(FundacionActivity.this, "Ficha actualizada.", Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onFailure(Call<List<Fundacion>> call, Throwable error) {
                        if (!isFinishing() && !isDestroyed()) {
                            errorGuardarFicha(dialog, "No pudimos confirmar el guardado. Revisa tu conexión.");
                        }
                    }
                });
    }

    private void errorGuardarFicha(AlertDialog dialog, String mensaje) {
        guardando = false;
        dialog.setCancelable(true);
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setEnabled(true);
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setEnabled(true);
        Toast.makeText(this, mensaje, Toast.LENGTH_LONG).show();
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
        if (fundacionSeleccionada != null) return;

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

    }

    private void mostrarInformacion() {
        if (fundacionSeleccionada == null) return;
        txtNombreFundacion.setText(fundacionSeleccionada.getNombre());
        if (txtTituloHeaderFundacion != null) {
            txtTituloHeaderFundacion.setText(fundacionSeleccionada.getNombre());
        }
        txtDescripcionFundacion.setText(fundacionSeleccionada.getDescripcion());
        String direccion = fundacionSeleccionada.getDireccion();
        String ciudad = fundacionSeleccionada.getCiudad();
        String ubicacion = direccion.isEmpty() ? ciudad : direccion;
        if (!direccion.isEmpty() && !ciudad.isEmpty() && !direccion.equalsIgnoreCase(ciudad)) {
            ubicacion += ", " + ciudad;
        }
        txtDireccionFundacion.setText("Ubicación: " + ubicacion);
        txtDireccionFundacion.setVisibility(ubicacion.isEmpty() ? View.GONE : View.VISIBLE);
        String programas = fundacionSeleccionada.getProgramas();
        txtProgramasFundacion.setText("Programas: " + programas);
        txtProgramasFundacion.setVisibility(programas.isEmpty() ? View.GONE : View.VISIBLE);
        TextView contacto = findViewById(R.id.txtContactoFundacion);
        String telefono = fundacionSeleccionada.getTelefono();
        String correo = fundacionSeleccionada.getEmail();
        String datosContacto = telefono == null || telefono.isEmpty() ? "" : "Teléfono: " + telefono;
        if (correo != null && !correo.isEmpty()) {
            datosContacto += (datosContacto.isEmpty() ? "" : "\n") + "Correo: " + correo;
        }
        contacto.setText(datosContacto);
        contacto.setVisibility(fundacionSeleccionada.muestraContacto() && !datosContacto.isEmpty()
                ? View.VISIBLE : View.GONE);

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
