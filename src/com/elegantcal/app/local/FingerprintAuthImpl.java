package com.elegantcal.app.local;

import android.app.Activity;
import android.content.Context;
import android.hardware.fingerprint.FingerprintManager;
import android.os.CancellationSignal;

public class FingerprintAuthImpl {

    static boolean isAvailable(Context context) {
        try {
            FingerprintManager fm = (FingerprintManager) context.getSystemService(Context.FINGERPRINT_SERVICE);
            return fm != null && fm.isHardwareDetected() && fm.hasEnrolledFingerprints();
        } catch (Throwable t) {
            return false;
        }
    }

    static CancellationSignal authenticate(Activity activity, final BiometricHelper.Callback callback) {
        FingerprintManager fm = (FingerprintManager) activity.getSystemService(Context.FINGERPRINT_SERVICE);
        if (fm == null || !fm.isHardwareDetected() || !fm.hasEnrolledFingerprints()) {
            callback.onError("Fingerprint unlock is not available on this device.");
            return null;
        }
        final CancellationSignal signal = new CancellationSignal();
        fm.authenticate(null, signal, 0, new FingerprintManager.AuthenticationCallback() {
            @Override
            public void onAuthenticationSucceeded(FingerprintManager.AuthenticationResult result) {
                callback.onSuccess();
            }

            @Override
            public void onAuthenticationError(int errorCode, CharSequence errString) {
                callback.onError(errString == null ? "Fingerprint cancelled." : errString.toString());
            }

            @Override
            public void onAuthenticationHelp(int helpCode, CharSequence helpString) {
                callback.onError(helpString == null ? "Fingerprint not recognized." : helpString.toString());
            }

            @Override
            public void onAuthenticationFailed() {
                callback.onError("Fingerprint not recognized. Try again.");
            }
        }, null);
        return signal;
    }
}
