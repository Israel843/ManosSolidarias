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
 * Clasificador local de 1000 objetos en español (object_classifier_v2.tflite).
 * Se combina con Google ML Kit Image Labeling y Text Recognition en DonationScorer
 * para cubrir tanto objetos específicos (bolígrafo, licuadora, televisor, escoba...)
 * como categorías amplias y lectura de texto/etiquetas (calculadora, cargador...).
 */
public class TfliteDonationClassifier {

    private static final String MODEL_V2 = "object_classifier_v2.tflite";
    private static final String LABELS_V2 = "labels_v2_es.txt";
    private static final int INPUT_SIZE = 224;

    private Interpreter interpreterV2;
    private List<String> labelsV2 = new ArrayList<>();

    public TfliteDonationClassifier(Context context) {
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
        return interpreterV2 != null && labelsV2.size() == 1000;
    }

    public List<PredictionResult.Candidate> classifyGeneral(Bitmap bitmap, int topK) {
        List<PredictionResult.Candidate> results = new ArrayList<>();
        if (!isAvailable() || bitmap == null) {
            return results;
        }
        int w = bitmap.getWidth();
        int h = bitmap.getHeight();
        int min = Math.min(w, h);
        Bitmap square = Bitmap.createBitmap(bitmap, (w - min) / 2, (h - min) / 2, min, min);
        Bitmap resizedCenter = Bitmap.createScaledBitmap(square, INPUT_SIZE, INPUT_SIZE, true);
        if (square != bitmap && square != resizedCenter && !square.isRecycled()) square.recycle();

        float[][] outCenter = new float[1][labelsV2.size()];
        interpreterV2.run(toBuffer(resizedCenter), outCenter);
        if (resizedCenter != bitmap && !resizedCenter.isRecycled()) resizedCenter.recycle();

        // Segunda pasada sin recorte cuadrado para objetos alargados (ej. bolígrafos, tijeras, escobas)
        float[] combined = outCenter[0];
        if (Math.abs(w - h) > min * 0.15f) {
            Bitmap resizedFull = Bitmap.createScaledBitmap(bitmap, INPUT_SIZE, INPUT_SIZE, true);
            float[][] outFull = new float[1][labelsV2.size()];
            interpreterV2.run(toBuffer(resizedFull), outFull);
            if (resizedFull != bitmap && !resizedFull.isRecycled()) resizedFull.recycle();
            for (int i = 0; i < combined.length; i++) {
                combined[i] = 0.5f * combined[i] + 0.5f * outFull[0][i];
            }
        }

        for (int idx : topIndices(combined, topK)) {
            String rawLabel = labelsV2.get(idx);
            String cleanLabel = limpiarEtiqueta(rawLabel);
            results.add(new PredictionResult.Candidate(
                    "obj_" + idx, cleanLabel, categoriaFormularioDeEtiqueta(rawLabel), combined[idx]));
        }
        return results;
    }

    /** Convierte "Licuadora / Recipiente" -> "Licuadora" para mostrar un nombre natural. */
    static String limpiarEtiqueta(String raw) {
        if (raw == null) return "";
        int slash = raw.indexOf('/');
        String base = slash > 0 ? raw.substring(0, slash) : raw;
        base = base.trim();
        if ("Toilet Tissue".equalsIgnoreCase(base) || "Toilet Paper".equalsIgnoreCase(base)) {
            return "Papel higiénico";
        }
        return base;
    }

