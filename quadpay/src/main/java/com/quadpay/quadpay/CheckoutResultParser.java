package com.quadpay.quadpay;

import androidx.annotation.Nullable;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.regex.Pattern;

/** Parses shared mobile result contract v2 messages. Never throws and never logs payloads. */
final class CheckoutResultParser {
    static final int SCHEMA_VERSION = 2;
    static final int MAX_MESSAGE_LENGTH = 64 * 1024;

    private static final Pattern MONTH = Pattern.compile("^(0[1-9]|1[0-2])$");
    private static final Pattern YEAR = Pattern.compile("^[0-9]{4}$");
    private static final Pattern LAST4 = Pattern.compile("^[0-9]{4}$");

    private CheckoutResultParser() {}

    /**
     * @return the outcome for this attempt, or null when the message cannot be attributed to
     * {@code expectedCheckoutId} (not JSON, oversized, missing or different checkoutId) and must
     * be ignored. A message for this attempt that is otherwise malformed yields INVALID_RESULT.
     */
    @Nullable
    static QuadPayCheckoutResult parse(@Nullable String raw, String expectedCheckoutId) {
        if (raw == null || raw.length() > MAX_MESSAGE_LENGTH) {
            return null;
        }
        final JSONObject json;
        try {
            json = unwrapEnvelope(new JSONObject(raw));
        } catch (JSONException | RuntimeException e) {
            return null;
        }
        if (!expectedCheckoutId.equals(stringOrNull(json.opt("checkoutId")))) {
            return null;
        }
        try {
            return parseForAttempt(json, expectedCheckoutId);
        } catch (JSONException | RuntimeException e) {
            return invalid(expectedCheckoutId);
        }
    }

    /**
     * The CDN callback script reuses the existing bridge transport, so the v2 result arrives as
     * {@code {"messageType":"VirtualCheckoutResultMessage"|"CheckoutErrorMessage","message":<v2 result>}}.
     * A bare v2 result (as written in the contract) is accepted too. Only an envelope whose inner
     * object carries a checkoutId is unwrapped; the v1 envelopes never do.
     */
    private static JSONObject unwrapEnvelope(JSONObject json) {
        if (!json.has("checkoutId")) {
            Object inner = json.opt("message");
            if (inner instanceof JSONObject && ((JSONObject) inner).has("checkoutId")) {
                return (JSONObject) inner;
            }
        }
        return json;
    }

    /**
     * The page's existing close/cancel control posts the v1 {@code CheckoutCancelledMessage},
     * which has no checkoutId. Only a cancel is accepted in this form: it carries no data and can
     * only end the active attempt. v1 success messages are never accepted.
     */
    static boolean isLegacyCancel(@Nullable String raw) {
        if (raw == null || raw.length() > MAX_MESSAGE_LENGTH) {
            return false;
        }
        try {
            JSONObject json = new JSONObject(raw);
            return "CheckoutCancelledMessage".equals(stringOrNull(json.opt("messageType")))
                    && !json.has("checkoutId");
        } catch (JSONException | RuntimeException e) {
            return false;
        }
    }

    private static QuadPayCheckoutResult parseForAttempt(JSONObject json, String checkoutId)
            throws JSONException {
        if (!isSchemaVersion2(json.opt("schemaVersion"))) {
            return invalid(checkoutId);
        }
        String type = stringOrNull(json.opt("type"));
        if ("checkout.success".equals(type)) {
            return parseSuccess(json, checkoutId);
        } else if ("checkout.error".equals(type)) {
            return parseError(json, checkoutId);
        }
        return invalid(checkoutId);
    }

