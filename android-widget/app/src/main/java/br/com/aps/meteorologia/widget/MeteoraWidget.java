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
import android.util.SizeF;
import android.widget.RemoteViews;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/** O widget na tela inicial: monta a imagem de cada tamanho e o que acontece no toque. */
public final class MeteoraWidget extends AppWidgetProvider {

    static final String ACTION_RETRY = "br.com.aps.meteorologia.widget.RETRY";
    /** O Android limita a memória das imagens de um widget. */
    private static final int MAX_SIZES = 4;

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        String action = intent.getAction();
        if (ACTION_RETRY.equals(action) || Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) {
            if (ids(context).length == 0) return;
            redraw(context);
            RefreshJob.start(context);
        }
    }

    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        for (int id : ids) manager.updateAppWidget(id, build(context, manager.getAppWidgetOptions(id), Instant.now()));
        RefreshJob.start(context);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context context, AppWidgetManager manager, int id, Bundle options) {
        manager.updateAppWidget(id, build(context, options, Instant.now()));
    }

    @Override
    public void onDisabled(Context context) {
        RefreshJob.stop(context);
    }

    static void redraw(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        for (int id : ids(context)) manager.updateAppWidget(id, build(context, manager.getAppWidgetOptions(id), Instant.now()));
    }

    static int[] ids(Context context) {
        return AppWidgetManager.getInstance(context).getAppWidgetIds(new ComponentName(context, MeteoraWidget.class));
    }

    static RemoteViews build(Context context, Bundle options, Instant now) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Map<SizeF, RemoteViews> views = new LinkedHashMap<>();
            for (SizeF size : launcherSizes(options)) views.put(size, view(context, size, now));
            // a tela inicial escolhe sozinha entre retrato e paisagem
            if (!views.isEmpty()) return new RemoteViews(views);
        }
        return view(context, uprightSize(options), now);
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

    private static RemoteViews view(Context context, SizeF size, Instant now) {
        Store store = new Store(context);
        City city = store.city();
        Forecast forecast = store.forecast();
        Reading reading = city == null || forecast == null ? null : forecast.at(now);
        GaugesPainter painter = new GaugesPainter(context);
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget);

        if (reading != null) {
            String updated = UpdateTime.label(forecast.updatedAt(), now, ZoneId.systemDefault());
            views.setImageViewBitmap(R.id.art, painter.paint(city, reading, updated, size.getWidth(), size.getHeight()));
            views.setContentDescription(R.id.art, describe(context, city, reading, updated));
            views.setOnClickPendingIntent(android.R.id.background, openSite(context));
            return views;
        }
        int title = city == null ? R.string.widget_choose : R.string.widget_offline;
        int shortTitle = city == null ? R.string.widget_choose_short : R.string.widget_offline_short;
        views.setImageViewBitmap(R.id.art, painter.paintMessage(context.getString(title), context.getString(shortTitle), size.getWidth(), size.getHeight()));
        views.setContentDescription(R.id.art, context.getString(title));
        views.setOnClickPendingIntent(android.R.id.background, city == null ? chooseCity(context) : retry(context));
        return views;
    }

    static String describe(Context context, City city, Reading reading, String updated) {
        String wind = reading.wind() == null ? "–" : reading.wind() + " km/h";
        String text = context.getString(R.string.widget_talkback, city.name(), Math.round(reading.temperature()),
                Sky.of(reading).label(), GaugesPainter.percent(reading.humidity()), GaugesPainter.percent(reading.rainChance()), wind);
        return updated == null ? text : text + " " + context.getString(R.string.widget_updated, updated) + ".";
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
