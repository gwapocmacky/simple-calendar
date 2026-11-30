package com.elegantcal.app.local;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.method.PasswordTransformationMethod;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

public class SecretSettingsPanel {
    private final Context context;
    private final Prefs prefs;
    private final Runnable onSaved;

    public SecretSettingsPanel(Context context, Prefs prefs, Runnable onSaved) {
        this.context = context;
        this.prefs = prefs;
        this.onSaved = onSaved;
    }

    private int dialogTheme() {
        return prefs.isDarkMode() ? R.style.AppDialogThemeDark : R.style.AppDialogThemeLight;
    }

    public void show() {
        final float density = context.getResources().getDisplayMetrics().density;
        final boolean isDark = prefs.isDarkMode();
        final int accent = prefs.getAccentColor();

        int dialogBg = isDark ? 0xff12151c : 0xffffffff;
        int cardBg = isDark ? 0xff1a1e28 : 0xfff8fafc;
        int cardStroke = isDark ? 0xff282c38 : 0xffe2e8f0;
        int inputBg = isDark ? 0xff242836 : 0xffffffff;
        int inputStroke = isDark ? 0xff3b4052 : 0xffcbd5e1;

        int textPrimary = isDark ? 0xfff1f5f9 : 0xff0f172a;
        int textSecondary = isDark ? 0xff94a3b8 : 0xff64748b;
        int textMuted = isDark ? 0xff64748b : 0xff94a3b8;

        ScrollView scroll = new ScrollView(context);
        scroll.setVerticalScrollBarEnabled(false);

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding((int) (22 * density), (int) (22 * density), (int) (22 * density), (int) (22 * density));

        GradientDrawable rootBg = new GradientDrawable();
        rootBg.setShape(GradientDrawable.RECTANGLE);
        rootBg.setColor(dialogBg);
        rootBg.setCornerRadius(20 * density);
        root.setBackground(rootBg);

        scroll.addView(root);

        // Header
        LinearLayout headerRow = new LinearLayout(context);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);
        headerRow.setPadding(0, 0, 0, (int) (4 * density));

        View accentPill = new View(context);
        GradientDrawable pillBg = new GradientDrawable();
        pillBg.setShape(GradientDrawable.RECTANGLE);
        pillBg.setColor(accent);
        pillBg.setCornerRadius(3 * density);
        accentPill.setBackground(pillBg);
        LinearLayout.LayoutParams pillLp = new LinearLayout.LayoutParams((int) (4 * density), (int) (26 * density));
        pillLp.rightMargin = (int) (12 * density);
        accentPill.setLayoutParams(pillLp);
        headerRow.addView(accentPill);

        LinearLayout titleCol = new LinearLayout(context);
        titleCol.setOrientation(LinearLayout.VERTICAL);

        TextView tvTitle = new TextView(context);
        tvTitle.setText("Secret Settings");
        tvTitle.setTextSize(20);
        tvTitle.setTypeface(null, Typeface.BOLD);
        tvTitle.setTextColor(textPrimary);
        titleCol.addView(tvTitle);

        TextView tvSubtitle = new TextView(context);
        tvSubtitle.setText("Rate multipliers, app lock, and privacy controls");
        tvSubtitle.setTextSize(11);
        tvSubtitle.setTextColor(textSecondary);
        titleCol.addView(tvSubtitle);

        headerRow.addView(titleCol);
        root.addView(headerRow);