    private static QuadPayCheckoutResult parseSuccess(JSONObject json, String checkoutId)
            throws JSONException {
        String orderId = nonEmpty(json.opt("orderId"));
        JSONObject payment = objectOrNull(json.opt("payment"));
        if (orderId == null || payment == null) {
            return invalid(checkoutId);
        }
        QuadPayCardholder cardholder = null;
        QuadPayCustomer customer = null;
        if (isPresent(json.opt("cardholder"))) {
            cardholder = new QuadPayCardholder(requireObject(json.opt("cardholder")));
        }
        if (isPresent(json.opt("customer"))) {
            customer = new QuadPayCustomer(requireObject(json.opt("customer")));
        }

        String paymentType = stringOrNull(payment.opt("type"));
        if ("tokenized".equals(paymentType)) {
            String provider = nonEmpty(payment.opt("provider"));
            String token = nonEmpty(payment.opt("token"));
            String month = stringOrNull(payment.opt("expiryMonth"));
            String year = stringOrNull(payment.opt("expiryYear"));
            String brand = nonEmpty(payment.opt("brand"));
            String last4 = stringOrNull(payment.opt("last4"));
            Object cvcValue = payment.opt("cvc");
            String cvc = isPresent(cvcValue) ? nonEmpty(cvcValue) : null;
            if (provider == null || token == null || brand == null
                    || month == null || !MONTH.matcher(month).matches()
                    || year == null || !YEAR.matcher(year).matches()
                    || last4 == null || !LAST4.matcher(last4).matches()
                    || (isPresent(cvcValue) && cvc == null)) {
                return invalid(checkoutId);
            }
            return QuadPayCheckoutResult.success(checkoutId, orderId,
                    new QuadPayTokenizedPayment(provider, token, month, year, brand, last4, cvc),
                    null, cardholder, customer);
        } else if ("raw_card".equals(paymentType)) {
            JSONObject cardJson = requireObject(payment.opt("card"));
            for (String field : new String[]{"cvc", "number", "expirationMonth", "expirationYear", "brand"}) {
                if (nonEmpty(cardJson.opt(field)) == null) {
                    return invalid(checkoutId);
                }
            }
            QuadPayCard card = new QuadPayCard(cardJson);
            return QuadPayCheckoutResult.success(checkoutId, orderId, null, card, cardholder,
                    customer);
        }
        return invalid(checkoutId);
    }

    private static QuadPayCheckoutResult parseError(JSONObject json, String checkoutId) {
        JSONObject error = objectOrNull(json.opt("error"));
        if (error == null) {
            return invalid(checkoutId);
        }
        QuadPayCheckoutErrorCode code = QuadPayCheckoutErrorCode.fromCode(
                stringOrNull(error.opt("code")));
        String orderId = nonEmpty(json.opt("orderId"));
        if (code == QuadPayCheckoutErrorCode.CHECKOUT_CANCELLED) {
            return QuadPayCheckoutResult.cancelled(checkoutId, orderId);
        }
        return QuadPayCheckoutResult.failure(checkoutId, orderId, code,
                stringOrNull(error.opt("message")));
    }

    private static QuadPayCheckoutResult invalid(String checkoutId) {
        return QuadPayCheckoutResult.failure(checkoutId, null,
                QuadPayCheckoutErrorCode.INVALID_RESULT, null);
    }

    private static boolean isSchemaVersion2(Object value) {
        if (!(value instanceof Number)) {
            return false;
        }
        double d = ((Number) value).doubleValue();
        return d == SCHEMA_VERSION;
    }

    private static boolean isPresent(Object value) {
        return value != null && value != JSONObject.NULL;
    }

    private static JSONObject requireObject(Object value) throws JSONException {
        if (value instanceof JSONObject) {
            return (JSONObject) value;
        }
        throw new JSONException("expected object");
    }

    @Nullable
    private static JSONObject objectOrNull(Object value) {
        return value instanceof JSONObject ? (JSONObject) value : null;
    }

    @Nullable
    private static String stringOrNull(Object value) {
        return value instanceof String ? (String) value : null;
    }

    @Nullable
    private static String nonEmpty(Object value) {
        String s = stringOrNull(value);
        return (s == null || s.trim().isEmpty()) ? null : s;
    }
}
