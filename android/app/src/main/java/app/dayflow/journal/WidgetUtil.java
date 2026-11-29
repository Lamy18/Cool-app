package app.dayflow.journal;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.view.View;
import android.widget.RemoteViews;

import org.json.JSONArray;
import org.json.JSONObject;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.Calendar;
import java.util.Locale;

/** Builds both widgets from the summary the Dayflow page last sent. */
final class WidgetUtil {
    static final String PREFS = "dayflow";
    static final String KEY = "summary";
    static final String SPEND_KEY = "spend";

    private WidgetUtil() { }

    static void updateAll(Context ctx) {
        AppWidgetManager m = AppWidgetManager.getInstance(ctx);
        for (int id : m.getAppWidgetIds(new ComponentName(ctx, MediumWidget.class))) m.updateAppWidget(id, build(ctx, true));
        for (int id : m.getAppWidgetIds(new ComponentName(ctx, SmallWidget.class))) m.updateAppWidget(id, build(ctx, false));
        for (int id : m.getAppWidgetIds(new ComponentName(ctx, SpendWidget.class))) m.updateAppWidget(id, buildSpend(ctx));
    }

    /** The Spend widget, from the summary the Spend page last sent. Works out a fresh day's budget by itself after midnight. */
    static RemoteViews buildSpend(Context ctx) {
        RemoteViews v = new RemoteViews(ctx.getPackageName(), R.layout.widget_spend);
        v.setOnClickPendingIntent(R.id.s_root, open(ctx, "spend", 31));
        v.setOnClickPendingIntent(R.id.s_add, open(ctx, "spend-add", 32));
        String raw = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(SPEND_KEY, null);
        if (raw == null) {
            v.setTextViewText(R.id.s_label, "Spend");
            v.setTextViewText(R.id.s_left, "Open Spend");
            v.setTextViewText(R.id.s_sub, "Tap to set your budget");
            v.setTextViewText(R.id.s_month, "");
            return v;
        }
        try {
            JSONObject j = new JSONObject(raw);
            String cur = j.optString("cur", "$");
            int dec = j.optInt("dec", 2);
            long budget = j.optLong("budget", 0), allowance = j.optLong("allowance", 0), spentToday = j.optLong("spentToday", 0);
            long monthSpent = j.optLong("monthSpent", 0), daysLeft = j.optLong("daysLeft", 1);
            int startDay = Math.max(1, j.optInt("startDay", 1));
            LocalDate today = LocalDate.now();
            if (!today.toString().equals(j.optString("date"))) {
                // A new day since Spend was last opened: nothing spent yet today, and the budget is shared over the days left
                spentToday = 0;
                LocalDate end;
                try { end = LocalDate.parse(j.optString("cycleEnd")); } catch (Exception e) { end = today; }
                if (today.isAfter(end)) { monthSpent = 0; end = cycleEnd(today, startDay); }
                daysLeft = Math.max(1, ChronoUnit.DAYS.between(today, end) + 1);
                allowance = Math.max(0, (budget - monthSpent) / daysLeft);
            }
            long monthLeft = budget - monthSpent;
            if (budget > 0) {
                long left = allowance - spentToday;
                boolean over = left < 0;
                v.setTextViewText(R.id.s_label, over ? "Over today's budget by" : "Left to spend today");
                v.setTextViewText(R.id.s_left, money(Math.abs(left), cur, dec));
                v.setTextColor(R.id.s_left, over ? 0xFFFF7A5C : 0xFFFFFFFF);
                v.setViewVisibility(R.id.s_bar, over ? View.GONE : View.VISIBLE);
                v.setViewVisibility(R.id.s_bar_over, over ? View.VISIBLE : View.GONE);
                v.setProgressBar(R.id.s_bar, 100, allowance > 0 ? (int) Math.min(100, 100 * spentToday / allowance) : 0, false);
                v.setTextViewText(R.id.s_sub, "Spent " + money(spentToday, cur, dec) + " of " + money(allowance, cur, dec));
                v.setTextViewText(R.id.s_month, (monthLeft < 0 ? "−" : "") + money(Math.abs(monthLeft), cur, dec) + " left this month · " + daysLeft + (daysLeft == 1 ? " day" : " days"));
            } else {
                v.setTextViewText(R.id.s_label, "Spent today");
                v.setTextViewText(R.id.s_left, money(spentToday, cur, dec));
                v.setTextColor(R.id.s_left, 0xFFFFFFFF);
                v.setViewVisibility(R.id.s_bar, View.GONE);
                v.setViewVisibility(R.id.s_bar_over, View.GONE);
                v.setTextViewText(R.id.s_sub, "This month " + money(monthSpent, cur, dec));
                v.setTextViewText(R.id.s_month, "");
            }
        } catch (Exception e) {
            v.setTextViewText(R.id.s_left, "Open Spend");
        }
        return v;
    }

    private static LocalDate startFor(YearMonth ym, int day) {
        return ym.atDay(Math.min(day, ym.lengthOfMonth()));
    }

