package com.quadpay.quadpay;

import static org.junit.Assert.*;

import org.junit.Test;

public class CheckoutResultParserTest {
    static final String ID = "attempt-1";
    static final String CARDHOLDER = "{\"firstName\":\"A\",\"lastName\":\"B\",\"name\":\"A B\",\"address1\":\"1\",\"address2\":\"2\",\"city\":\"c\",\"state\":\"s\",\"postalCode\":\"p\",\"country\":\"US\"}";
    static final String CUSTOMER = "{\"firstName\":\"A\",\"lastName\":\"B\",\"address1\":\"1\",\"address2\":\"2\",\"city\":\"c\",\"state\":\"s\",\"postalCode\":\"p\",\"country\":\"US\",\"email\":\"e@x.co\",\"phoneNumber\":\"+1\"}";

    static String tokenized(String paymentOverrides) {
        return "{\"schemaVersion\":2,\"type\":\"checkout.success\",\"checkoutId\":\"" + ID + "\",\"orderId\":\"o1\","
                + "\"payment\":{\"type\":\"tokenized\",\"provider\":\"gr4vy\",\"token\":\"tok_1\",\"expiryMonth\":\"01\",\"expiryYear\":\"2030\",\"brand\":\"visa\",\"last4\":\"4242\"" + paymentOverrides + "},"
                + "\"cardholder\":" + CARDHOLDER + ",\"customer\":" + CUSTOMER + "}";
    }

    static QuadPayCheckoutResult parse(String raw) {
        return CheckoutResultParser.parse(raw, ID);
    }

    static void assertInvalid(String raw) {
        QuadPayCheckoutResult r = parse(raw);
        assertNotNull(r);
        assertEquals(QuadPayCheckoutResult.Status.FAILURE, r.getStatus());
        assertEquals(QuadPayCheckoutErrorCode.INVALID_RESULT, r.getError().getCode());
    }

    @Test
    public void tokenizedSuccess() {
        QuadPayCheckoutResult r = parse(tokenized(""));
        assertEquals(QuadPayCheckoutResult.Status.SUCCESS, r.getStatus());
        assertEquals("o1", r.getOrderId());
        assertNull(r.getRawCard());
        QuadPayTokenizedPayment p = r.getTokenizedPayment();
        assertEquals("gr4vy", p.getProvider());
        assertEquals("tok_1", p.getToken());
        assertEquals("01", p.getExpiryMonth());
        assertEquals("2030", p.getExpiryYear());
        assertEquals("4242", p.getLast4());
        assertNull(p.getCvc());
        assertNotNull(r.getCardholder());
        assertNotNull(r.getCustomer());
        assertFalse(p.toString().contains("tok_1"));
    }

    @Test
    public void tokenizedWithCvcAndUnknownFieldsIgnored() {
        QuadPayCheckoutResult r = parse(tokenized(",\"cvc\":\"123\",\"extra\":true"));
        assertEquals("123", r.getTokenizedPayment().getCvc());
        assertFalse(r.getTokenizedPayment().toString().contains("123"));
    }

    @Test
    public void nullCardholderAndCustomerAllowed() {
        String raw = tokenized("").replace(CARDHOLDER, "null").replace(CUSTOMER, "null");
        QuadPayCheckoutResult r = parse(raw);
        assertEquals(QuadPayCheckoutResult.Status.SUCCESS, r.getStatus());
        assertNull(r.getCardholder());
        assertNull(r.getCustomer());
    }

    @Test
    public void rawCardSuccess() {
        String raw = "{\"schemaVersion\":2,\"type\":\"checkout.success\",\"checkoutId\":\"" + ID + "\",\"orderId\":\"o1\","
                + "\"payment\":{\"type\":\"raw_card\",\"card\":{\"cvc\":\"123\",\"number\":\"4242424242424242\",\"expirationMonth\":\"01\",\"expirationYear\":\"2030\",\"brand\":\"visa\"}},"
                + "\"cardholder\":null,\"customer\":null}";
        QuadPayCheckoutResult r = parse(raw);
        assertEquals(QuadPayCheckoutResult.Status.SUCCESS, r.getStatus());
        assertNull(r.getTokenizedPayment());
        assertEquals("4242424242424242", r.getRawCard().number);
    }

    @Test
    public void malformedTokenizedFieldsAreInvalid() {
        assertInvalid(tokenized("").replace("\"expiryMonth\":\"01\"", "\"expiryMonth\":\"13\""));
        assertInvalid(tokenized("").replace("\"expiryMonth\":\"01\"", "\"expiryMonth\":\"1\""));
        assertInvalid(tokenized("").replace("\"2030\"", "\"30\""));
        assertInvalid(tokenized("").replace("\"4242\"", "\"42\""));
        assertInvalid(tokenized("").replace("\"tok_1\"", "\"\""));
        assertInvalid(tokenized("").replace("\"gr4vy\"", "\"\""));
        assertInvalid(tokenized("").replace("\"token\":\"tok_1\",", ""));
        assertInvalid(tokenized(",\"cvc\":\"\""));
    }

