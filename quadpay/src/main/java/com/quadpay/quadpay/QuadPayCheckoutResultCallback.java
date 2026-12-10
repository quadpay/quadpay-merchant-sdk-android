package com.quadpay.quadpay;

import androidx.annotation.NonNull;

/**
 * Receives the outcome of {@link QuadPay#startVirtualCheckoutV2}. Called exactly once, on the
 * main thread.
 */
public interface QuadPayCheckoutResultCallback {
    void onResult(@NonNull QuadPayCheckoutResult result);
}
