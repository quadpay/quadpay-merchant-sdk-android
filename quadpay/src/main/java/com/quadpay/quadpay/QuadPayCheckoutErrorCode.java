package com.quadpay.quadpay;

import androidx.annotation.NonNull;

/**
 * Error codes of the shared mobile result contract v2. Any code the SDK does not recognise is
 * reported as {@link #CHECKOUT_FAILED}.
 */
public enum QuadPayCheckoutErrorCode {
    MISSING_TOKENS,
    CARD_DETAILS_UNAVAILABLE,
    INVALID_RESULT,
    UNSUPPORTED_PROVIDER,
    CHECKOUT_FAILED,
    CHECKOUT_TIMEOUT,
    CHECKOUT_CANCELLED;

    @NonNull
    static QuadPayCheckoutErrorCode fromCode(String code) {
        if (code != null) {
            for (QuadPayCheckoutErrorCode value : values()) {
                if (value.name().equals(code)) {
                    return value;
                }
            }
        }
        return CHECKOUT_FAILED;
    }

    /** Merchant-safe default text, used when the gateway message is missing or blank. */
    @NonNull
    String defaultMessage() {
        switch (this) {
            case MISSING_TOKENS:
                return "Payment details were not available for this checkout.";
            case CARD_DETAILS_UNAVAILABLE:
                return "Card details were not available for this checkout.";
            case INVALID_RESULT:
                return "The checkout result could not be read.";
            case UNSUPPORTED_PROVIDER:
                return "The payment provider is not supported.";
            case CHECKOUT_TIMEOUT:
                return "The checkout timed out.";
            case CHECKOUT_CANCELLED:
                return "The checkout was cancelled.";
            case CHECKOUT_FAILED:
            default:
                return "The checkout could not be completed.";
        }
    }
}
