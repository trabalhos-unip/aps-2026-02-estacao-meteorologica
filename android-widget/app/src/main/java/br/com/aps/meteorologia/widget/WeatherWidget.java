package br.com.aps.meteorologia.widget;

import android.annotation.TargetApi;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.SizeF;
import android.widget.RemoteViews;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

/** Base dos widgets na tela inicial: monta a imagem de cada tamanho e o que acontece no toque. */
abstract class WeatherWidget extends AppWidgetProvider {

    static final String ACTION_RETRY = "br.com.aps.meteorologia.widget.RETRY";
    /** O Android limita a memória das imagens de um widget. */
    private static final int MAX_SIZES = 4;
    private static final long HOLD_MS = 8_000;

    abstract Kind kind();

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        String action = intent.getAction();
        if (ACTION_RETRY.equals(action) || Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) {
            if (!anyPlaced(context)) return;
            redraw(context);
            // zera também uma espera longa que a versão anterior tenha deixado
            RefreshJob.stop(context);
            RefreshJob.start(context);
        }
    }

    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        for (int id : ids) manager.updateAppWidget(id, build(context, kind(), manager.getAppWidgetOptions(id), Instant.now()));
        RefreshJob.start(context);
        // nem sempre há resultado a segurar: fora de um aviso do Android, ele é nulo
        PendingResult result = goAsync();
        if (result != null) fetchNow(context.getApplicationContext(), result);
    }

    /** Busca sem depender do agendador, que o celular pode estar segurando para poupar bateria. */
    private static void fetchNow(Context context, PendingResult result) {
        AtomicBoolean open = new AtomicBoolean(true);
        Runnable finish = () -> {
            if (open.getAndSet(false)) result.finish();
        };
        // o Android fecha o app que segura o aviso por mais de 10 segundos
        new Handler(Looper.getMainLooper()).postDelayed(finish, HOLD_MS);
        new Thread(() -> {
            RefreshJob.fetchIfOld(context, new MeteoraApi(MeteoraApi.SITE), Instant.now());
            redraw(context);
            finish.run();
        }).start();
    }

    @Override
    public void onAppWidgetOptionsChanged(Context context, AppWidgetManager manager, int id, Bundle options) {
        manager.updateAppWidget(id, build(context, kind(), options, Instant.now()));
    }

    @Override
    public void onDisabled(Context context) {
        if (!anyPlaced(context)) RefreshJob.stop(context);
    }

    static void redraw(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        for (Kind kind : Kind.values()) {
            for (int id : ids(context, kind)) manager.updateAppWidget(id, build(context, kind, manager.getAppWidgetOptions(id), Instant.now()));
        }
    }

    static boolean anyPlaced(Context context) {
        for (Kind kind : Kind.values()) if (ids(context, kind).length > 0) return true;
        return false;
    }

    private static int[] ids(Context context, Kind kind) {
        return AppWidgetManager.getInstance(context).getAppWidgetIds(new ComponentName(context, kind.provider));
    }

    static RemoteViews build(Context context, Kind kind, Bundle options, Instant now) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Map<SizeF, RemoteViews> views = new LinkedHashMap<>();
            for (SizeF size : launcherSizes(options)) views.put(size, view(context, kind, size, now));
            // a tela inicial escolhe sozinha entre retrato e paisagem
            if (!views.isEmpty()) return new RemoteViews(views);
        }
        return view(context, kind, uprightSize(options), now);
    }

    @TargetApi(Build.VERSION_CODES.S)
    @SuppressWarnings("deprecation") // a versão tipada só existe do Android 13 em diante
    private static Set<SizeF> launcherSizes(Bundle options) {
        Set<SizeF> sizes = new LinkedHashSet<>();
        ArrayList<SizeF> offered = options.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES);
        if (offered == null) return sizes;
        for (SizeF size : offered) {
            if (size.getWidth() > 0 && size.getHeight() > 0 && sizes.size() < MAX_SIZES) sizes.add(size);
        }
        return sizes;
    }

    /** Em retrato, o Android informa a menor largura e a maior altura. */
    private static SizeF uprightSize(Bundle options) {
        int width = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH);
        int height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT);
        return width > 0 && height > 0 ? new SizeF(width, height) : new SizeF(342, 164);
    }

    private static RemoteViews view(Context context, Kind kind, SizeF size, Instant now) {
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget);
        Moment moment = Moment.load(context, now);
        Painter.Art art = moment == null ? null : kind.painter(context).paint(moment, size.getWidth(), size.getHeight());
        if (art != null) {
            views.setImageViewBitmap(R.id.art, art.bitmap());
            views.setContentDescription(R.id.art, art.description());
            views.setOnClickPendingIntent(android.R.id.background, openSite(context));
            return views;
        }
        boolean noCity = new Store(context).city() == null;
        String text = context.getString(noCity ? R.string.widget_choose : R.string.widget_offline);
        String shortText = context.getString(noCity ? R.string.widget_choose_short : R.string.widget_offline_short);
        views.setImageViewBitmap(R.id.art, MessagePainter.paint(context, text, shortText, size.getWidth(), size.getHeight()));
        views.setContentDescription(R.id.art, text);
        views.setOnClickPendingIntent(android.R.id.background, noCity ? chooseCity(context) : retry(context));
        return views;
    }

    private static PendingIntent openSite(Context context) {
        Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(MeteoraApi.SITE)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static PendingIntent chooseCity(Context context) {
        Intent intent = new Intent(context, CityActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return PendingIntent.getActivity(context, 1, intent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static PendingIntent retry(Context context) {
        Intent intent = new Intent(context, MeteoraWidget.class).setAction(ACTION_RETRY);
        return PendingIntent.getBroadcast(context, 2, intent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
}