    /** Last day of the budget month that contains {@code d}, when months start on {@code startDay}. Mirrors the web app. */
    static LocalDate cycleEnd(LocalDate d, int startDay) {
        YearMonth ym = YearMonth.from(d);
        LocalDate s = startFor(ym, startDay);
        if (d.isBefore(s)) s = startFor(ym.minusMonths(1), startDay);
        return startFor(YearMonth.from(s).plusMonths(1), startDay).minusDays(1);
    }

    static String money(long cents, String cur, int dec) {
        return cur + String.format(Locale.US, dec == 0 ? "%,.0f" : "%,.2f", cents / 100.0);
    }

    static RemoteViews build(Context ctx, boolean medium) {
        RemoteViews v = new RemoteViews(ctx.getPackageName(), medium ? R.layout.widget_medium : R.layout.widget_small);
        String raw = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null);

        Calendar now = Calendar.getInstance();
        String today = String.format(Locale.US, "%04d-%02d-%02d", now.get(Calendar.YEAR), now.get(Calendar.MONTH) + 1, now.get(Calendar.DAY_OF_MONTH));
        int hour = now.get(Calendar.HOUR_OF_DAY);
        int dow = (now.get(Calendar.DAY_OF_WEEK) + 5) % 7;   // Monday = 0, like the web app

        int done = 0, total = 0, hp = 100, level = 1;
        String mood = "content", petName = "Mimic", cdTitle = "", cdEmoji = "";
        long cdTarget = 0;
        boolean fainted = false, hasData = raw != null;

        if (hasData) {
            try {
                JSONObject j = new JSONObject(raw);
                petName = j.optString("petName", petName);
                hp = j.optInt("petHp", 100);
                level = j.optInt("petLevel", 1);
                fainted = j.optBoolean("petFainted", false);
                cdTitle = j.optString("cdTitle", "");
                cdEmoji = j.optString("cdEmoji", "");
                cdTarget = j.optLong("cdTarget", 0);
                if (today.equals(j.optString("date"))) {
                    done = j.optInt("done", 0);
                    total = j.optInt("total", 0);
                    mood = j.optString("petMood", "content");
                } else {
                    // A new day started since the app was last opened: today's habits are all still to do
                    JSONArray t = j.optJSONArray("totalsByDow");
                    total = t != null && t.length() == 7 ? t.optInt(dow, 0) : 0;
                    done = 0;
                    mood = fainted ? "fainted" : "content";
                }
            } catch (Exception ignored) { hasData = false; }
        }
        if (!fainted && (hour >= 23 || hour < 6)) mood = "sleep";
        if (fainted) mood = "fainted";

        v.setImageViewResource(R.id.w_pet, petImage(mood));

        String habits;
        if (!hasData) habits = "Open Dayflow";
        else if (total == 0) habits = "Rest day";
        else habits = done + "/" + total + (medium ? " habits done" : "");
        v.setTextViewText(R.id.w_habits, habits);
        v.setProgressBar(R.id.w_bar, 100, total == 0 ? (hasData ? 100 : 0) : Math.round(100f * done / total), false);
        v.setTextViewText(R.id.w_hp, "❤️ " + hp);

        if (medium) {
            v.setTextViewText(R.id.w_title, petName + " · Lv " + level + " · " + moodWord(mood));
            if (cdTarget > 0) {
                long ms = cdTarget - System.currentTimeMillis();
                String cd;
                if (ms <= 0) cd = cdEmoji + " " + cdTitle + " · today!";
                else {
                    long days = ms / 86_400_000L;
                    cd = cdEmoji + " " + days + (days == 1 ? " day" : " days") + " · " + cdTitle;
                }
                v.setTextViewText(R.id.w_cd, cd.trim());
                v.setViewVisibility(R.id.w_cd, View.VISIBLE);
            } else {
                v.setViewVisibility(R.id.w_cd, View.GONE);
            }
            v.setOnClickPendingIntent(R.id.w_pet, open(ctx, "pet", 11));
            v.setOnClickPendingIntent(R.id.w_habits_box, open(ctx, "habits", 12));
            v.setOnClickPendingIntent(R.id.w_cd, open(ctx, "countdowns", 13));
            v.setOnClickPendingIntent(R.id.w_root, open(ctx, "home", 14));
        } else {
            v.setOnClickPendingIntent(R.id.w_root, open(ctx, "habits", 21));
        }
        return v;
    }

    private static int petImage(String mood) {
        switch (mood) {
            case "happy": return R.drawable.pet_happy;
            case "sad": return R.drawable.pet_sad;
            case "sleep": return R.drawable.pet_sleep;
            case "fainted": return R.drawable.pet_fainted;
            default: return R.drawable.pet_content;
        }
    }

    private static String moodWord(String mood) {
        switch (mood) {
            case "happy": return "stuffed!";
            case "sad": return "hungry";
            case "sleep": return "asleep";
            case "fainted": return "fainted";
            default: return "content";
        }
    }

    private static PendingIntent open(Context ctx, String tab, int code) {
        Intent i = new Intent(ctx, MainActivity.class);
        i.putExtra("tab", tab);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        return PendingIntent.getActivity(ctx, code, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
}
