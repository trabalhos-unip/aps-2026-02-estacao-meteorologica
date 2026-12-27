package br.com.aps.meteorologia.widget;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.PowerManager;
import android.provider.Settings;

/** Economia de bateria: com ela, o celular suspende o app que ninguém abre, e o widget para no tempo. */
final class BatteryLimits {

    private static final String SEEN = "samsung_list_seen";
    /** Lista "Nunca suspensos" do Samsung (developer.samsung.com/mobile/app-management.html). */
    private static final String SAMSUNG_LIST = "com.samsung.android.sm.ACTION_OPEN_CHECKABLE_LISTACTIVITY";
    private static final String SAMSUNG_CARE = "com.samsung.android.lool";
    private static final int NEVER_SLEEPING = 2;

    enum Step { ALLOW, SAMSUNG_LIST, DONE }

    private BatteryLimits() {}

    static Step next(Context context) {
        if (!context.getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(context.getPackageName())) return Step.ALLOW;
        // o Samsung não informa se o app está na lista: basta ter aberto uma vez
        boolean samsung = "samsung".equalsIgnoreCase(Build.MANUFACTURER);
        return samsung && !context.getSharedPreferences("battery", Context.MODE_PRIVATE).getBoolean(SEEN, false) ? Step.SAMSUNG_LIST : Step.DONE;
    }

    /** Abre a tela do passo que falta. Devolve falso se este celular não tem essa tela. */
    @SuppressLint("BatteryLife") // a restrição é da Play Store, e o app só é instalado por arquivo
    static boolean open(Activity screen) {
        Step step = next(screen);
        if (step == Step.DONE) return true;
        Intent intent = step == Step.ALLOW
                ? new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + screen.getPackageName()))
                : new Intent(SAMSUNG_LIST).setPackage(SAMSUNG_CARE).putExtra("activity_type", NEVER_SLEEPING);
        if (step == Step.SAMSUNG_LIST) screen.getSharedPreferences("battery", Context.MODE_PRIVATE).edit().putBoolean(SEEN, true).apply();
        try {
            screen.startActivity(intent);
            return true;
        } catch (ActivityNotFoundException | SecurityException e) {
            return false;
        }
    }
}
