package com.elegantcal.app.local;

import android.app.Activity;
import android.content.Context;
import android.os.Build;
import android.os.CancellationSignal;

public class BiometricHelper {

    public interface Callback {
        void onSuccess();
        void onError(String message);
    }

    public static boolean isAvailable(Context context) {
        if (Build.VERSION.SDK_INT < 23) return false;
        try {
            return FingerprintAuthImpl.isAvailable(context);
        } catch (Throwable t) {
            return false;
        }
    }

    public static CancellationSignal authenticate(Activity activity, final Callback callback) {
        if (Build.VERSION.SDK_INT < 23) {
            callback.onError("Fingerprint unlock is not available on this device.");
            return null;
        }
        try {
            return FingerprintAuthImpl.authenticate(activity, callback);
        } catch (Throwable t) {
            callback.onError("Could not start fingerprint unlock.");
            return null;
        }
    }
}
