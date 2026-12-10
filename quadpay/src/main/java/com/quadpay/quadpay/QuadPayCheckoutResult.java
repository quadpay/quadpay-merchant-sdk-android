package com.quadpay.quadpay;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * Exactly one outcome of a checkout started with {@link QuadPay#startVirtualCheckoutV2}.
 *
 * <p>On {@link Status#SUCCESS} exactly one of {@link #getTokenizedPayment()} and
 * {@link #getRawCard()} is non-null.
 */
public final class QuadPayCheckoutResult {
    public enum Status { SUCCESS, FAILURE, CANCELLED }

    private final Status status;
    private final String checkoutId;
    private final String orderId;
    private final QuadPayTokenizedPayment tokenizedPayment;
    private final QuadPayCard rawCard;
    private final QuadPayCardholder cardholder;
    private final QuadPayCustomer customer;
    private final QuadPayCheckoutError error;

    private QuadPayCheckoutResult(Status status, String checkoutId, String orderId,
                                  QuadPayTokenizedPayment tokenizedPayment, QuadPayCard rawCard,
                                  QuadPayCardholder cardholder, QuadPayCustomer customer,
                                  QuadPayCheckoutError error) {
        this.status = status;
        this.checkoutId = checkoutId;
        this.orderId = orderId;
        this.tokenizedPayment = tokenizedPayment;
        this.rawCard = rawCard;
        this.cardholder = cardholder;
        this.customer = customer;
        this.error = error;
    }

    static QuadPayCheckoutResult success(String checkoutId, String orderId,
                                         @Nullable QuadPayTokenizedPayment tokenized,
                                         @Nullable QuadPayCard rawCard,
                                         @Nullable QuadPayCardholder cardholder,
                                         @Nullable QuadPayCustomer customer) {
        return new QuadPayCheckoutResult(Status.SUCCESS, checkoutId, orderId, tokenized, rawCard,
                cardholder, customer, null);
    }

    static QuadPayCheckoutResult failure(String checkoutId, @Nullable String orderId,
                                         QuadPayCheckoutErrorCode code, @Nullable String message) {
        String safe = (message == null || message.trim().isEmpty()) ? code.defaultMessage() : message;
        return new QuadPayCheckoutResult(Status.FAILURE, checkoutId, orderId, null, null, null,
                null, new QuadPayCheckoutError(code, safe));
    }

    static QuadPayCheckoutResult cancelled(String checkoutId, @Nullable String orderId) {
        return new QuadPayCheckoutResult(Status.CANCELLED, checkoutId, orderId, null, null, null,
                null, null);
    }

    @NonNull public Status getStatus() { return status; }
    /** Opaque per-attempt identifier created by the SDK. Safe to use as a correlation ID. */
    @NonNull public String getCheckoutId() { return checkoutId; }
    /** Set on success; may also be set on failure/cancellation if an order already existed. */
    @Nullable public String getOrderId() { return orderId; }
    @Nullable public QuadPayTokenizedPayment getTokenizedPayment() { return tokenizedPayment; }
    @Nullable public QuadPayCard getRawCard() { return rawCard; }
    @Nullable public QuadPayCardholder getCardholder() { return cardholder; }
    @Nullable public QuadPayCustomer getCustomer() { return customer; }
    /** Non-null only for {@link Status#FAILURE}. */
    @Nullable public QuadPayCheckoutError getError() { return error; }

    /** Never includes payment, cardholder or customer data. */
    @Override
    public String toString() {
        return "QuadPayCheckoutResult{status=" + status + ", checkoutId=" + checkoutId
                + (error != null ? ", error=" + error.getCode() : "") + "}";
    }
}
