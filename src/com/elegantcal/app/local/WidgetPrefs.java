package com.elegantcal.app.local;

import android.content.Context;
import android.content.SharedPreferences;

public class WidgetPrefs {
    public static final int THEME_DARK = 0;
    public static final int THEME_LIGHT = 1;
    public static final int THEME_AMOLED = 2;

    private static final String NAME = "calendar_widget_prefs";

    private static SharedPreferences sp(Context context) {
        return context.getSharedPreferences(NAME, Context.MODE_PRIVATE);
    }

    public static int getTheme(Context context, int widgetId) {
        return sp(context).getInt("theme_" + widgetId, THEME_DARK);
    }

    public static boolean showMonth(Context context, int widgetId) {
        return sp(context).getBoolean("show_month_" + widgetId, true);
    }

    public static boolean showToday(Context context, int widgetId) {
        return sp(context).getBoolean("show_today_" + widgetId, true);
    }

    public static boolean showIncomeButton(Context context, int widgetId) {
        return sp(context).getBoolean("show_income_btn_" + widgetId, true);
    }

    public static boolean showEventButton(Context context, int widgetId) {
        return sp(context).getBoolean("show_event_btn_" + widgetId, true);
    }

    public static void save(Context context, int widgetId, int theme, boolean month,
                            boolean today, boolean incomeButton, boolean eventButton) {
        sp(context).edit()
                .putInt("theme_" + widgetId, theme)
                .putBoolean("show_month_" + widgetId, month)
                .putBoolean("show_today_" + widgetId, today)
                .putBoolean("show_income_btn_" + widgetId, incomeButton)
                .putBoolean("show_event_btn_" + widgetId, eventButton)
                .apply();
    }

    public static void clear(Context context, int widgetId) {
        sp(context).edit()
                .remove("theme_" + widgetId)
                .remove("show_month_" + widgetId)
                .remove("show_today_" + widgetId)
                .remove("show_income_btn_" + widgetId)
                .remove("show_event_btn_" + widgetId)
                .apply();
    }
}
