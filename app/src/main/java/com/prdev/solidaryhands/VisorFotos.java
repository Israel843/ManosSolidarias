package com.prdev.solidaryhands;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.view.Gravity;
import android.view.MotionEvent;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import com.bumptech.glide.Glide;
import com.prdev.solidaryhands.models.FotoDonacion;

import java.util.List;

/** Muestra las fotos de una donación a pantalla completa. Desliza o usa las flechas. */
public final class VisorFotos {

    private VisorFotos() {}

    public static void mostrar(Context context, List<FotoDonacion> fotos, int inicio) {
        if (fotos == null || fotos.isEmpty()) return;

        final Dialog dialogo = new Dialog(context, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        final FrameLayout raiz = new FrameLayout(context);
        raiz.setBackgroundColor(Color.BLACK);

        final ImageView imagen = new ImageView(context);
        imagen.setScaleType(ImageView.ScaleType.FIT_CENTER);
        raiz.addView(imagen, new FrameLayout.LayoutParams(-1, -1));

        final TextView titulo = texto(context, "", 15, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        FrameLayout.LayoutParams pTitulo = new FrameLayout.LayoutParams(-2, -2,
                Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        pTitulo.topMargin = dp(context, 48);
        raiz.addView(titulo, pTitulo);

        TextView cerrar = texto(context, "✕", 24, Gravity.CENTER);
        cerrar.setContentDescription("Cerrar");
        FrameLayout.LayoutParams pCerrar = new FrameLayout.LayoutParams(
                dp(context, 52), dp(context, 52), Gravity.TOP | Gravity.END);
        pCerrar.topMargin = dp(context, 36);
        pCerrar.setMarginEnd(dp(context, 8));
        raiz.addView(cerrar, pCerrar);
        cerrar.setOnClickListener(v -> dialogo.dismiss());

        final TextView anterior = texto(context, "‹", 40, Gravity.CENTER);
        anterior.setContentDescription("Foto anterior");
        raiz.addView(anterior, new FrameLayout.LayoutParams(
                dp(context, 52), dp(context, 80), Gravity.START | Gravity.CENTER_VERTICAL));

        final TextView siguiente = texto(context, "›", 40, Gravity.CENTER);
        siguiente.setContentDescription("Foto siguiente");
        raiz.addView(siguiente, new FrameLayout.LayoutParams(
                dp(context, 52), dp(context, 80), Gravity.END | Gravity.CENTER_VERTICAL));

        final int[] actual = {Math.max(0, Math.min(inicio, fotos.size() - 1))};
        final Runnable pintar = () -> {
            FotoDonacion foto = fotos.get(actual[0]);
            Glide.with(context)
                    .load(foto.getUrlFoto())
                    .fitCenter()
                    .error(android.R.drawable.ic_menu_report_image)
                    .into(imagen);
            titulo.setText(foto.getEtiqueta() + "  ·  " + (actual[0] + 1) + "/" + fotos.size());
            boolean variasFotos = fotos.size() > 1;
            anterior.setAlpha(variasFotos && actual[0] > 0 ? 1f : 0.25f);
            siguiente.setAlpha(variasFotos && actual[0] < fotos.size() - 1 ? 1f : 0.25f);
        };

        final Runnable irAnterior = () -> {
            if (actual[0] > 0) {
                actual[0]--;
                pintar.run();
            }
        };
        final Runnable irSiguiente = () -> {
            if (actual[0] < fotos.size() - 1) {
                actual[0]++;
                pintar.run();
            }
        };
        anterior.setOnClickListener(v -> irAnterior.run());
        siguiente.setOnClickListener(v -> irSiguiente.run());

        final android.view.GestureDetector gestos = new android.view.GestureDetector(context,
                new android.view.GestureDetector.SimpleOnGestureListener() {
                    @Override
                    public boolean onDown(MotionEvent e) {
                        return true;
                    }

                    @Override
                    public boolean onFling(MotionEvent e1, MotionEvent e2, float vx, float vy) {
                        if (Math.abs(vx) < Math.abs(vy)) return false;
                        if (vx < 0) irSiguiente.run(); else irAnterior.run();
                        return true;
                    }
                });
        imagen.setOnTouchListener((v, evento) -> gestos.onTouchEvent(evento));

        pintar.run();
        dialogo.setContentView(raiz);
        dialogo.show();
    }

    private static TextView texto(Context context, String valor, int size, int gravedad) {
        TextView t = new TextView(context);
        t.setText(valor);
        t.setTextColor(Color.WHITE);
        t.setTextSize(size);
        t.setGravity(gravedad);
        return t;
    }

    private static int dp(Context context, int valor) {
        return Math.round(valor * context.getResources().getDisplayMetrics().density);
    }
}
