package com.elegantcal.app.local;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Base64;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Locale;

public class Prefs {
    private static final String PREF_NAME = "elegant_calendar_prefs";
    private static final String KEY_DARK_MODE = "key_dark_mode";
    private static final String KEY_ACCENT_COLOR = "key_accent_color";
    private static final String KEY_FAB_X = "key_fab_x";
    private static final String KEY_FAB_Y = "key_fab_y";
    private static final String KEY_PRIVACY_MODE = "key_privacy_mode";
    private static final String KEY_COMPACT_CALENDAR = "key_compact_calendar";
    private static final String KEY_APP_LOCK = "key_app_lock";
    private static final String KEY_BIOMETRIC = "key_biometric";
    private static final String KEY_PIN_HASH = "key_pin_hash";
    private static final String KEY_PIN_SALT = "key_pin_salt";
    private static final String KEY_PIN_LENGTH = "key_pin_length";
    private static final String KEY_RECOVERY_QUESTION = "key_recovery_question";
    private static final String KEY_RECOVERY_HASH = "key_recovery_hash";
    private static final String KEY_RECOVERY_SALT = "key_recovery_salt";

    private final SharedPreferences sp;

    public Prefs(Context context) {
        this.sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public boolean isDarkMode() {
        return sp.getBoolean(KEY_DARK_MODE, true); // default dark
    }

    public void setDarkMode(boolean dark) {
        sp.edit().putBoolean(KEY_DARK_MODE, dark).apply();
    }

    public int getAccentColor() {
        return sp.getInt(KEY_ACCENT_COLOR, 0xff7c6af7);
    }

    public void setAccentColor(int color) {
        sp.edit().putInt(KEY_ACCENT_COLOR, color).apply();
    }

    // Multipliers
    public double overtimeMultiplier() {
        return Double.parseDouble(sp.getString("overtime_mult", "1.25"));
    }

    public void setOvertimeMultiplier(double v) {
        sp.edit().putString("overtime_mult", String.valueOf(v)).apply();
    }

    public double holidayMultiplier() {
        return Double.parseDouble(sp.getString("holiday_mult", "1.30"));
    }

    public void setHolidayMultiplier(double v) {
        sp.edit().putString("holiday_mult", String.valueOf(v)).apply();
    }

    public double doublePayMultiplier() {
        return Double.parseDouble(sp.getString("double_pay_mult", "2.00"));
    }

    public void setDoublePayMultiplier(double v) {
        sp.edit().putString("double_pay_mult", String.valueOf(v)).apply();
    }

    // Component includes in total
    public boolean includeRegular() {
        return sp.getBoolean("include_regular", true);
    }

    public void setIncludeRegular(boolean v) {
        sp.edit().putBoolean("include_regular", v).apply();
    }

    public boolean includeOvertime() {
        return sp.getBoolean("include_overtime", true);
    }

    public void setIncludeOvertime(boolean v) {
        sp.edit().putBoolean("include_overtime", v).apply();
    }

    public boolean includeHoliday() {
        return sp.getBoolean("include_holiday", true);
    }

    public void setIncludeHoliday(boolean v) {
        sp.edit().putBoolean("include_holiday", v).apply();
    }

    public boolean includeDoublePay() {
        return sp.getBoolean("include_double_pay", true);
    }

    public void setIncludeDoublePay(boolean v) {
        sp.edit().putBoolean("include_double_pay", v).apply();
    }

    public boolean includeExtra() {
        return sp.getBoolean("include_extra", true);
    }

    public void setIncludeExtra(boolean v) {
        sp.edit().putBoolean("include_extra", v).apply();
    }

    public boolean showMonthSplitBar() {
        return sp.getBoolean("show_month_split_bar", true);
    }

    public void setShowMonthSplitBar(boolean v) {
        sp.edit().putBoolean("show_month_split_bar", v).apply();
    }

    public float getFabXRatio() {
        return sp.getFloat(KEY_FAB_X, -1f);
    }

    public float getFabYRatio() {
        return sp.getFloat(KEY_FAB_Y, -1f);
    }

    public void setFabPosition(float xRatio, float yRatio) {
        sp.edit().putFloat(KEY_FAB_X, xRatio).putFloat(KEY_FAB_Y, yRatio).apply();
    }

    public void resetFabPosition() {
        sp.edit().remove(KEY_FAB_X).remove(KEY_FAB_Y).apply();
    }

    public boolean isPrivacyMode() {
        return sp.getBoolean(KEY_PRIVACY_MODE, false);
    }

    public void setPrivacyMode(boolean v) {
        sp.edit().putBoolean(KEY_PRIVACY_MODE, v).apply();
    }

    public boolean isCompactCalendar() {
        return sp.getBoolean(KEY_COMPACT_CALENDAR, false);
    }

    public void setCompactCalendar(boolean v) {
        sp.edit().putBoolean(KEY_COMPACT_CALENDAR, v).apply();
    }

    public boolean isAppLockEnabled() {
        return sp.getBoolean(KEY_APP_LOCK, false);
    }

    public void setAppLockEnabled(boolean v) {
        sp.edit().putBoolean(KEY_APP_LOCK, v).apply();
    }

    public boolean isBiometricEnabled() {
        return sp.getBoolean(KEY_BIOMETRIC, false);
    }

    public void setBiometricEnabled(boolean v) {
        sp.edit().putBoolean(KEY_BIOMETRIC, v).apply();
    }

    public boolean hasPin() {
        return sp.contains(KEY_PIN_HASH) && sp.contains(KEY_PIN_SALT);
    }

    public int getPinLength() {
        return sp.getInt(KEY_PIN_LENGTH, 4);
    }

    public void setPin(String pin) {
        try {
            byte[] salt = new byte[16];
            new SecureRandom().nextBytes(salt);
            byte[] hash = hashPin(pin, salt);
            sp.edit()
                    .putString(KEY_PIN_SALT, Base64.encodeToString(salt, Base64.NO_WRAP))
                    .putString(KEY_PIN_HASH, Base64.encodeToString(hash, Base64.NO_WRAP))
                    .putInt(KEY_PIN_LENGTH, pin.length())
                    .apply();
        } catch (Exception ignored) {
        }
    }

    public boolean checkPin(String pin) {
        if (pin == null || !hasPin()) return false;
        try {
            byte[] salt = Base64.decode(sp.getString(KEY_PIN_SALT, ""), Base64.NO_WRAP);
            byte[] expected = Base64.decode(sp.getString(KEY_PIN_HASH, ""), Base64.NO_WRAP);
            byte[] actual = hashPin(pin, salt);
            return MessageDigest.isEqual(expected, actual);
        } catch (Exception e) {
            return false;
        }
    }

    public void clearPin() {
        sp.edit().remove(KEY_PIN_HASH).remove(KEY_PIN_SALT).remove(KEY_PIN_LENGTH).apply();
    }

    public boolean hasRecovery() {
        return sp.contains(KEY_RECOVERY_QUESTION)
                && sp.contains(KEY_RECOVERY_HASH)
                && sp.contains(KEY_RECOVERY_SALT);
    }

    public String getRecoveryQuestion() {
        return sp.getString(KEY_RECOVERY_QUESTION, "");
    }

    public void setRecovery(String question, String answer) {
        try {
            String normalized = answer.trim().toLowerCase(Locale.US);
            byte[] salt = new byte[16];
            new SecureRandom().nextBytes(salt);
            byte[] hash = hashPin(normalized, salt);
            sp.edit()
                    .putString(KEY_RECOVERY_QUESTION, question.trim())
                    .putString(KEY_RECOVERY_SALT, Base64.encodeToString(salt, Base64.NO_WRAP))
                    .putString(KEY_RECOVERY_HASH, Base64.encodeToString(hash, Base64.NO_WRAP))
                    .apply();
        } catch (Exception ignored) {
        }
    }

    public boolean checkRecoveryAnswer(String answer) {
        if (answer == null || !hasRecovery()) return false;
        try {
            String normalized = answer.trim().toLowerCase(Locale.US);
            byte[] salt = Base64.decode(sp.getString(KEY_RECOVERY_SALT, ""), Base64.NO_WRAP);
            byte[] expected = Base64.decode(sp.getString(KEY_RECOVERY_HASH, ""), Base64.NO_WRAP);
            byte[] actual = hashPin(normalized, salt);
            return MessageDigest.isEqual(expected, actual);
        } catch (Exception e) {
            return false;
        }
    }

    public void clearRecovery() {
        sp.edit().remove(KEY_RECOVERY_QUESTION).remove(KEY_RECOVERY_HASH)
                .remove(KEY_RECOVERY_SALT).apply();
    }

    private static byte[] hashPin(String pin, byte[] salt) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        digest.update(salt);
        return digest.digest(pin.getBytes(StandardCharsets.UTF_8));
    }
}
