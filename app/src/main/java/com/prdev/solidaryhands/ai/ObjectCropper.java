package com.prdev.solidaryhands.ai;

import android.graphics.Bitmap;
import android.graphics.Rect;

import com.google.android.gms.tasks.Tasks;
import com.google.mlkit.vision.barcode.BarcodeScanner;
import com.google.mlkit.vision.barcode.BarcodeScanning;
import com.google.mlkit.vision.barcode.common.Barcode;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.objects.DetectedObject;
import com.google.mlkit.vision.objects.ObjectDetection;
import com.google.mlkit.vision.objects.ObjectDetector;
import com.google.mlkit.vision.objects.defaults.ObjectDetectorOptions;

import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Localiza el objeto principal usando Google ML Kit Object Detection para recortar el fondo
 * antes de clasificar y extraer el color. También detecta códigos ISBN de libros con Barcode Scanning.
 */
public final class ObjectCropper {

    private ObjectCropper() {}

    public static Bitmap cropMainObject(Bitmap source) {
        if (source == null) return null;
        ObjectDetector detector = null;
        try {
            ObjectDetectorOptions options = new ObjectDetectorOptions.Builder()
                    .setDetectorMode(ObjectDetectorOptions.SINGLE_IMAGE_MODE)
                    .enableMultipleObjects()
                    .build();
            detector = ObjectDetection.getClient(options);
            List<DetectedObject> objects = Tasks.await(
                    detector.process(InputImage.fromBitmap(source, 0)),
                    2500, TimeUnit.MILLISECONDS);
            if (objects == null || objects.isEmpty()) {
                return source;
            }

            int w = source.getWidth();
            int h = source.getHeight();
            float totalArea = w * (float) h;
            float cx = w * 0.5f;
            float cy = h * 0.5f;

            Rect bestBox = null;
            float bestScore = -1f;

            for (DetectedObject obj : objects) {
                Rect box = obj.getBoundingBox();
                float areaRatio = (box.width() * (float) box.height()) / totalArea;
                if (areaRatio < 0.03f || areaRatio > 0.92f) continue;

                float dx = (box.centerX() - cx) / Math.max(1f, w);
                float dy = (box.centerY() - cy) / Math.max(1f, h);
                float centerBonus = 1f - (float) Math.hypot(dx, dy);
                float score = areaRatio * 0.5f + centerBonus * 0.5f;
                if (score > bestScore) {
                    bestScore = score;
                    bestBox = box;
                }
            }

            if (bestBox == null) {
                return source;
            }

            int padX = Math.round(bestBox.width() * 0.12f);
            int padY = Math.round(bestBox.height() * 0.12f);
            int left = Math.max(0, bestBox.left - padX);
            int top = Math.max(0, bestBox.top - padY);
            int right = Math.min(w, bestBox.right + padX);
            int bottom = Math.min(h, bestBox.bottom + padY);
            int cropW = right - left;
            int cropH = bottom - top;
            if (cropW < 32 || cropH < 32) {
                return source;
            }
            return Bitmap.createBitmap(source, left, top, cropW, cropH);
        } catch (Exception ignored) {
            return source;
        } finally {
            if (detector != null) {
                try {
                    detector.close();
                } catch (Exception ignored) {
                }
            }
        }
    }

    public static boolean isBookIsbn(Bitmap source) {
        if (source == null) return false;
        BarcodeScanner scanner = null;
        try {
            scanner = BarcodeScanning.getClient();
            List<Barcode> barcodes = Tasks.await(
                    scanner.process(InputImage.fromBitmap(source, 0)),
                    1500, TimeUnit.MILLISECONDS);
            if (barcodes == null) return false;
            for (Barcode b : barcodes) {
                if (b.getValueType() == Barcode.TYPE_ISBN) {
                    return true;
                }
                String raw = b.getRawValue();
                if (raw != null && (raw.startsWith("978") || raw.startsWith("979")) && raw.length() == 13) {
                    return true;
                }
            }
            return false;
        } catch (Exception ignored) {
            return false;
        } finally {
            if (scanner != null) {
                try {
                    scanner.close();
                } catch (Exception ignored) {
                }
            }
        }
    }
}
