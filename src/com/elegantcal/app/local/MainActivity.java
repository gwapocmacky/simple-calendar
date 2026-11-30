package com.elegantcal.app.local;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextWatcher;
import android.text.method.PasswordTransformationMethod;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewTreeObserver;
import android.view.Window;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.DecimalFormat;
import java.util.List;
import java.util.Map;

public class MainActivity extends Activity {

    public static final String EXTRA_OPEN_ADD = "open_add";
    public static final String OPEN_ADD_INCOME = "income";
    public static final String OPEN_ADD_EVENT = "event";
    public static final String OPEN_ADD_TODAY = "today";

    private CalendarDbHelper dbHelper;
    private Prefs prefs;

    private CalendarDate currentMonth;
    private CalendarDate selectedDay;
    private CalendarDate today;

    // Views
    private FrameLayout mainRoot;
    private ScrollView mainScroll;
    private LinearLayout topBar;
    private TextView tvMonthHeader;
    private Button btnPrevMonth;
    private Button btnNextMonth;
    private Button btnThemeToggle;
    private Button btnToday;

    private LinearLayout cardMonthSummary;
    private TextView tvMonthTotalLabel;
    private TextView tvMonthTotalValue;
    private Button btnShareMonth;
    private Button btnPrivacyToggle;
    private Button btnCalendarDensity;
    private TextView tvHalf1Title;
    private TextView tvHalf1Label;
    private TextView tvHalf2Label;
    private TextView tvHalf2Title;
    private View viewMonthHalf1Bar;
    private View viewMonthHalf2Bar;
    private View containerMonthSplitBar;
    private View containerMonthSplitLabels;

    private LinearLayout cardCalendar;
    private FrameLayout monthViewContainer;
    private MonthView monthView;

    private TextView tvSelectedDateTitle;
    private Button btnAddEventMain;
    private Button btnCopyYesterday;
    private LinearLayout containerDailyIncome;
    private LinearLayout containerEvents;
    private TextView tvEmptyDay;
    private LinearLayout emptyActions;
    private Button btnEmptyAddIncome;
    private Button btnEmptyAddEvent;

    private Button fabAdd;
    private static final int FAB_ACTION_SETTINGS = 0x10000001;
    private static final int FAB_ACTION_MOVE = 0x10000002;
    private final Handler fabHideHandler = new Handler(Looper.getMainLooper());
    private final Runnable showFabRunnable = new Runnable() {
        @Override
        public void run() {
            if (appUnlocked && lockOverlay == null) {
                fabAdd.setVisibility(View.VISIBLE);
            }
        }
    };
    private int lastScrollY = -1;

    private float fabDownRawX;
    private float fabDownRawY;
    private int fabStartLeft;
    private int fabStartTop;
    private boolean fabDragging;
    private int fabTouchSlop;

    private long lastHeaderTap = 0;

    private double monthTotal;
    private double monthFirstHalf;
    private double monthSecondHalf;
    private int monthEarningDays;

    private boolean appUnlocked = true;
    private View lockOverlay;
    private Intent pendingLockedIntent;
    private CancellationSignal fingerprintSignal;

    private final DecimalFormat numFormat = new DecimalFormat("#,##0.##");

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        dbHelper = new CalendarDbHelper(this);
        prefs = new Prefs(this);
        appUnlocked = !(prefs.isAppLockEnabled() && prefs.hasPin());
        EventReminderScheduler.rescheduleAll(this, dbHelper);

        today = CalendarDate.today();
        currentMonth = CalendarDate.today();
        selectedDay = CalendarDate.today();

        initViews();
        setupListeners();
        applyTheme(prefs.isDarkMode());

