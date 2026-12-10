package com.quadpay.quadpay;

import androidx.annotation.NonNull;

/** A checkout failure. {@link #getMessage()} is safe to show to the merchant's user. */
public final class QuadPayCheckoutError {
    private final QuadPayCheckoutErrorCode code;
    private final String message;

    QuadPayCheckoutError(@NonNull QuadPayCheckoutErrorCode code, @NonNull String message) {
        this.code = code;
        this.message = message;
    }

    @NonNull
    public QuadPayCheckoutErrorCode getCode() {
        return code;
    }

    @NonNull
    public String getMessage() {
        return message;
    }

    @Override
    public String toString() {
        return code + ": " + message;
    }
}
