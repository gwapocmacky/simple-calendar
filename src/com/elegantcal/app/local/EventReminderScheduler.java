package com.elegantcal.app.local;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class EventReminderScheduler {
    public static final String EXTRA_EVENT_ID = "event_id";
    public static final String EXTRA_TITLE = "event_title";
    public static final String EXTRA_DATE = "event_date";
    public static final String EXTRA_TIME = "event_time";
    public static final String EXTRA_DESC = "event_desc";

    public static void schedule(Context context, Event event) {
        if (event == null || event.id <= 0) return;
        int[] hm = parseTime(event.time);
        if (hm == null) return;

        CalendarDate date = CalendarDate.fromDateStr(event.dateStr);
        Calendar cal = Calendar.getInstance();
        cal.set(date.year, date.month, date.day, hm[0], hm[1], 0);
        cal.set(Calendar.MILLISECOND, 0);
        long trigger = cal.getTimeInMillis();
        if (trigger <= System.currentTimeMillis()) return;

        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        PendingIntent pi = pendingIntent(context, event, PendingIntent.FLAG_UPDATE_CURRENT);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pi);
        } else {
            am.set(AlarmManager.RTC_WAKEUP, trigger, pi);
        }
    }

    public static void cancel(Context context, Event event) {
        if (event == null || event.id <= 0) return;
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        PendingIntent pi = pendingIntent(context, event, PendingIntent.FLAG_UPDATE_CURRENT);
        am.cancel(pi);
        pi.cancel();
    }

    public static void rescheduleAll(Context context, CalendarDbHelper db) {
        List<Event> events = db.getEventsFromDate(CalendarDate.today().toDateStr());
        for (Event event : events) schedule(context, event);
    }

    private static PendingIntent pendingIntent(Context context, Event event, int baseFlags) {
        Intent intent = new Intent(context, EventReminderReceiver.class);
        intent.putExtra(EXTRA_EVENT_ID, (int) event.id);
        intent.putExtra(EXTRA_TITLE, event.title);
        intent.putExtra(EXTRA_DATE, event.dateStr);
        intent.putExtra(EXTRA_TIME, event.time);
        intent.putExtra(EXTRA_DESC, event.description);
        int flags = baseFlags;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }
        return PendingIntent.getBroadcast(context, (int) (event.id & 0x7fffffff), intent, flags);
    }

    public static int[] parseTime(String s) {
        if (s == null) return null;
        String t = s.trim().toUpperCase(Locale.US);
        if (t.isEmpty() || t.equals("ALL DAY")) return null;
        Matcher m = Pattern.compile("^(\\d{1,2}):(\\d{2})\\s*(AM|PM)?$").matcher(t);
        if (!m.matches()) return null;
        try {
            int h = Integer.parseInt(m.group(1));
            int min = Integer.parseInt(m.group(2));
            String ap = m.group(3);
            if (ap != null) {
                if (h == 12) h = 0;
                if ("PM".equals(ap)) h += 12;
            }
            if (h < 0 || h > 23 || min < 0 || min > 59) return null;
            return new int[]{h, min};
        } catch (Exception e) {
            return null;
        }
    }
}
