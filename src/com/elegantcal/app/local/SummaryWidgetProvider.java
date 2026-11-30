package com.elegantcal.app.local;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.view.View;
import android.widget.RemoteViews;

import java.text.DecimalFormat;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;
import java.util.Map;

public class SummaryWidgetProvider extends AppWidgetProvider {

    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        for (int id : appWidgetIds) updateWidget(context, appWidgetManager, id);
    }

    @Override
    public void onDeleted(Context context, int[] appWidgetIds) {
        for (int id : appWidgetIds) WidgetPrefs.clear(context, id);
        super.onDeleted(context, appWidgetIds);
    }

    public static void updateAll(Context context) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(context);
        int[] ids = mgr.getAppWidgetIds(new ComponentName(context, SummaryWidgetProvider.class));
        for (int id : ids) updateWidget(context, mgr, id);
    }

    public static void updateWidgetById(Context context, int id) {
        updateWidget(context, AppWidgetManager.getInstance(context), id);
    }

    private static void updateWidget(Context context, AppWidgetManager mgr, int id) {
        RemoteViews rv = new RemoteViews(context.getPackageName(), R.layout.widget_summary);
        CalendarDbHelper db = new CalendarDbHelper(context);
        Prefs prefs = new Prefs(context);
        DecimalFormat fmt = new DecimalFormat("#,##0.##");
        Calendar now = Calendar.getInstance();
        String ym = new SimpleDateFormat("yyyy-MM", Locale.US).format(now.getTime());
        String today = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(now.getTime());
        Map<String, Double> map = db.getIncomeTotalsForMonth(ym);
        double month = 0;
        for (Double v : map.values()) month += v;
        Double todayVal = map.get(today);

        int theme = WidgetPrefs.getTheme(context, id);
        boolean showMonth = WidgetPrefs.showMonth(context, id);
        boolean showToday = WidgetPrefs.showToday(context, id);
        boolean showIncome = WidgetPrefs.showIncomeButton(context, id);
        boolean showEvent = WidgetPrefs.showEventButton(context, id);

        int bgRes = theme == WidgetPrefs.THEME_LIGHT ? R.drawable.widget_bg_light
                : theme == WidgetPrefs.THEME_AMOLED ? R.drawable.widget_bg_amoled
                : R.drawable.widget_bg;
        int titleColor;
        int monthColor;
        int todayColor;
        if (theme == WidgetPrefs.THEME_LIGHT) {
            titleColor = 0xff64748b;
            monthColor = 0xff059669;
            todayColor = 0xff334155;
        } else {
            titleColor = 0xff94a3b8;
            monthColor = 0xff34d399;
            todayColor = 0xffe2e8f0;
        }

        rv.setInt(R.id.widget_root, "setBackgroundResource", bgRes);
        rv.setTextColor(R.id.widget_title, titleColor);
        rv.setTextColor(R.id.widget_month_total, monthColor);
        rv.setTextColor(R.id.widget_today_total, todayColor);

        rv.setViewVisibility(R.id.widget_title, showMonth ? View.VISIBLE : View.GONE);
        rv.setViewVisibility(R.id.widget_month_total, showMonth ? View.VISIBLE : View.GONE);
        rv.setViewVisibility(R.id.widget_today_total, showToday ? View.VISIBLE : View.GONE);
        rv.setViewVisibility(R.id.widget_quick_income, showIncome ? View.VISIBLE : View.GONE);
        rv.setViewVisibility(R.id.widget_quick_event, showEvent ? View.VISIBLE : View.GONE);
        rv.setViewVisibility(R.id.widget_button_row,
                (showIncome || showEvent) ? View.VISIBLE : View.GONE);

        boolean privacy = prefs.isPrivacyMode();
        rv.setTextViewText(R.id.widget_month_total, privacy ? "••••" : fmt.format(month));
        rv.setTextViewText(R.id.widget_today_total,
                "Today: " + (privacy ? "••••" : fmt.format(todayVal == null ? 0 : todayVal)));

        Intent intent = new Intent(context, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(context, 0, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        rv.setOnClickPendingIntent(R.id.widget_root, pi);

        Intent incomeIntent = new Intent(context, MainActivity.class);
        incomeIntent.putExtra(MainActivity.EXTRA_OPEN_ADD, MainActivity.OPEN_ADD_INCOME);
        incomeIntent.putExtra(EventReminderScheduler.EXTRA_DATE, today);
        PendingIntent incomePi = PendingIntent.getActivity(context, 1, incomeIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        rv.setOnClickPendingIntent(R.id.widget_quick_income, incomePi);

        Intent eventIntent = new Intent(context, MainActivity.class);
        eventIntent.putExtra(MainActivity.EXTRA_OPEN_ADD, MainActivity.OPEN_ADD_EVENT);
        eventIntent.putExtra(EventReminderScheduler.EXTRA_DATE, today);
        PendingIntent eventPi = PendingIntent.getActivity(context, 2, eventIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        rv.setOnClickPendingIntent(R.id.widget_quick_event, eventPi);

        mgr.updateAppWidget(id, rv);
    }
}
