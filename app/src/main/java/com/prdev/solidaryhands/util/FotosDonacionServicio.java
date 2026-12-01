package com.prdev.solidaryhands.util;

import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;
import android.util.Log;

import com.prdev.solidaryhands.models.Donacion;
import com.prdev.solidaryhands.network.SessionManager;
import com.prdev.solidaryhands.network.SupabaseClient;
import com.prdev.solidaryhands.network.SupabaseConfig;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import okhttp3.HttpUrl;
import okhttp3.MediaType;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

/** Conserva los JPEG pendientes y los sincroniza con la solicitud ya registrada. */
public final class FotosDonacionServicio {
    private static final int JOB_ID = 18403;
    private static final String BUCKET = "fotos-solicitudes";
    private static final String PREFIJO_PRIVADO = SupabaseConfig.SUPABASE_URL
            + "storage/v1/object/authenticated/" + BUCKET + "/";
    private static final String[] TIPOS = {"FRONTAL", "TRASERA", "DETALLE", "EXTRA"};
    private static final MediaType JPEG = MediaType.parse("image/jpeg");
    private static final MediaType JSON = MediaType.parse("application/json");
    private static final ExecutorService COLA = Executors.newSingleThreadExecutor();
    private static final Handler PRINCIPAL = new Handler(Looper.getMainLooper());

    private FotosDonacionServicio() {}

    public interface AlTerminar {
        void ejecutar(int pendientes, int noGuardadas);
    }

    public static void subir(Context context, Donacion donacion, Uri[] fotos, AlTerminar alTerminar) {
        Context app = context.getApplicationContext();
        Uri[] originales = fotos.clone();
        COLA.execute(() -> {
            String donante = donacion.getUserId();
            long id = donacion.getId();
            File carpeta = carpeta(app, donante, id);
            int noGuardadas = 0;
            for (int i = 0; i < originales.length && i < TIPOS.length; i++) {
                if (originales[i] != null
                        && !FotosDonacion.guardarJpeg(app, originales[i], archivo(carpeta, TIPOS[i]), 1600)) {
                    noGuardadas++;
                }
            }
            programar(app);
            if (originales.length > 0) FotosDonacion.guardar(app, donacion, originales[0]);
            if (hayConexion(app)) sincronizarDonacion(app, donante, id, carpeta);
            int pendientes = contarArchivos(carpeta);
            int fallidas = noGuardadas;
            PRINCIPAL.post(() -> alTerminar.ejecutar(pendientes, fallidas));
        });
    }

    /** Las portadas de versiones anteriores se incorporan desde el historial original. */
    public static void recuperarPortadas(Context context, List<Donacion> sinFrontal) {
        if (sinFrontal.isEmpty()) return;
        Context app = context.getApplicationContext();
        String donante = usuarioActivo(app);
        if (donante == null) return;
        COLA.execute(() -> {
            if (!donante.equals(usuarioActivo(app))) return;
            List<Long> recuperadas = new ArrayList<>();
            for (Donacion donacion : sinFrontal) {
                if (donacion.getId() == null || donacion.getId() <= 0) continue;
                File portada = FotosDonacion.obtener(app, donacion, donante);
                File pendiente = archivo(carpeta(app, donante, donacion.getId()), TIPOS[0]);
                if (portada != null && !pendiente.isFile()
                        && FotosDonacion.guardarJpeg(app, Uri.fromFile(portada), pendiente, 1000)) {
                    recuperadas.add(donacion.getId());
                }
            }
            programar(app);
            if (hayConexion(app)) {
                for (long id : recuperadas) sincronizarDonacion(app, donante, id, carpeta(app, donante, id));
            }
        });
    }

    public static synchronized void programar(Context context) {
        String donante = usuarioActivo(context);
        File[] pendientes = donante == null ? null : carpetaCuenta(context, donante).listFiles(File::isDirectory);
        if (pendientes == null || pendientes.length == 0) return;
        JobScheduler scheduler = context.getSystemService(JobScheduler.class);
        if (scheduler.getPendingJob(JOB_ID) != null) return;
        JobInfo job = new JobInfo.Builder(JOB_ID, new ComponentName(context, FotosDonacionJob.class))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPersisted(true)
                .setBackoffCriteria(30_000L, JobInfo.BACKOFF_POLICY_EXPONENTIAL)
                .build();
        if (scheduler.schedule(job) != JobScheduler.RESULT_SUCCESS) {
            Log.w("FotosDonacionServicio", "Android no pudo programar la sincronización de fotos.");
        }
    }

    static Future<?> sincronizarPendientes(Context context, java.util.function.Consumer<Boolean> alTerminar) {
        Context app = context.getApplicationContext();
        return COLA.submit(() -> {
            String donante = usuarioActivo(app);
            File[] carpetas = donante == null ? null : carpetaCuenta(app, donante).listFiles(File::isDirectory);
            boolean reintentar = false;
            if (carpetas != null) {
                for (File carpeta : carpetas) {
                    if (Thread.currentThread().isInterrupted()) return;
                    if (!donante.equals(usuarioActivo(app))) break;
                    try {
                        sincronizarDonacion(app, donante, Long.parseLong(carpeta.getName()), carpeta);
                        reintentar |= contarArchivos(carpeta) > 0;
                    } catch (NumberFormatException error) {
                        Log.w("FotosDonacionServicio", "Se omitió una carpeta de fotos sin identificador válido.");
                    }
                }
            }
            boolean repetir = reintentar && donante.equals(usuarioActivo(app));
            PRINCIPAL.post(() -> alTerminar.accept(repetir));
        });
    }

