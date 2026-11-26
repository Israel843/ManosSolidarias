package com.prdev.solidaryhands.ai;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.graphics.Bitmap;

import org.tensorflow.lite.Interpreter;

import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.MappedByteBuffer;
import java.nio.channels.FileChannel;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Clasificador HIBRIDO (100% local):
 *
 *  - Modelo V1 (donation_classifier.tflite): 12 clases propias de donacion (polera, camisa,
 *    licuadora...). Entrenado con imagen "aplastada" a 224x224 y pixeles en [0..255].
 *  - Modelo V2 (object_classifier_v2.tflite): 1000 clases generales en espanol (celular,
 *    laptop, taladro...). Necesita center-crop y pixeles normalizados a [-1..1].
 *
 * IMPORTANTE: cada modelo tiene su propio preprocesado. No mezclarlos.
 * Si falta un modelo, el otro sigue funcionando.
 */
public class TfliteDonationClassifier {

    private static final String MODEL_V1 = "donation_classifier.tflite";
    private static final String LABELS_V1 = "labels.txt";
    private static final String MODEL_V2 = "object_classifier_v2.tflite";
    private static final String LABELS_V2 = "labels_v2_es.txt";
    private static final int INPUT_SIZE = 224;

    private Interpreter interpreterV1;
    private List<String> labelsV1 = new ArrayList<>();
    private Interpreter interpreterV2;
    private List<String> labelsV2 = new ArrayList<>();

    public TfliteDonationClassifier(Context context) {
        try {
            if (assetExists(context, MODEL_V1) && assetExists(context, LABELS_V1)) {
                interpreterV1 = crearInterprete(loadModelFile(context, MODEL_V1));
                labelsV1 = loadLabels(context, LABELS_V1);
            }
        } catch (Exception e) {
            interpreterV1 = null;
        }
        try {
            if (assetExists(context, MODEL_V2) && assetExists(context, LABELS_V2)) {
                interpreterV2 = crearInterprete(loadModelFile(context, MODEL_V2));
                labelsV2 = loadLabels(context, LABELS_V2);
            }
        } catch (Exception e) {
            interpreterV2 = null;
        }
    }

    private static Interpreter crearInterprete(MappedByteBuffer buffer) {
        Interpreter.Options options = new Interpreter.Options();
        options.setNumThreads(4);
        return new Interpreter(buffer, options);
    }

    public boolean isAvailable() {
        return isV1Available() || isV2Available();
    }

    public boolean isV1Available() {
        return interpreterV1 != null && !labelsV1.isEmpty();
    }

    public boolean isV2Available() {
        // El modelo V2 debe tener exactamente tantas etiquetas como salidas (1000)
        return interpreterV2 != null && labelsV2.size() == 1000;
    }

    /** V1: 12 clases de donacion. Misma firma que antes para no romper nada. */
    public List<PredictionResult.Candidate> classifyTopK(Bitmap bitmap, int topK) {
        List<PredictionResult.Candidate> results = new ArrayList<>();
        if (!isV1Available() || bitmap == null) {
            return results;
        }
        Bitmap resized = Bitmap.createScaledBitmap(bitmap, INPUT_SIZE, INPUT_SIZE, true);
        ByteBuffer input = toBuffer(resized, false);   // [0..255], SIN center-crop (como se entreno)
        if (resized != bitmap && !resized.isRecycled()) resized.recycle();

        float[][] output = new float[1][labelsV1.size()];
        interpreterV1.run(input, output);

        for (int idx : topIndices(output[0], topK)) {
            CatalogConfig.CatalogItem item = CatalogConfig.getByKey(labelsV1.get(idx));
            results.add(new PredictionResult.Candidate(
                    item.key, item.displayName, item.category, output[0][idx]));
        }
        return results;
    }

    /**
     * V2: 1000 clases generales. Devuelve las topK. La categoria ya viene "traducida"
     * a los mismos nombres que usa CatalogConfig / DonationScorer.mapearCategoria().
     */
    public List<PredictionResult.Candidate> classifyGeneral(Bitmap bitmap, int topK) {
        List<PredictionResult.Candidate> results = new ArrayList<>();
        if (!isV2Available() || bitmap == null) {
            return results;
        }
        int w = bitmap.getWidth();
        int h = bitmap.getHeight();
        int min = Math.min(w, h);
        Bitmap square = Bitmap.createBitmap(bitmap, (w - min) / 2, (h - min) / 2, min, min);
        Bitmap resized = Bitmap.createScaledBitmap(square, INPUT_SIZE, INPUT_SIZE, true);
        if (square != bitmap && square != resized && !square.isRecycled()) square.recycle();

        ByteBuffer input = toBuffer(resized, true);    // [-1..1] + center-crop
        if (resized != bitmap && !resized.isRecycled()) resized.recycle();

        float[][] output = new float[1][labelsV2.size()];
        interpreterV2.run(input, output);

        for (int idx : topIndices(output[0], topK)) {
            String label = labelsV2.get(idx);
            results.add(new PredictionResult.Candidate(
                    "obj_" + idx, label, categoriaDeEtiqueta(label), output[0][idx]));
        }
        return results;
    }

