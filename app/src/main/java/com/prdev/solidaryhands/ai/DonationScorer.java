package com.prdev.solidaryhands.ai;

import android.content.Context;
import android.graphics.Bitmap;
import android.os.Handler;
import android.os.Looper;

import com.google.android.gms.tasks.Tasks;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Evalúa una donación usando un motor híbrido 100% local:
 *  - Clasificador de 1000 objetos en español (object_classifier_v2.tflite)
 *  - Google ML Kit Image Labeling (categorías amplias y respaldo)
 *  - Google ML Kit Text Recognition (OCR para calculadora, cargador, marcas)
 *  - Extractor de color predominante (ColorExtractor)
 */
public class DonationScorer {

    public interface Callback {
        void onResult(ScoreResult result);
    }

    private static final float[] PESOS_FOTO = {1f, 1f, 0.5f, 1f};

    private final TfliteDonationClassifier tflite;
    private final MlKitFallbackAnalyzer mlKit;
    private final TextRecognizer lector = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());

    public DonationScorer(Context context) {
        this.tflite = new TfliteDonationClassifier(context.getApplicationContext());
        this.mlKit = new MlKitFallbackAnalyzer();
    }

    public void evaluate(List<Bitmap> fotos, String categoriaDeclarada,
                         String condicionDeclarada, Callback callback) {
        executor.execute(() -> {
            ScoreResult result;
            try {
                result = compute(fotos, categoriaDeclarada, condicionDeclarada);
            } catch (Exception e) {
                result = new ScoreResult();
                result.motor = "Error";
                result.detalleCalidad = "No se pudo analizar: " + e.getMessage();
                result.detalleObjeto = "Intenta con otras fotografías.";
            }
            final ScoreResult finalResult = result;
            main.post(() -> callback.onResult(finalResult));
        });
    }

    private ScoreResult compute(List<Bitmap> fotos, String categoriaDeclarada, String condicionDeclarada) {
        long inicio = System.currentTimeMillis();
        ScoreResult r = new ScoreResult();
        boolean usoV2 = tflite.isAvailable();
        r.motor = usoV2 ? "Híbrido (1000 objetos + ML Kit)" : "Google ML Kit";

        // ---------- 1) Calidad de fotos ----------
        float sumaCalidad = 0f;
        float sumaPesos = 0f;
        float minNitidez = Float.MAX_VALUE;
        float sumaBrillo = 0f;
        for (int i = 0; i < fotos.size(); i++) {
            ImageQuality.Result q = ImageQuality.evaluate(fotos.get(i));
            float peso = PESOS_FOTO[Math.min(i, PESOS_FOTO.length - 1)];
            sumaCalidad += q.score * peso;
            sumaPesos += peso;
            sumaBrillo += q.brightness;
            minNitidez = Math.min(minNitidez, q.sharpness);
        }
        r.calidadFotos = sumaPesos > 0 ? sumaCalidad / sumaPesos : 0f;
        float brilloMedio = fotos.isEmpty() ? 0f : sumaBrillo / fotos.size();
        r.detalleCalidad = describirCalidad(r.calidadFotos, minNitidez, brilloMedio);

        // ---------- 2) Reconocimiento híbrido (V2 1000 clases + Google ML Kit) ----------
        boolean sinCategoriaPrevia = categoriaDeclarada == null
                || categoriaDeclarada.trim().isEmpty()
                || categoriaDeclarada.startsWith("Seleccionar");
        r.categoriaReconocible = true;

        Map<String, Float> probEspecificos = new LinkedHashMap<>();
        Map<String, Float> probGenericos = new LinkedHashMap<>();
        Map<String, String> categoriaPorObjeto = new HashMap<>();
        Map<String, Integer> vistasPorObjeto = new HashMap<>();
        Map<String, Float> rawLabelsMap = new LinkedHashMap<>();

        float pesoAcum = 0f;
        float masaCategoriaDeclarada = 0f;
        Bitmap primerRecorte = null;

        for (int i = 0; i < fotos.size(); i++) {
            float peso = PESOS_FOTO[Math.min(i, PESOS_FOTO.length - 1)];
            Bitmap foto = fotos.get(i);
            Bitmap recorte = ObjectCropper.cropMainObject(foto);
            if (i == 0) {
                primerRecorte = recorte;
            }
            pesoAcum += peso;
            Set<String> vistosEnEstaFoto = new HashSet<>();

            // 2a) Modelo local de 1000 objetos en español sobre el objeto recortado
            if (usoV2) {
                List<PredictionResult.Candidate> v2 = tflite.classifyGeneral(recorte, 5);
                for (int k = 0; k < v2.size(); k++) {
                    PredictionResult.Candidate c = v2.get(k);
                    if (c.confidence < 0.08f) continue;
                    // Multiplicador suave para que las probabilidades de 1000 clases sean comparables con ML Kit
                    float scoreAjustado = Math.min(1f, c.confidence * 1.6f);
                    if (k < 2) {
                        rawLabelsMap.merge("V2:" + c.label, c.confidence, Math::max);
                    }
                    boolean esOtros = "Otros".equals(c.category);
                    Map<String, Float> destino = esOtros ? probGenericos : probEspecificos;
                    destino.merge(c.label, scoreAjustado * peso, Float::sum);
                    categoriaPorObjeto.putIfAbsent(c.label, c.category);
                    if (k < 3 && c.confidence >= 0.10f && vistosEnEstaFoto.add(c.label)) {
                        vistasPorObjeto.merge(c.label, 1, Integer::sum);
                    }
                    if (!sinCategoriaPrevia && categoriaDeclarada.equals(c.category)) {
                        masaCategoriaDeclarada += scoreAjustado * peso;
                    }
                }
            }

            // 2b) Google ML Kit Image Labeling sobre el objeto recortado
            List<MlKitFallbackAnalyzer.RecognizedItem> items = mlKit.analyzeSync(recorte);
            for (MlKitFallbackAnalyzer.RecognizedItem item : items) {
                rawLabelsMap.merge(item.rawLabel, item.confidence, Math::max);
                Map<String, Float> destino = item.isGeneric ? probGenericos : probEspecificos;
                destino.merge(item.objectName, item.confidence * peso, Float::sum);
                categoriaPorObjeto.put(item.objectName, item.formCategory);
                if (vistosEnEstaFoto.add(item.objectName)) {
                    vistasPorObjeto.merge(item.objectName, 1, Integer::sum);
                }

                if (!sinCategoriaPrevia && categoriaDeclarada.equals(item.formCategory)) {
                    masaCategoriaDeclarada += item.confidence * peso;
                }
            }

            if (i > 0 && recorte != null && recorte != foto && !recorte.isRecycled()) {
                recorte.recycle();
            }
        }
        r.etiquetasRaw = formatearEtiquetasRaw(rawLabelsMap);

        // Elegir el mejor objeto: priorizar etiquetas específicas sobre genéricas
        Map<String, Float> mapaPrincipal = !probEspecificos.isEmpty() ? probEspecificos : probGenericos;
        String mejorObjeto = null;
        float mejorProb = 0f;
        for (Map.Entry<String, Float> e : mapaPrincipal.entrySet()) {
            float p = pesoAcum > 0 ? e.getValue() / pesoAcum : 0f;
            if (p > mejorProb) {
                mejorProb = p;
                mejorObjeto = e.getKey();
            }
        }

        if (mejorObjeto != null) {
            r.vistasCoincidentes = vistasPorObjeto.getOrDefault(mejorObjeto, 0);
            r.objetoDetectado = mejorObjeto;
            r.confianzaObjeto = Math.min(1f, mejorProb);
            r.categoriaDetectada = categoriaPorObjeto.getOrDefault(mejorObjeto, "Otros");
            r.coincideCategoria = !sinCategoriaPrevia
                    && categoriaDeclarada.equals(r.categoriaDetectada);
        }

        r.colorDetectado = primerRecorte == null ? ""
                : ColorExtractor.extractDominantColorName(primerRecorte);
        if (primerRecorte != null && !fotos.isEmpty() && primerRecorte != fotos.get(0) && !primerRecorte.isRecycled()) {
            primerRecorte.recycle();
        }

        // 2c) Reconocimiento por texto (OCR) y código de barras ISBN con Google ML Kit
        for (int i = fotos.size() - 1; i >= 0; i--) {
            if (ObjectCropper.isBookIsbn(fotos.get(i))) {
                r.identificadoPorEtiqueta = true;
                r.objetoDetectado = "Libro";
                r.categoriaDetectada = "Material escolar";
                r.confianzaObjeto = Math.max(r.confianzaObjeto, 0.92f);
                r.coincideCategoria = !sinCategoriaPrevia && "Material escolar".equals(categoriaDeclarada);
                break;
            }
            try {
                String texto = Tasks.await(lector.process(InputImage.fromBitmap(fotos.get(i), 0)),
                        3, java.util.concurrent.TimeUnit.SECONDS).getText();
                if (EtiquetaCargador.reconoce(texto)) {
                    r.identificadoPorEtiqueta = true;
                    r.objetoDetectado = "Cargador";
                    r.categoriaDetectada = "Tecnología";
                    r.confianzaObjeto = Math.max(r.confianzaObjeto, 0.90f);
                    r.coincideCategoria = !sinCategoriaPrevia && "Tecnología".equals(categoriaDeclarada);
                    break;
                } else if (EtiquetaCargador.reconoceCalculadora(texto)) {
                    r.identificadoPorEtiqueta = true;
                    r.objetoDetectado = "Calculadora";
                    r.categoriaDetectada = "Material escolar";
                    r.confianzaObjeto = Math.max(r.confianzaObjeto, 0.90f);
                    r.coincideCategoria = !sinCategoriaPrevia && "Material escolar".equals(categoriaDeclarada);
                    break;
                } else if (EtiquetaCargador.reconoceBoligrafo(texto)) {
                    r.identificadoPorEtiqueta = true;
                    r.objetoDetectado = "Bolígrafo";
                    r.categoriaDetectada = "Material escolar";
                    r.confianzaObjeto = Math.max(r.confianzaObjeto, 0.85f);
                    r.coincideCategoria = !sinCategoriaPrevia && "Material escolar".equals(categoriaDeclarada);
                    break;
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            } catch (java.util.concurrent.ExecutionException | java.util.concurrent.TimeoutException e) {
                break;
            }
        }

        resolverAmbiguedadPapelYTaza(r, rawLabelsMap);

        // ---------- 3) Puntuación del objeto ----------
        float condicion = puntajeCondicion(condicionDeclarada);
        float masaMediaDeclarada = pesoAcum > 0 ? masaCategoriaDeclarada / pesoAcum : 0f;

        if (!r.objetoDetectado.isEmpty()) {
            float reconocimiento = r.identificadoPorEtiqueta
                    ? (r.coincideCategoria || sinCategoriaPrevia ? 10f : 5f)
                    : Math.min(1f, r.confianzaObjeto / 0.50f) * 10f;
            if (!r.identificadoPorEtiqueta && !sinCategoriaPrevia && !r.coincideCategoria && masaMediaDeclarada < 0.25f) {
                reconocimiento *= 0.65f;
            }
            r.puntuacionObjeto = 0.65f * reconocimiento + 0.35f * condicion;
            if (r.identificadoPorEtiqueta) {
                r.detalleObjeto = r.objetoDetectado + " identificado por texto/etiqueta con Google ML Kit. "
                        + (r.coincideCategoria || sinCategoriaPrevia
                        ? "Categoría: " + r.categoriaDetectada + "."
                        : "Revisa la categoría elegida.");
            } else {
                r.detalleObjeto = describirObjeto(r, masaMediaDeclarada, categoriaDeclarada, sinCategoriaPrevia);
            }
        } else {
            r.puntuacionObjeto = condicion * 0.80f;
            if (!r.reconocimientoAmbiguo) {
                r.detalleObjeto = "No se identificó un objeto específico con suficiente certeza; puedes completar los campos manualmente.";
            }
        }

        // ---------- 4) Final ----------
        r.puntuacionFinal = clamp10(0.35f * r.calidadFotos + 0.65f * r.puntuacionObjeto);
        r.calidadFotos = clamp10(r.calidadFotos);
        r.puntuacionObjeto = clamp10(r.puntuacionObjeto);

        if (r.puntuacionFinal >= 6f) {
            r.nivel = 2;
        } else if (r.puntuacionFinal >= 4f) {
            r.nivel = 1;
        } else {
            r.nivel = 0;
        }
        r.tiempoMs = System.currentTimeMillis() - inicio;
        return r;
    }

    private static String formatearEtiquetasRaw(Map<String, Float> rawLabelsMap) {
        if (rawLabelsMap.isEmpty()) return "";
        java.util.List<Map.Entry<String, Float>> list = new java.util.ArrayList<>(rawLabelsMap.entrySet());
        list.sort((a, b) -> Float.compare(b.getValue(), a.getValue()));
        StringBuilder sb = new StringBuilder();
        int limit = Math.min(4, list.size());
        for (int i = 0; i < limit; i++) {
            if (i > 0) sb.append(", ");
            sb.append(list.get(i).getKey())
                    .append(" (")
                    .append(Math.round(list.get(i).getValue() * 100f))
                    .append("%)");
        }
        return sb.toString();
    }

    static void resolverAmbiguedadPapelYTaza(ScoreResult resultado, Map<String, Float> etiquetas) {
        if (resultado.identificadoPorEtiqueta) return;
        String objeto = resultado.objetoDetectado;
        if (!"Taza".equals(objeto) && !"Vajilla".equals(objeto) && !"Papel higiénico".equals(objeto)) {
            return;
        }
        boolean papel = false;
        boolean taza = false;
        for (Map.Entry<String, Float> etiqueta : etiquetas.entrySet()) {
            if (etiqueta.getValue() < 0.75f) continue;
            String nombre = etiqueta.getKey().toLowerCase(Locale.ROOT);
            if (nombre.startsWith("v2:")) nombre = nombre.substring(3);
            papel |= "papel higiénico".equals(nombre) || "toilet tissue".equals(nombre)
                    || "toilet paper".equals(nombre);
            taza |= "taza".equals(nombre) || "cup".equals(nombre) || "mug".equals(nombre);
        }
        if (!papel || !taza) return;

        resultado.reconocimientoAmbiguo = true;
        resultado.objetoDetectado = "";
        resultado.categoriaDetectada = null;
        resultado.coincideCategoria = false;
        resultado.confianzaObjeto = 0f;
        resultado.vistasCoincidentes = 0;
        resultado.detalleObjeto = "Las fotos podrían mostrar papel higiénico o una taza. Confirma el objeto en el formulario.";
    }

    private static String describirCalidad(float score, float nitidezMin, float brillo) {
        StringBuilder sb = new StringBuilder();
        if (score >= 7.5f) {
            sb.append("Fotografías nítidas y bien iluminadas.");
        } else if (score >= 5f) {
            sb.append("Calidad aceptable.");
        } else {
            sb.append("Calidad baja.");
        }
        if (nitidezMin < 10f) {
            sb.append(" Alguna foto está borrosa: mantén firme el celular.");
        }
        if (brillo < 70f) {
            sb.append(" Hay poca luz, busca un lugar más iluminado.");
        } else if (brillo > 205f) {
            sb.append(" Hay demasiada luz o reflejos.");
        }
        return sb.toString();
    }

    private static String describirObjeto(ScoreResult r, float masaMedia,
                                        String categoriaDeclarada, boolean sinCategoriaPrevia) {
        int pct = Math.round(r.confianzaObjeto * 100f);
        StringBuilder sb = new StringBuilder();
        sb.append(String.format(Locale.getDefault(),
                "%s detectó: %s (%d%% de confianza). ", r.motor, r.objetoDetectado, pct));
        if (sinCategoriaPrevia) {
            sb.append("Categoría sugerida: ").append(r.categoriaDetectada).append(".");
        } else if (r.coincideCategoria) {
            sb.append("Coincide con la categoría \"").append(categoriaDeclarada).append("\".");
        } else if (masaMedia >= 0.25f) {
            sb.append("Es compatible con la categoría \"").append(categoriaDeclarada).append("\".");
        } else {
            sb.append("Categoría sugerida: ").append(r.categoriaDetectada)
                    .append(" (elegiste \"").append(categoriaDeclarada).append("\").");
        }
        return sb.toString();
    }

    private static float puntajeCondicion(String condicion) {
        if (condicion == null) return 6f;
        switch (condicion) {
            case "Nuevo":
                return 10f;
            case "Muy bien":
                return 8.5f;
            case "Bueno":
                return 7f;
            case "Usado":
                return 5.5f;
            default:
                return 6f;
        }
    }

    private static float clamp10(float v) {
        return Math.max(0f, Math.min(10f, v));
    }

    public void close() {
        executor.execute(() -> {
            lector.close();
            tflite.close();
        });
        executor.shutdown();
    }
}