    @Test
    public void malformedEnvelopeIsInvalid() {
        assertInvalid(tokenized("").replace("\"schemaVersion\":2", "\"schemaVersion\":3"));
        assertInvalid(tokenized("").replace("\"schemaVersion\":2,", ""));
        assertInvalid(tokenized("").replace("checkout.success", "checkout.weird"));
        assertInvalid(tokenized("").replace("\"type\":\"tokenized\"", "\"type\":\"crypto\""));
        assertInvalid(tokenized("").replace("\"orderId\":\"o1\"", "\"orderId\":\"\""));
        assertInvalid(tokenized("").replace(CUSTOMER, "\"nope\""));
    }

    @Test
    public void errorMapsKnownAndUnknownCodes() {
        String known = "{\"schemaVersion\":2,\"type\":\"checkout.error\",\"checkoutId\":\"" + ID + "\",\"orderId\":null,\"error\":{\"code\":\"MISSING_TOKENS\",\"message\":\"Nope\"}}";
        QuadPayCheckoutResult r = parse(known);
        assertEquals(QuadPayCheckoutResult.Status.FAILURE, r.getStatus());
        assertEquals(QuadPayCheckoutErrorCode.MISSING_TOKENS, r.getError().getCode());
        assertEquals("Nope", r.getError().getMessage());
        assertNull(r.getOrderId());

        QuadPayCheckoutResult unknown = parse(known.replace("MISSING_TOKENS", "SOMETHING_NEW"));
        assertEquals(QuadPayCheckoutErrorCode.CHECKOUT_FAILED, unknown.getError().getCode());

        QuadPayCheckoutResult blank = parse(known.replace("Nope", ""));
        assertFalse(blank.getError().getMessage().isEmpty());
    }

    @Test
    public void cancelledCodeIsCancelledOutcome() {
        String raw = "{\"schemaVersion\":2,\"type\":\"checkout.error\",\"checkoutId\":\"" + ID + "\",\"orderId\":null,\"error\":{\"code\":\"CHECKOUT_CANCELLED\",\"message\":\"x\"}}";
        assertEquals(QuadPayCheckoutResult.Status.CANCELLED, parse(raw).getStatus());
    }

    @Test
    public void unattributableMessagesAreIgnored() {
        assertNull(parse(null));
        assertNull(parse(""));
        assertNull(parse("not json"));
        assertNull(parse("[1,2]"));
        assertNull(parse("{}"));
        assertNull(parse(tokenized("").replace(ID, "other-attempt")));
        assertNull(parse(tokenized("").replace("\"checkoutId\":\"" + ID + "\"", "\"checkoutId\":7")));
        StringBuilder big = new StringBuilder("{\"checkoutId\":\"" + ID + "\",\"x\":\"");
        for (int i = 0; i < CheckoutResultParser.MAX_MESSAGE_LENGTH; i++) big.append('a');
        assertNull(parse(big.append("\"}").toString()));
    }

    @Test
    public void envelopeFromCdnScriptIsUnwrapped() {
        String success = "{\"messageType\":\"VirtualCheckoutResultMessage\",\"message\":" + tokenized("") + "}";
        QuadPayCheckoutResult r = parse(success);
        assertEquals(QuadPayCheckoutResult.Status.SUCCESS, r.getStatus());
        assertEquals("tok_1", r.getTokenizedPayment().getToken());

        String error = "{\"messageType\":\"CheckoutErrorMessage\",\"message\":{\"schemaVersion\":2,\"type\":\"checkout.error\",\"checkoutId\":\"" + ID + "\",\"orderId\":null,\"error\":{\"code\":\"CARD_DETAILS_UNAVAILABLE\",\"message\":\"Card details could not be retrieved.\"}}}";
        QuadPayCheckoutResult e = parse(error);
        assertEquals(QuadPayCheckoutErrorCode.CARD_DETAILS_UNAVAILABLE, e.getError().getCode());
    }

    @Test
    public void envelopeForAnotherAttemptOrLegacyEnvelopeIsIgnored() {
        String other = "{\"messageType\":\"VirtualCheckoutResultMessage\",\"message\":" + tokenized("").replace(ID, "other") + "}";
        assertNull(parse(other));
        String legacy = "{\"messageType\":\"VirtualCheckoutSuccessfulMessage\",\"message\":{\"orderId\":\"o\",\"card\":{}}}";
        assertNull(parse(legacy));
    }
}