        renderCalendar();
        renderDayDetails();
        if (appUnlocked) {
            handleIntent(getIntent());
        } else {
            pendingLockedIntent = getIntent();
        }
        try { SummaryWidgetProvider.updateAll(this); } catch (Exception ignored) {}
        ShortcutHelper.ensureShortcuts(this);
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (!appUnlocked) showLockOverlayIfNeeded();
        restoreFabIfUnlocked();
    }

    @Override
    protected void onResume() {
        super.onResume();
        restoreFabIfUnlocked();
    }

    private void restoreFabIfUnlocked() {
        if (fabAdd != null && appUnlocked && lockScreenGone()) {
            fabAdd.setVisibility(View.VISIBLE);
        }
    }

    private boolean lockScreenGone() {
        return lockOverlay == null || lockOverlay.getParent() == null;
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (appUnlocked) {
            handleIntent(intent);
        } else {
            pendingLockedIntent = intent;
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        try { SummaryWidgetProvider.updateAll(this); } catch (Exception ignored) {}
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (prefs != null && prefs.isAppLockEnabled() && prefs.hasPin()
                && !isChangingConfigurations()) {
            appUnlocked = false;
        }
    }

    @Override
    protected void onDestroy() {
        fabHideHandler.removeCallbacks(showFabRunnable);
        if (fingerprintSignal != null) {
            fingerprintSignal.cancel();
            fingerprintSignal = null;
        }
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        if (lockOverlay != null && lockOverlay.getParent() != null) {
            moveTaskToBack(true);
            return;
        }
        super.onBackPressed();
    }

    private void handleIntent(Intent intent) {
        if (intent == null) return;
        String dateStr = intent.getStringExtra(EventReminderScheduler.EXTRA_DATE);
        if (dateStr != null && !dateStr.trim().isEmpty()) {
            CalendarDate date = CalendarDate.fromDateStr(dateStr);
            selectedDay = date;
            currentMonth = date;
            monthView.setMonth(currentMonth);
            monthView.setSelected(selectedDay);
            renderCalendar();
            renderDayDetails();
        }
        String openAdd = intent.getStringExtra(EXTRA_OPEN_ADD);
        if (OPEN_ADD_TODAY.equals(openAdd)) {
            today = CalendarDate.today();
            currentMonth = CalendarDate.today();
            selectedDay = CalendarDate.today();
            monthView.setMonth(currentMonth);
            monthView.setSelected(selectedDay);
            monthView.setToday(today);
            renderCalendar();
            renderDayDetails();
        } else if (OPEN_ADD_INCOME.equals(openAdd)) {
            showAddIncomeDialog();
        } else if (OPEN_ADD_EVENT.equals(openAdd)) {
            showAddEventDialog(null);
        }
        intent.removeExtra(EXTRA_OPEN_ADD);
        intent.removeExtra(EventReminderScheduler.EXTRA_DATE);
    }

    private void ensureNotificationPermission() {
        String permission = "android.permission.POST_NOTIFICATIONS";
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(permission) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{permission}, 1001);
        }
    }

    private void initViews() {
        mainRoot = (FrameLayout) findViewById(R.id.main_root);
        mainScroll = (ScrollView) findViewById(R.id.main_scroll);
        topBar = (LinearLayout) findViewById(R.id.top_bar);
        tvMonthHeader = (TextView) findViewById(R.id.tv_month_header);
        btnPrevMonth = (Button) findViewById(R.id.btn_prev_month);
        btnNextMonth = (Button) findViewById(R.id.btn_next_month);
        btnThemeToggle = (Button) findViewById(R.id.btn_theme_toggle);
        btnToday = (Button) findViewById(R.id.btn_today);

        cardMonthSummary = (LinearLayout) findViewById(R.id.card_month_summary);
        tvMonthTotalLabel = (TextView) findViewById(R.id.tv_month_total_label);
        tvMonthTotalValue = (TextView) findViewById(R.id.tv_month_total_value);
        btnShareMonth = (Button) findViewById(R.id.btn_share_month);
        btnPrivacyToggle = (Button) findViewById(R.id.btn_privacy_toggle);
        btnCalendarDensity = (Button) findViewById(R.id.btn_calendar_density);
        tvHalf1Title = (TextView) findViewById(R.id.tv_half1_title);
        tvHalf1Label = (TextView) findViewById(R.id.tv_half1_label);
        tvHalf2Label = (TextView) findViewById(R.id.tv_half2_label);
        tvHalf2Title = (TextView) findViewById(R.id.tv_half2_title);
        viewMonthHalf1Bar = findViewById(R.id.view_month_half1_bar);
        viewMonthHalf2Bar = findViewById(R.id.view_month_half2_bar);
        containerMonthSplitBar = findViewById(R.id.container_month_split_bar);
        containerMonthSplitLabels = findViewById(R.id.container_month_split_labels);

        cardCalendar = (LinearLayout) findViewById(R.id.card_calendar);
        monthViewContainer = (FrameLayout) findViewById(R.id.month_view_container);

        monthView = new MonthView(this);
        monthView.setCompactMode(prefs.isCompactCalendar());
        monthView.setPrivacyMode(prefs.isPrivacyMode());
        monthView.setMonth(currentMonth);
        monthView.setSelected(selectedDay);
        monthView.setToday(today);
        monthViewContainer.addView(monthView);

        tvSelectedDateTitle = (TextView) findViewById(R.id.tv_selected_date_title);
        btnAddEventMain = (Button) findViewById(R.id.btn_add_event_main);
        btnCopyYesterday = (Button) findViewById(R.id.btn_copy_yesterday);
        containerDailyIncome = (LinearLayout) findViewById(R.id.container_daily_income);
        containerEvents = (LinearLayout) findViewById(R.id.container_events);
        tvEmptyDay = (TextView) findViewById(R.id.tv_empty_day);
        emptyActions = (LinearLayout) findViewById(R.id.empty_actions);
        btnEmptyAddIncome = (Button) findViewById(R.id.btn_empty_add_income);
        btnEmptyAddEvent = (Button) findViewById(R.id.btn_empty_add_event);

        fabAdd = (Button) findViewById(R.id.fab_add);
        fabTouchSlop = ViewConfiguration.get(this).getScaledTouchSlop();
        setupFabAccessibility();
    }

    private void setupListeners() {
        btnPrevMonth.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                currentMonth = currentMonth.plusMonths(-1);
                monthView.setMonth(currentMonth);
                renderCalendar();
            }
        });

        btnNextMonth.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                currentMonth = currentMonth.plusMonths(1);
                monthView.setMonth(currentMonth);
                renderCalendar();
            }
        });

        btnToday.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                today = CalendarDate.today();
                currentMonth = CalendarDate.today();
                selectedDay = CalendarDate.today();
                monthView.setMonth(currentMonth);
                monthView.setSelected(selectedDay);
                monthView.setToday(today);
                renderCalendar();
                renderDayDetails();
            }
        });

        btnThemeToggle.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                boolean newDark = !prefs.isDarkMode();
                prefs.setDarkMode(newDark);
                applyTheme(newDark);
                renderDayDetails();
            }
        });

        btnShareMonth.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showShareDialog();
            }
        });

        btnPrivacyToggle.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                prefs.setPrivacyMode(!prefs.isPrivacyMode());
                renderCalendar();
                renderDayDetails();
                try { SummaryWidgetProvider.updateAll(MainActivity.this); } catch (Exception ignored) {}
            }
        });

        btnCalendarDensity.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                prefs.setCompactCalendar(!prefs.isCompactCalendar());
                monthView.setCompactMode(prefs.isCompactCalendar());
                renderCalendar();
            }
        });

        // Double tap on Month Header opens Color Wheel picker
        tvMonthHeader.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                long now = System.currentTimeMillis();
                if (now - lastHeaderTap < 400) {
                    showColorWheelDialog();
                }
                lastHeaderTap = now;
            }
        });

        monthView.setClickListener(new MonthView.OnDayClickListener() {
            @Override
            public void onDayClick(CalendarDate date) {
                selectedDay = date;
                monthView.setSelected(selectedDay);
                renderDayDetails();
            }
        });

        monthView.setDoubleTapListener(new MonthView.OnDayDoubleTapListener() {
            @Override
            public void onDayDoubleTap(CalendarDate date) {
                selectedDay = date;
                monthView.setSelected(selectedDay);
                renderDayDetails();
                copyLastIncomeToSelectedDate();
            }
        });

        monthView.setLongClickListener(new MonthView.OnDayLongClickListener() {
            @Override
            public void onDayLongClick(final CalendarDate date) {
                selectedDay = date;
                monthView.setSelected(selectedDay);
                for (Event event : dbHelper.getEventsForDate(date.toDateStr())) {
                    EventReminderScheduler.cancel(MainActivity.this, event);
                }
                dbHelper.clearAllForDate(date.toDateStr());
                renderCalendar();
                renderDayDetails();
            }
        });

        btnAddEventMain.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showAddEventDialog(null);
            }
        });

        btnEmptyAddIncome.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showAddIncomeDialog();
            }
        });

        btnEmptyAddEvent.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showAddEventDialog(null);
            }
        });

        btnCopyYesterday.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                copyYesterdayIncome();
            }
        });

        mainScroll.getViewTreeObserver().addOnScrollChangedListener(new ViewTreeObserver.OnScrollChangedListener() {
            @Override
            public void onScrollChanged() {
                if (!appUnlocked) return;
                int y = mainScroll.getScrollY();
                if (lastScrollY == -1) {
                    lastScrollY = y;
                    return;
                }
                if (y == lastScrollY) return;
                lastScrollY = y;
                fabHideHandler.removeCallbacks(showFabRunnable);
                fabAdd.setVisibility(View.INVISIBLE);
                fabHideHandler.postDelayed(showFabRunnable, 550);
            }
        });

        fabAdd.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!appUnlocked) return;
                showAddIncomeDialog();
            }
        });

        fabAdd.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                if (!appUnlocked) return true;
                openSecretSettings();
                return true;
            }
        });

        fabAdd.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                if (!appUnlocked) return true;
                if (event.getAction() == MotionEvent.ACTION_DOWN) {
                    stopFabAnimation();
                    fabDragging = false;
                    fabDownRawX = event.getRawX();
                    fabDownRawY = event.getRawY();
                    int[] fabLoc = locationInRoot(fabAdd);
                    fabStartLeft = fabLoc[0];
                    fabStartTop = fabLoc[1];
                    return false;
                }

                if (event.getAction() == MotionEvent.ACTION_MOVE) {
                    float dx = event.getRawX() - fabDownRawX;
                    float dy = event.getRawY() - fabDownRawY;
                    if (!fabDragging && Math.sqrt(dx * dx + dy * dy) > fabTouchSlop) {
                        fabDragging = true;
                        fabAdd.setPressed(false);
                    }
                    if (fabDragging) {
                        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) fabAdd.getLayoutParams();
                        lp.gravity = Gravity.TOP | Gravity.START;
                        lp.leftMargin = clampFab(fabStartLeft + (int) dx, maxFabX());
                        lp.topMargin = clampFab(fabStartTop + (int) dy, maxFabY());
                        fabAdd.setLayoutParams(lp);
                        return true;
                    }
                    return false;
                }

                if (event.getAction() == MotionEvent.ACTION_UP || event.getAction() == MotionEvent.ACTION_CANCEL) {
                    if (fabDragging) {
                        snapFabToEdge();
                        fabDragging = false;
                        return true;
                    }
                }
                return false;
            }
        });

        applyFabPosition();
    }

    private void applyFabPosition() {
        final float xRatio = prefs.getFabXRatio();
        final float yRatio = prefs.getFabYRatio();
        mainRoot.post(new Runnable() {
            @Override
            public void run() {
                FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) fabAdd.getLayoutParams();
                int maxX = maxFabX();
                int maxY = maxFabY();
                if (xRatio < 0f || yRatio < 0f) {
                    int margin = (int) (20 * getResources().getDisplayMetrics().density);
                    lp.gravity = Gravity.BOTTOM | Gravity.END;
                    lp.leftMargin = margin;
                    lp.topMargin = margin;
                    lp.rightMargin = margin;
                    lp.bottomMargin = margin;
                    fabAdd.setLayoutParams(lp);
                    return;
                }
                if (maxX <= 0 || maxY <= 0) {
                    return;
                }
                lp.gravity = Gravity.TOP | Gravity.START;
                lp.leftMargin = clampFab((int) (xRatio * maxX), maxX);
                lp.topMargin = clampFab((int) (yRatio * maxY), maxY);
                lp.rightMargin = 0;
                lp.bottomMargin = 0;
                fabAdd.setLayoutParams(lp);
            }
        });
    }

    private void snapFabToEdge() {
        final FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) fabAdd.getLayoutParams();
        final int maxX = maxFabX();
        final int startLeft = lp.leftMargin;
        final int target = (startLeft + fabAdd.getWidth() / 2) <= maxX / 2 ? 0 : maxX;
        if (startLeft == target) {
            lp.leftMargin = target;
            fabAdd.setLayoutParams(lp);
            saveFabPosition();
            return;
        }
        fabAdd.animate().translationX(target - startLeft).setDuration(180).withEndAction(new Runnable() {
            @Override
            public void run() {
                FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) fabAdd.getLayoutParams();
                p.leftMargin = target;
                fabAdd.setTranslationX(0f);
                fabAdd.setLayoutParams(p);
                saveFabPosition();
            }
        }).start();
    }

    private void stopFabAnimation() {
        fabAdd.animate().cancel();
        float translation = fabAdd.getTranslationX();
        if (translation != 0f) {
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) fabAdd.getLayoutParams();
            lp.leftMargin = clampFab(lp.leftMargin + Math.round(translation), maxFabX());
            fabAdd.setTranslationX(0f);
            fabAdd.setLayoutParams(lp);
        }
    }

    private void saveFabPosition() {
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) fabAdd.getLayoutParams();
        int maxX = maxFabX();
        int maxY = maxFabY();
        float xRatio = maxX > 0 ? lp.leftMargin / (float) maxX : 0f;
        float yRatio = maxY > 0 ? lp.topMargin / (float) maxY : 0f;
        prefs.setFabPosition(Math.max(0f, Math.min(1f, xRatio)), Math.max(0f, Math.min(1f, yRatio)));
    }

    private int[] locationInRoot(View view) {
        int[] viewLoc = new int[2];
        int[] rootLoc = new int[2];
        view.getLocationOnScreen(viewLoc);
        mainRoot.getLocationOnScreen(rootLoc);
        return new int[]{viewLoc[0] - rootLoc[0], viewLoc[1] - rootLoc[1]};
    }

    private int maxFabX() {
        return Math.max(0, mainRoot.getWidth() - fabAdd.getWidth());
    }

    private int maxFabY() {
        return Math.max(0, mainRoot.getHeight() - fabAdd.getHeight());
    }

    private int clampFab(int value, int max) {
        if (value < 0) {
            return 0;
        }
        if (value > max) {
            return max;
        }
        return value;
    }

    private void showLockOverlayIfNeeded() {
        if (appUnlocked || prefs == null || !prefs.isAppLockEnabled() || !prefs.hasPin()) {
            appUnlocked = true;
            return;
        }
        if (lockOverlay != null && lockOverlay.getParent() != null) return;
        if (mainRoot == null) return;

        final boolean isDark = prefs.isDarkMode();
        final int bgColor = getResources().getColor(isDark ? R.color.bg_dark : R.color.bg_light);
        final int cardColor = getResources().getColor(isDark ? R.color.surface_dark : R.color.surface_light);
        final int textColor = getResources().getColor(isDark ? R.color.text_dark : R.color.text_light);
        final int textSoft = getResources().getColor(isDark ? R.color.text_soft_dark : R.color.text_soft_light);
        final int accent = prefs.getAccentColor();
        final float density = getResources().getDisplayMetrics().density;

        FrameLayout overlay = new FrameLayout(this);
        overlay.setBackgroundColor(bgColor);
        overlay.setClickable(true);
        overlay.setFocusable(true);
        overlay.setFocusableInTouchMode(true);
        overlay.setElevation(24 * density);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setPadding((int) (24 * density), (int) (26 * density),
                (int) (24 * density), (int) (26 * density));
        GradientDrawable boxBg = new GradientDrawable();
        boxBg.setShape(GradientDrawable.RECTANGLE);
        boxBg.setColor(cardColor);
        boxBg.setCornerRadius(22 * density);
        boxBg.setStroke((int) density, getResources().getColor(isDark
                ? R.color.card_stroke_dark : R.color.card_stroke_light));
        box.setBackground(boxBg);

        TextView badge = new TextView(this);
        badge.setText("PRIVATE CALENDAR");
        badge.setTextSize(10);
        badge.setTypeface(null, Typeface.BOLD);
        badge.setTextColor(accent);
        badge.setGravity(Gravity.CENTER);
        box.addView(badge);

        TextView title = new TextView(this);
        title.setText(R.string.app_locked);
        title.setTextSize(26);
        title.setTypeface(null, Typeface.BOLD);
        title.setTextColor(textColor);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, (int) (8 * density), 0, 0);
        box.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText(R.string.enter_pin);
        subtitle.setTextSize(13);
        subtitle.setTextColor(textSoft);
        subtitle.setGravity(Gravity.CENTER);
        subtitle.setPadding(0, (int) (4 * density), 0, (int) (18 * density));
        box.addView(subtitle);

        final TextView error = new TextView(this);
        error.setText(R.string.pin_error);
        error.setTextSize(12);
        error.setTypeface(null, Typeface.BOLD);
        error.setTextColor(getResources().getColor(R.color.danger));
        error.setGravity(Gravity.CENTER);
        error.setVisibility(View.GONE);
        error.setPadding(0, (int) (4 * density), 0, (int) (6 * density));

        final EditText pin = new EditText(this);
        pin.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        pin.setTransformationMethod(PasswordTransformationMethod.getInstance());
        pin.setSingleLine(true);
        pin.setMaxLines(1);
        pin.setTextSize(24);
        pin.setTextColor(textColor);
        pin.setGravity(Gravity.CENTER);
        pin.setImeOptions(EditorInfo.IME_ACTION_DONE);
        pin.setPadding((int) (14 * density), 0, (int) (14 * density), 0);
        GradientDrawable pinBg = new GradientDrawable();
        pinBg.setShape(GradientDrawable.RECTANGLE);
        pinBg.setColor(isDark ? 0xff1e2130 : 0xfff1f5f9);
        pinBg.setCornerRadius(12 * density);
        pinBg.setStroke((int) density, getResources().getColor(isDark
                ? R.color.card_stroke_dark : R.color.card_stroke_light));
        pin.setBackground(pinBg);
        LinearLayout.LayoutParams pinLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, (int) (52 * density));
        pin.setLayoutParams(pinLp);
        box.addView(pin);
        box.addView(error);

        Button unlock = new Button(this);
        unlock.setText(R.string.unlock);
        unlock.setTextSize(14);
        unlock.setTypeface(null, Typeface.BOLD);
        unlock.setTextColor(Color.WHITE);
        GradientDrawable unlockBg = new GradientDrawable();
        unlockBg.setShape(GradientDrawable.RECTANGLE);
        unlockBg.setColor(accent);
        unlockBg.setCornerRadius(12 * density);
        unlock.setBackground(unlockBg);
        LinearLayout.LayoutParams unlockLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, (int) (46 * density));
        unlockLp.setMargins(0, (int) (10 * density), 0, 0);
        unlock.setLayoutParams(unlockLp);
        box.addView(unlock);

        final Button fingerprint = new Button(this);
        fingerprint.setText(R.string.use_fingerprint);
        fingerprint.setTextSize(13);
        fingerprint.setTextColor(accent);
        fingerprint.setBackgroundColor(Color.TRANSPARENT);
        fingerprint.setVisibility(prefs.isBiometricEnabled() && BiometricHelper.isAvailable(this)
                ? View.VISIBLE : View.GONE);
        box.addView(fingerprint);

        Button forgot = new Button(this);
        forgot.setText(R.string.forgot_pin);
        forgot.setTextSize(13);
        forgot.setTextColor(textSoft);
        forgot.setBackgroundColor(Color.TRANSPARENT);
        forgot.setVisibility(prefs.hasRecovery() ? View.VISIBLE : View.GONE);
        forgot.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showRecoveryDialog();
            }
        });
        box.addView(forgot);

        final Runnable unlockRunnable = new Runnable() {
            @Override
            public void run() {
                unlockApp();
            }
        };

        unlock.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                attemptPinUnlock(pin.getText().toString(), error, pin);
            }
        });

        pin.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, android.view.KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_DONE) {
                    attemptPinUnlock(pin.getText().toString(), error, pin);
                    return true;
                }
                return false;
            }
        });

        pin.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override
            public void afterTextChanged(Editable s) {
                error.setVisibility(View.GONE);
                if (s.length() == prefs.getPinLength()) {
                    attemptPinUnlock(s.toString(), error, pin);
                }
            }
        });

        fingerprint.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                error.setText(R.string.fingerprint_hint);
                error.setTextColor(textSoft);
                error.setVisibility(View.VISIBLE);
                fingerprintSignal = BiometricHelper.authenticate(MainActivity.this,
                        new BiometricHelper.Callback() {
                            @Override
                            public void onSuccess() {
                                runOnUiThread(unlockRunnable);
                            }

                            @Override
                            public void onError(String message) {
                                runOnUiThread(new Runnable() {
                                    @Override
                                    public void run() {
                                        error.setText(R.string.pin_error);
                                        error.setTextColor(getResources().getColor(R.color.danger));
                                        error.setVisibility(View.VISIBLE);
                                    }
                                });
                            }
                        });
            }
        });

        FrameLayout.LayoutParams boxLp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER);
        boxLp.leftMargin = (int) (24 * density);
        boxLp.rightMargin = (int) (24 * density);
        overlay.addView(box, boxLp);

        mainRoot.addView(overlay, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        lockOverlay = overlay;
        pin.requestFocus();
    }

    private void attemptPinUnlock(String candidate, TextView error, EditText pin) {
        if (prefs.checkPin(candidate)) {
            unlockApp();
            return;
        }
        error.setText(R.string.pin_error);
        error.setTextColor(getResources().getColor(R.color.danger));
        error.setVisibility(View.VISIBLE);
        pin.setText("");
    }

    private void showRecoveryDialog() {
        if (!prefs.hasRecovery()) return;
        float density = getResources().getDisplayMetrics().density;

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding((int) (20 * density), (int) (8 * density),
                (int) (20 * density), 0);

        TextView question = new TextView(this);
        question.setText(prefs.getRecoveryQuestion());
        question.setTextSize(14);
        question.setTypeface(null, Typeface.BOLD);
        question.setTextColor(getResources().getColor(prefs.isDarkMode()
                ? R.color.text_dark : R.color.text_light));
        question.setPadding(0, 0, 0, (int) (10 * density));
        box.addView(question);

        final EditText answer = new EditText(this);
        answer.setHint(R.string.secret_answer);
        answer.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        answer.setSingleLine(true);
        box.addView(answer);

        AlertDialog.Builder builder = new AlertDialog.Builder(this, dialogTheme());
        builder.setTitle(R.string.recover_app_lock);
        builder.setView(box);
        builder.setPositiveButton(R.string.continue_label, null);
        builder.setNegativeButton("Cancel", null);
        final AlertDialog dialog = builder.create();
        dialog.setOnShowListener(new DialogInterface.OnShowListener() {
            @Override
            public void onShow(DialogInterface d) {
                dialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (prefs.checkRecoveryAnswer(answer.getText().toString())) {
                            dialog.dismiss();
                            showRecoveryPinDialog();
                        } else {
                            answer.setError(getString(R.string.recovery_answer_error));
                        }
                    }
                });
            }
        });
        dialog.show();
    }

    private void showRecoveryPinDialog() {
        float density = getResources().getDisplayMetrics().density;
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding((int) (20 * density), (int) (8 * density),
                (int) (20 * density), 0);

        TextView hint = new TextView(this);
        hint.setText(R.string.set_new_pin);
        hint.setTextSize(13);
        hint.setTextColor(getResources().getColor(prefs.isDarkMode()
                ? R.color.text_soft_dark : R.color.text_soft_light));
        hint.setPadding(0, 0, 0, (int) (10 * density));
        box.addView(hint);

        final EditText first = new EditText(this);
        first.setHint(R.string.new_pin);
        first.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        first.setTransformationMethod(PasswordTransformationMethod.getInstance());
        first.setFilters(new InputFilter[]{new InputFilter.LengthFilter(8)});
        first.setSingleLine(true);
        box.addView(first);

        final EditText second = new EditText(this);
        second.setHint(R.string.confirm_pin);
        second.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        second.setTransformationMethod(PasswordTransformationMethod.getInstance());
        second.setFilters(new InputFilter[]{new InputFilter.LengthFilter(8)});
        second.setSingleLine(true);
        box.addView(second);

        AlertDialog.Builder builder = new AlertDialog.Builder(this, dialogTheme());
        builder.setTitle(R.string.set_new_pin);
        builder.setView(box);
        builder.setPositiveButton(R.string.save_pin, null);
        builder.setNegativeButton("Cancel", null);
        final AlertDialog dialog = builder.create();
        dialog.setOnShowListener(new DialogInterface.OnShowListener() {
            @Override
            public void onShow(DialogInterface d) {
                dialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        String pin = first.getText().toString().trim();
                        String confirm = second.getText().toString().trim();
                        if (!pin.matches("\\d{4,8}")) {
                            first.setError(getString(R.string.pin_length_error));
                            return;
                        }
                        if (!pin.equals(confirm)) {
                            second.setError(getString(R.string.pin_mismatch));
                            return;
                        }
                        prefs.setPin(pin);
                        prefs.setAppLockEnabled(true);
                        dialog.dismiss();
                        unlockApp();
                    }
                });
            }
        });
        dialog.show();
    }

    private void unlockApp() {
        appUnlocked = true;
        if (fingerprintSignal != null) {
            fingerprintSignal.cancel();
            fingerprintSignal = null;
        }
        if (lockOverlay != null && mainRoot != null) {
            mainRoot.removeView(lockOverlay);
        }
        lockOverlay = null;
        if (fabAdd != null) fabAdd.setVisibility(View.VISIBLE);
        Intent intent = pendingLockedIntent;
        pendingLockedIntent = null;
        if (intent != null) handleIntent(intent);
    }

    private void showShareDialog() {
        final String[] options = {
                getString(R.string.share_as_text),
                getString(R.string.share_as_image)
        };
        new AlertDialog.Builder(this, dialogTheme())
                .setTitle("Share " + currentMonth.monthLabel() + " summary")
                .setItems(options, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        String text = MonthlySummarySharer.buildText(currentMonth.monthLabel(),
                                monthTotal, monthFirstHalf, monthSecondHalf, monthEarningDays);
                        String subject = "Elegant Calendar - " + currentMonth.monthLabel();
                        if (which == 0) {
                            MonthlySummarySharer.shareText(MainActivity.this, text, subject);
                        } else {
                            MonthlySummarySharer.shareImage(MainActivity.this, currentMonth.monthLabel(),
                                    monthTotal, monthFirstHalf, monthSecondHalf, monthEarningDays,
                                    prefs.isDarkMode(), prefs.getAccentColor());
                        }
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private String moneyText(double value) {
        return prefs.isPrivacyMode() ? "••••" : numFormat.format(value);
    }

    private void showColorWheelDialog() {
        final float density = getResources().getDisplayMetrics().density;
        boolean isDark = prefs.isDarkMode();
        int dialogBg = isDark ? 0xff12151c : 0xffffffff;
        int textPrimary = isDark ? 0xfff1f5f9 : 0xff0f172a;
        int textSecondary = isDark ? 0xff94a3b8 : 0xff64748b;

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding((int) (24 * density), (int) (20 * density), (int) (24 * density), (int) (20 * density));
        root.setGravity(Gravity.CENTER_HORIZONTAL);

        GradientDrawable rootBg = new GradientDrawable();
        rootBg.setShape(GradientDrawable.RECTANGLE);
        rootBg.setColor(dialogBg);
        rootBg.setCornerRadius(20 * density);
        root.setBackground(rootBg);

        TextView title = new TextView(this);
        title.setText("Choose App Accent");
        title.setTextSize(18);
        title.setTypeface(null, Typeface.BOLD);
        title.setTextColor(textPrimary);
        title.setGravity(Gravity.CENTER);
        root.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("Rotate wheel to pick any color");
        subtitle.setTextSize(12);
        subtitle.setTextColor(textSecondary);
        subtitle.setGravity(Gravity.CENTER);
        subtitle.setPadding(0, (int) (3 * density), 0, (int) (14 * density));
        root.addView(subtitle);

        final ColorWheelView colorWheel = new ColorWheelView(this);
        int size = (int) (220 * density);
        LinearLayout.LayoutParams cwp = new LinearLayout.LayoutParams(size, size);
        cwp.gravity = Gravity.CENTER_HORIZONTAL;
        colorWheel.setLayoutParams(cwp);
        colorWheel.setColor(prefs.getAccentColor());

        final GradientDrawable applyBg = new GradientDrawable();
        applyBg.setShape(GradientDrawable.RECTANGLE);
        applyBg.setCornerRadius(12 * density);
        applyBg.setColor(prefs.getAccentColor());

        final int[] picked = new int[]{prefs.getAccentColor()};
        colorWheel.setOnColorSelectedListener(new ColorWheelView.OnColorSelectedListener() {
            @Override
            public void onColorSelected(int color) {
                picked[0] = color;
                applyBg.setColor(color);
            }
        });
        root.addView(colorWheel);

        Button btnApply = new Button(this);
        btnApply.setText("Apply Color");
        btnApply.setTextColor(Color.WHITE);
        btnApply.setTextSize(14);
        btnApply.setTypeface(null, Typeface.BOLD);
        btnApply.setBackground(applyBg);

        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, (int) (44 * density));
        blp.setMargins(0, (int) (18 * density), 0, 0);
        btnApply.setLayoutParams(blp);
        root.addView(btnApply);

        AlertDialog.Builder builder = new AlertDialog.Builder(this, dialogTheme());
        builder.setView(root);
        final AlertDialog dialog = builder.create();
        dialog.show();

        btnApply.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                prefs.setAccentColor(picked[0]);
                applyTheme(prefs.isDarkMode());
                renderCalendar();
                renderDayDetails();
                dialog.dismiss();
            }
        });
    }

    private void openSecretSettings() {
        new SecretSettingsPanel(MainActivity.this, prefs, new Runnable() {
            @Override
            public void run() {
                if (!prefs.isAppLockEnabled()) appUnlocked = true;
                restoreFabIfUnlocked();
                applyTheme(prefs.isDarkMode());
                applyFabPosition();
                renderCalendar();
                renderDayDetails();
                try { SummaryWidgetProvider.updateAll(MainActivity.this); } catch (Exception ignored) {}
            }
        }).show();
    }

    private int dialogTheme() {
        return prefs != null && prefs.isDarkMode()
                ? R.style.AppDialogThemeDark
                : R.style.AppDialogThemeLight;
    }

    private void applySystemBars(boolean isDark, int bgColor, int statusColor) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.LOLLIPOP) return;
        Window window = getWindow();
        window.setStatusBarColor(statusColor);
        window.setNavigationBarColor(bgColor);
        View decor = window.getDecorView();
        int flags = decor.getSystemUiVisibility();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            if (isDark) flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            else flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        }
        if (Build.VERSION.SDK_INT >= 26) {
            if (isDark) flags &= ~0x00000010;
            else flags |= 0x00000010;
        }
        decor.setSystemUiVisibility(flags);
    }

    private void setupFabAccessibility() {
        fabAdd.setContentDescription(getString(R.string.fab_accessibility));
        fabAdd.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override
            public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.addAction(new AccessibilityNodeInfo.AccessibilityAction(
                        FAB_ACTION_SETTINGS, getString(R.string.fab_open_settings)));
                info.addAction(new AccessibilityNodeInfo.AccessibilityAction(
                        FAB_ACTION_MOVE, getString(R.string.fab_move_other_side)));
            }

            @Override
            public boolean performAccessibilityAction(View host, int action, Bundle args) {
                if (action == FAB_ACTION_SETTINGS) {
                    if (appUnlocked && lockScreenGone()) openSecretSettings();
                    return true;
                }
                if (action == FAB_ACTION_MOVE) {
                    snapFabToOtherSide();
                    return true;
                }
                return super.performAccessibilityAction(host, action, args);
            }
        });
    }

    private void snapFabToOtherSide() {
        if (fabAdd == null || !appUnlocked || lockScreenGone() == false) return;
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) fabAdd.getLayoutParams();
        int maxX = maxFabX();
        lp.leftMargin = lp.leftMargin < maxX / 2 ? maxX : 0;
        fabAdd.setLayoutParams(lp);
        saveFabPosition();
    }

    private void applyTheme(boolean isDark) {
        int bgColor = getResources().getColor(isDark ? R.color.bg_dark : R.color.bg_light);
        int cardBgColor = getResources().getColor(isDark ? R.color.surface_dark : R.color.surface_light);
        int cardStroke = getResources().getColor(isDark ? R.color.card_stroke_dark : R.color.card_stroke_light);
        int textColor = getResources().getColor(isDark ? R.color.text_dark : R.color.text_light);
        int textSoft = getResources().getColor(isDark ? R.color.text_soft_dark : R.color.text_soft_light);
        int dividerColor = getResources().getColor(isDark ? R.color.divider_dark : R.color.divider_light);
        int accent = prefs.getAccentColor();
        int navBtnBg = getResources().getColor(isDark ? R.color.surface_dark_2 : R.color.surface_light_2);
        int navBtnText = textColor;

        mainRoot.setBackgroundColor(bgColor);
        applySystemBars(isDark, bgColor, cardBgColor);

        // Top bar
        topBar.setBackgroundColor(cardBgColor);
        tvMonthHeader.setTextColor(textColor);
        btnPrevMonth.setTextColor(navBtnText);
        btnNextMonth.setTextColor(navBtnText);
        btnThemeToggle.setTextColor(navBtnText);
        btnThemeToggle.setText(isDark ? "☀️" : "🌙");
        btnThemeToggle.setContentDescription(getString(R.string.theme_toggle) + ": " + (isDark ? "Dark mode" : "Light mode"));

        float density = getResources().getDisplayMetrics().density;

        // Card backgrounds
        GradientDrawable navBg1 = new GradientDrawable();
        navBg1.setShape(GradientDrawable.RECTANGLE);
        navBg1.setCornerRadius(12 * density);
        navBg1.setColor(navBtnBg);
        btnPrevMonth.setBackground(navBg1);
        GradientDrawable navBg2 = new GradientDrawable();
        navBg2.setShape(GradientDrawable.RECTANGLE);
        navBg2.setCornerRadius(12 * density);
        navBg2.setColor(navBtnBg);
        btnNextMonth.setBackground(navBg2);
        GradientDrawable navBg3 = new GradientDrawable();
        navBg3.setShape(GradientDrawable.RECTANGLE);
        navBg3.setCornerRadius(12 * density);
        navBg3.setColor(navBtnBg);
        btnThemeToggle.setBackground(navBg3);

        btnShareMonth.setTextColor(textSoft);
        btnShareMonth.setBackground(roundedBackground(navBtnBg, 10 * density, 0, 0));
        btnPrivacyToggle.setTextColor(textSoft);
        btnPrivacyToggle.setBackground(roundedBackground(navBtnBg, 10 * density, 0, 0));
        btnCalendarDensity.setTextColor(textSoft);
        btnCalendarDensity.setBackground(roundedBackground(navBtnBg, 10 * density, 0, 0));

        GradientDrawable cardBg1 = new GradientDrawable();
        cardBg1.setShape(GradientDrawable.RECTANGLE);
        cardBg1.setCornerRadius(14 * density);
        cardBg1.setColor(cardBgColor);
        cardBg1.setStroke((int) (1 * density), cardStroke);
        cardMonthSummary.setBackground(cardBg1);

        GradientDrawable cardBg2 = new GradientDrawable();
        cardBg2.setShape(GradientDrawable.RECTANGLE);
        cardBg2.setCornerRadius(14 * density);
        cardBg2.setColor(cardBgColor);
        cardBg2.setStroke((int) (1 * density), cardStroke);
        cardCalendar.setBackground(cardBg2);

        GradientDrawable btnBg = new GradientDrawable();
        btnBg.setShape(GradientDrawable.RECTANGLE);
        btnBg.setColor(accent);
        btnBg.setCornerRadius(10 * density);
        btnAddEventMain.setBackground(btnBg);
        btnCopyYesterday.setBackground(btnBg);
        btnEmptyAddIncome.setBackground(btnBg);
        btnEmptyAddIncome.setTextColor(Color.WHITE);
        btnEmptyAddEvent.setBackground(roundedBackground(navBtnBg, 10 * density, 0, 0));
        btnEmptyAddEvent.setTextColor(textSoft);
        btnToday.setBackground(btnBg);

        GradientDrawable fabBg = new GradientDrawable();
        fabBg.setShape(GradientDrawable.OVAL);
        fabBg.setColor(accent);
        fabAdd.setBackground(fabBg);
        fabAdd.setElevation(8f);
        fabAdd.setTextColor(Color.WHITE);

        tvMonthTotalLabel.setTextColor(textSoft);
        tvMonthTotalValue.setTextColor(getResources().getColor(isDark ? R.color.income_light_text : R.color.income_dark_text));
        tvHalf1Title.setTextColor(textSoft);
        tvHalf1Label.setTextColor(textColor);
        tvHalf2Label.setTextColor(textColor);
        tvHalf2Title.setTextColor(textSoft);
        tvSelectedDateTitle.setTextColor(textColor);
        tvEmptyDay.setTextColor(textSoft);

        monthView.setDarkMode(isDark, accent);
    }

    private void renderCalendar() {
        tvMonthHeader.setText(currentMonth.monthLabel());

        String prefix = currentMonth.toYearMonthPrefix();
        Map<String, List<String>> eventsMap = dbHelper.getEventColorsForMonth(prefix);
        Map<String, Double> incomeMap = dbHelper.getIncomeTotalsForMonth(prefix);

        monthView.setPrivacyMode(prefs.isPrivacyMode());
        monthView.setCompactMode(prefs.isCompactCalendar());
        monthView.setData(eventsMap, incomeMap);

        // Compute Month Summary
        double totalMonth = 0;
        double firstHalf = 0;
        double secondHalf = 0;
        int earningDays = 0;

        for (Map.Entry<String, Double> entry : incomeMap.entrySet()) {
            double val = entry.getValue();
            totalMonth += val;
            if (val > 0) earningDays++;
            CalendarDate d = CalendarDate.fromDateStr(entry.getKey());
            if (d.day <= 15) {
                firstHalf += val;
            } else {
                secondHalf += val;
            }
        }

        monthTotal = totalMonth;
        monthFirstHalf = firstHalf;
        monthSecondHalf = secondHalf;
        monthEarningDays = earningDays;

        int maxDays = currentMonth.daysInMonth();
        tvMonthTotalValue.setText(moneyText(totalMonth));
        tvHalf1Label.setText("+" + moneyText(firstHalf));
        tvHalf2Label.setText("+" + moneyText(secondHalf));
        tvHalf2Title.setText("Second half · 16–" + maxDays);
        btnPrivacyToggle.setText(prefs.isPrivacyMode() ? R.string.show_amounts : R.string.hide_amounts);
        btnCalendarDensity.setText(prefs.isCompactCalendar() ? R.string.expand_calendar : R.string.compact_calendar);


        boolean showSplit = prefs.showMonthSplitBar();
        containerMonthSplitBar.setVisibility(showSplit ? View.VISIBLE : View.GONE);
        containerMonthSplitLabels.setVisibility(View.VISIBLE);

        if (showSplit) {
            float density = getResources().getDisplayMetrics().density;
            int dividerColor = getResources().getColor(prefs.isDarkMode() ? R.color.divider_dark : R.color.divider_light);
            double sum = firstHalf + secondHalf;
            LinearLayout.LayoutParams p1 = (LinearLayout.LayoutParams) viewMonthHalf1Bar.getLayoutParams();
            LinearLayout.LayoutParams p2 = (LinearLayout.LayoutParams) viewMonthHalf2Bar.getLayoutParams();
            if (sum <= 0) {
                p1.weight = 1f; p2.weight = 1f;
                viewMonthHalf1Bar.setBackground(roundedBackground(dividerColor, 6 * density, 0, 0));
                viewMonthHalf2Bar.setBackground(roundedBackground(dividerColor, 6 * density, 0, 0));
            } else {
                p1.weight = (float) Math.max(0.15, firstHalf / sum);
                p2.weight = (float) Math.max(0.15, secondHalf / sum);
                int accent = prefs.getAccentColor();
                viewMonthHalf1Bar.setBackground(roundedBackground(accent, 6 * density, 0, 0));
                viewMonthHalf2Bar.setBackground(roundedBackground(getResources().getColor(R.color.income), 6 * density, 0, 0));
            }
            viewMonthHalf1Bar.setLayoutParams(p1);
            viewMonthHalf2Bar.setLayoutParams(p2);
        }
    }

    private void renderDayDetails() {
        if (selectedDay == null) return;

        boolean isDark = prefs.isDarkMode();
        int textColor = getResources().getColor(isDark ? R.color.text_dark : R.color.text_light);
        int textSoft = getResources().getColor(isDark ? R.color.text_soft_dark : R.color.text_soft_light);
        int cardBgColor = getResources().getColor(isDark ? R.color.surface_dark : R.color.surface_light);
        int cardStroke = getResources().getColor(isDark ? R.color.card_stroke_dark : R.color.card_stroke_light);
        float density = getResources().getDisplayMetrics().density;

        tvSelectedDateTitle.setText(selectedDay.fullLabel());

        containerDailyIncome.removeAllViews();
        containerEvents.removeAllViews();

        String dateKey = selectedDay.toDateStr();
        final Event income = dbHelper.getIncomeForDate(dateKey);
        List<Event> events = dbHelper.getEventsForDate(dateKey);

        boolean hasIncome = (income != null && income.total > 0);
        boolean hasEvents = (!events.isEmpty());

        boolean isEmpty = !hasIncome && !hasEvents;
        tvEmptyDay.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
        emptyActions.setVisibility(isEmpty ? View.VISIBLE : View.GONE);

        Event yesterdayIncome = dbHelper.getIncomeForDate(selectedDay.plusDays(-1).toDateStr());
        boolean canCopyYesterday = !hasIncome && yesterdayIncome != null && yesterdayIncome.total > 0;
        btnCopyYesterday.setVisibility(canCopyYesterday ? View.VISIBLE : View.GONE);

        // Render Daily Income Card
        if (hasIncome) {
            LinearLayout incomeCard = new LinearLayout(this);
            incomeCard.setOrientation(LinearLayout.VERTICAL);
            incomeCard.setPadding((int) (14 * density), (int) (12 * density), (int) (14 * density), (int) (12 * density));
            GradientDrawable icBg = new GradientDrawable();
            icBg.setShape(GradientDrawable.RECTANGLE); icBg.setCornerRadius(12 * density); icBg.setColor(cardBgColor);
            icBg.setStroke((int) (1 * density), getResources().getColor(isDark ? R.color.income_stroke_dark : R.color.income_stroke_light));
            incomeCard.setBackground(icBg);

            TextView tvIncTitle = new TextView(this);
            tvIncTitle.setText(getString(R.string.earnings_label) + ": +" + moneyText(income.total));
            tvIncTitle.setTextSize(15); tvIncTitle.setTypeface(null, Typeface.BOLD);
            tvIncTitle.setTextColor(getResources().getColor(isDark ? R.color.income_light_text : R.color.income_dark_text));
            incomeCard.addView(tvIncTitle);

            StringBuilder sb = new StringBuilder();
            if (income.regular > 0) sb.append("Regular: ").append(moneyText(income.regular)).append("  ");
            if (income.overtime > 0) sb.append("OT: ").append(moneyText(income.overtime)).append("  ");
            if (income.doublePay > 0) sb.append("Double: ").append(moneyText(income.doublePay)).append("  ");
            if (income.holiday > 0) sb.append("Holiday: ").append(moneyText(income.holiday)).append("  ");
            if (income.extra > 0) sb.append("Extra: ").append(moneyText(income.extra));
            if (sb.length() > 0) {
                TextView tvBreakdown = new TextView(this);
                tvBreakdown.setText(sb.toString().trim()); tvBreakdown.setTextSize(12); tvBreakdown.setTextColor(textSoft);
                tvBreakdown.setPadding(0, (int) (4 * density), 0, 0);
                incomeCard.addView(tvBreakdown);
            }


            LinearLayout actions = new LinearLayout(this);
            actions.setOrientation(LinearLayout.HORIZONTAL); actions.setGravity(Gravity.CENTER_VERTICAL);
            TextView actEdit = actionBtn("Edit", prefs.getAccentColor(), density);
            TextView actDel = actionBtn("Delete", getResources().getColor(R.color.danger), density);
            actions.addView(actEdit); actions.addView(actDel);

            final SwipeRevealLayout swipe = new SwipeRevealLayout(this);
            swipe.setViews(incomeCard, actions, (int)(140*density));
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            slp.setMargins(0,0,0,(int)(7*density)); swipe.setLayoutParams(slp);
            actEdit.setOnClickListener(new View.OnClickListener(){ @Override public void onClick(View v){ swipe.close(); showAddIncomeDialog(income);} });
            actDel.setOnClickListener(new View.OnClickListener(){ @Override public void onClick(View v){ swipe.close();
                new AlertDialog.Builder(MainActivity.this, dialogTheme()).setTitle("Delete Earnings").setMessage("Remove earnings for " + selectedDay.fullLabel() + "?")
                        .setPositiveButton("Delete", new DialogInterface.OnClickListener(){ @Override public void onClick(DialogInterface d,int w){ dbHelper.deleteIncomeForDate(income.dateStr); renderCalendar(); renderDayDetails(); }})
                        .setNegativeButton("Cancel", null).show();
            }});
            containerDailyIncome.addView(swipe);
        }

        for (final Event evt : events) {
            containerEvents.addView(createEventCard(evt, textColor, textSoft, cardBgColor, cardStroke, density, isDark));
        }
    }

    private TextView actionBtn(String text, int color, float density) {
        TextView tv = new TextView(this);
        tv.setText(text); tv.setTextSize(12); tv.setTypeface(null, Typeface.BOLD); tv.setTextColor(color);
        tv.setGravity(Gravity.CENTER); tv.setMinWidth((int)(64*density)); tv.setMinHeight((int)(44*density));
        tv.setPadding((int)(12*density), 0, (int)(12*density), 0);
        return tv;
    }

    private View createEventCard(final Event evt, int textColor, int textSoft, int cardBgColor, int cardStroke, float density, boolean isDark) {
        int categoryColor = parseEventColor(evt.color);
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding((int) (13 * density), (int) (12 * density), (int) (10 * density), (int) (12 * density));
        card.setBackground(roundedBackground(cardBgColor, 14 * density, (int) density, cardStroke));

        TextView chip = new TextView(this);
        chip.setText(categoryName(evt.color));
        chip.setTextSize(11); chip.setTypeface(null, Typeface.BOLD); chip.setTextColor(categoryColor); chip.setGravity(Gravity.CENTER);
        chip.setPadding((int) (9 * density), (int) (4 * density), (int) (9 * density), (int) (4 * density));
        chip.setBackground(roundedBackground(withAlpha(categoryColor, isDark ? 46 : 30), 10 * density, (int) density, withAlpha(categoryColor, 130)));
        card.addView(chip);

        TextView title = new TextView(this);
        title.setText(evt.title); title.setTextSize(15); title.setTypeface(null, Typeface.BOLD); title.setTextColor(textColor);
        title.setPadding(0, (int) (5 * density), 0, 0); card.addView(title);

        if (evt.time != null && !evt.time.trim().isEmpty()) {
            TextView time = new TextView(this);
            time.setText("Time · " + evt.time.trim()); time.setTextSize(12); time.setTextColor(prefs.getAccentColor());
            time.setPadding(0, (int) (3 * density), 0, 0); card.addView(time);
        }
        if (evt.description != null && !evt.description.trim().isEmpty()) {
            TextView notes = new TextView(this);
            notes.setText(evt.description.trim()); notes.setTextSize(12); notes.setTextColor(textSoft);
            notes.setPadding(0, (int) (4 * density), 0, 0); card.addView(notes);
        }

        LinearLayout actions = new LinearLayout(this); actions.setOrientation(LinearLayout.HORIZONTAL); actions.setGravity(Gravity.CENTER_VERTICAL);
        TextView actEdit = actionBtn("Edit", prefs.getAccentColor(), density);
        TextView actDel = actionBtn("Delete", getResources().getColor(R.color.danger), density);
        actions.addView(actEdit); actions.addView(actDel);

        final SwipeRevealLayout swipe = new SwipeRevealLayout(this);
        swipe.setViews(card, actions, (int)(140*density));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        slp.setMargins(0, 0, 0, (int) (7 * density)); swipe.setLayoutParams(slp);
        actEdit.setOnClickListener(new View.OnClickListener(){ @Override public void onClick(View v){ swipe.close(); showAddEventDialog(evt); }});
        actDel.setOnClickListener(new View.OnClickListener(){ @Override public void onClick(View v){ swipe.close();
            new AlertDialog.Builder(MainActivity.this, dialogTheme()).setTitle("Delete Event").setMessage("Are you sure you want to delete \"" + evt.title + "\"?")
                    .setPositiveButton("Delete", new DialogInterface.OnClickListener(){ @Override public void onClick(DialogInterface d,int w){ EventReminderScheduler.cancel(MainActivity.this, evt); dbHelper.deleteEvent(evt.id); renderCalendar(); renderDayDetails(); }})
                    .setNegativeButton("Cancel", null).show();
        }});
        return swipe;
    }

    private void showAddEventDialog(final Event editing) {
        final boolean isEdit = editing != null;
        final CalendarDate initialDate = isEdit
                ? CalendarDate.fromDateStr(editing.dateStr)
                : selectedDay;
        final CalendarDate[] chosenDate = new CalendarDate[]{initialDate};

        AlertDialog.Builder builder = new AlertDialog.Builder(this, dialogTheme());
        LayoutInflater inflater = getLayoutInflater();
        View dialogView = inflater.inflate(R.layout.dialog_add_event, null);
        builder.setView(dialogView);
        builder.setTitle(isEdit ? "Edit Event" : "Add Event");

        final EditText etTitle = (EditText) dialogView.findViewById(R.id.et_event_title);
        final EditText etTime = (EditText) dialogView.findViewById(R.id.et_event_time);
        final Button btnPickDate = (Button) dialogView.findViewById(R.id.btn_pick_date);
        final Button btnPickTime = (Button) dialogView.findViewById(R.id.btn_pick_time);
        final CheckBox cbAllDay = (CheckBox) dialogView.findViewById(R.id.cb_all_day);
        final EditText etDesc = (EditText) dialogView.findViewById(R.id.et_event_desc);
        final RadioButton rbWork = (RadioButton) dialogView.findViewById(R.id.rb_work);
        final RadioButton rbPersonal = (RadioButton) dialogView.findViewById(R.id.rb_personal);
        final RadioButton rbUrgent = (RadioButton) dialogView.findViewById(R.id.rb_urgent);
        final RadioButton rbHealth = (RadioButton) dialogView.findViewById(R.id.rb_health);
        rbWork.setTextColor(prefs.getAccentColor());

        btnPickDate.setText(getString(R.string.pick_date) + ": " + chosenDate[0].fullLabel());
        btnPickDate.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                new android.app.DatePickerDialog(MainActivity.this, dialogTheme(),
                        new android.app.DatePickerDialog.OnDateSetListener() {
                            @Override
                            public void onDateSet(android.widget.DatePicker view, int year, int month, int dayOfMonth) {
                                chosenDate[0] = new CalendarDate(year, month, dayOfMonth);
                                btnPickDate.setText(getString(R.string.pick_date) + ": " + chosenDate[0].fullLabel());
                            }
                        }, chosenDate[0].year, chosenDate[0].month, chosenDate[0].day).show();
            }
        });

        final View.OnClickListener openTimePicker = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                java.util.Calendar c = java.util.Calendar.getInstance();
                int h = c.get(java.util.Calendar.HOUR_OF_DAY);
                int m = c.get(java.util.Calendar.MINUTE);
                int[] parsed = parseTimeToHm(etTime.getText().toString().trim());
                if (parsed != null) { h = parsed[0]; m = parsed[1]; }
                cbAllDay.setChecked(false);
                new android.app.TimePickerDialog(MainActivity.this, dialogTheme(),
                        new android.app.TimePickerDialog.OnTimeSetListener() {
                            @Override
                            public void onTimeSet(android.widget.TimePicker view, int hourOfDay, int minute) {
                                etTime.setText(formatHm(hourOfDay, minute));
                            }
                        }, h, m, false).show();
            }
        };
        btnPickTime.setOnClickListener(openTimePicker);
        etTime.setOnClickListener(openTimePicker);
        cbAllDay.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                if (isChecked) etTime.setText(getString(R.string.all_day));
                else etTime.setText("");
            }
        });

        if (isEdit) {
            String existingTime = editing.time == null ? "" : editing.time.trim();
            boolean allDay = existingTime.isEmpty()
                    || existingTime.equalsIgnoreCase(getString(R.string.all_day));
            etTitle.setText(editing.title);
            cbAllDay.setChecked(allDay);
            etTime.setText(allDay ? getString(R.string.all_day) : existingTime);
            etDesc.setText(editing.description);
            selectCategoryRadio(editing.color, rbWork, rbPersonal, rbUrgent, rbHealth);
        } else {
            cbAllDay.setChecked(true);
            etTime.setText(getString(R.string.all_day));
        }

        builder.setPositiveButton(isEdit ? "Save Changes" : "Save Event", null);
        builder.setNegativeButton("Cancel", null);
        final AlertDialog dialog = builder.create();
        dialog.setOnShowListener(new DialogInterface.OnShowListener() {
            @Override
            public void onShow(DialogInterface d) {
                dialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        String title = etTitle.getText().toString().trim();
                        if (title.isEmpty()) {
                            etTitle.setError(getString(R.string.event_title_required));
                            return;
                        }
                        String time = cbAllDay.isChecked()
                                ? getString(R.string.all_day)
                                : etTime.getText().toString().trim();
                        if (time.isEmpty()) {
                            etTime.setError(getString(R.string.time_required));
                            return;
                        }
                        String desc = etDesc.getText().toString().trim();
                        String color = eventColorFromRadio(rbWork, rbPersonal, rbUrgent, rbHealth);

                        Event savedEvent;
                        if (editing != null) {
                            EventReminderScheduler.cancel(MainActivity.this, editing);
                            editing.dateStr = chosenDate[0].toDateStr();
                            editing.title = title;
                            editing.time = time;
                            editing.description = desc;
                            editing.color = color;
                            dbHelper.updateEvent(editing);
                            savedEvent = editing;
                        } else {
                            savedEvent = Event.createEvent(chosenDate[0].toDateStr(), title, time, desc, color);
                            savedEvent.id = dbHelper.insertEvent(savedEvent);
                        }
                        ensureNotificationPermission();
                        EventReminderScheduler.schedule(MainActivity.this, savedEvent);
                        selectedDay = chosenDate[0];
                        currentMonth = new CalendarDate(chosenDate[0].year, chosenDate[0].month, 1);
                        monthView.setMonth(currentMonth);
                        monthView.setSelected(selectedDay);
                        monthView.setToday(today);
                        renderCalendar();
                        renderDayDetails();
                        dialog.dismiss();
                    }
                });
            }
        });
        dialog.show();
        int accent = prefs.getAccentColor();
        Button positive = dialog.getButton(DialogInterface.BUTTON_POSITIVE);
        Button negative = dialog.getButton(DialogInterface.BUTTON_NEGATIVE);
        if (positive != null) positive.setTextColor(accent);
        if (negative != null) negative.setTextColor(accent);
    }

    private static String eventColorFromRadio(RadioButton work, RadioButton personal, RadioButton urgent, RadioButton health) {
        if (personal.isChecked()) return "#10b981";
        if (urgent.isChecked()) return "#ef4444";
        if (health.isChecked()) return "#06b6d4";
        return "#7c6af7";
    }

    private static void selectCategoryRadio(String color, RadioButton work, RadioButton personal, RadioButton urgent, RadioButton health) {
        String normalized = color == null ? "" : color.toLowerCase();
        if ("#10b981".equals(normalized)) personal.setChecked(true);
        else if ("#ef4444".equals(normalized)) urgent.setChecked(true);
        else if ("#06b6d4".equals(normalized)) health.setChecked(true);
        else work.setChecked(true);
    }

    private static int parseEventColor(String color) {
        try {
            return Color.parseColor(color);
        } catch (Exception e) {
            return Color.parseColor("#7c6af7");
        }
    }

    private static int withAlpha(int color, int alpha) {
        return Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color));
    }

    private GradientDrawable roundedBackground(int color, float radius, int strokeWidth, int strokeColor) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.RECTANGLE);
        drawable.setCornerRadius(radius);
        drawable.setColor(color);
        if (strokeWidth > 0) drawable.setStroke(strokeWidth, strokeColor);
        return drawable;
    }

    private String categoryName(String color) {
        String normalized = color == null ? "" : color.toLowerCase();
        if ("#10b981".equals(normalized)) return getString(R.string.personal);
        if ("#ef4444".equals(normalized)) return getString(R.string.urgent);
        if ("#06b6d4".equals(normalized)) return getString(R.string.health);
        return getString(R.string.work);
    }

    private void showAddIncomeDialog() {
        showAddIncomeDialog(dbHelper.getIncomeForDate(selectedDay.toDateStr()));
    }

    private void showAddIncomeDialog(final Event existing) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this, dialogTheme());
        LayoutInflater inflater = getLayoutInflater();
        View dialogView = inflater.inflate(R.layout.dialog_add_income, null);
        builder.setView(dialogView);
        builder.setTitle("Earnings: " + selectedDay.fullLabel());

        final EditText etRegular = (EditText) dialogView.findViewById(R.id.et_regular);
        final Button btnOtMinus = (Button) dialogView.findViewById(R.id.btn_ot_minus);
        final EditText etOtHours = (EditText) dialogView.findViewById(R.id.et_ot_hours);
        final Button btnOtPlus = (Button) dialogView.findViewById(R.id.btn_ot_plus);
        final EditText etOvertime = (EditText) dialogView.findViewById(R.id.et_overtime);

        final CheckBox cbHoliday = (CheckBox) dialogView.findViewById(R.id.cb_holiday);
        final EditText etHoliday = (EditText) dialogView.findViewById(R.id.et_holiday);

        final CheckBox cbDoublePay = (CheckBox) dialogView.findViewById(R.id.cb_double_pay);
        int accent = prefs.getAccentColor();
        float density = getResources().getDisplayMetrics().density;
        btnOtMinus.setBackground(roundedBackground(accent, 12 * density, 0, 0));
        btnOtPlus.setBackground(roundedBackground(accent, 12 * density, 0, 0));
        btnOtMinus.setTextColor(Color.WHITE);
        btnOtPlus.setTextColor(Color.WHITE);
        ColorStateList accentTint = ColorStateList.valueOf(accent);
        cbHoliday.setButtonTintList(accentTint);
        cbDoublePay.setButtonTintList(accentTint);
        final EditText etDoublePay = (EditText) dialogView.findViewById(R.id.et_double_pay);

        final EditText etExtra = (EditText) dialogView.findViewById(R.id.et_extra);
        final TextView tvCalcTotal = (TextView) dialogView.findViewById(R.id.tv_calc_total);

        // Pre-fill existing data if editing
        if (existing != null) {
            if (existing.regular > 0) etRegular.setText(String.valueOf(existing.regular));
            if (existing.overtime > 0) {
                etOvertime.setText(String.valueOf(existing.overtime));
                if (existing.regular > 0) {
                    double hourly = existing.regular / 8.0 * prefs.overtimeMultiplier();
                    if (hourly > 0) {
                        int h = (int) Math.round(existing.overtime / hourly);
                        etOtHours.setText(String.valueOf(h));
                    }
                }
            }
            if (existing.holiday > 0) {
                cbHoliday.setChecked(true);
                etHoliday.setText(String.valueOf(existing.holiday));
            }
            if (existing.doublePay > 0) {
                cbDoublePay.setChecked(true);
                etDoublePay.setText(String.valueOf(existing.doublePay));
            }
            if (existing.extra > 0) etExtra.setText(String.valueOf(existing.extra));
            tvCalcTotal.setText(numFormat.format(existing.total));
        }

        // Live calculation callback
        final Runnable recompute = new Runnable() {
            private boolean updating = false;
            @Override
            public void run() {
                if (updating) return;
                updating = true;
                try {
                    double reg = parseVal(etRegular.getText().toString());
                    long hours = parseLong(etOtHours.getText().toString());

                    double ot = 0;
                    if (prefs.includeOvertime() && reg > 0 && hours > 0) {
                        ot = (reg / 8.0) * prefs.overtimeMultiplier() * hours;
                        etOvertime.setText(numFormat.format(ot));
                    }

                    double hol = 0;
                    if (prefs.includeHoliday() && cbHoliday.isChecked() && reg > 0) {
                        hol = reg * prefs.holidayMultiplier();
                        etHoliday.setText(numFormat.format(hol));
                    }

                    double dp = 0;
                    if (prefs.includeDoublePay() && cbDoublePay.isChecked() && reg > 0) {
                        dp = reg * prefs.doublePayMultiplier();
                        etDoublePay.setText(numFormat.format(dp));
                    }

                    double extra = parseVal(etExtra.getText().toString());

                    double total = 0;
                    if (prefs.includeHoliday() && cbHoliday.isChecked()) {
                        total = hol + ot + (prefs.includeExtra() ? extra : 0);
                    } else if (prefs.includeDoublePay() && cbDoublePay.isChecked()) {
                        total = dp + ot + (prefs.includeExtra() ? extra : 0);
                    } else {
                        if (prefs.includeRegular()) total += reg;
                        if (prefs.includeOvertime()) total += ot;
                        if (prefs.includeExtra()) total += extra;
                    }

                    tvCalcTotal.setText(numFormat.format(total));
                } finally {
                    updating = false;
                }
            }
        };

        // Stepper buttons for Overtime hours
        btnOtMinus.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                long h = parseLong(etOtHours.getText().toString());
                if (h > 0) h--;
                etOtHours.setText(String.valueOf(h));
                recompute.run();
            }
        });

        btnOtPlus.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                long h = parseLong(etOtHours.getText().toString());
                h++;
                etOtHours.setText(String.valueOf(h));
                recompute.run();
            }
        });

        TextWatcher watcher = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) { recompute.run(); }
        };

        etRegular.addTextChangedListener(watcher);
        etOtHours.addTextChangedListener(watcher);
        etExtra.addTextChangedListener(watcher);

        cbHoliday.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                if (isChecked) cbDoublePay.setChecked(false); // Mutually exclusive
                recompute.run();
            }
        });

        cbDoublePay.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                if (isChecked) cbHoliday.setChecked(false); // Mutually exclusive
                recompute.run();
            }
        });


        builder.setPositiveButton("Save Earnings", null);
        builder.setNegativeButton("Cancel", null);
        final AlertDialog dialog = builder.create();
        dialog.setOnShowListener(new DialogInterface.OnShowListener() {
            @Override
            public void onShow(DialogInterface d) {
                dialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        double reg = parseVal(etRegular.getText().toString());
                        long hours = parseLong(etOtHours.getText().toString());

                        double ot = parseVal(etOvertime.getText().toString());
                        if (ot <= 0 && reg > 0 && hours > 0) {
                            ot = (reg / 8.0) * prefs.overtimeMultiplier() * hours;
                        }

                        double hol = cbHoliday.isChecked() ? (reg * prefs.holidayMultiplier()) : 0;
                        double dp = cbDoublePay.isChecked() ? (reg * prefs.doublePayMultiplier()) : 0;
                        double extra = parseVal(etExtra.getText().toString());

                        double total = 0;
                        if (cbHoliday.isChecked()) {
                            total = hol + ot + extra;
                        } else if (cbDoublePay.isChecked()) {
                            total = dp + ot + extra;
                        } else {
                            total = reg + ot + extra;
                        }

                        if (reg < 0) {
                            etRegular.setError(getString(R.string.amount_required));
                            return;
                        }
                        if (hours < 0) {
                            etOtHours.setError(getString(R.string.amount_required));
                            return;
                        }
                        if (ot < 0) {
                            etOvertime.setError(getString(R.string.amount_required));
                            return;
                        }
                        if (extra < 0) {
                            etExtra.setError(getString(R.string.amount_required));
                            return;
                        }
                        if (total <= 0) {
                            etRegular.setError(getString(R.string.amount_required));
                            return;
                        }

                        Event inc = Event.createIncome(selectedDay.toDateStr(), reg, ot, dp, hol, extra);
                        inc.total = total;
                        dbHelper.upsertIncome(inc);

                        renderCalendar();
                        renderDayDetails();
                        dialog.dismiss();
                    }
                });
            }
        });
        dialog.show();
        Button positive = dialog.getButton(DialogInterface.BUTTON_POSITIVE);
        Button negative = dialog.getButton(DialogInterface.BUTTON_NEGATIVE);
        if (positive != null) positive.setTextColor(accent);
        if (negative != null) negative.setTextColor(accent);
    }

    private void copyYesterdayIncome() {
        Event source = dbHelper.getIncomeForDate(selectedDay.plusDays(-1).toDateStr());
        if (source == null || source.total <= 0) {
            Toast.makeText(this, "No earnings found for yesterday", Toast.LENGTH_SHORT).show();
            return;
        }
        Event income = Event.createIncome(
                selectedDay.toDateStr(),
                source.regular,
                source.overtime,
                source.doublePay,
                source.holiday,
                source.extra
        );
        income.total = source.total;
        dbHelper.upsertIncome(income);
        renderCalendar();
        renderDayDetails();
        Toast.makeText(this, "Copied yesterday's earnings", Toast.LENGTH_SHORT).show();
    }

    private void copyLastIncomeToSelectedDate() {
        if (!CalendarDbHelper.hasLastIncome) {
            return;
        }

        Event inc = Event.createIncome(
                selectedDay.toDateStr(),
                CalendarDbHelper.lastRegular,
                CalendarDbHelper.lastOvertime,
                CalendarDbHelper.lastDoublePay,
                CalendarDbHelper.lastHoliday,
                CalendarDbHelper.lastExtra
        );

        dbHelper.upsertIncome(inc);
        renderCalendar();
        renderDayDetails();
    }

    private double parseVal(String s) {
        if (s == null || s.trim().isEmpty()) return 0.0;
        try {
            return Double.parseDouble(s.replace(",", "").trim());
        } catch (Exception e) {
            return 0.0;
        }
    }

    private long parseLong(String s) {
        if (s == null || s.trim().isEmpty()) return 0;
        try {
            return Long.parseLong(s.trim());
        } catch (Exception e) {
            return 0;
        }
    }

    private String formatHm(int hour24, int minute) {
        int h = hour24 % 12;
        if (h == 0) h = 12;
        String ampm = hour24 < 12 ? "AM" : "PM";
        return String.format(java.util.Locale.US, "%d:%02d %s", h, minute, ampm);
    }

    private int[] parseTimeToHm(String s) {
        if (s == null) return null;
        String t = s.trim().toUpperCase(java.util.Locale.US);
        if (t.isEmpty() || t.equals("ALL DAY")) return null;
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("^(\\d{1,2}):(\\d{2})\\s*(AM|PM)?$").matcher(t);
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
        } catch (Exception e) { return null; }
    }
}
