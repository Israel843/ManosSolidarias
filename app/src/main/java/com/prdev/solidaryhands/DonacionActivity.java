package com.prdev.solidaryhands;

import androidx.activity.ComponentActivity;
import androidx.activity.OnBackPressedCallback;
import android.app.AlertDialog;
import android.content.Context;
import android.os.Bundle;
import android.content.Intent;
import android.net.Uri;
import android.util.Log;
import android.view.View;
import android.widget.*;
import android.graphics.Bitmap;

import com.bumptech.glide.Glide;
import com.prdev.solidaryhands.ai.ColorExtractor;
import com.prdev.solidaryhands.ai.DonationScorer;
import com.prdev.solidaryhands.ai.ScoreResult;
import com.prdev.solidaryhands.models.Donacion;
import com.prdev.solidaryhands.models.EstadoDonacion;
import com.prdev.solidaryhands.models.DonacionSupabase;
import com.prdev.solidaryhands.models.Fundacion;
import com.prdev.solidaryhands.network.SessionManager;
import com.prdev.solidaryhands.network.SupabaseClient;
import com.prdev.solidaryhands.util.FotosDonacion;
import com.prdev.solidaryhands.util.FotosDonacionServicio;
import com.prdev.solidaryhands.util.ImagenUtil;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

@SuppressWarnings({"unchecked", "deprecation"})
public class DonacionActivity extends ComponentActivity {
    private final OnBackPressedCallback volverAlFormulario = new OnBackPressedCallback(false) {
        @Override
        public void handleOnBackPressed() {
            if (!enviando) mostrarPaso(false);
        }
    };

    private EditText edtTipoObjeto;
    private EditText edtDescripcion;
    private EditText edtCantidad;

    private Spinner spnCategoria;
    private Spinner spnUnidad;
    private Spinner spnCondicion;
    private RadioGroup listaEntrega;
    private EditText direccionRetiro;
    private RadioGroup listaFundaciones;
    private boolean enDestino;
    private boolean cargandoFundaciones;
    private long fundacionId = -1L;
    private long necesidadId = -1L;

    // DATOS DEL OBJETO
    private String tipo, descripcion, cantidad;
    private String categoria, unidad, condicion;
    private String entrega, fundacion;

    // PASO 2
    private ImageView[] imagenes = new ImageView[4];
    private Uri[] fotos = new Uri[4];
    private List<Bitmap> fotosDecodificadas;

    private TextView resumen, detalles;
    private Button verDetalles, analizar, enviar, enviarDestino;
    private boolean fotosAnalizadas;
    private String tipoIA, descripcionIA, categoriaIA;
    private boolean enviando;

    // RED NEURONAL (TFLite) + PUNTUACION
    private DonationScorer scorer;
    private ScoreResult ultimoResultado;
    private int analisisId = 0;   // para ignorar resultados viejos si el usuario retrocede

    private static final int REQ_GALERIA = 100;   // 100..103
    private static final int REQ_CAMARA = 200;    // 200..203
    private static final String[] NOMBRES_FOTO = {
            "Fotografía frontal", "Fotografía trasera", "Detalle / Etiqueta", "Fotografía extra"
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_donacion);
        UiInsets.aplicar(this, R.id.donacionHeader, R.id.donacionFooter, true, true);