        // Divider
        View div1 = new View(context);
        div1.setBackgroundColor(cardStroke);
        LinearLayout.LayoutParams dlp1 = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1);
        dlp1.setMargins(0, (int) (12 * density), 0, (int) (16 * density));
        div1.setLayoutParams(dlp1);
        root.addView(div1);

        // Section 1: Multipliers Card
        LinearLayout multCard = new LinearLayout(context);
        multCard.setOrientation(LinearLayout.VERTICAL);
        multCard.setPadding((int) (14 * density), (int) (12 * density), (int) (14 * density), (int) (14 * density));

        GradientDrawable mcBg = new GradientDrawable();
        mcBg.setShape(GradientDrawable.RECTANGLE);
        mcBg.setColor(cardBg);
        mcBg.setCornerRadius(14 * density);
        mcBg.setStroke((int) (1 * density), cardStroke);
        multCard.setBackground(mcBg);

        TextView tvMultHeader = new TextView(context);
        tvMultHeader.setText("Rate Multipliers");
        tvMultHeader.setTextSize(14);
        tvMultHeader.setTypeface(null, Typeface.BOLD);
        tvMultHeader.setTextColor(textPrimary);
        tvMultHeader.setPadding(0, 0, 0, (int) (10 * density));
        multCard.addView(tvMultHeader);

        // Overtime Row
        final EditText etOtMult = createMultiplierRow(context, multCard,
                "Overtime", "Regular ÷ 8 × 1.25 × mult",
                String.valueOf(prefs.overtimeMultiplier()),
                textPrimary, textMuted, inputBg, inputStroke, density);

        // Holiday Row
        final EditText etHolMult = createMultiplierRow(context, multCard,
                "Holiday", "Regular × mult",
                String.valueOf(prefs.holidayMultiplier()),
                textPrimary, textMuted, inputBg, inputStroke, density);

        // Double Pay Row
        final EditText etDpMult = createMultiplierRow(context, multCard,
                "Double Pay", "Regular × mult",
                String.valueOf(prefs.doublePayMultiplier()),
                textPrimary, textMuted, inputBg, inputStroke, density);

        root.addView(multCard);

        // Section 2: Include in Total Card
        LinearLayout incCard = new LinearLayout(context);
        incCard.setOrientation(LinearLayout.VERTICAL);
        incCard.setPadding((int) (14 * density), (int) (12 * density), (int) (14 * density), (int) (14 * density));
        LinearLayout.LayoutParams icLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        icLp.setMargins(0, (int) (14 * density), 0, 0);
        incCard.setLayoutParams(icLp);

        GradientDrawable icBg = new GradientDrawable();
        icBg.setShape(GradientDrawable.RECTANGLE);
        icBg.setColor(cardBg);
        icBg.setCornerRadius(14 * density);
        icBg.setStroke((int) (1 * density), cardStroke);
        incCard.setBackground(icBg);

        TextView tvIncHeader = new TextView(context);
        tvIncHeader.setText("Include in Monthly & Day Totals");
        tvIncHeader.setTextSize(14);
        tvIncHeader.setTypeface(null, Typeface.BOLD);
        tvIncHeader.setTextColor(textPrimary);
        tvIncHeader.setPadding(0, 0, 0, (int) (8 * density));
        incCard.addView(tvIncHeader);

        final CheckBox cbRegular = createCheckBox(context, "Regular Pay", prefs.includeRegular(), textPrimary, accent);
        final CheckBox cbOvertime = createCheckBox(context, "Overtime Earnings", prefs.includeOvertime(), textPrimary, accent);
        final CheckBox cbHoliday = createCheckBox(context, "Holiday Earnings", prefs.includeHoliday(), textPrimary, accent);
        final CheckBox cbDoublePay = createCheckBox(context, "Double Pay Earnings", prefs.includeDoublePay(), textPrimary, accent);
        final CheckBox cbExtra = createCheckBox(context, "Extra / Bonus Earnings", prefs.includeExtra(), textPrimary, accent);
        final CheckBox cbSplitBar = createCheckBox(context, "Show month split bar (1–15 / 16–end)", prefs.showMonthSplitBar(), textPrimary, accent);

        incCard.addView(cbRegular);
        incCard.addView(cbOvertime);
        incCard.addView(cbHoliday);
        incCard.addView(cbDoublePay);
        incCard.addView(cbExtra);
        incCard.addView(cbSplitBar);

        root.addView(incCard);

        // Section 3: App Lock Card
        LinearLayout lockCard = new LinearLayout(context);
        lockCard.setOrientation(LinearLayout.VERTICAL);
        lockCard.setPadding((int) (14 * density), (int) (12 * density), (int) (14 * density), (int) (14 * density));
        LinearLayout.LayoutParams lcLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lcLp.setMargins(0, (int) (14 * density), 0, 0);
        lockCard.setLayoutParams(lcLp);

        GradientDrawable lcBg = new GradientDrawable();
        lcBg.setShape(GradientDrawable.RECTANGLE);
        lcBg.setColor(cardBg);
        lcBg.setCornerRadius(14 * density);
        lcBg.setStroke((int) (1 * density), cardStroke);
        lockCard.setBackground(lcBg);

        TextView tvLockHeader = new TextView(context);
        tvLockHeader.setText(R.string.app_lock);
        tvLockHeader.setTextSize(14);
        tvLockHeader.setTypeface(null, Typeface.BOLD);
        tvLockHeader.setTextColor(textPrimary);
        tvLockHeader.setPadding(0, 0, 0, (int) (8 * density));
        lockCard.addView(tvLockHeader);

        final CheckBox cbAppLock = createCheckBox(context, context.getString(R.string.enable_app_lock),
                prefs.isAppLockEnabled(), textPrimary, accent);
        final CheckBox cbBiometric = createCheckBox(context, context.getString(R.string.fingerprint_unlock),
                prefs.isBiometricEnabled(), textPrimary, accent);
        boolean biometricAvailable = BiometricHelper.isAvailable(context);
        if (!biometricAvailable) {
            cbBiometric.setChecked(false);
            cbBiometric.setEnabled(false);
            cbBiometric.setText(context.getString(R.string.fingerprint_unlock) + " (not available)");
        }
        lockCard.addView(cbAppLock);
        lockCard.addView(cbBiometric);

        final TextView tvPinStatus = new TextView(context);
        tvPinStatus.setText(prefs.hasPin() ? "PIN is set" : "No PIN set");
        tvPinStatus.setTextSize(12);
        tvPinStatus.setTextColor(textSecondary);
        tvPinStatus.setPadding(0, (int) (4 * density), 0, (int) (6 * density));
        lockCard.addView(tvPinStatus);

        final Button btnSetPin = new Button(context);
        btnSetPin.setText(prefs.hasPin() ? R.string.change_pin : R.string.set_pin);
        btnSetPin.setTextSize(13);
        btnSetPin.setTypeface(null, Typeface.BOLD);
        btnSetPin.setTextColor(accent);
        btnSetPin.setBackgroundColor(Color.TRANSPARENT);
        btnSetPin.setPadding(0, 0, 0, 0);
        btnSetPin.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showPinDialog(tvPinStatus, btnSetPin, cbAppLock);
            }
        });
        lockCard.addView(btnSetPin);

        final TextView tvRecoveryStatus = new TextView(context);
        tvRecoveryStatus.setTextSize(12);
        tvRecoveryStatus.setTextColor(textSecondary);
        tvRecoveryStatus.setPadding(0, (int) (6 * density), 0, (int) (6 * density));
        updateRecoveryStatus(tvRecoveryStatus);
        lockCard.addView(tvRecoveryStatus);

        final Button btnRecovery = new Button(context);
        btnRecovery.setText(prefs.hasRecovery() ? R.string.change_recovery : R.string.set_recovery);
        btnRecovery.setTextSize(13);
        btnRecovery.setTypeface(null, Typeface.BOLD);
        btnRecovery.setTextColor(accent);
        btnRecovery.setBackgroundColor(Color.TRANSPARENT);
        btnRecovery.setPadding(0, 0, 0, 0);
        btnRecovery.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showRecoverySetup(tvRecoveryStatus, btnRecovery);
            }
        });
        lockCard.addView(btnRecovery);
        root.addView(lockCard);

        // Action Buttons Row
        LinearLayout actionsRow = new LinearLayout(context);
        actionsRow.setOrientation(LinearLayout.HORIZONTAL);
        actionsRow.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams actLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        actLp.setMargins(0, (int) (18 * density), 0, 0);
        actionsRow.setLayoutParams(actLp);

        Button btnResetFab = new Button(context);
        btnResetFab.setText(R.string.reset_fab_position);
        btnResetFab.setTextSize(13);
        btnResetFab.setTextColor(textSecondary);
        btnResetFab.setBackgroundColor(Color.TRANSPARENT);

        Button btnCancel = new Button(context);
        btnCancel.setText("Cancel");
        btnCancel.setTextSize(13);
        btnCancel.setTextColor(textSecondary);
        btnCancel.setBackgroundColor(Color.TRANSPARENT);

        Button btnApply = new Button(context);
        btnApply.setText("Save Settings");
        btnApply.setTextSize(13);
        btnApply.setTypeface(null, Typeface.BOLD);
        btnApply.setTextColor(Color.WHITE);

        GradientDrawable applyBg = new GradientDrawable();
        applyBg.setShape(GradientDrawable.RECTANGLE);
        applyBg.setColor(accent);
        applyBg.setCornerRadius(10 * density);
        btnApply.setBackground(applyBg);
        btnApply.setPadding((int) (16 * density), (int) (8 * density), (int) (16 * density), (int) (8 * density));

        actionsRow.addView(btnResetFab);

        View resetGap = new View(context);
        resetGap.setLayoutParams(new LinearLayout.LayoutParams((int) (6 * density), 1));
        actionsRow.addView(resetGap);

        actionsRow.addView(btnCancel);

        View gap = new View(context);
        gap.setLayoutParams(new LinearLayout.LayoutParams((int) (8 * density), 1));
        actionsRow.addView(gap);

        actionsRow.addView(btnApply);
        root.addView(actionsRow);

        AlertDialog.Builder builder = new AlertDialog.Builder(context, dialogTheme());
        builder.setView(scroll);
        final AlertDialog dialog = builder.create();
        dialog.show();

        btnResetFab.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                prefs.resetFabPosition();
                dialog.dismiss();
                if (onSaved != null) {
                    onSaved.run();
                }
            }
        });

        btnCancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });

        btnApply.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    double ot = Double.parseDouble(etOtMult.getText().toString().trim());
                    prefs.setOvertimeMultiplier(ot);
                } catch (Exception ex) {
                    prefs.setOvertimeMultiplier(1.25);
                }
                try {
                    double hol = Double.parseDouble(etHolMult.getText().toString().trim());
                    prefs.setHolidayMultiplier(hol);
                } catch (Exception ex) {
                    prefs.setHolidayMultiplier(1.30);
                }
                try {
                    double dp = Double.parseDouble(etDpMult.getText().toString().trim());
                    prefs.setDoublePayMultiplier(dp);
                } catch (Exception ex) {
                    prefs.setDoublePayMultiplier(2.00);
                }

                prefs.setIncludeRegular(cbRegular.isChecked());
                prefs.setIncludeOvertime(cbOvertime.isChecked());
                prefs.setIncludeHoliday(cbHoliday.isChecked());
                prefs.setIncludeDoublePay(cbDoublePay.isChecked());
                prefs.setIncludeExtra(cbExtra.isChecked());
                prefs.setShowMonthSplitBar(cbSplitBar.isChecked());

                boolean wantLock = cbAppLock.isChecked();
                if (wantLock && !prefs.hasPin()) {
                    Toast.makeText(context, R.string.pin_required, Toast.LENGTH_SHORT).show();
                    return;
                }
                prefs.setAppLockEnabled(wantLock);
                prefs.setBiometricEnabled(wantLock && cbBiometric.isChecked());

                dialog.dismiss();

                if (onSaved != null) {
                    onSaved.run();
                }
            }
        });
    }

    private void updateRecoveryStatus(TextView status) {
        if (prefs.hasRecovery()) {
            status.setText("Recovery: " + prefs.getRecoveryQuestion());
        } else {
            status.setText(R.string.recovery_not_set);
        }
        status.setMaxLines(2);
        status.setEllipsize(android.text.TextUtils.TruncateAt.END);
    }

    private void showRecoverySetup(final TextView status, final Button button) {
        float density = context.getResources().getDisplayMetrics().density;
        LinearLayout box = new LinearLayout(context);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding((int) (20 * density), (int) (8 * density),
                (int) (20 * density), 0);

        TextView hint = new TextView(context);
        hint.setText("Used on the lock screen if you forget your PIN.");
        hint.setTextSize(12);
        hint.setTextColor(prefs.isDarkMode() ? 0xff94a3b8 : 0xff64748b);
        hint.setPadding(0, 0, 0, (int) (12 * density));
        box.addView(hint);

        final EditText question = new EditText(context);
        question.setHint(R.string.recovery_question);
        question.setSingleLine(true);
        question.setText(prefs.getRecoveryQuestion());
        box.addView(question);

        final EditText answer = new EditText(context);
        answer.setHint(R.string.secret_answer);
        answer.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        answer.setSingleLine(true);
        box.addView(answer);

        AlertDialog.Builder builder = new AlertDialog.Builder(context, dialogTheme());
        builder.setTitle(prefs.hasRecovery() ? R.string.change_recovery : R.string.set_recovery);
        builder.setView(box);
        builder.setPositiveButton(R.string.save_recovery, null);
        builder.setNegativeButton("Cancel", null);
        final AlertDialog dialog = builder.create();
        dialog.setOnShowListener(new DialogInterface.OnShowListener() {
            @Override
            public void onShow(DialogInterface d) {
                dialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        String q = question.getText().toString().trim();
                        String a = answer.getText().toString().trim();
                        if (q.isEmpty() || a.isEmpty()) {
                            Toast.makeText(context, R.string.recovery_required, Toast.LENGTH_SHORT).show();
                            return;
                        }
                        prefs.setRecovery(q, a);
                        updateRecoveryStatus(status);
                        button.setText(R.string.change_recovery);
                        Toast.makeText(context, R.string.recovery_saved, Toast.LENGTH_SHORT).show();
                        dialog.dismiss();
                    }
                });
            }
        });
        dialog.show();
    }

    private void showPinDialog(final TextView status, final Button setButton, final CheckBox lockCheck) {
        float density = context.getResources().getDisplayMetrics().density;
        LinearLayout box = new LinearLayout(context);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding((int) (20 * density), (int) (8 * density),
                (int) (20 * density), 0);

        TextView hint = new TextView(context);
        hint.setText("Use 4 to 8 digits. The PIN is stored as a salted hash.");
        hint.setTextSize(12);
        hint.setTextColor(prefs.isDarkMode() ? 0xff94a3b8 : 0xff64748b);
        hint.setPadding(0, 0, 0, (int) (12 * density));
        box.addView(hint);

        final EditText first = new EditText(context);
        first.setHint(R.string.new_pin);
        first.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        first.setTransformationMethod(PasswordTransformationMethod.getInstance());
        first.setFilters(new InputFilter[]{new InputFilter.LengthFilter(8)});
        first.setSingleLine(true);
        box.addView(first);

        final EditText second = new EditText(context);
        second.setHint(R.string.confirm_pin);
        second.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        second.setTransformationMethod(PasswordTransformationMethod.getInstance());
        second.setFilters(new InputFilter[]{new InputFilter.LengthFilter(8)});
        second.setSingleLine(true);
        box.addView(second);

        AlertDialog.Builder builder = new AlertDialog.Builder(context, dialogTheme());
        builder.setTitle(prefs.hasPin() ? R.string.change_pin : R.string.set_pin);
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
                            Toast.makeText(context, R.string.pin_length_error, Toast.LENGTH_SHORT).show();
                            return;
                        }
                        if (!pin.equals(confirm)) {
                            Toast.makeText(context, R.string.pin_mismatch, Toast.LENGTH_SHORT).show();
                            return;
                        }
                        prefs.setPin(pin);
                        lockCheck.setChecked(true);
                        status.setText("PIN is set");
                        setButton.setText(R.string.change_pin);
                        Toast.makeText(context, R.string.pin_set, Toast.LENGTH_SHORT).show();
                        dialog.dismiss();
                    }
                });
            }
        });
        dialog.show();
    }

    private static EditText createMultiplierRow(Context ctx, LinearLayout parent,
                                                 String label, String formula, String initialVal,
                                                 int textColor, int textMuted, int inputBg, int inputStroke, float density) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, (int) (4 * density), 0, (int) (6 * density));

        LinearLayout labelCol = new LinearLayout(ctx);
        labelCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams lcp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        labelCol.setLayoutParams(lcp);

        TextView tvLabel = new TextView(ctx);
        tvLabel.setText(label);
        tvLabel.setTextSize(13);
        tvLabel.setTypeface(null, Typeface.BOLD);
        tvLabel.setTextColor(textColor);
        labelCol.addView(tvLabel);

        TextView tvFormula = new TextView(ctx);
        tvFormula.setText(formula);
        tvFormula.setTextSize(11);
        tvFormula.setTextColor(textMuted);
        labelCol.addView(tvFormula);

        row.addView(labelCol);

        EditText et = new EditText(ctx);
        et.setText(initialVal);
        et.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        et.setTextColor(textColor);
        et.setTextSize(14);
        et.setGravity(Gravity.CENTER);

        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.RECTANGLE);
        bg.setColor(inputBg);
        bg.setCornerRadius(8 * density);
        bg.setStroke((int) (1 * density), inputStroke);
        et.setBackground(bg);

        LinearLayout.LayoutParams etLp = new LinearLayout.LayoutParams((int) (70 * density), (int) (40 * density));
        et.setLayoutParams(etLp);

        row.addView(et);
        parent.addView(row);
        return et;
    }

    private static CheckBox createCheckBox(Context ctx, String label, boolean checked, int textColor, int accent) {
        CheckBox cb = new CheckBox(ctx);
        cb.setText(label);
        cb.setTextSize(13);
        cb.setTextColor(textColor);
        cb.setChecked(checked);
        return cb;
    }
}
