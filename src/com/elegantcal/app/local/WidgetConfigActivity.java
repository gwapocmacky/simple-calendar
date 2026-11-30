package com.elegantcal.app.local;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

public class WidgetConfigActivity extends Activity {

    private int widgetId = AppWidgetManager.INVALID_APPWIDGET_ID;
    private float density;

    private int bg;
    private int card;
    private int stroke;
    private int text;
    private int soft;
    private int accent;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setResult(RESULT_CANCELED);

        widgetId = getIntent().getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,
                AppWidgetManager.INVALID_APPWIDGET_ID);
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish();
            return;
        }

        Prefs prefs = new Prefs(this);
        boolean dark = prefs.isDarkMode();
        density = getResources().getDisplayMetrics().density;
        bg = dark ? 0xff0d0f14 : 0xfff8fafc;
        card = dark ? 0xff161b26 : 0xffffffff;
        stroke = dark ? 0xff2a3140 : 0xffe2e8f0;
        text = dark ? 0xfff1f5f9 : 0xff0f172a;
        soft = dark ? 0xff94a3b8 : 0xff64748b;
        accent = prefs.getAccentColor();

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(bg);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding((int) (22 * density), (int) (24 * density),
                (int) (22 * density), (int) (24 * density));
        scroll.addView(root);

        TextView title = new TextView(this);
        title.setText("Widget settings");
        title.setTextSize(22);
        title.setTypeface(null, Typeface.BOLD);
        title.setTextColor(text);
        root.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("Choose this widget's theme, content, and quick-add buttons.");
        subtitle.setTextSize(12);
        subtitle.setTextColor(soft);
        subtitle.setPadding(0, (int) (4 * density), 0, (int) (18 * density));
        root.addView(subtitle);

        final RadioGroup themeGroup = new RadioGroup(this);
        themeGroup.setOrientation(RadioGroup.VERTICAL);
        addSection(root, "Theme");
        RadioButton rbDark = radio("Dark", WidgetPrefs.THEME_DARK);
        RadioButton rbLight = radio("Light", WidgetPrefs.THEME_LIGHT);
        RadioButton rbAmoled = radio("AMOLED black", WidgetPrefs.THEME_AMOLED);
        themeGroup.addView(rbDark);
        themeGroup.addView(rbLight);
        themeGroup.addView(rbAmoled);
        int theme = WidgetPrefs.getTheme(this, widgetId);
        if (theme == WidgetPrefs.THEME_LIGHT) rbLight.setChecked(true);
        else if (theme == WidgetPrefs.THEME_AMOLED) rbAmoled.setChecked(true);
        else rbDark.setChecked(true);
        root.addView(wrapCard(themeGroup));

        addSection(root, "Content");
        LinearLayout contentBox = new LinearLayout(this);
        contentBox.setOrientation(LinearLayout.VERTICAL);
        final CheckBox cbMonth = check("Month total", WidgetPrefs.showMonth(this, widgetId));
        final CheckBox cbToday = check("Today total", WidgetPrefs.showToday(this, widgetId));
        contentBox.addView(cbMonth);
        contentBox.addView(cbToday);
        root.addView(wrapCard(contentBox));

        addSection(root, "Quick-add buttons");
        LinearLayout buttonBox = new LinearLayout(this);
        buttonBox.setOrientation(LinearLayout.VERTICAL);
        final CheckBox cbIncome = check("Show + Income button", WidgetPrefs.showIncomeButton(this, widgetId));
        final CheckBox cbEvent = check("Show + Event button", WidgetPrefs.showEventButton(this, widgetId));
        buttonBox.addView(cbIncome);
        buttonBox.addView(cbEvent);
        root.addView(wrapCard(buttonBox));

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams actionsLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        actionsLp.setMargins(0, (int) (20 * density), 0, 0);
        actions.setLayoutParams(actionsLp);

        Button cancel = new Button(this);
        cancel.setText("Cancel");
        cancel.setTextColor(soft);
        cancel.setBackgroundColor(Color.TRANSPARENT);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        Button save = new Button(this);
        save.setText("Save widget");
        save.setTextColor(Color.WHITE);
        save.setTypeface(null, Typeface.BOLD);
        GradientDrawable saveBg = new GradientDrawable();
        saveBg.setShape(GradientDrawable.RECTANGLE);
        saveBg.setColor(accent);
        saveBg.setCornerRadius(10 * density);
        save.setBackground(saveBg);
        save.setPadding((int) (18 * density), (int) (8 * density),
                (int) (18 * density), (int) (8 * density));
        save.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                boolean showMonth = cbMonth.isChecked();
                boolean showToday = cbToday.isChecked();
                boolean showIncome = cbIncome.isChecked();
                boolean showEvent = cbEvent.isChecked();
                if (!showMonth && !showToday && !showIncome && !showEvent) {
                    Toast.makeText(WidgetConfigActivity.this,
                            "Choose at least one item to show.", Toast.LENGTH_SHORT).show();
                    return;
                }
                int selectedTheme = WidgetPrefs.THEME_DARK;
                int checkedId = themeGroup.getCheckedRadioButtonId();
                if (checkedId == rbLight.getId()) selectedTheme = WidgetPrefs.THEME_LIGHT;
                else if (checkedId == rbAmoled.getId()) selectedTheme = WidgetPrefs.THEME_AMOLED;

                WidgetPrefs.save(WidgetConfigActivity.this, widgetId, selectedTheme,
                        showMonth, showToday, showIncome, showEvent);
                SummaryWidgetProvider.updateWidgetById(WidgetConfigActivity.this, widgetId);

                Intent result = new Intent();
                result.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId);
                setResult(RESULT_OK, result);
                finish();
            }
        });

        actions.addView(cancel);
        LinearLayout.LayoutParams gap = new LinearLayout.LayoutParams(
                (int) (8 * density), 1);
        View spacer = new View(this);
        spacer.setLayoutParams(gap);
        actions.addView(spacer);
        actions.addView(save);
        root.addView(actions);

        setContentView(scroll);
    }

    private void addSection(LinearLayout parent, String label) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextSize(12);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setTextColor(soft);
        tv.setPadding(0, 0, 0, (int) (7 * density));
        parent.addView(tv);
    }

    private RadioButton radio(String label, int tag) {
        RadioButton rb = new RadioButton(this);
        rb.setText(label);
        rb.setTextSize(14);
        rb.setTextColor(text);
        rb.setTag(tag);
        rb.setPadding(0, (int) (4 * density), 0, (int) (4 * density));
        return rb;
    }

    private CheckBox check(String label, boolean checked) {
        CheckBox cb = new CheckBox(this);
        cb.setText(label);
        cb.setTextSize(14);
        cb.setTextColor(text);
        cb.setChecked(checked);
        cb.setPadding(0, (int) (4 * density), 0, (int) (4 * density));
        return cb;
    }

    private LinearLayout wrapCard(View content) {
        LinearLayout cardBox = new LinearLayout(this);
        cardBox.setOrientation(LinearLayout.VERTICAL);
        cardBox.setPadding((int) (14 * density), (int) (10 * density),
                (int) (14 * density), (int) (10 * density));
        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setShape(GradientDrawable.RECTANGLE);
        cardBg.setColor(card);
        cardBg.setCornerRadius(14 * density);
        cardBg.setStroke((int) density, stroke);
        cardBox.setBackground(cardBg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, (int) (14 * density));
        cardBox.setLayoutParams(lp);
        cardBox.addView(content);
        return cardBox;
    }
}
