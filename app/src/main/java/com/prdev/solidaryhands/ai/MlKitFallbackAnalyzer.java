package com.prdev.solidaryhands.ai;

import android.graphics.Bitmap;

import com.google.android.gms.tasks.Tasks;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.label.ImageLabel;
import com.google.mlkit.vision.label.ImageLabeler;
import com.google.mlkit.vision.label.ImageLabeling;
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Analizador de imágenes basado en Google ML Kit On-Device Image Labeling.
 * Reconoce objetos en inglés desde ML Kit, los traduce al español y los clasifica
 * en las categorías del formulario de donaciones.
 */
public class MlKitFallbackAnalyzer {

    private static final float CONFIDENCE_THRESHOLD = 0.35f;

    public static class RecognizedItem {
        public final String objectName;
        public final String formCategory;
        public final float confidence;
        public final boolean isGeneric;
        public final String rawLabel;

        public RecognizedItem(String objectName, String formCategory, float confidence, boolean isGeneric) {
            this(objectName, formCategory, confidence, isGeneric, objectName);
        }

        public RecognizedItem(String objectName, String formCategory, float confidence, boolean isGeneric, String rawLabel) {
            this.objectName = objectName;
            this.formCategory = formCategory;
            this.confidence = confidence;
            this.isGeneric = isGeneric;
            this.rawLabel = rawLabel;
        }
    }

    private static final class MappingEntry {
        final String spanishName;
        final String formCategory;
        final boolean isGeneric;

        MappingEntry(String spanishName, String formCategory, boolean isGeneric) {
            this.spanishName = spanishName;
            this.formCategory = formCategory;
            this.isGeneric = isGeneric;
        }
    }

    // Ordenado de más específico a más general para evitar falsos positivos con subcadenas.
    private static final Map<String, MappingEntry> EXACT_MAP = new LinkedHashMap<>();

