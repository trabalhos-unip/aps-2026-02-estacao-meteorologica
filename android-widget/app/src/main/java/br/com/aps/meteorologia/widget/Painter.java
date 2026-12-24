package br.com.aps.meteorologia.widget;

import android.graphics.Bitmap;

/** Desenho de um dos widgets. */
interface Painter {

    /** Nulo quando a previsão guardada não tem o que este widget precisa. */
    Art paint(Moment moment, float widthDp, float heightDp);

    /** Imagem pronta e o que ela diz, para o leitor de tela. */
    record Art(Bitmap bitmap, String description) {}
}
