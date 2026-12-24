package br.com.aps.meteorologia.widget;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Paint;

/** Cartão sem dados: ainda sem cidade ou sem previsão guardada. */
final class MessagePainter {

    private MessagePainter() {}

    static Bitmap paint(Context context, String text, String shortText, float widthDp, float heightDp) {
        Card card = new Card(context, widthDp, heightDp, false);
        Colors colors = Colors.OVERCAST;
        colors.background(card, Sky.Palette.OVERCAST);
        float width = card.wide ? Card.WIDE : Card.HEIGHT;
        card.text("Meteora", width / 2, 76, card.wide ? 20 : 17, card.semibold, colors.ink, Paint.Align.CENTER, width - 32);
        card.text(card.wide ? text : shortText, width / 2, 102, 13, card.regular, colors.muted, Paint.Align.CENTER, width - 24);
        return card.bitmap;
    }
}