    /** Mapea las 1000 etiquetas en español directamente a las 9 categorías del formulario. */
    static String categoriaFormularioDeEtiqueta(String name) {
        String s = name.toLowerCase(Locale.ROOT);

        if (contiene(s, "mochila", "bolígrafo", "pluma", "borrador", "tajalápiz", "cuaderno",
                "lápiz", "regla", "sobre", "carpeta", "abrelatas", "abrecartas", "calculadora")) {
            return "Material escolar";
        }
        if (contiene(s, "escoba", "trapeador", "jabón", "detergente", "champú", "toalla",
                "basurero", "cepillo", "esponja", "papel higiénico", "balde", "cubeta",
                "loción", "perfume", "desodorante", "toilet tissue", "toilet paper")) {
            return "Higiene y limpieza";
        }
        if (contiene(s, "peluche", "oso de", "juguete", "pelota", "globo", "guitarra", "piano",
                "violín", "flauta", "arpa", "tambor", "batería", "muñeca", "rompecabezas", "balón")) {
            return "Juguetes";
        }
        if (contiene(s, "celular", "teléfono", "monitor", "laptop", "pantalla", "teclado", "mouse",
                "televisor", "reloj", "cámara", "videocámara", "computadora", "parlante",
                "micrófono", "disco duro", "módem", "joystick", "control", "reproductor",
                "cargador", "adaptador", "auricular", "audífono", "tablet", "impresora", "ipod")) {
            return "Tecnología";
        }
        if (contiene(s, "polera", "polerón", "chamarra", "pantalón", "jean", "suéter", "abrigo",
                "zapatilla", "zapato", "calzado", "sandalia", "short", "falda", "traje", "pijama",
                "calcetín", "corbata", "cartera", "billetera", "sombrero", "casco", "lentes",
                "delantal", "bata", "camisa", "vestido", "bota", "bufanda", "guante")) {
            return "Ropa y calzado";
        }
        if (contiene(s, "licuadora", "microondas", "plancha", "refrigerador", "lavadora",
                "lavavajillas", "tostadora", "aspiradora", "cocina", "estufa", "cafetera",
                "máquina de coser", "olla", "sartén", "tetera", "batidora",
                "horno", "ventilador", "secador")) {
            return "Electrodomésticos";
        }
        if (contiene(s, "silla", "mesa", "escritorio", "sofá", "sillón", "lámpara", "estante",
                "almohada", "ropero", "armario", "frazada", "edredón", "mecedora", "cama",
                "colchón", "taburete", "cómoda", "espejo")) {
            return "Muebles";
        }
        if (contiene(s, "manzana", "banana", "plátano", "naranja", "limón", "pan", "fruta",
                "verdura", "brócoli", "coliflor", "zanahoria", "maíz", "arroz", "pasta",
                "fresa", "piña", "leche", "botella", "lata", "conserva")) {
            return "Alimentos";
        }
        return "Otros";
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

    private static ByteBuffer toBuffer(Bitmap bitmap) {
        ByteBuffer buffer = ByteBuffer.allocateDirect(4 * INPUT_SIZE * INPUT_SIZE * 3);
        buffer.order(ByteOrder.nativeOrder());
        int[] pixels = new int[INPUT_SIZE * INPUT_SIZE];
        bitmap.getPixels(pixels, 0, INPUT_SIZE, 0, 0, INPUT_SIZE, INPUT_SIZE);
        for (int p : pixels) {
            float r = ((p >> 16) & 0xFF) / 127.5f - 1f;
            float g = ((p >> 8) & 0xFF) / 127.5f - 1f;
            float b = (p & 0xFF) / 127.5f - 1f;
            buffer.putFloat(r);
            buffer.putFloat(g);
            buffer.putFloat(b);
        }
        buffer.rewind();
        return buffer;
    }

    public void close() {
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

    private static MappedByteBuffer loadModelFile(Context context, String fileName) throws IOException {
        AssetFileDescriptor fd = context.getAssets().openFd(fileName);
        try (FileInputStream fis = new FileInputStream(fd.getFileDescriptor())) {
            FileChannel channel = fis.getChannel();
            return channel.map(FileChannel.MapMode.READ_ONLY, fd.getStartOffset(), fd.getLength());
        }
    }

    private static List<String> loadLabels(Context context, String fileName) throws IOException {
        List<String> list = new ArrayList<>();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(context.getAssets().open(fileName)))) {
            String line;
            while ((line = br.readLine()) != null) {
                list.add(line.trim());
            }
        }
        return list;
    }
}
