package com.quadpay.quadpay;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * A provider token for a card. Never contains the card number. The token is opaque: do not parse
 * it or treat it as a card number.
 */
public final class QuadPayTokenizedPayment {
    private final String provider;
    private final String token;
    private final String expiryMonth;
    private final String expiryYear;
    private final String brand;
    private final String last4;
    private final String cvc;

    QuadPayTokenizedPayment(String provider, String token, String expiryMonth, String expiryYear,
                            String brand, String last4, @Nullable String cvc) {
        this.provider = provider;
        this.token = token;
        this.expiryMonth = expiryMonth;
        this.expiryYear = expiryYear;
        this.brand = brand;
        this.last4 = last4;
        this.cvc = cvc;
    }

    /** Token provider identifier, e.g. {@code "gr4vy"}. */
    @NonNull public String getProvider() { return provider; }
    /** Opaque provider token. */
    @NonNull public String getToken() { return token; }
    /** Zero-padded month, {@code "01"} to {@code "12"}. */
    @NonNull public String getExpiryMonth() { return expiryMonth; }
    /** Four-digit year. */
    @NonNull public String getExpiryYear() { return expiryYear; }
    @NonNull public String getBrand() { return brand; }
    /** Last four digits of the card number. */
    @NonNull public String getLast4() { return last4; }
    /** Only present when the integration requires it; omitted by default. */
    @Nullable public String getCvc() { return cvc; }

    /** Deliberately excludes the token and cvc so it is safe to log. */
    @Override
    public String toString() {
        return "QuadPayTokenizedPayment{provider=" + provider + ", brand=" + brand
                + ", last4=" + last4 + "}";
    }
}
