package com.elegantcal.app.local;

import android.content.Context;
import android.content.Intent;
import android.os.Build;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

public class ShortcutHelper {

    public static void ensureShortcuts(Context context) {
        if (Build.VERSION.SDK_INT < 25) return;
        try {
            Object manager = context.getSystemService("shortcut");
            if (manager == null) return;

            Class<?> builderClass = Class.forName("android.content.pm.ShortcutInfo$Builder");
            Class<?> iconClass = Class.forName("android.graphics.drawable.Icon");
            Class<?> managerClass = Class.forName("android.content.pm.ShortcutManager");

            Method shortLabel = builderClass.getMethod("setShortLabel", CharSequence.class);
            Method longLabel = builderClass.getMethod("setLongLabel", CharSequence.class);
            Method setIntent = builderClass.getMethod("setIntent", Intent.class);
            Method setIcon = builderClass.getMethod("setIcon", iconClass);
            Method build = builderClass.getMethod("build");
            Method createIcon = iconClass.getMethod("createWithResource", Context.class, int.class);
            Method setDynamic = managerClass.getMethod("setDynamicShortcuts", List.class);

            Object icon = createIcon.invoke(null, context, R.mipmap.ic_launcher);
            List<Object> shortcuts = new ArrayList<Object>();
            shortcuts.add(build(context, builderClass, shortLabel, longLabel, setIntent, setIcon, build,
                    icon, "add_income", R.string.shortcut_income, R.string.shortcut_income_long,
                    MainActivity.OPEN_ADD_INCOME, true));
            shortcuts.add(build(context, builderClass, shortLabel, longLabel, setIntent, setIcon, build,
                    icon, "add_event", R.string.shortcut_event, R.string.shortcut_event_long,
                    MainActivity.OPEN_ADD_EVENT, true));
            shortcuts.add(build(context, builderClass, shortLabel, longLabel, setIntent, setIcon, build,
                    icon, "today", R.string.shortcut_today, R.string.shortcut_today_long,
                    MainActivity.OPEN_ADD_TODAY, true));
            setDynamic.invoke(manager, shortcuts);
        } catch (Throwable ignored) {
        }
    }

    private static Object build(Context context, Class<?> builderClass, Method shortLabel,
                                Method longLabel, Method setIntent, Method setIcon, Method build,
                                Object icon, String id, int shortLabelRes, int longLabelRes,
                                String openAdd, boolean today) throws Exception {
        Object builder = builderClass.getConstructor(Context.class, String.class)
                .newInstance(context, id);
        shortLabel.invoke(builder, context.getString(shortLabelRes));
        longLabel.invoke(builder, context.getString(longLabelRes));
        setIcon.invoke(builder, icon);

        Intent intent = new Intent(Intent.ACTION_VIEW);
        intent.setClass(context, MainActivity.class);
        intent.putExtra(MainActivity.EXTRA_OPEN_ADD, openAdd);
        if (today) {
            intent.putExtra(EventReminderScheduler.EXTRA_DATE, CalendarDate.today().toDateStr());
        }
        setIntent.invoke(builder, intent);
        return build.invoke(builder);
    }
}
