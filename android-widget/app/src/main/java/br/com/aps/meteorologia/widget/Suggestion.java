package br.com.aps.meteorologia.widget;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * O que vale a pena fazer: agora, mais tarde ou amanhã.
 *
 * @param activity nula quando nenhum horário de hoje ou de amanhã serve
 * @param start    primeira hora; end é a hora em que deixa de valer
 * @param scene    medidas da hora sugerida, para o cenário combinar com ela
 */
record Suggestion(When when, Activity activity, int start, int end, Reading scene) {

    enum When { BEST_NOW, GOOD_NOW, AFTER_RAIN, LATER, CAREFUL_NOW, TOMORROW, TOMORROW_CAREFUL, NONE }

    static Suggestion of(Forecast forecast, Instant now) {
        LocalDateTime time = forecast.clock(now);
        Reading current = forecast.at(now);
        int hour = time.getHour();
        Reading[] today = forecast.day(time.toLocalDate());
        today[hour] = current;

        List<Activity> good = new ArrayList<>();
        for (Activity activity : Activity.values()) {
            if (isOpen(activity, hour) && activity.level(current) == 0) good.add(activity);
        }
        if (!good.isEmpty()) {
            // com várias boas ao mesmo tempo, reveza a cada hora em vez de repetir sempre a mesma
            Activity activity = good.get((time.getDayOfYear() + hour) % good.size());
            return now(good.size() == 1 ? When.BEST_NOW : When.GOOD_NOW, activity, today, hour, 0);
        }

        Suggestion later = window(today, hour + 1, 0, current.isWet() ? When.AFTER_RAIN : When.LATER);
        if (later != null) return later;

        Activity careful = null;
        for (Activity activity : Activity.values()) {
            boolean possible = isOpen(activity, hour) && !current.isWet() && activity.level(current) == 1;
            if (possible && (careful == null || activity.score(current) < careful.score(current))) careful = activity;
        }
        if (careful != null) return now(When.CAREFUL_NOW, careful, today, hour, 1);

        Reading[] tomorrow = forecast.day(time.toLocalDate().plusDays(1));
        Suggestion next = window(tomorrow, 0, 0, When.TOMORROW);
        if (next == null) next = window(tomorrow, 0, 1, When.TOMORROW_CAREFUL);
        return next == null ? new Suggestion(When.NONE, null, hour, hour, current) : next;
    }

    private static boolean isOpen(Activity activity, int hour) {
        return hour >= activity.open && hour <= activity.close;
    }

    private static Suggestion now(When when, Activity activity, Reading[] day, int hour, int level) {
        int end = hour + 1;
        while (end <= activity.close && day[end] != null && activity.level(day[end]) <= level) end++;
        return new Suggestion(when, activity, hour, end, day[hour]);
    }

    /** A janela que começa mais cedo; no empate, a mais confortável. */
    private static Suggestion window(Reading[] day, int from, int level, When when) {
        Activity found = null;
        Activity.Window best = null;
        for (Activity activity : Activity.values()) {
            Activity.Window window = activity.bestWindow(day, from);
            if (window == null || window.level() > level) continue;
            boolean earlier = best == null || window.start() < best.start() || (window.start() == best.start() && window.cost() < best.cost());
            if (!earlier) continue;
            found = activity;
            best = window;
        }
        return best == null ? null : new Suggestion(when, found, best.start(), best.end(), day[best.start()]);
    }
}
