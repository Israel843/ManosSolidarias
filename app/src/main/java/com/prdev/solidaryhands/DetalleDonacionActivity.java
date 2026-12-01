package com.prdev.solidaryhands;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.os.Bundle;
import android.text.InputFilter;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.IntentCompat;

import com.prdev.solidaryhands.models.Donacion;
import com.prdev.solidaryhands.models.DonacionSupabase;
import com.prdev.solidaryhands.models.EstadoDonacion;
import com.prdev.solidaryhands.models.FotoDonacionRemota;
import com.prdev.solidaryhands.network.SupabaseClient;
import com.prdev.solidaryhands.network.SupabaseDbService;
import com.prdev.solidaryhands.util.FotosDonacionVista;
import com.prdev.solidaryhands.util.FotosDonacionServicio;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class DetalleDonacionActivity extends AppCompatActivity {
    static final String EXTRA_DONACION = "donacion";
    static final String EXTRA_ID = "donacionId";
    static final String EXTRA_GESTION = "gestionarDonacion";
    static final String EXTRA_ACCION = "accionDonacion";
    static final String EXTRA_NOTIFICACION = "notificacionDonacionId";

    private boolean analisisAbierto;
    private boolean gestionar;
    private long donacionId;
    private long notificacionId;
    private String accionInicial;
    private SupabaseDbService servicio;
    private AlertDialog dialogoGestion;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Donacion local = IntentCompat.getSerializableExtra(getIntent(), EXTRA_DONACION, Donacion.class);
        donacionId = getIntent().getLongExtra(EXTRA_ID, -1L);
        if (donacionId <= 0 && local != null && local.getId() != null
                && !EstadoDonacion.GUARDADA_LOCAL.equals(local.getEstado())) {
            donacionId = local.getId();
        }
        if (donacionId <= 0 && local == null) {
            finish();
            return;
        }

        gestionar = getIntent().getBooleanExtra(EXTRA_GESTION, false);
        notificacionId = getIntent().getLongExtra(EXTRA_NOTIFICACION, -1L);
        accionInicial = savedInstanceState == null ? getIntent().getStringExtra(EXTRA_ACCION) : null;
        analisisAbierto = savedInstanceState != null && savedInstanceState.getBoolean("analisisAbierto");
        servicio = SupabaseClient.getInstance(this).getDbService();

        setContentView(R.layout.activity_historial_detalle);
        UiInsets.aplicar(this, R.id.historialCabecera, R.id.historialScreen, false, true);
        findViewById(R.id.btnVolverHistorial).setOnClickListener(v -> finish());
        findViewById(R.id.solicitudReintentar).setOnClickListener(v -> cargarSolicitud());
        ponerTexto(R.id.historialTitulo, getString(gestionar ? R.string.solicitud_titulo : R.string.historial_detalle));

        if (local != null) {
            mostrarDonacion(local);
        } else {
            findViewById(R.id.historialScroll).setVisibility(View.INVISIBLE);
        }
        if (donacionId > 0) {
            cargarSolicitud();
            cargarFotos();
        }
    }

    private void cargarSolicitud() {
        aviso(R.string.solicitud_cargando, false);
        findViewById(R.id.solicitudAcciones).setVisibility(View.GONE);
        servicio.getSolicitudDonacion("eq." + donacionId).enqueue(new Callback<List<DonacionSupabase>>() {
            @Override
            public void onResponse(Call<List<DonacionSupabase>> call, Response<List<DonacionSupabase>> response) {
                if (isFinishing() || isDestroyed()) return;
                if (!response.isSuccessful() || response.body() == null || response.body().size() != 1) {
                    aviso(R.string.solicitud_error, true);
                    return;
                }
                DonacionSupabase solicitud = response.body().get(0);
                Donacion donacion = solicitud.toDonacion();
                mostrarDonacion(donacion);
                if (!gestionar && !solicitud.tieneFotoFrontal()) {
                    FotosDonacionServicio.recuperarPortadas(DetalleDonacionActivity.this,
                            Collections.singletonList(donacion));
                }
                findViewById(R.id.historialScroll).setVisibility(View.VISIBLE);
                aviso(0, false);
                mostrarCoordinacion(solicitud);
                if (gestionar) mostrarAcciones(solicitud);
                if (notificacionId > 0) marcarAvisoLeido();
            }

            @Override
            public void onFailure(Call<List<DonacionSupabase>> call, Throwable error) {
                if (!isFinishing() && !isDestroyed()) aviso(R.string.solicitud_error, true);
            }
        });
    }

    private void marcarAvisoLeido() {
        servicio.marcarNotificacionDonacion("eq." + notificacionId, Collections.singletonMap("leida", true))
                .enqueue(new Callback<Void>() {
                    @Override
                    public void onResponse(Call<Void> call, Response<Void> response) {
                        if (response.isSuccessful()) notificacionId = -1L;
                    }

                    @Override
                    public void onFailure(Call<Void> call, Throwable error) {
                        // El aviso seguirá sin leer hasta que el donante vuelva a abrirlo.
                    }
                });
    }

    private void aviso(int texto, boolean reintentar) {
        TextView aviso = findViewById(R.id.solicitudError);
        aviso.setVisibility(texto == 0 ? View.GONE : View.VISIBLE);
        if (texto != 0) aviso.setText(texto);
        findViewById(R.id.solicitudReintentar).setVisibility(reintentar ? View.VISIBLE : View.GONE);
    }

    private void mostrarDonacion(Donacion donacion) {
        HistorialFormato.enlazarResumen(findViewById(R.id.historialScreen), donacion);
        FotosDonacionVista.mostrarPortada(findViewById(R.id.historialPortada),
                findViewById(R.id.historialIcono), donacion, false);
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
        findViewById(R.id.historialAnalisis).setVisibility(analisis.isEmpty() ? View.GONE : View.VISIBLE);
        if (!analisis.isEmpty()) {
            ponerTexto(R.id.historialAnalisisTexto, getString(R.string.historial_puntaje_ia, analisis));
            mostrarAnalisis(analisisAbierto);
            findViewById(R.id.historialVerAnalisis).setOnClickListener(v -> mostrarAnalisis(!analisisAbierto));
        }
    }

    private void mostrarCoordinacion(DonacionSupabase solicitud) {
        String estado = solicitud.getEstado();
        boolean retiro = esRetiro(solicitud);
        int titulo = retiro ? R.string.destino_retiro : R.string.destino_encuentro;
        String texto;
        if (EstadoDonacion.RECHAZADA.equals(estado)) {
            titulo = R.string.solicitud_respuesta;
            texto = solicitud.getMotivoRechazo().isEmpty()
                    ? getString(R.string.solicitud_sin_motivo) : solicitud.getMotivoRechazo();
        } else if (EstadoDonacion.ACEPTADA.equals(estado) || EstadoDonacion.RECIBIDA.equals(estado)) {
            texto = solicitud.getFechaEntrega().isEmpty()
                    ? getString(R.string.solicitud_lugar_fecha_pendiente)
                    : getString(R.string.solicitud_fecha_resumen, HistorialFormato.fecha(solicitud.getFechaEntrega(), true));
            if (!solicitud.getLugarEntrega().isEmpty()) {
                texto += "\n" + getString(retiro ? R.string.solicitud_lugar_retiro_resumen
                        : R.string.solicitud_lugar_encuentro_resumen, solicitud.getLugarEntrega());
            }
            if (!solicitud.getInstruccionesEntrega().isEmpty()) texto += "\n" + solicitud.getInstruccionesEntrega();
            if (!solicitud.getFechaRecepcion().isEmpty()) {
                texto += "\n" + getString(R.string.solicitud_recepcion_resumen,
                        HistorialFormato.fecha(solicitud.getFechaRecepcion(), true));
            }
        } else {
            if (retiro && !solicitud.getDireccionRetiro().isEmpty()) {
                titulo = R.string.solicitud_retiro_propuesto;
                texto = solicitud.getDireccionRetiro();
            } else {
                texto = getString(R.string.solicitud_pendiente_coordinar);
            }
        }
        ponerTexto(R.id.solicitudCoordinacionTitulo, getString(titulo));
        ponerTexto(R.id.solicitudCoordinacionDetalle, texto);
        findViewById(R.id.solicitudCoordinacion).setVisibility(View.VISIBLE);
    }

    private boolean esRetiro(DonacionSupabase solicitud) {
        return "retiro".equalsIgnoreCase(solicitud.getTipoEntrega().trim());
    }

    private void mostrarAcciones(DonacionSupabase solicitud) {
        if (solicitud.getRevisionGestion() == null) {
            aviso(R.string.solicitud_legacy, false);
            return;
        }
        String estado = solicitud.getEstado();
        boolean pendiente = EstadoDonacion.pendiente(estado);
        boolean aceptada = EstadoDonacion.ACEPTADA.equals(estado);
        findViewById(R.id.solicitudAcciones).setVisibility(pendiente || aceptada ? View.VISIBLE : View.GONE);
        vincularBoton(R.id.solicitudRevision, EstadoDonacion.ENVIADA.equals(estado), v ->
                confirmar(solicitud, EstadoDonacion.EN_REVISION, R.string.solicitud_en_revision,
                        R.string.solicitud_revision_mensaje));
        vincularBoton(R.id.solicitudAceptar, pendiente || aceptada, v -> coordinar(solicitud));
        ((Button) findViewById(R.id.solicitudAceptar)).setText(aceptada
                ? R.string.solicitud_reprogramar : R.string.solicitud_coordinar_aceptar);
        vincularBoton(R.id.solicitudRechazar, pendiente, v -> pedirMotivo(solicitud));
        vincularBoton(R.id.solicitudRecibir, aceptada, v ->
                confirmar(solicitud, EstadoDonacion.RECIBIDA, R.string.solicitud_confirmar_recepcion,
                        R.string.solicitud_recepcion_mensaje));

        String accion = accionInicial;
        accionInicial = null;
        if (pendiente && EstadoDonacion.ACEPTADA.equals(accion)) coordinar(solicitud);
        if (pendiente && EstadoDonacion.RECHAZADA.equals(accion)) pedirMotivo(solicitud);
    }

    private void vincularBoton(int id, boolean visible, View.OnClickListener listener) {
        View boton = findViewById(id);
        boton.setVisibility(visible ? View.VISIBLE : View.GONE);
        boton.setOnClickListener(listener);
    }

    private void confirmar(DonacionSupabase solicitud, String estado, int titulo, int mensaje) {
        AlertDialog dialogo = dialogo(titulo).setMessage(mensaje).create();
        prepararDialogo(dialogo, () -> guardar(dialogo, solicitud, estado, new HashMap<>()));
    }

    private void pedirMotivo(DonacionSupabase solicitud) {
        LinearLayout formulario = formulario();
        EditText motivo = campo(formulario, R.string.solicitud_motivo, "", 600, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        motivo.setHint(R.string.solicitud_motivo_ejemplo);
        AlertDialog dialogo = dialogo(R.string.solicitud_rechazar_titulo).setView(enScroll(formulario)).create();
        prepararDialogo(dialogo, () -> {
            String valor = motivo.getText().toString().trim();
            if (valor.isEmpty()) {
                motivo.setError(getString(R.string.solicitud_motivo_faltante));
                return;
            }
            HashMap<String, Object> cambios = new HashMap<>();
            cambios.put("p_motivo", valor);
            guardar(dialogo, solicitud, EstadoDonacion.RECHAZADA, cambios);
        });
    }

    private void coordinar(DonacionSupabase solicitud) {
        boolean retiro = esRetiro(solicitud);
        LinearLayout formulario = formulario();
        TextView instruccionesModo = new TextView(this);
        instruccionesModo.setText(retiro ? R.string.solicitud_retiro_coordinado : R.string.solicitud_encuentro_coordinado);
        formulario.addView(instruccionesModo);
        int tituloLugar = retiro ? R.string.destino_direccion_retiro : R.string.solicitud_lugar_encuentro;
        String lugarInicial = solicitud.getLugarEntrega();
        if (lugarInicial.isEmpty() && retiro) lugarInicial = solicitud.getDireccionRetiro();
        EditText lugar = campo(formulario, tituloLugar, lugarInicial, 300, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_POSTAL_ADDRESS);
        EditText instrucciones = campo(formulario, R.string.solicitud_instrucciones,
                solicitud.getInstruccionesEntrega(), 600, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        Button elegirFecha = new Button(this);
        elegirFecha.setText(R.string.solicitud_fecha_hora);
        elegirFecha.setAllCaps(false);
        formulario.addView(elegirFecha);
        Calendar fecha = Calendar.getInstance();
        long fechaActual = HistorialFormato.instante(solicitud.getFechaEntrega());
        if (fechaActual != Long.MIN_VALUE) {
            fecha.setTimeInMillis(fechaActual);
            elegirFecha.setText(HistorialFormato.fecha(solicitud.getFechaEntrega(), true));
        }
        boolean[] fechaElegida = {fechaActual != Long.MIN_VALUE};
        elegirFecha.setOnClickListener(v -> pedirFecha(fecha, elegirFecha, fechaElegida));

        AlertDialog dialogo = dialogo(EstadoDonacion.ACEPTADA.equals(solicitud.getEstado())
                ? R.string.solicitud_reprogramar : R.string.solicitud_coordinar_aceptar)
                .setView(enScroll(formulario)).create();
        prepararDialogo(dialogo, () -> {
            String direccion = lugar.getText().toString().trim();
            if (direccion.isEmpty()) {
                lugar.setError(getString(R.string.solicitud_lugar_faltante));
                return;
            }
            if (!fechaElegida[0] || fecha.getTimeInMillis() <= System.currentTimeMillis()) {
                Toast.makeText(this, R.string.solicitud_fecha_faltante, Toast.LENGTH_SHORT).show();
                return;
            }
            SimpleDateFormat formato = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.ROOT);
            formato.setTimeZone(fecha.getTimeZone());
            HashMap<String, Object> cambios = new HashMap<>();
            cambios.put("p_fecha_entrega", formato.format(fecha.getTime()));
            cambios.put("p_lugar_entrega", direccion);
            cambios.put("p_instrucciones", instrucciones.getText().toString().trim());
            guardar(dialogo, solicitud, EstadoDonacion.ACEPTADA, cambios);
        });
    }

    private void pedirFecha(Calendar fecha, Button boton, boolean[] elegida) {
        DatePickerDialog calendario = new DatePickerDialog(this, (vista, anio, mes, dia) ->
                new TimePickerDialog(this, (reloj, hora, minuto) -> {
                    fecha.set(anio, mes, dia, hora, minuto, 0);
                    fecha.set(Calendar.MILLISECOND, 0);
                    elegida[0] = true;
                    boton.setText(new SimpleDateFormat("dd/MM/yyyy · HH:mm", Locale.getDefault()).format(fecha.getTime()));
                }, fecha.get(Calendar.HOUR_OF_DAY), fecha.get(Calendar.MINUTE), true).show(),
                fecha.get(Calendar.YEAR), fecha.get(Calendar.MONTH), fecha.get(Calendar.DAY_OF_MONTH));
        calendario.getDatePicker().setMinDate(System.currentTimeMillis());
        calendario.show();
    }

    private AlertDialog.Builder dialogo(int titulo) {
        return new AlertDialog.Builder(this).setTitle(titulo)
                .setNegativeButton(R.string.solicitud_cancelar, null)
                .setPositiveButton(R.string.solicitud_confirmar, null);
    }

    private void prepararDialogo(AlertDialog dialogo, Runnable accion) {
        dialogoGestion = dialogo;
        dialogo.setOnShowListener(v -> dialogo.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(b -> accion.run()));
        dialogo.show();
    }

    private LinearLayout formulario() {
        LinearLayout formulario = new LinearLayout(this);
        formulario.setOrientation(LinearLayout.VERTICAL);
        formulario.setPadding(dp(24), dp(10), dp(24), dp(12));
        return formulario;
    }

    private ScrollView enScroll(View contenido) {
        ScrollView scroll = new ScrollView(this);
        scroll.addView(contenido);
        return scroll;
    }

    private EditText campo(LinearLayout padre, int etiqueta, String valor, int maximo, int tipo) {
        TextView nombre = new TextView(this);
        nombre.setText(etiqueta);
        nombre.setPadding(0, dp(10), 0, 0);
        EditText campo = new EditText(this);
        campo.setId(View.generateViewId());
        nombre.setLabelFor(campo.getId());
        campo.setInputType(tipo);
        campo.setFilters(new InputFilter[]{new InputFilter.LengthFilter(maximo)});
        campo.setText(valor);
        padre.addView(nombre);
        padre.addView(campo);
        return campo;
    }

    private void guardar(AlertDialog dialogo, DonacionSupabase solicitud, String estado, HashMap<String, Object> cambios) {
        cambios.put("p_donacion_id", solicitud.getId());
        cambios.put("p_revision", solicitud.getRevisionGestion());
        cambios.put("p_estado", EstadoDonacion.codigo(estado));
        habilitarDialogo(dialogo, false);
        servicio.gestionarSolicitudDonacion(cambios).enqueue(new Callback<Long>() {
            @Override
            public void onResponse(Call<Long> call, Response<Long> response) {
                if (isFinishing() || isDestroyed()) return;
                if (response.isSuccessful() && response.body() != null) {
                    dialogo.dismiss();
                    Toast.makeText(DetalleDonacionActivity.this, R.string.solicitud_guardada, Toast.LENGTH_SHORT).show();
                    cargarSolicitud();
                } else if (response.code() == 409) {
                    dialogo.dismiss();
                    Toast.makeText(DetalleDonacionActivity.this, R.string.solicitud_cambio_concurrente, Toast.LENGTH_LONG).show();
                    cargarSolicitud();
                } else {
                    errorGuardado(dialogo);
                }
            }

            @Override
            public void onFailure(Call<Long> call, Throwable error) {
                if (!isFinishing() && !isDestroyed()) errorGuardado(dialogo);
            }
        });
    }

    private void errorGuardado(AlertDialog dialogo) {
        habilitarDialogo(dialogo, true);
        Toast.makeText(this, R.string.solicitud_error_guardar, Toast.LENGTH_LONG).show();
    }

    private void habilitarDialogo(AlertDialog dialogo, boolean habilitado) {
        dialogo.setCancelable(habilitado);
        dialogo.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(habilitado);
        dialogo.getButton(AlertDialog.BUTTON_NEGATIVE).setEnabled(habilitado);
    }

    private void cargarFotos() {
        findViewById(R.id.solicitudFotos).setVisibility(View.VISIBLE);
        TextView estado = findViewById(R.id.solicitudFotosEstado);
        estado.setVisibility(View.VISIBLE);
        estado.setText(R.string.solicitud_fotos_cargando);
        estado.setOnClickListener(null);
        estado.setClickable(false);
        servicio.getFotosDonacion("eq." + donacionId).enqueue(new Callback<List<FotoDonacionRemota>>() {
            @Override
            public void onResponse(Call<List<FotoDonacionRemota>> call, Response<List<FotoDonacionRemota>> response) {
                if (isFinishing() || isDestroyed()) return;
                if (!response.isSuccessful() || response.body() == null) {
                    reintentarFotos(estado);
                    return;
                }
                LinearLayout lista = findViewById(R.id.solicitudFotosLista);
                lista.removeAllViews();
                for (FotoDonacionRemota foto : response.body()) {
                    if (foto == null || !foto.tieneUrlSegura()) continue;
                    agregarFoto(lista, foto);
                }
                estado.setText(R.string.solicitud_sin_fotos);
                estado.setVisibility(lista.getChildCount() == 0 ? View.VISIBLE : View.GONE);
            }

            @Override
            public void onFailure(Call<List<FotoDonacionRemota>> call, Throwable error) {
                if (!isFinishing() && !isDestroyed()) reintentarFotos(estado);
            }
        });
    }

    private void reintentarFotos(TextView estado) {
        estado.setText(R.string.solicitud_error_fotos);
        estado.setOnClickListener(v -> cargarFotos());
    }

    private void agregarFoto(LinearLayout lista, FotoDonacionRemota foto) {
        String tipo = foto.getTipo() == null ? "" : foto.getTipo().toLowerCase(Locale.getDefault());
        ImageView imagen = new ImageView(this);
        imagen.setContentDescription(getString(R.string.solicitud_foto_abrir, tipo));
        imagen.setFocusable(true);
        imagen.setBackgroundResource(R.drawable.bg_surface_soft);
        imagen.setClipToOutline(true);
        LinearLayout.LayoutParams medidas = new LinearLayout.LayoutParams(dp(100), dp(94));
        medidas.setMargins(0, dp(8), dp(8), 0);
        lista.addView(imagen, medidas);
        FotosDonacionVista.cargarRemota(imagen, foto.getUrl()).override(320, 320).centerCrop()
                .placeholder(R.drawable.ic_historial_caja).error(R.drawable.ic_historial_caja).into(imagen);
        imagen.setOnClickListener(v -> {
            ImageView ampliada = new ImageView(this);
            ampliada.setMinimumHeight(dp(260));
            ampliada.setAdjustViewBounds(true);
            FotosDonacionVista.cargarRemota(ampliada, foto.getUrl()).override(1000).fitCenter()
                    .error(R.drawable.ic_historial_caja).into(ampliada);
            new AlertDialog.Builder(this).setTitle(imagen.getContentDescription()).setView(ampliada)
                    .setPositiveButton(R.string.solicitud_cerrar, null).show();
        });
    }

    private void ponerTexto(int id, String valor) {
        ((TextView) findViewById(id)).setText(valor);
    }

    private void mostrarAnalisis(boolean abierto) {
        analisisAbierto = abierto;
        findViewById(R.id.historialAnalisisTexto).setVisibility(abierto ? View.VISIBLE : View.GONE);
        Button boton = findViewById(R.id.historialVerAnalisis);
        boton.setText(abierto ? R.string.historial_ocultar_analisis : R.string.historial_ver_analisis);
    }

    private int dp(int valor) {
        return Math.round(valor * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onSaveInstanceState(Bundle estado) {
        super.onSaveInstanceState(estado);
        estado.putBoolean("analisisAbierto", analisisAbierto);
    }

    @Override
    protected void onDestroy() {
        if (dialogoGestion != null) dialogoGestion.dismiss();
        super.onDestroy();
    }
}