    static {
        // --- Electrodomésticos ---
        add("blender", "Licuadora", "Electrodomésticos", false);
        add("microwave oven", "Microondas", "Electrodomésticos", false);
        add("microwave", "Microondas", "Electrodomésticos", false);
        add("refrigerator", "Refrigerador", "Electrodomésticos", false);
        add("fridge", "Refrigerador", "Electrodomésticos", false);
        add("washing machine", "Lavadora", "Electrodomésticos", false);
        add("dishwasher", "Lavavajillas", "Electrodomésticos", false);
        add("vacuum cleaner", "Aspiradora", "Electrodomésticos", false);
        add("coffee maker", "Cafetera", "Electrodomésticos", false);
        add("coffeemaker", "Cafetera", "Electrodomésticos", false);
        add("toaster", "Tostadora", "Electrodomésticos", false);
        add("sewing machine", "Máquina de coser", "Electrodomésticos", false);
        add("hair dryer", "Secador de cabello", "Electrodomésticos", false);
        add("electric fan", "Ventilador", "Electrodomésticos", false);
        add("fan", "Ventilador", "Electrodomésticos", false);
        add("iron", "Plancha", "Electrodomésticos", false);
        add("mixer", "Batidora", "Electrodomésticos", false);
        add("oven", "Horno", "Electrodomésticos", false);
        add("stove", "Cocina", "Electrodomésticos", false);
        add("kettle", "Tetera", "Electrodomésticos", false);
        add("frying pan", "Sartén", "Electrodomésticos", false);
        add("skillet", "Sartén", "Electrodomésticos", false);
        add("saucepan", "Olla", "Electrodomésticos", false);
        add("pot", "Olla", "Electrodomésticos", false);

        // --- Tecnología ---
        add("television", "Televisor", "Tecnología", false);
        add("tv", "Televisor", "Tecnología", false);
        add("laptop", "Laptop", "Tecnología", false);
        add("notebook computer", "Laptop", "Tecnología", false);
        add("mobile phone", "Celular", "Tecnología", false);
        add("smartphone", "Celular", "Tecnología", false);
        add("cellphone", "Celular", "Tecnología", false);
        add("telephone", "Teléfono", "Tecnología", false);
        add("computer monitor", "Monitor", "Tecnología", false);
        add("monitor", "Monitor", "Tecnología", false);
        add("computer keyboard", "Teclado", "Tecnología", false);
        add("keyboard", "Teclado", "Tecnología", false);
        add("computer mouse", "Mouse", "Tecnología", false);
        add("mouse", "Mouse", "Tecnología", false);
        add("headphones", "Audífonos", "Tecnología", false);
        add("earphones", "Audífonos", "Tecnología", false);
        add("loudspeaker", "Parlante", "Tecnología", false);
        add("speaker", "Parlante", "Tecnología", false);
        add("camera", "Cámara", "Tecnología", false);
        add("printer", "Impresora", "Tecnología", false);
        add("tablet computer", "Tablet", "Tecnología", false);
        add("tablet", "Tablet", "Tecnología", false);
        add("remote control", "Control remoto", "Tecnología", false);
        add("microphone", "Micrófono", "Tecnología", false);
        add("charger", "Cargador", "Tecnología", false);
        add("router", "Router", "Tecnología", false);
        add("smartwatch", "Reloj inteligente", "Tecnología", false);
        add("watch", "Reloj", "Tecnología", false);

        // --- Juguetes ---
        add("jigsaw puzzle", "Rompecabezas", "Juguetes", false);
        add("puzzle", "Rompecabezas", "Juguetes", false);
        add("teddy bear", "Peluche", "Juguetes", false);
        add("stuffed toy", "Peluche", "Juguetes", false);
        add("plush", "Peluche", "Juguetes", false);
        add("doll", "Muñeca", "Juguetes", false);
        add("action figure", "Figura de acción", "Juguetes", false);
        add("board game", "Juego de mesa", "Juguetes", false);
        add("soccer ball", "Pelota", "Juguetes", false);
        add("basketball", "Pelota", "Juguetes", false);
        add("ball", "Pelota", "Juguetes", false);
        add("lego", "Bloques de juguete", "Juguetes", false);
        add("building blocks", "Bloques de juguete", "Juguetes", false);
        add("kite", "Cometa", "Juguetes", false);
        add("skateboard", "Patineta", "Juguetes", false);
        add("tricycle", "Triciclo", "Juguetes", false);
        add("toy", "Juguete", "Juguetes", false);

        // --- Higiene y limpieza ---
        add("broom", "Escoba", "Higiene y limpieza", false);
        add("mop", "Trapeador", "Higiene y limpieza", false);
        add("bucket", "Balde", "Higiene y limpieza", false);
        add("sponge", "Esponja", "Higiene y limpieza", false);
        add("soap", "Jabón", "Higiene y limpieza", false);
        add("detergent", "Detergente", "Higiene y limpieza", false);
        add("shampoo", "Champú", "Higiene y limpieza", false);
        add("toothbrush", "Cepillo de dientes", "Higiene y limpieza", false);
        add("toothpaste", "Pasta dental", "Higiene y limpieza", false);
        add("towel", "Toalla", "Higiene y limpieza", false);
        add("waste container", "Basurero", "Higiene y limpieza", false);
        add("trash can", "Basurero", "Higiene y limpieza", false);
        add("spray bottle", "Rociador", "Higiene y limpieza", false);
        add("toilet paper", "Papel higiénico", "Higiene y limpieza", false);
        add("toilet tissue", "Papel higiénico", "Higiene y limpieza", false);
        add("hand sanitizer", "Alcohol en gel", "Higiene y limpieza", false);
        add("diaper", "Pañal", "Higiene y limpieza", false);
        add("brush", "Cepillo", "Higiene y limpieza", false);

        // --- Ropa y calzado ---
        add("t-shirt", "Polera", "Ropa y calzado", false);
        add("jersey", "Polera", "Ropa y calzado", false);
        add("shirt", "Camisa", "Ropa y calzado", false);
        add("sweater", "Chompa", "Ropa y calzado", false);
        add("cardigan", "Chompa", "Ropa y calzado", false);
        add("hoodie", "Polerón", "Ropa y calzado", false);
        add("sweatshirt", "Polerón", "Ropa y calzado", false);
        add("jacket", "Chamarra", "Ropa y calzado", false);
        add("coat", "Abrigo", "Ropa y calzado", false);
        add("shorts", "Short", "Ropa y calzado", false);
        add("jeans", "Jean", "Ropa y calzado", false);
        add("denim", "Prenda de mezclilla", "Ropa y calzado", true);
        add("trousers", "Pantalón", "Ropa y calzado", false);
        add("pants", "Pantalón", "Ropa y calzado", false);
        add("sneakers", "Zapatillas", "Ropa y calzado", false);
        add("running shoe", "Zapatillas", "Ropa y calzado", false);
        add("shoe", "Zapato", "Ropa y calzado", false);
        add("boot", "Bota", "Ropa y calzado", false);
        add("sandal", "Sandalia", "Ropa y calzado", false);
        add("dress", "Vestido", "Ropa y calzado", false);
        add("skirt", "Falda", "Ropa y calzado", false);
        add("sock", "Calcetín", "Ropa y calzado", false);
        add("cap", "Gorra", "Ropa y calzado", false);
        add("hat", "Sombrero", "Ropa y calzado", false);
        add("scarf", "Bufanda", "Ropa y calzado", false);
        add("glove", "Guante", "Ropa y calzado", false);
        add("sunglasses", "Lentes de sol", "Ropa y calzado", false);
        add("glasses", "Lentes", "Ropa y calzado", false);
        add("handbag", "Cartera", "Ropa y calzado", false);

        // --- Muebles ---
        add("armchair", "Sillón", "Muebles", false);
        add("chair", "Silla", "Muebles", false);
        add("table", "Mesa", "Muebles", false);
        add("desk", "Escritorio", "Muebles", false);
        add("sofa", "Sofá", "Muebles", false);
        add("couch", "Sofá", "Muebles", false);
        add("bed", "Cama", "Muebles", false);
        add("mattress", "Colchón", "Muebles", false);
        add("bookshelf", "Estante", "Muebles", false);
        add("shelf", "Estante", "Muebles", false);
        add("wardrobe", "Ropero", "Muebles", false);
        add("cabinet", "Gabinete", "Muebles", false);
        add("stool", "Taburete", "Muebles", false);
        add("lamp", "Lámpara", "Muebles", false);
        add("mirror", "Espejo", "Muebles", false);
        add("pillow", "Almohada", "Muebles", false);
        add("blanket", "Frazada", "Muebles", false);

        // --- Material escolar ---
        add("backpack", "Mochila", "Material escolar", false);
        add("notebook", "Cuaderno", "Material escolar", false);
        add("book", "Libro", "Material escolar", false);
        add("pencil", "Lápiz", "Material escolar", false);
        add("ballpoint pen", "Bolígrafo", "Material escolar", false);
        add("fountain pen", "Bolígrafo", "Material escolar", false);
        add("writing implement", "Bolígrafo", "Material escolar", false);
        add("pen", "Bolígrafo", "Material escolar", false);
        add("eraser", "Borrador", "Material escolar", false);
        add("ruler", "Regla", "Material escolar", false);
        add("scissors", "Tijera", "Material escolar", false);
        add("calculator", "Calculadora", "Material escolar", false);
        add("marker", "Marcador", "Material escolar", false);
        add("writing", "Bolígrafo", "Material escolar", false);
        add("calligraphy", "Bolígrafo", "Material escolar", false);

        // --- Alimentos ---
        add("canned food", "Alimento enlatado", "Alimentos", false);
        add("tin can", "Alimento enlatado", "Alimentos", false);
        add("bread", "Pan", "Alimentos", false);
        add("fruit", "Fruta", "Alimentos", false);
        add("vegetable", "Verdura", "Alimentos", false);
        add("milk", "Leche", "Alimentos", false);
        add("cereal", "Cereal", "Alimentos", false);
        add("rice", "Arroz", "Alimentos", false);
        add("pasta", "Fideo", "Alimentos", false);
        add("bottle", "Botella", "Alimentos", false);

        // --- Otros específicos ---
        add("bicycle", "Bicicleta", "Otros", false);
        add("umbrella", "Paraguas", "Otros", false);
        add("suitcase", "Maleta", "Otros", false);
        add("luggage", "Maleta", "Otros", false);
        add("bag", "Bolso", "Otros", false);
        add("guitar", "Guitarra", "Otros", false);
        add("hammer", "Martillo", "Otros", false);
        add("screwdriver", "Desarmador", "Otros", false);

        // --- Etiquetas genéricas de ML Kit (sirven para reforzar categoría) ---
        add("home appliance", "Electrodoméstico", "Electrodomésticos", true);
        add("kitchen appliance", "Electrodoméstico", "Electrodomésticos", true);
        add("small appliance", "Electrodoméstico", "Electrodomésticos", true);
        add("major appliance", "Electrodoméstico", "Electrodomésticos", true);
        add("electronic device", "Equipo electrónico", "Tecnología", true);
        add("consumer electronics", "Equipo electrónico", "Tecnología", true);
        add("electronics", "Equipo electrónico", "Tecnología", true);
        add("computer", "Computadora", "Tecnología", true);
        add("clothing", "Prenda de vestir", "Ropa y calzado", true);
        add("apparel", "Prenda de vestir", "Ropa y calzado", true);
        add("outerwear", "Prenda de abrigo", "Ropa y calzado", true);
        add("footwear", "Calzado", "Ropa y calzado", true);
        add("furniture", "Mueble", "Muebles", true);
        add("cleaning product", "Artículo de limpieza", "Higiene y limpieza", true);
        add("cleaning", "Artículo de limpieza", "Higiene y limpieza", true);
        add("hygiene", "Artículo de higiene", "Higiene y limpieza", true);
        add("personal care", "Artículo de higiene", "Higiene y limpieza", true);
        add("stationery", "Útil escolar", "Material escolar", true);
        add("office supplies", "Útil escolar", "Material escolar", true);
        add("school supply", "Útil escolar", "Material escolar", true);
        add("food", "Alimento", "Alimentos", true);
        add("grocery", "Alimento", "Alimentos", true);
        add("kitchenware", "Utensilio de cocina", "Electrodomésticos", true);
        add("tableware", "Vajilla", "Otros", true);
        add("plate", "Plato", "Otros", false);
        add("cup", "Taza", "Otros", false);
        add("mug", "Taza", "Otros", false);
    }

