package com.elegantcal.app.local;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.text.TextUtils;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;

public class EventReminderReceiver extends BroadcastReceiver {
    public static final String CHANNEL_ID = "event_reminders";

    @Override
    public void onReceive(Context context, Intent intent) {
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;

        createChannel(context, nm);

        int id = intent.getIntExtra(EventReminderScheduler.EXTRA_EVENT_ID, 0);
        String title = intent.getStringExtra(EventReminderScheduler.EXTRA_TITLE);
        String date = intent.getStringExtra(EventReminderScheduler.EXTRA_DATE);
        String time = intent.getStringExtra(EventReminderScheduler.EXTRA_TIME);
        String desc = intent.getStringExtra(EventReminderScheduler.EXTRA_DESC);

        Intent open = new Intent(context, MainActivity.class);
        open.putExtra(EventReminderScheduler.EXTRA_DATE, date);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }
        PendingIntent contentIntent = PendingIntent.getActivity(context, id, open, flags);

        String text = date == null ? "" : date;
        if (!TextUtils.isEmpty(time)) text = text + " · " + time;
        if (!TextUtils.isEmpty(desc)) text = text + " · " + desc;

        Notification.Builder builder = new Notification.Builder(context);
        if (Build.VERSION.SDK_INT >= 26) {
            try {
                builder.getClass().getMethod("setChannelId", String.class).invoke(builder, CHANNEL_ID);
            } catch (Exception ignored) {
            }
        }
        builder.setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(TextUtils.isEmpty(title) ? context.getString(R.string.reminder_default_title) : title)
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setAutoCancel(true)
                .setContentIntent(contentIntent);
        if (Build.VERSION.SDK_INT < 26) {
            builder.setPriority(Notification.PRIORITY_HIGH);
        }

        nm.notify(id <= 0 ? 1 : id, builder.build());
    }

    private static void createChannel(Context context, NotificationManager nm) {
        if (Build.VERSION.SDK_INT < 26) return;
        try {
            Class<?> channelClass = Class.forName("android.app.NotificationChannel");
            Constructor<?> ctor = channelClass.getConstructor(String.class, CharSequence.class, int.class);
            Object channel = ctor.newInstance(CHANNEL_ID, context.getString(R.string.reminder_channel_name), 4);
            Method setDescription = channelClass.getMethod("setDescription", String.class);
            setDescription.invoke(channel, context.getString(R.string.reminder_channel_desc));
            Method create = NotificationManager.class.getMethod("createNotificationChannel", channelClass);
            create.invoke(nm, channel);
        } catch (Exception ignored) {
        }
    }
}
