package com.elegantcal.app.local;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.DecimalFormat;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class MonthView extends LinearLayout {
    private static final long DOUBLE_TAP_DELAY = 350;

    public interface OnDayClickListener {
        void onDayClick(CalendarDate date);
    }
    public interface OnDayLongClickListener {
        void onDayLongClick(CalendarDate date);
    }
    public interface OnDayDoubleTapListener {
        void onDayDoubleTap(CalendarDate date);
    }

    private CalendarDate currentMonth;
    private CalendarDate selectedDay;
    private CalendarDate today;

    private Map<String, List<String>> eventColorsByDate = new HashMap<String, List<String>>();
    private Map<String, Double> incomeByDate = new HashMap<String, Double>();

    private OnDayClickListener clickListener;
    private OnDayLongClickListener longClickListener;
    private OnDayDoubleTapListener doubleTapListener;

    private long lastTapTime = 0;
    private CalendarDate lastTapDay = null;

    private boolean isDark = true;
    private boolean privacyMode;
    private boolean compactMode;
    private int accentColor = 0xff7c6af7;
    private GradientDrawable todayBg;
    private final Handler animHandler = new Handler(Looper.getMainLooper());
    private int hue = 0;
    private final Runnable animateToday = new Runnable() {
        @Override
        public void run() {
            if (todayBg != null) {
                hue = (hue + 6) % 360;
                int stroke = Color.HSVToColor(new float[]{hue, isDark ? 0.75f : 0.55f, isDark ? 0.95f : 0.85f});
                int fill = Color.HSVToColor(isDark ? 90 : 55, new float[]{hue, isDark ? 0.45f : 0.35f, isDark ? 0.40f : 1.0f});
                todayBg.setColor(fill);
                todayBg.setStroke(Math.max(2, (int) (1.5f * getContext().getResources().getDisplayMetrics().density)), stroke);
            }
            animHandler.postDelayed(this, 80);
        }
    };

    private final DecimalFormat numFormat = new DecimalFormat("#,##0.##");

    public MonthView(Context context) {
        super(context);
        init();
    }

    public MonthView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        setOrientation(VERTICAL);
    }

    public void setDarkMode(boolean dark, int accent) {
        this.isDark = dark;
        this.accentColor = accent;
        rebuild();
    }

    private int color(int res) {
        return getContext().getResources().getColor(res);
    }

    public void setMonth(CalendarDate c) {
        this.currentMonth = c;
        rebuild();
    }

    public void setSelected(CalendarDate d) {
        this.selectedDay = d;
        rebuild();
    }

    public void setToday(CalendarDate t) {
        this.today = t;
        rebuild();
    }

    public void setData(Map<String, List<String>> events, Map<String, Double> income) {
        this.eventColorsByDate = (events == null) ? new HashMap<String, List<String>>() : events;
        this.incomeByDate = (income == null) ? new HashMap<String, Double>() : income;
        rebuild();
    }

    public void setPrivacyMode(boolean privacy) {
        if (this.privacyMode == privacy) return;
        this.privacyMode = privacy;
        rebuild();
    }

    public void setCompactMode(boolean compact) {
        if (this.compactMode == compact) return;
        this.compactMode = compact;
        rebuild();
    }

    public void setClickListener(OnDayClickListener l) { this.clickListener = l; }
    public void setLongClickListener(OnDayLongClickListener l) { this.longClickListener = l; }
    public void setDoubleTapListener(OnDayDoubleTapListener l) { this.doubleTapListener = l; }

    private void rebuild() {
        animHandler.removeCallbacks(animateToday);
        todayBg = null;
        removeAllViews();
        if (currentMonth == null) return;

        Context ctx = getContext();
        float density = ctx.getResources().getDisplayMetrics().density;

        int textColor = isDark ? 0xfff1f5f9 : 0xff0f172a;
        int mutedColor = color(isDark ? R.color.muted_dark : R.color.muted_light);
        int dividerColor = isDark ? 0xFF3A4256 : color(R.color.divider_light);

        // Weekday header row
        LinearLayout header = new LinearLayout(ctx);
        header.setOrientation(HORIZONTAL);
        header.setLayoutParams(new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        header.setPadding((int) (4 * density), (int) ((compactMode ? 4 : 6) * density),
                (int) (4 * density), (int) ((compactMode ? 6 : 10) * density));

        String[] days = {"Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"};
        for (int i = 0; i < 7; i++) {
            TextView tv = new TextView(ctx);
            tv.setText(days[i]);
            tv.setGravity(Gravity.CENTER);
            tv.setTextSize(11);
            tv.setTypeface(null, Typeface.BOLD);
            tv.setTextColor((i == 0 || i == 6) ? accentColor : mutedColor);
            tv.setLayoutParams(new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
            header.addView(tv);
        }
        addView(header);

        // Header divider
        View hLine = new View(ctx);
        hLine.setBackgroundColor(dividerColor);
        LayoutParams hLineLp = new LayoutParams(LayoutParams.MATCH_PARENT, Math.max(1, (int) density));
        hLineLp.setMargins(0, 0, 0, 0);
        hLine.setLayoutParams(hLineLp);
        addView(hLine);

        int totalDays = currentMonth.daysInMonth();
        int firstDay = currentMonth.firstDayOfWeek(); // 0 to 6
        int totalCells = firstDay + totalDays;
        int rows = (totalCells + 6) / 7;

        int cellMinHeight = (int) ((compactMode ? 42 : 60) * density);
        int idx = 0;

        for (int r = 0; r < rows; r++) {
            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(HORIZONTAL);
            row.setLayoutParams(new LayoutParams(LayoutParams.MATCH_PARENT, cellMinHeight));

            for (int c = 0; c < 7; c++) {
                if (idx < firstDay || idx >= firstDay + totalDays) {
                    View empty = new View(ctx);
                    empty.setLayoutParams(new LayoutParams(0, LayoutParams.MATCH_PARENT, 1f));
                    empty.setBackgroundColor(isDark ? 0xFF141821 : 0xFFF8FAFC);
                    row.addView(empty);
                } else {
                    int dayNum = idx - firstDay + 1;
                    View cell = createDayCell(ctx, dayNum, density);
                    row.addView(cell);
                }
                if (c < 6) {
                    View vDiv = new View(ctx);
                    vDiv.setLayoutParams(new LayoutParams(Math.max(1, (int) density), LayoutParams.MATCH_PARENT));
                    vDiv.setBackgroundColor(dividerColor);
                    row.addView(vDiv);
                }
                idx++;
            }
            addView(row);
            if (r < rows - 1) {
                View rDiv = new View(ctx);
                rDiv.setLayoutParams(new LayoutParams(LayoutParams.MATCH_PARENT, Math.max(1, (int) density)));
                rDiv.setBackgroundColor(dividerColor);
                addView(rDiv);
            }
        }
    }

    private View createDayCell(final Context ctx, final int dayNum, float density) {
        final CalendarDate date = new CalendarDate(currentMonth.year, currentMonth.month, dayNum);
        final String dateKey = date.toDateStr();

        boolean isSel = (selectedDay != null && selectedDay.isSameDay(date));
        boolean isTod = (today != null && today.isSameDay(date));

        Double income = incomeByDate.get(dateKey);
        List<String> eventColors = eventColorsByDate.get(dateKey);

        LinearLayout cell = new LinearLayout(ctx);
        cell.setOrientation(VERTICAL);
        cell.setGravity(Gravity.CENTER_HORIZONTAL | Gravity.TOP);
        cell.setLayoutParams(new LayoutParams(0, LayoutParams.MATCH_PARENT, 1f));
        cell.setPadding((int) (2 * density), (int) ((compactMode ? 3 : 6) * density),
                (int) (2 * density), (int) ((compactMode ? 2 : 4) * density));
        cell.setMinimumHeight((int) ((compactMode ? 36 : 56) * density));
        String description = dateKey
                + (!privacyMode && income != null ? ", earnings " + income : "")
                + (eventColors != null && !eventColors.isEmpty() ? ", " + eventColors.size() + " events" : "");
        cell.setContentDescription(description);

        // Flat grid style (option 1) with clear selected/today states
        int baseBg = isDark ? 0xFF141821 : 0xFFF8FAFC;
        if (isSel) {
            GradientDrawable bg = new GradientDrawable();
            bg.setShape(GradientDrawable.RECTANGLE);
            bg.setCornerRadius(10 * density);
            bg.setColor(isDark ? 0xFF2A225A : 0xFFEDE9FE);
            bg.setStroke((int) (1.5f * density), accentColor);
            cell.setBackground(bg);
        } else if (isTod) {
            GradientDrawable bg = new GradientDrawable();
            bg.setShape(GradientDrawable.RECTANGLE);
            bg.setCornerRadius(10 * density);
            bg.setColor(isDark ? 0xFF20283A : 0xFFDBEAFE);
            bg.setStroke(Math.max(1, (int) density), isDark ? 0xFF60A5FA : 0xFF3B82F6);
            todayBg = bg;
            animHandler.removeCallbacks(animateToday);
            animHandler.post(animateToday);
            cell.setBackground(bg);
        } else {
            cell.setBackgroundColor(baseBg);
        }

        // Day Number TextView
        TextView tvDay = new TextView(ctx);
        tvDay.setText(String.valueOf(dayNum));
        tvDay.setTextSize(compactMode ? 13 : 14);
        tvDay.setTypeface(null, (isTod || isSel) ? Typeface.BOLD : Typeface.NORMAL);

        if (isSel) {
            tvDay.setTextColor(isDark ? 0xFFE9D5FF : accentColor);
        } else if (isTod) {
            tvDay.setTextColor(isDark ? 0xFFBFDBFE : 0xFF1D4ED8);
        } else {
            tvDay.setTextColor(isDark ? 0xfff1f5f9 : 0xff0f172a);
        }
        cell.addView(tvDay);

        // Event dots row (if any)
        if (eventColors != null && !eventColors.isEmpty()) {
            LinearLayout dotRow = new LinearLayout(ctx);
            dotRow.setOrientation(HORIZONTAL);
            dotRow.setGravity(Gravity.CENTER);
            dotRow.setLayoutParams(new LayoutParams(LayoutParams.WRAP_CONTENT,
                    (int) ((compactMode ? 4 : 5) * density)));
            dotRow.setPadding(0, (int) (1 * density), 0, 0);

            int maxDots = Math.min(eventColors.size(), compactMode ? 3 : 4);
            for (int i = 0; i < maxDots; i++) {
                View dot = new View(ctx);
                int dotSize = (int) (4 * density);
                LayoutParams dlp = new LayoutParams(dotSize, dotSize);
                dlp.setMargins((int) (1 * density), 0, (int) (1 * density), 0);
                dot.setLayoutParams(dlp);

                GradientDrawable dotBg = new GradientDrawable();
                dotBg.setShape(GradientDrawable.OVAL);
                int c = 0xff7c6af7;
                try {
                    c = Color.parseColor(eventColors.get(i));
                } catch (Exception ignored) {}
                dotBg.setColor(c);
                dot.setBackground(dotBg);

                dotRow.addView(dot);
            }
            cell.addView(dotRow);
        }

        // Income badge (if any)
        if (income != null && income > 0) {
            TextView tvIncome = new TextView(ctx);
            tvIncome.setText(formatIncome(income));
            tvIncome.setTextSize(TypedValue.COMPLEX_UNIT_SP, compactMode ? 8 : 9);
            tvIncome.setTypeface(null, Typeface.BOLD);
            tvIncome.setTextColor(color(isDark ? R.color.income_light_text : R.color.income_dark_text));
            tvIncome.setGravity(Gravity.CENTER);
            tvIncome.setSingleLine(true);
            tvIncome.setEllipsize(TextUtils.TruncateAt.END);
            tvIncome.setMaxWidth((int) ((compactMode ? 38 : 44) * density));
            tvIncome.setPadding((int) (2 * density), (int) (1 * density), (int) (2 * density), (int) (1 * density));
            GradientDrawable incomeBg = new GradientDrawable();
            incomeBg.setShape(GradientDrawable.RECTANGLE);
            incomeBg.setCornerRadius(6 * density);
            incomeBg.setColor(color(isDark ? R.color.income_stroke_dark : R.color.income_stroke_light));
            incomeBg.setAlpha(isDark ? 70 : 120);
            tvIncome.setBackground(incomeBg);

            LayoutParams ilp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            ilp.setMargins(0, (int) (2 * density), 0, 0);
            cell.addView(tvIncome, ilp);
        }

        // Click / Double tap / Long click listener
        cell.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                long now = System.currentTimeMillis();
                if (lastTapDay != null && lastTapDay.isSameDay(date) && (now - lastTapTime < DOUBLE_TAP_DELAY)) {
                    if (doubleTapListener != null) {
                        doubleTapListener.onDayDoubleTap(date);
                    }
                    lastTapTime = 0;
                    lastTapDay = null;
                } else {
                    lastTapTime = now;
                    lastTapDay = date;
                    if (clickListener != null) {
                        clickListener.onDayClick(date);
                    }
                }
            }
        });

        cell.setOnLongClickListener(new OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                if (longClickListener != null) {
                    longClickListener.onDayLongClick(date);
                    return true;
                }
                return false;
            }
        });

        return cell;
    }

    private String formatIncome(double value) {
        if (privacyMode) return "+•••";
        double abs = Math.abs(value);
        if (abs >= 1000000) {
            return String.format("+%.1fM", value / 1000000).replace(".0", "");
        }
        if (abs >= 10000) {
            return String.format("+%.1fk", value / 1000).replace(".0", "");
        }
        return "+" + numFormat.format(value);
    }

    @Override
    protected void onDetachedFromWindow() {
        animHandler.removeCallbacks(animateToday);
        super.onDetachedFromWindow();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (todayBg != null) {
            animHandler.removeCallbacks(animateToday);
            animHandler.post(animateToday);
        }
    }
}