    private static void add(String english, String spanish, String formCategory, boolean isGeneric) {
        EXACT_MAP.put(english, new MappingEntry(spanish, formCategory, isGeneric));
    }

    /**
     * Analiza una fotografía usando Google ML Kit Image Labeling de forma síncrona.
     */
    public List<RecognizedItem> analyzeSync(Bitmap bitmap) {
        List<RecognizedItem> results = new ArrayList<>();
        if (bitmap == null) {
            return results;
        }
        ImageLabeler labeler = null;
        try {
            labeler = ImageLabeling.getClient(
                    new ImageLabelerOptions.Builder()
                            .setConfidenceThreshold(CONFIDENCE_THRESHOLD)
                            .build()
            );
            InputImage image = InputImage.fromBitmap(bitmap, 0);
            List<ImageLabel> labels = Tasks.await(labeler.process(image));

            for (ImageLabel label : labels) {
                RecognizedItem item = mapLabel(label.getText(), label.getConfidence());
                if (item != null) {
                    results.add(item);
                }
            }
        } catch (Exception ignored) {
        } finally {
            if (labeler != null) {
                try {
                    labeler.close();
                } catch (Exception ignored) {
                }
            }
        }
        return results;
    }

    /**
     * Traduce una etiqueta de ML Kit al español y determina su categoría del formulario.
     * Devuelve null si la etiqueta es demasiado abstracta (ej. "Product", "Material").
     */
    public static RecognizedItem mapLabel(String rawLabel, float confidence) {
        if (rawLabel == null || rawLabel.trim().isEmpty()) {
            return null;
        }
        String normalized = rawLabel.trim().toLowerCase(Locale.ROOT);

        // 1) Coincidencia exacta
        MappingEntry exact = EXACT_MAP.get(normalized);
        if (exact != null) {
            return new RecognizedItem(exact.spanishName, exact.formCategory, confidence, exact.isGeneric, rawLabel);
        }

        // 2) Coincidencia por palabra/subcadena (en orden de diccionario)
        for (Map.Entry<String, MappingEntry> entry : EXACT_MAP.entrySet()) {
            String key = entry.getKey();
            if (containsWord(normalized, key)) {
                MappingEntry val = entry.getValue();
                return new RecognizedItem(val.spanishName, val.formCategory, confidence, val.isGeneric, rawLabel);
            }
        }

        // 3) Filtrar etiquetas demasiado abstractas que no representan un objeto donable
        if (isTooAbstract(normalized)) {
            return null;
        }

        // 4) Fallback: devolver etiqueta capitalizada en categoría "Otros"
        String capitalized = rawLabel.substring(0, 1).toUpperCase(Locale.ROOT) + rawLabel.substring(1);
        return new RecognizedItem(capitalized, "Otros", confidence * 0.75f, true, rawLabel);
    }

    private static boolean containsWord(String text, String keyword) {
        if (text.equals(keyword)) return true;
        int idx = text.indexOf(keyword);
        if (idx < 0) return false;
        boolean leftOk = (idx == 0) || !Character.isLetterOrDigit(text.charAt(idx - 1));
        int end = idx + keyword.length();
        boolean rightOk = (end == text.length()) || !Character.isLetterOrDigit(text.charAt(end));
        return leftOk && rightOk;
    }

    private static boolean isTooAbstract(String normalized) {
        return normalized.equals("product")
                || normalized.equals("material")
                || normalized.equals("plastic")
                || normalized.equals("metal")
                || normalized.equals("wood")
                || normalized.equals("glass")
                || normalized.equals("rectangle")
                || normalized.equals("circle")
                || normalized.equals("pattern")
                || normalized.equals("design")
                || normalized.equals("brand")
                || normalized.equals("font")
                || normalized.equals("text")
                || normalized.equals("indoor")
                || normalized.equals("room")
                || normalized.equals("floor")
                || normalized.equals("wall")
                || normalized.equals("hand")
                || normalized.equals("finger");
    }
}
