package com.elegantcal.app.local;

import android.app.Activity;
import android.content.ClipData;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.net.Uri;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.text.DecimalFormat;

public class MonthlySummarySharer {

    private static final DecimalFormat FMT = new DecimalFormat("#,##0.##");

    public static String buildText(String monthLabel, double total, double firstHalf,
                                   double secondHalf, int earningDays) {
        double average = earningDays > 0 ? total / earningDays : 0;
        return "Elegant Calendar - " + monthLabel + "\n"
                + "Month total: " + FMT.format(total) + "\n"
                + "1-15: " + FMT.format(firstHalf) + "\n"
                + "16-end: " + FMT.format(secondHalf) + "\n"
                + "Earning days: " + earningDays + "\n"
                + "Average per earning day: " + FMT.format(average);
    }

    public static void shareText(Activity activity, String text, String subject) {
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/plain");
        send.putExtra(Intent.EXTRA_SUBJECT, subject);
        send.putExtra(Intent.EXTRA_TEXT, text);
        activity.startActivity(Intent.createChooser(send, "Share monthly summary"));
    }

    public static void shareImage(Activity activity, String monthLabel, double total,
                                  double firstHalf, double secondHalf, int earningDays,
                                  boolean dark, int accent) {
        try {
            File dir = new File(activity.getCacheDir(), "share");
            if (!dir.exists() && !dir.mkdirs()) throw new IllegalStateException("No cache dir");
            File file = new File(dir, "month-summary.png");

            Bitmap bitmap = render(monthLabel, total, firstHalf, secondHalf, earningDays, dark, accent);
            FileOutputStream out = new FileOutputStream(file);
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out);
            out.close();
            bitmap.recycle();

            Uri uri = Uri.parse("content://" + SummaryShareProvider.AUTHORITY + "/" + file.getName());
            String text = buildText(monthLabel, total, firstHalf, secondHalf, earningDays);
            Intent send = new Intent(Intent.ACTION_SEND);
            send.setType("image/png");
            send.putExtra(Intent.EXTRA_SUBJECT, "Elegant Calendar - " + monthLabel);
            send.putExtra(Intent.EXTRA_TEXT, text);
            send.putExtra(Intent.EXTRA_STREAM, uri);
            send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            send.setClipData(ClipData.newUri(activity.getContentResolver(), "Monthly summary", uri));
            activity.startActivity(Intent.createChooser(send, "Share monthly summary"));
        } catch (Exception e) {
            Toast.makeText(activity, "Could not create share image", Toast.LENGTH_SHORT).show();
        }
    }

    private static Bitmap render(String monthLabel, double total, double firstHalf,
                                 double secondHalf, int earningDays, boolean dark, int accent) {
        int w = 1080;
        int h = 1350;
        Bitmap bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);

        int bgTop = dark ? 0xff0d0f14 : 0xfff8fafc;
        int bgBottom = dark ? 0xff171b26 : 0xffeeeef6;
        int card = dark ? 0xff161b26 : 0xffffffff;
        int stroke = dark ? 0xff2a3140 : 0xffe2e8f0;
        int text = dark ? 0xfff1f5f9 : 0xff0f172a;
        int soft = dark ? 0xff94a3b8 : 0xff64748b;

        Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        bgPaint.setShader(new LinearGradient(0, 0, 0, h, bgTop, bgBottom, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, bgPaint);

        Paint accentPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        accentPaint.setColor(accent);
        canvas.drawRoundRect(96, 74, 176, 88, 7, 7, accentPaint);

        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        paint.setTextSize(30);
        paint.setColor(soft);
        canvas.drawText("ELEGANT CALENDAR", 96, 140, paint);

        paint.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        paint.setTextSize(70);
        paint.setColor(text);
        canvas.drawText(monthLabel, 96, 245, paint);

        paint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        paint.setTextSize(28);
        paint.setColor(soft);
        canvas.drawText("MONTH TOTAL", 96, 352, paint);

        paint.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        paint.setTextSize(108);
        paint.setColor(accent);
        canvas.drawText(FMT.format(total), 96, 470, paint);

        Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        line.setColor(stroke);
        line.setStrokeWidth(2);
        canvas.drawLine(96, 532, w - 96, 532, line);

        float gap = 32;
        float cardWidth = (w - 192 - gap) / 2f;
        drawCard(canvas, 96, 592, 96 + cardWidth, 802, card, stroke);
        drawCard(canvas, 96 + cardWidth + gap, 592, w - 96, 802, card, stroke);

        paint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        paint.setTextSize(28);
        paint.setColor(soft);
        canvas.drawText("1-15", 132, 654, paint);
        canvas.drawText("16-END", 136 + cardWidth, 654, paint);

        paint.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        paint.setTextSize(54);
        paint.setColor(text);
        canvas.drawText(FMT.format(firstHalf), 132, 742, paint);
        canvas.drawText(FMT.format(secondHalf), 136 + cardWidth, 742, paint);

        double average = earningDays > 0 ? total / earningDays : 0;
        paint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        paint.setTextSize(28);
        paint.setColor(soft);
        canvas.drawText("EARNING DAYS", 96, 900, paint);
        canvas.drawText("AVERAGE / DAY", 96 + cardWidth + gap, 900, paint);

        paint.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        paint.setTextSize(48);
        paint.setColor(text);
        canvas.drawText(String.valueOf(earningDays), 96, 960, paint);
        canvas.drawText(FMT.format(average), 96 + cardWidth + gap, 960, paint);

        paint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        paint.setTextSize(26);
        paint.setColor(soft);
        canvas.drawText("Shared from Elegant Calendar", 96, 1240, paint);

        return bitmap;
    }

    private static void drawCard(Canvas canvas, float left, float top, float right, float bottom,
                                 int color, int strokeColor) {
        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        fill.setColor(color);
        canvas.drawRoundRect(left, top, right, bottom, 28, 28, fill);

        Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(2);
        stroke.setColor(strokeColor);
        canvas.drawRoundRect(left, top, right, bottom, 28, 28, stroke);
    }
}