    /**
     * Suma la probabilidad de TODAS las clases V2 que pertenecen a una categoria.
     * Mas robusto que mirar solo el top-N, porque en 1000 clases la probabilidad se
     * reparte entre sinonimos (ej. "Laptop" + "Laptop / Cuaderno").
     */
    public float masaCategoriaGeneral(Bitmap bitmap, String categoria) {
        if (!isV2Available() || bitmap == null || categoria == null) return 0f;
        float masa = 0f;
        for (PredictionResult.Candidate c : classifyGeneral(bitmap, labelsV2.size())) {
            if (categoria.equals(c.category)) masa += c.confidence;
        }
        return Math.min(1f, masa);
    }

    /** Traduce una etiqueta en espanol del modelo V2 a las categorias de la app. */
    static String categoriaDeEtiqueta(String name) {
        String s = name.toLowerCase(Locale.ROOT);

        // Orden importante: lo especifico antes que lo general.
        if (contiene(s, "mochila", "bolígrafo", "borrador", "tajalápiz", "cuaderno", "lápiz", "regla")) {
            return "Educación";
        }
        if (contiene(s, "peluche", "oso de", "juguete", "pelota", "globo", "guitarra", "piano",
                "violín", "flauta", "arpa", "tambor", "batería", "muñeca")) {
            return "Recreación";
        }
        if (contiene(s, "celular", "teléfono", "monitor", "laptop", "pantalla", "teclado", "mouse",
                "televisor", "reloj", "cámara", "videocámara", "computadora", "parlante",
                "micrófono", "disco duro", "módem", "joystick", "control", "reproductor")) {
            return "Tecnología";
        }
        if (contiene(s, "polera", "polerón", "chamarra", "pantalón", "jean", "suéter", "abrigo",
                "zapatilla", "zapato", "calzado", "sandalia", "short", "falda", "traje", "pijama",
                "calcetín", "corbata", "cartera", "billetera", "sombrero", "casco", "lentes",
                "delantal", "bata", "paraguas")) {
            return "Ropa y Calzado";
        }
        if (contiene(s, "licuadora", "microondas", "plancha", "refrigerador", "lavadora",
                "lavavajillas", "tostadora", "aspiradora", "cocina", "estufa", "cafetera",
                "máquina de coser", "olla", "sartén", "tetera", "taza", "plato")) {
            return "Electrodomésticos";
        }
        if (contiene(s, "silla", "mesa", "escritorio", "sofá", "sillón", "lámpara", "estante",
                "almohada", "ropero", "armario", "frazada", "edredón", "mecedora")) {
            return "Hogar / Muebles";
        }
        if (contiene(s, "auto", "motor", "rueda", "llanta", "camión", "camioneta", "bicicleta",
                "grúa", "radiador", "parrilla", "taladro", "cortacésped", "scooter", "moto")) {
            return "Vehículos y Motor";
        }
        return "Objetos Varios";
    }

    private static boolean contiene(String texto, String... claves) {
        for (String c : claves) {
            if (texto.contains(c)) return true;
        }
        return false;
    }

    private static int[] topIndices(float[] probs, int topK) {
        Integer[] idx = new Integer[probs.length];
        for (int i = 0; i < probs.length; i++) idx[i] = i;
        Arrays.sort(idx, Comparator.comparingDouble((Integer i) -> probs[i]).reversed());
        int n = Math.min(topK, idx.length);
        int[] out = new int[n];
        for (int i = 0; i < n; i++) out[i] = idx[i];
        return out;
    }

    /** minusUnoAUno=true -> [-1..1] (V2). false -> [0..255] (V1). */
    private static ByteBuffer toBuffer(Bitmap bitmap, boolean minusOneToOne) {
        ByteBuffer buffer = ByteBuffer.allocateDirect(4 * INPUT_SIZE * INPUT_SIZE * 3);
        buffer.order(ByteOrder.nativeOrder());
        int[] pixels = new int[INPUT_SIZE * INPUT_SIZE];
        bitmap.getPixels(pixels, 0, INPUT_SIZE, 0, 0, INPUT_SIZE, INPUT_SIZE);
        for (int p : pixels) {
            float r = (p >> 16) & 0xFF;
            float g = (p >> 8) & 0xFF;
            float b = p & 0xFF;
            if (minusOneToOne) {
                r = r / 127.5f - 1f;
                g = g / 127.5f - 1f;
                b = b / 127.5f - 1f;
            }
            buffer.putFloat(r);
            buffer.putFloat(g);
            buffer.putFloat(b);
        }
        buffer.rewind();
        return buffer;
    }

    public void close() {
        if (interpreterV1 != null) {
            interpreterV1.close();
            interpreterV1 = null;
        }
        if (interpreterV2 != null) {
            interpreterV2.close();
            interpreterV2 = null;
        }
    }

    private static boolean assetExists(Context context, String fileName) {
        try {
            String[] list = context.getAssets().list("");
            if (list == null) return false;
            for (String item : list) {
                if (fileName.equals(item)) return true;
            }
            return false;
        } catch (IOException e) {
            return false;
        }
    }

    private static MappedByteBuffer loadModelFile(Context context, String path) throws IOException {
        try (AssetFileDescriptor fd = context.getAssets().openFd(path);
             FileInputStream fis = new FileInputStream(fd.getFileDescriptor())) {
            FileChannel channel = fis.getChannel();
            return channel.map(FileChannel.MapMode.READ_ONLY, fd.getStartOffset(), fd.getDeclaredLength());
        }
    }

    private static List<String> loadLabels(Context context, String path) throws IOException {
        List<String> list = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(context.getAssets().open(path), "UTF-8"))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String t = line.trim();
                if (!t.isEmpty()) list.add(t);
            }
        }
        return list;
    }
}