        getOnBackPressedDispatcher().addCallback(this, volverAlFormulario);
        findViewById(R.id.btnVolver).setOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());

        categoria = getIntent().getStringExtra("categoriaSugerida");
        fundacion = getIntent().getStringExtra("fundacionSugerida");
        fundacionId = getIntent().getLongExtra("fundacionIdSugerida", -1L);
        necesidadId = getIntent().getLongExtra("necesidadIdSugerida", -1L);
        mostrarContextoNecesidad(getIntent().getStringExtra("cantidadNecesidad"));

        scorer = new DonationScorer(this);

        if (savedInstanceState != null) {
            for (int i = 0; i < fotos.length; i++) fotos[i] = savedInstanceState.getParcelable("foto" + i);
            fotosAnalizadas = savedInstanceState.getBoolean("analizadas");
            tipoIA = savedInstanceState.getString("tipoIA");
            descripcionIA = savedInstanceState.getString("descripcionIA");
            categoriaIA = savedInstanceState.getString("categoriaIA");
            ultimoResultado = (ScoreResult) savedInstanceState.getSerializable("evaluacion");
            fundacionId = savedInstanceState.getLong("fundacionId", fundacionId);
            necesidadId = savedInstanceState.getLong("necesidadId", necesidadId);
            fundacion = savedInstanceState.getString("fundacion", fundacion);
        }
        configurarFormulario();
        if (savedInstanceState != null) {
            listaEntrega.check(savedInstanceState.getInt("opcionEntrega", View.NO_ID));
        }
        configurarFotos();
        resumen = findViewById(R.id.resumenIA);
        detalles = findViewById(R.id.detallesIA);
        verDetalles = findViewById(R.id.verDetallesIA);
        verDetalles.setOnClickListener(v -> {
            boolean abrir = detalles.getVisibility() != View.VISIBLE;
            detalles.setVisibility(abrir ? View.VISIBLE : View.GONE);
            verDetalles.setText(abrir ? "Ocultar detalles" : "Ver detalles");
        });
        if (savedInstanceState != null && fotosAnalizadas) {
            mostrarResumen(savedInstanceState.getString("resumen"), savedInstanceState.getString("detalles"));
        }
        if (savedInstanceState != null && savedInstanceState.getBoolean("destino") && ultimoResultado != null) mostrarPaso(true);
    }

    private void mostrarContextoNecesidad(String cantidadNecesidad) {
        View contexto = findViewById(R.id.contextoNecesidad);
        if (necesidadId <= 0 || fundacion == null || fundacion.trim().isEmpty()) {
            contexto.setVisibility(View.GONE);
            return;
        }
        contexto.setVisibility(View.VISIBLE);
        TextView detalle = findViewById(R.id.txtContextoNecesidad);
        String texto = fundacion;
        if (categoria != null && !categoria.trim().isEmpty()) texto += " · " + categoria;
        if (cantidadNecesidad != null && !cantidadNecesidad.trim().isEmpty()) {
            texto += " · Meta: " + cantidadNecesidad;
        }
        detalle.setText(texto);
    }

    private void mostrarPaso(boolean destino) {
        volverAlFormulario.setEnabled(destino || enviando);
        enDestino = destino;
        findViewById(R.id.seccionFotos).setVisibility(destino ? View.GONE : View.VISIBLE);
        findViewById(R.id.seccionObjeto).setVisibility(destino ? View.GONE : View.VISIBLE);
        findViewById(R.id.seccionDestino).setVisibility(destino ? View.VISIBLE : View.GONE);
        findViewById(R.id.confirmacionFooter).setVisibility(destino ? View.VISIBLE : View.GONE);
        TextView titulo = findViewById(R.id.donacionTitulo);
        titulo.setText(destino ? R.string.destino_titulo : R.string.donacion_titulo);
        findViewById(R.id.donacionPantalla).setBackgroundResource(
                destino ? R.color.home_ivory : R.drawable.bg_auth);
        findViewById(R.id.donacionFooter).setBackgroundResource(
                destino ? R.drawable.bg_donacion_footer : 0);
        ((ScrollView) findViewById(R.id.contenedorPasos)).scrollTo(0, 0);
        if (destino) {
            actualizarResumenDestino();
            actualizarEnvio();
            if (listaFundaciones.getChildCount() == 0) cargarFundaciones();
        }
    }

    @Override
    protected void onRestoreInstanceState(Bundle estado) {
        super.onRestoreInstanceState(estado);
        if (enDestino) actualizarResumenDestino();
    }

    private void actualizarResumenDestino() {
        TextView objeto = findViewById(R.id.destinoObjeto);
        objeto.setText(edtTipoObjeto.getText().toString().trim());
        TextView detalle = findViewById(R.id.destinoDetalle);
        detalle.setText(getString(R.string.destino_detalle,
                edtCantidad.getText().toString().trim(),
                spnUnidad.getSelectedItem(),
                spnCategoria.getSelectedItem()));
        ImageView foto = findViewById(R.id.destinoFoto);
        Glide.with(this).load(fotos[0]).centerCrop().into(foto);
    }

    private void actualizarEnvio() {
        boolean tieneFundacion = listaFundaciones.getCheckedRadioButtonId() != View.NO_ID;
        boolean tieneEntrega = listaEntrega.getCheckedRadioButtonId() != View.NO_ID;
        boolean retiro = listaEntrega.getCheckedRadioButtonId() == R.id.entregaRetiro;
        direccionRetiro.setVisibility(retiro ? View.VISIBLE : View.GONE);
        enviarDestino.setEnabled(enDestino && ultimoResultado != null
                && tieneFundacion && tieneEntrega && !enviando);
        TextView aviso = findViewById(R.id.destinoAviso);
        aviso.setText(!tieneFundacion ? R.string.destino_elige_fundacion
                : !tieneEntrega ? R.string.destino_elige_entrega
                : retiro ? R.string.destino_revisar : R.string.destino_encuentro_aviso);
    }

    @Override
    protected void onSaveInstanceState(Bundle estado) {
        super.onSaveInstanceState(estado);
        for (int i = 0; i < fotos.length; i++) estado.putParcelable("foto" + i, fotos[i]);
        estado.putString("tipoIA", tipoIA);
        estado.putString("descripcionIA", descripcionIA);
        estado.putString("categoriaIA", categoriaIA);
        estado.putBoolean("analizadas", fotosAnalizadas);
        estado.putString("resumen", resumen.getText().toString());
        estado.putString("detalles", detalles.getText().toString());
        estado.putString("fundacion", fundacion);
        estado.putLong("fundacionId", fundacionId);
        estado.putLong("necesidadId", necesidadId);
        estado.putBoolean("destino", enDestino);
        estado.putInt("opcionEntrega", listaEntrega.getCheckedRadioButtonId());
        estado.putSerializable("evaluacion", ultimoResultado);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        analisisId++;
        if (scorer != null) {
            scorer.close();
        }
    }

    private void configurarFormulario() {
        View vista = findViewById(R.id.contenedorPasos);
        edtTipoObjeto = vista.findViewById(R.id.edtTipoObjeto);
        edtDescripcion = vista.findViewById(R.id.edtDescripcion);
        edtCantidad = vista.findViewById(R.id.edtCantidad);

        spnCategoria = vista.findViewById(R.id.spnCategoria);
        spnUnidad = vista.findViewById(R.id.spnUnidad);
        spnCondicion = vista.findViewById(R.id.spnCondicion);
        listaEntrega = vista.findViewById(R.id.entregaOpciones);
        direccionRetiro = vista.findViewById(R.id.direccionRetiroDonacion);
        listaFundaciones = vista.findViewById(R.id.fundaciones);
        enviarDestino = findViewById(R.id.enviarDonacion);

        configurarSpinner(spnCategoria, new String[]{
                "Seleccionar categoría",
                "Ropa y calzado",
                "Alimentos",
                "Muebles",
                "Electrodomésticos",
                "Tecnología",
                "Material escolar",
                "Juguetes",
                "Higiene y limpieza",
                "Otros"
        });

        configurarSpinner(spnUnidad, new String[]{
                "Unidad",
                "Kilogramos",
                "Litros",
                "Paquetes",
                "Cajas",
                "Docenas"
        });

        configurarSpinner(spnCondicion, new String[]{
                "Seleccionar condición",
                "Nuevo",
                "Muy bien",
                "Bueno",
                "Usado"
        });

        findViewById(R.id.reintentarFundaciones).setOnClickListener(v -> cargarFundaciones());
        findViewById(R.id.destinoEditar).setOnClickListener(v -> mostrarPaso(false));
        listaFundaciones.setOnCheckedChangeListener((grupo, id) -> {
            RadioButton opcion = grupo.findViewById(id);
            if (opcion == null) {
                actualizarEnvio();
                return;
            }
            Fundacion elegida = (Fundacion) opcion.getTag();
            if (fundacionId != elegida.getId()) {
                necesidadId = -1L;
                if (fundacionId > 0) listaEntrega.clearCheck();
            }
            fundacionId = elegida.getId();
            fundacion = elegida.getNombre();
            actualizarEnvio();
        });
        listaEntrega.setOnCheckedChangeListener((grupo, id) -> actualizarEnvio());
        enviarDestino.setOnClickListener(v -> {
            if (enviando || !enDestino || ultimoResultado == null
                    || listaFundaciones.getCheckedRadioButtonId() == View.NO_ID) return;
            RadioButton opcion = listaEntrega.findViewById(listaEntrega.getCheckedRadioButtonId());
            if (opcion == null) return;
            if (opcion.getId() == R.id.entregaRetiro && direccionRetiro.getText().toString().trim().isEmpty()) {
                direccionRetiro.setError(getString(R.string.destino_direccion_faltante));
                direccionRetiro.requestFocus();
                return;
            }
            guardarDatos();
            entrega = opcion.getText().toString();
            registrarDonacion();
        });

        // RESTAURAR DATOS
        if (tipo != null) edtTipoObjeto.setText(tipo);
        if (descripcion != null) edtDescripcion.setText(descripcion);
        if (cantidad != null) edtCantidad.setText(cantidad);

        seleccionarSpinner(spnCategoria, categoria);
        seleccionarSpinner(spnUnidad, unidad);
        seleccionarSpinner(spnCondicion, condicion);


        enviar = vista.findViewById(R.id.btnSiguiente1);
        enviar.setOnClickListener(v -> {
            if (!fotosAnalizadas) {
                avisarFotos("Analiza las tres fotografías antes de continuar.");
                return;
            }
            if (!validarPaso1()) return;
            guardarDatos();
            analizarImagenes(true);
        });
    }

    private void cargarFundaciones() {
        if (cargandoFundaciones) return;
        cargandoFundaciones = true;
        TextView estado = findViewById(R.id.estadoFundaciones);
        View reintentar = findViewById(R.id.reintentarFundaciones);
        estado.setText(R.string.destino_cargando);
        estado.setVisibility(View.VISIBLE);
        reintentar.setVisibility(View.GONE);
        SupabaseClient.getInstance(this).getDbService().getFundaciones().enqueue(new Callback<List<Fundacion>>() {
            @Override
            public void onResponse(Call<List<Fundacion>> call, Response<List<Fundacion>> respuesta) {
                cargandoFundaciones = false;
                if (isFinishing() || isDestroyed()) return;
                if (!respuesta.isSuccessful() || respuesta.body() == null) {
                    onFailure(call, new IllegalStateException());
                    return;
                }
                listaFundaciones.clearCheck();
                listaFundaciones.removeAllViews();
                for (Fundacion item : respuesta.body()) {
                    if (item.getId() == null || !item.tieneFundador() || item.getNombre().trim().isEmpty()) continue;
                    RadioButton opcion = (RadioButton) getLayoutInflater()
                            .inflate(R.layout.item_donacion_fundacion, listaFundaciones, false);
                    opcion.setId(View.generateViewId());
                    opcion.setTag(item);
                    opcion.setText(item.getNombre());
                    listaFundaciones.addView(opcion);
                    if (item.getId() == fundacionId) listaFundaciones.check(opcion.getId());
                }
                boolean vacia = listaFundaciones.getChildCount() == 0;
                estado.setText(R.string.destino_sin_fundaciones);
                estado.setVisibility(vacia ? View.VISIBLE : View.GONE);
                reintentar.setVisibility(vacia ? View.VISIBLE : View.GONE);
            }

            @Override
            public void onFailure(Call<List<Fundacion>> call, Throwable error) {
                cargandoFundaciones = false;
                if (isFinishing() || isDestroyed()) return;
                estado.setText(R.string.destino_error_fundaciones);
                estado.setVisibility(View.VISIBLE);
                reintentar.setVisibility(View.VISIBLE);
            }
        });
    }

    private void configurarSpinner(
            Spinner spinner, String[] opciones) {

        ArrayAdapter<String> adapter =
                new ArrayAdapter<>(
                        this,
                        android.R.layout.simple_spinner_item,
                        opciones
                );

        adapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item);

        spinner.setAdapter(adapter);
    }

    private void seleccionarSpinner(
            Spinner spinner, String valor) {

        if (valor == null) return;

        ArrayAdapter adapter =
                (ArrayAdapter) spinner.getAdapter();

        int posicion = adapter.getPosition(valor);

        if (posicion >= 0) {
            spinner.setSelection(posicion);
        }
    }

    private boolean validarPaso1() {

        for (EditText campo : new EditText[]{edtTipoObjeto, edtDescripcion, edtCantidad}) {
            if (campo.getText().toString().trim().isEmpty()) {
                campo.setError("Completa este campo.");
                campo.requestFocus();
                return false;
            }
        }

        try {

            double valor = Double.parseDouble(
                    edtCantidad.getText().toString().trim());

            if (valor <= 0) {

                edtCantidad.setError("La cantidad debe ser mayor a cero.");
                edtCantidad.requestFocus();

                return false;
            }

        } catch (NumberFormatException e) {

            edtCantidad.setError("Introduce una cantidad válida.");
            edtCantidad.requestFocus();

            return false;
        }

        for (Spinner campo : new Spinner[]{spnCategoria, spnCondicion}) {
            if (campo.getSelectedItemPosition() <= 0) {
                String mensaje = String.valueOf(campo.getItemAtPosition(0));
                if (campo.getSelectedView() instanceof TextView) {
                    ((TextView) campo.getSelectedView()).setError(mensaje);
                }
                campo.requestRectangleOnScreen(new android.graphics.Rect(0, 0, campo.getWidth(), campo.getHeight()));
                Toast.makeText(this, mensaje, Toast.LENGTH_SHORT).show();
                return false;
            }
        }
        return true;
    }

    private void guardarDatos() {

        tipo = edtTipoObjeto.getText().toString().trim();
        descripcion = edtDescripcion.getText().toString().trim();
        cantidad = edtCantidad.getText().toString().trim();

        categoria = spnCategoria.getSelectedItem().toString();
        unidad = spnUnidad.getSelectedItem().toString();
        condicion = spnCondicion.getSelectedItem().toString();
    }

    // PASO 2: FOTOGRAFIA
    private void configurarFotos() {
        View vista = findViewById(R.id.contenedorPasos);
        int[] idsImagenes = {
                R.id.imgFrente,
                R.id.imgTrasera,
                R.id.imgDetalle,
                R.id.imgExtra
        };

        int[] idsBotones = {
                R.id.btnFrente,
                R.id.btnTrasera,
                R.id.btnDetalle,
                R.id.btnExtra
        };

        for (int i = 0; i < 4; i++) {

            final int indice = i;

            imagenes[i] = vista.findViewById(idsImagenes[i]);

            if (fotos[i] != null) {
                mostrarMiniatura(imagenes[i], fotos[i]);
            }

            vista.findViewById(idsBotones[i])
                    .setOnClickListener(v -> seleccionarFoto(indice));
        }

        analizar = vista.findViewById(R.id.btnSiguiente2);
        analizar.setOnClickListener(v -> {

                    if (fotos[0] == null
                            || fotos[1] == null
                            || fotos[2] == null) {

                        Toast.makeText(this,
                                "Selecciona las tres fotografías obligatorias.",
                                Toast.LENGTH_SHORT).show();

                        return;
                    }

                    analizarImagenes(false);
                });
    }

    // Pregunta si quiere usar la CAMARA (dentro de la app) o la GALERIA
    private void seleccionarFoto(int indice) {

        if (enviando) return;
        String[] opciones = {"Tomar foto con la cámara", "Elegir de la galería"};

        new AlertDialog.Builder(this)
                .setTitle(NOMBRES_FOTO[indice])
                .setItems(opciones, (dialogo, cual) -> {
                    if (cual == 0) {
                        abrirCamara(indice);
                    } else {
                        abrirGaleria(indice);
                    }
                })
                .show();
    }

    private void abrirCamara(int indice) {

        Intent intent = new Intent(this, ScannerActivity.class);
        intent.putExtra(ScannerActivity.EXTRA_TITULO, NOMBRES_FOTO[indice]);

        startActivityForResult(intent, REQ_CAMARA + indice);
    }

    private void abrirGaleria(int indice) {

        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);

        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("image/*");

        startActivityForResult(intent, REQ_GALERIA + indice);
    }

    @Override
    protected void onActivityResult(
            int requestCode, int resultCode, Intent data) {

        super.onActivityResult(requestCode, resultCode, data);

        if (resultCode != RESULT_OK || data == null) return;

        // FOTO TOMADA CON LA CAMARA DE LA APP
        if (requestCode >= REQ_CAMARA && requestCode <= REQ_CAMARA + 3) {

            int indice = requestCode - REQ_CAMARA;
            String ruta = data.getStringExtra(ScannerActivity.EXTRA_RUTA_FOTO);

            if (ruta != null) {
                fotos[indice] = Uri.fromFile(new File(ruta));

                invalidarAnalisis();
                if (imagenes[indice] != null) {
                    mostrarMiniatura(imagenes[indice], fotos[indice]);
                }
            }
            return;
        }

        // FOTO ELEGIDA DE LA GALERIA
        if (requestCode >= REQ_GALERIA && requestCode <= REQ_GALERIA + 3) {

            int indice = requestCode - REQ_GALERIA;

            Uri uri = data.getData();

            if (uri != null) {

                try {

                    getContentResolver().takePersistableUriPermission(
                            uri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION
                    );

                } catch (SecurityException ignored) {
                    // El permiso persistente puede no estar disponible.
                }

                fotos[indice] = uri;

                invalidarAnalisis();
                if (imagenes[indice] != null) {
                    mostrarMiniatura(imagenes[indice], uri);
                }
            }
        }
    }

    // Muestra la foto en el recuadro (quita el padding/tinte del icono de camara)
    private void mostrarMiniatura(ImageView imageView, Uri uri) {
        int padding = uri == null ? Math.round(22 * getResources().getDisplayMetrics().density) : 0;
        imageView.setPadding(padding, padding, padding, padding);
        imageView.setImageTintList(null);
        Glide.with(this).load(uri)
                .fallback(android.R.drawable.ic_menu_camera)
                .error(android.R.drawable.ic_menu_camera)
                .centerCrop().into(imageView);
    }

    private void avisarFotos(String mensaje) {
        resumen.setText(mensaje);
        resumen.requestRectangleOnScreen(new android.graphics.Rect(0, 0, resumen.getWidth(), resumen.getHeight()));
        Toast.makeText(this, mensaje, Toast.LENGTH_SHORT).show();
    }

    private void limpiarSugerenciasIA() {
        if (edtTipoObjeto.getText().toString().equals(tipoIA)) edtTipoObjeto.setText("");
        if (edtDescripcion.getText().toString().equals(descripcionIA)) edtDescripcion.setText("");
        if (spnCategoria.getSelectedItem().equals(categoriaIA)) spnCategoria.setSelection(0);
        tipoIA = descripcionIA = categoriaIA = null;
    }

    private void invalidarAnalisis() {
        limpiarSugerenciasIA();
        analisisId++;
        fotosAnalizadas = false;
        fotosDecodificadas = null;
        ultimoResultado = null;
        analizar.setEnabled(true);
        enviar.setEnabled(true);
        mostrarResumen("Cuando tengas las tres fotos, pulsa Analizar imágenes.", "");
    }

    private void mostrarResumen(String texto, String detalle) {
        resumen.setText(texto);
        detalles.setText(detalle);
        detalles.setVisibility(View.GONE);
        verDetalles.setText("Ver detalles");
        verDetalles.setVisibility(detalle == null || detalle.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void analizarImagenes(boolean paraEnviar) {
        final int idActual = ++analisisId;

        analizar.setEnabled(false);
        enviar.setEnabled(false);
        mostrarResumen(paraEnviar ? "Evaluando la donación…" : "Analizando fotos…", "");
        final Uri[] copiaFotos = fotos.clone();
        final String categoriaDeclarada = paraEnviar ? categoria : null;
        final String condicionDeclarada = paraEnviar ? condicion : null;

        if (fotosDecodificadas != null) {
            evaluarFotos(idActual, paraEnviar, categoriaDeclarada, condicionDeclarada);
            return;
        }

        new Thread(() -> {
            List<Bitmap> bitmaps = new ArrayList<>(copiaFotos.length);
            for (int i = 0; i < copiaFotos.length; i++) {
                Uri uri = copiaFotos[i];
                if (uri == null && i == copiaFotos.length - 1) continue;
                try {
                    if (uri == null) throw new java.io.IOException("Falta una foto obligatoria");
                    bitmaps.add(ImagenUtil.cargarBitmap(this, uri, 960));
                } catch (Exception error) {
                    Log.w("DonacionFotos", "No se pudo abrir la foto " + NOMBRES_FOTO[i], error);
                    int indice = i;
                    runOnUiThread(() -> {
                        if (!analisisVigente(idActual)) return;
                        fotos[indice] = null;
                        ultimoResultado = null;
                        ImageView imagen = imagenes[indice];
                        mostrarMiniatura(imagen, null);
                        String mensaje = indice == fotos.length - 1
                                ? "Quitamos la foto extra porque no se pudo abrir. Puedes volver a analizar con las tres obligatorias."
                                : "No se pudo abrir «" + NOMBRES_FOTO[indice]
                                        + "». Vuelve a elegir solo esa foto y analiza de nuevo.";
                        mostrarErrorAnalisis(mensaje);
                        imagen.requestRectangleOnScreen(new android.graphics.Rect(0, 0, imagen.getWidth(), imagen.getHeight()));
                    });
                    return;
                }
            }
            runOnUiThread(() -> {
                if (!analisisVigente(idActual)) return;
                fotosDecodificadas = bitmaps;
                evaluarFotos(idActual, paraEnviar, categoriaDeclarada, condicionDeclarada);
            });
        }, "lectura-fotos-donacion").start();
    }

    private boolean analisisVigente(int idActual) {
        return idActual == analisisId && !isFinishing() && !isDestroyed();
    }

    private void evaluarFotos(int idActual, boolean paraEnviar, String categoriaDeclarada,
                              String condicionDeclarada) {
        scorer.evaluate(fotosDecodificadas, categoriaDeclarada, condicionDeclarada, resultado -> {
            if (!analisisVigente(idActual)) return;
            analizar.setEnabled(true);
            enviar.setEnabled(true);
            if ("Error".equals(resultado.motor)) {
                mostrarErrorAnalisis("Vuelve a analizar las fotos.");
            } else if (!paraEnviar) {
                aplicarSugerencias(resultado);
            } else if (!categoriaDeclarada.equals(spnCategoria.getSelectedItem())
                    || !condicionDeclarada.equals(spnCondicion.getSelectedItem())) {
                mostrarResumen("Cambiaste los datos durante la evaluación. Revisa y vuelve a enviar.", "");
            } else if (resultado.nivel == 0) {
                mostrarResumen("Revisa las fotos o la categoría antes de enviar.", resultado.detalleObjeto);
                avisarFotos(resumen.getText().toString());
            } else if (validarPaso1()) {
                guardarDatos();
                ultimoResultado = resultado;
                String estado = resultado.nivel == 2 ? "Aprobada para envío" : "Con observaciones";
                String balance = "Calidad de fotos · " + formatoPuntaje(resultado.calidadFotos)
                        + "/10\nEvaluación del objeto · " + formatoPuntaje(resultado.puntuacionObjeto)
                        + "/10\nPuntuación final · " + formatoPuntaje(resultado.puntuacionFinal)
                        + "/10\n" + resultado.detalleObjeto;
                mostrarResumen(estado, balance);
                mostrarPaso(true);
            }
        });
    }

    private void mostrarErrorAnalisis(String mensaje) {

        analizar.setEnabled(true);
        enviar.setEnabled(true);
        fotosAnalizadas = false;
        avisarFotos(mensaje);
    }

    private String formatoPuntaje(float valor) {
        return String.format(Locale.getDefault(), "%.1f", valor);
    }

    private void aplicarSugerencias(ScoreResult r) {
        fotosAnalizadas = true;
        String sugerencia = ColorExtractor.formatObjectWithColor(r.objetoDetectado, r.colorDetectado);
        String calidad = "Calidad de fotos · " + formatoPuntaje(r.calidadFotos) + "/10\n" + r.detalleCalidad;
        String color = r.colorDetectado.isEmpty() ? "" : "\nColor predominante · " + r.colorDetectado;
        String rawInfo = r.etiquetasRaw.isEmpty() ? "" : "\nEtiquetas de los modelos · " + r.etiquetasRaw;
        if (r.reconocimientoAmbiguo) {
            limpiarSugerenciasIA();
            mostrarResumen("Confirma el objeto · Fotos " + formatoPuntaje(r.calidadFotos) + "/10",
                    calidad + "\n" + r.detalleObjeto + rawInfo);
            return;
        }
        if (r.puedeSugerir()) {
            if (edtTipoObjeto.length() == 0) edtTipoObjeto.setText(tipoIA = r.objetoDetectado);
            if (edtDescripcion.length() == 0 && !sugerencia.isEmpty()) edtDescripcion.setText(descripcionIA = sugerencia);
            if (spnCategoria.getSelectedItemPosition() == 0 && r.categoriaDetectada != null) {
                categoriaIA = "Otros";
                for (int i = 1; i < spnCategoria.getCount(); i++) {
                    String opcion = spnCategoria.getItemAtPosition(i).toString();
                    if (opcion.equalsIgnoreCase(r.categoriaDetectada)) {
                        categoriaIA = opcion;
                        break;
                    }
                }
                seleccionarSpinner(spnCategoria, categoriaIA);
            }
            String fuente = r.identificadoPorEtiqueta ? "Texto de la etiqueta (ML Kit)"
                    : r.motor + " · " + Math.round(100 * r.confianzaObjeto) + " %";
            mostrarResumen("Posible " + r.objetoDetectado + " · Fotos " + formatoPuntaje(r.calidadFotos)
                    + "/10", calidad + "\nReconocimiento · " + fuente + color + rawInfo);
        } else {
            if (edtDescripcion.length() == 0 && !r.colorDetectado.isEmpty()) {
                edtDescripcion.setText(descripcionIA = "Color predominante: " + r.colorDetectado.toLowerCase(Locale.ROOT) + ".");
            }
            mostrarResumen("Objeto por confirmar · Fotos " + formatoPuntaje(r.calidadFotos) + "/10",
                    calidad + "\nReconocimiento · Sin identificación fiable" + color + rawInfo
                            + "\nPrueba una foto más cercana o en fondo blanco liso.");
        }
    }

    private void registrarDonacion() {

        // Crear fecha de registro
        String fecha = new SimpleDateFormat(
                "dd/MM/yyyy HH:mm",
                Locale.getDefault()
        ).format(new Date());

        // La puntuación de la IA se guarda junto a la descripción
        String descripcionFinal = descripcion;
        if (ultimoResultado != null) {
            descripcionFinal += "\n[Puntuación IA: "
                    + formatoPuntaje(ultimoResultado.puntuacionFinal) + "/10";
            if (ultimoResultado.puedeSugerir()) {
                descripcionFinal += " · Detectado: " + ultimoResultado.objetoDetectado;
            }
            if (!ultimoResultado.colorDetectado.isEmpty()) {
                descripcionFinal += " · Color: " + ultimoResultado.colorDetectado;
            }
            descripcionFinal += "]";
        }

        String userId = SessionManager
                .getInstance(DonacionActivity.this).getUserId();

        Donacion nuevaDonacionLocal = new Donacion(
                userId,
                tipo,
                categoria,
                descripcionFinal,
                cantidad,
                unidad,
                condicion,
                entrega,
                fundacion,
                fecha,
                EstadoDonacion.GUARDADA_LOCAL
        );

        Uri fotoFrontal = fotos[0];
        enviar.setEnabled(false);
        analizar.setEnabled(false);
        enviando = true;
        volverAlFormulario.setEnabled(true);
        enviarDestino.setText(R.string.destino_enviando);
        actualizarEnvio();

        if (userId == null || userId.isEmpty() || "demo_user".equals(userId)
                || fundacionId < 0) {
            DonacionesRepositorio.agregar(this, nuevaDonacionLocal);
            guardarPortadaYMostrarHistorial(nuevaDonacionLocal, fotoFrontal);
            return;
        }

        double cantidadNumero = Double.parseDouble(cantidad);
        Double puntaje = ultimoResultado != null
                ? (double) ultimoResultado.puntuacionFinal : null;
        DonacionSupabase nuevaDonacion = new DonacionSupabase(
                userId, fundacionId, necesidadId > 0 ? necesidadId : null,
                tipo, categoria, descripcionFinal, cantidadNumero, unidad,
                condicion, entrega, puntaje, EstadoDonacion.ENVIADA);
        if (listaEntrega.getCheckedRadioButtonId() == R.id.entregaRetiro) {
            nuevaDonacion.setDireccionRetiro(direccionRetiro.getText().toString().trim());
        }

        SupabaseClient.getInstance(this).getDbService()
                .insertDonacion("return=representation", nuevaDonacion)
                .enqueue(new Callback<List<DonacionSupabase>>() {
                    @Override
                    public void onResponse(Call<List<DonacionSupabase>> call,
                                           Response<List<DonacionSupabase>> response) {
                        List<DonacionSupabase> resultado = response.body();
                        if (!response.isSuccessful() || resultado == null || resultado.size() != 1
                                || resultado.get(0).getId() == null) {
                            guardarEnvioNoConfirmado(nuevaDonacionLocal, fotoFrontal);
                            return;
                        }
                        Donacion confirmada = resultado.get(0).toDonacion();
                        confirmada.setFundacion(nuevaDonacionLocal.getFundacion());
                        enviarDestino.setText("Subiendo fotografías...");
                        FotosDonacionServicio.subir(DonacionActivity.this, confirmada,
                                fotos, (pendientes, noGuardadas) -> {
                                    if (isFinishing() || isDestroyed()) return;
                                    String mensaje = "Donación enviada correctamente a " + confirmada.getFundacion() + ".";
                                    if (pendientes > 0) mensaje += " Las fotos pendientes se sincronizarán automáticamente.";
                                    if (noGuardadas > 0) mensaje += " No se pudieron preparar todas las fotografías.";
                                    Toast.makeText(DonacionActivity.this, mensaje, Toast.LENGTH_LONG).show();
                                    mostrarHistorial(confirmada);
                                });
                    }

                    @Override
                    public void onFailure(Call<List<DonacionSupabase>> call, Throwable throwable) {
                        guardarEnvioNoConfirmado(nuevaDonacionLocal, fotoFrontal);
                    }
                });
    }

    private void guardarEnvioNoConfirmado(Donacion donacion, Uri fotoFrontal) {
        DonacionesRepositorio.agregar(this, donacion);
        Toast.makeText(this, R.string.seguimiento_envio_no_confirmado, Toast.LENGTH_LONG).show();
        guardarPortadaYMostrarHistorial(donacion, fotoFrontal);
    }

    private void guardarPortadaYMostrarHistorial(Donacion donacion, Uri fotoFrontal) {
        Context aplicacion = getApplicationContext();
        new Thread(() -> {
            FotosDonacion.guardar(aplicacion, donacion, fotoFrontal);
            runOnUiThread(() -> mostrarHistorial(donacion));
        }, "portada-donacion").start();
    }

    private void mostrarHistorial(Donacion donacion) {
        if (isFinishing() || isDestroyed()) return;
        startActivity(new Intent(this, HistorialActivity.class)
                .putExtra(HistorialActivity.EXTRA_DONACION_RECIENTE, donacion));
        finish();
    }
}