    private static void sincronizarDonacion(Context context, String donante, long id, File carpeta) {
        if (!carpeta.isDirectory()) return;
        for (String tipo : TIPOS) {
            if (Thread.currentThread().isInterrupted() || !donante.equals(usuarioActivo(context))) return;
            File foto = archivo(carpeta, tipo);
            if (foto.isFile() && subirUna(context, donante, id, foto, tipo) && !foto.delete()) {
                Log.w("FotosDonacionServicio", "No se pudo retirar de la cola una foto ya sincronizada.");
            }
        }
        if (contarArchivos(carpeta) == 0 && !carpeta.delete()) {
            Log.d("FotosDonacionServicio", "La carpeta temporal de fotos se conserva.");
        }
    }

    private static boolean subirUna(Context context, String donante, long id, File foto, String tipo) {
        SupabaseClient cliente = SupabaseClient.getInstance(context);
        String ruta = Uri.encode(donante) + "/" + id + "/" + nombre(tipo);
        String url = PREFIJO_PRIVADO + ruta;
        try {
            Request subida = solicitud(SupabaseConfig.SUPABASE_URL + "storage/v1/object/" + BUCKET + "/" + ruta, donante)
                    .post(RequestBody.create(foto, JPEG))
                    .build();
            try (Response respuesta = cliente.nuevaSolicitud(subida).execute()) {
                if (!respuesta.isSuccessful() && !archivoDisponible(cliente, donante, url)) {
                    Log.w("FotosDonacionServicio", "Storage rechazó " + tipo + ": " + respuesta.code());
                    return false;
                }
            }
            if (fotoRegistrada(cliente, donante, id, url)) return true;

            JSONObject fila = new JSONObject();
            fila.put("donacion_id", id);
            fila.put("url_foto", url);
            fila.put("tipo_foto", tipo);
            Request registro = solicitud(SupabaseConfig.SUPABASE_URL + "rest/v1/fotos_donacion", donante)
                    .header("Prefer", "return=minimal")
                    .post(RequestBody.create(fila.toString(), JSON))
                    .build();
            try (Response respuesta = cliente.nuevaSolicitud(registro).execute()) {
                if (!respuesta.isSuccessful()) Log.w("FotosDonacionServicio", "No se registró " + tipo + ": " + respuesta.code());
                return respuesta.isSuccessful();
            }
        } catch (Exception error) {
            Log.w("FotosDonacionServicio", "La foto " + tipo + " seguirá pendiente.", error);
            return false;
        }
    }

    private static boolean archivoDisponible(SupabaseClient cliente, String donante, String url) throws IOException {
        try (Response respuesta = cliente.nuevaSolicitud(solicitud(url, donante).get().build()).execute()) {
            return respuesta.isSuccessful();
        }
    }

    private static boolean fotoRegistrada(SupabaseClient cliente, String donante, long id, String url) throws Exception {
        HttpUrl endpoint = HttpUrl.get(SupabaseConfig.SUPABASE_URL + "rest/v1/fotos_donacion").newBuilder()
                .addQueryParameter("select", "id")
                .addQueryParameter("donacion_id", "eq." + id)
                .addQueryParameter("url_foto", "eq." + url)
                .addQueryParameter("limit", "1")
                .build();
        try (Response respuesta = cliente.nuevaSolicitud(solicitud(endpoint.toString(), donante).get().build()).execute()) {
            if (!respuesta.isSuccessful() || respuesta.body() == null) {
                throw new IOException("No se pudo consultar el registro de la foto");
            }
            return new JSONArray(respuesta.body().string()).length() > 0;
        }
    }

    private static Request.Builder solicitud(String url, String donante) {
        return new Request.Builder().url(url)
                .tag(SupabaseClient.CuentaSolicitud.class, new SupabaseClient.CuentaSolicitud(donante));
    }

    private static String usuarioActivo(Context context) {
        String id = SessionManager.getInstance(context).getUserId();
        return id == null || id.isEmpty() || "demo_user".equals(id) ? null : id;
    }

    private static boolean hayConexion(Context context) {
        return context.getSystemService(ConnectivityManager.class).getActiveNetwork() != null;
    }

    private static File carpetaCuenta(Context context, String donante) {
        String cuenta = Base64.encodeToString(donante.getBytes(StandardCharsets.UTF_8),
                Base64.URL_SAFE | Base64.NO_WRAP | Base64.NO_PADDING);
        return new File(new File(context.getNoBackupFilesDir(), "fotos_donacion_pendientes"), cuenta);
    }

    private static File carpeta(Context context, String donante, long id) {
        return new File(carpetaCuenta(context, donante), String.valueOf(id));
    }

    private static File archivo(File carpeta, String tipo) {
        return new File(carpeta, nombre(tipo));
    }

    private static String nombre(String tipo) {
        return tipo.toLowerCase(Locale.ROOT) + ".jpg";
    }

    private static int contarArchivos(File carpeta) {
        int total = 0;
        for (String tipo : TIPOS) if (archivo(carpeta, tipo).isFile()) total++;
        return total;
    }

    public static String prefijoFotosPrivadas() {
        return PREFIJO_PRIVADO;
    }
}
