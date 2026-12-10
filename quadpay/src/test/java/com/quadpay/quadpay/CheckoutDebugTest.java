package com.quadpay.quadpay;

import static org.junit.Assert.*;

import org.junit.Test;

public class CheckoutDebugTest {
    @Test
    public void tokenPathSegmentsAreRedactedAndQueryDropped() {
        String url = "https://gw.example.com/mobile/virtual/v2/authorize/callback/eyJhbGciOiJIUzI1NiJ9.eyJvcmRlcklkIjoiMSJ9.sig?x=secret";
        String d = CheckoutDebug.describeUrl(url);
        assertEquals("https://gw.example.com/mobile/virtual/v2/authorize/callback/<redacted>?x", d);
        assertFalse(d.contains("secret"));
    }

    @Test
    public void plainPathsAndNullsSurvive() {
        assertEquals("https://gw.example.com/a/b", CheckoutDebug.describeUrl("https://gw.example.com/a/b"));
        assertEquals("https://gw.example.com", CheckoutDebug.describeUrl("https://gw.example.com"));
        assertEquals("null", CheckoutDebug.describeUrl(null));
    }

    @Test
    public void messageDescriptionRedactsValues() {
        String d = CheckoutDebug.describeMessage("{\"type\":\"checkout.success\",\"orderId\":\"o1\",\"payment\":{\"token\":\"tok\"}}");
        assertTrue(d.contains("type=checkout.success"));
        assertTrue(d.contains("orderId=<redacted>"));
        assertTrue(d.contains("token=<redacted>"));
        assertFalse(d.contains("=tok"));
    }

    @Test
    public void nestedPaymentStructureShownWithSecretsRedacted() {
        String raw = "{\"message\":{\"messageType\":\"X\",\"schemaVersion\":2,\"checkoutId\":\"c1\"},"
                + "\"virtual\":{\"payment\":{\"type\":\"tokenized\",\"provider\":\"gr4vy\",\"token\":\"SECRETTOKEN\","
                + "\"cvc\":\"999\",\"brand\":\"visa\",\"last4\":\"4242\",\"card\":{\"number\":\"4111111111111111\"}}}}";
        String d = CheckoutDebug.describeMessage(raw);
        assertTrue(d.contains("messageType=X"));
        assertTrue(d.contains("schemaVersion=2"));
        assertTrue(d.contains("checkoutId=c1"));
        assertTrue(d.contains("type=tokenized"));
        assertTrue(d.contains("token=<redacted>"));
        assertTrue(d.contains("cvc=<redacted>"));
        assertTrue(d.contains("number=<redacted>"));
        assertFalse(d.contains("SECRETTOKEN"));
        assertFalse(d.contains("999"));
        assertFalse(d.contains("4111"));
    }

    @Test
    public void newCdnFlagValueIsShownOtherQueryValuesAreNot() {
        String d = CheckoutDebug.describeUrl("https://cdn.example.com/v1/quadpay.js?newcdn=true&email=a%40b.co");
        assertEquals("https://cdn.example.com/v1/quadpay.js?newcdn=true,email", d);
    }

    @Test
    public void staticAssetFileNamesShownButTokensStillRedacted() {
        assertEquals("https://cdn.example.com/v1/quadpay-checkout-bundle.min.js?newcdn=false",
                CheckoutDebug.describeUrl("https://cdn.example.com/v1/quadpay-checkout-bundle.min.js?newcdn=false"));
        assertEquals("https://gw.example.com/cb/<redacted>",
                CheckoutDebug.describeUrl("https://gw.example.com/cb/eyJhbGciOiJIUzI1NiJ9.eyJvcmRlcklkIjoiMSJ9.sigsigsigsigsig"));
        // a token that merely ends in an asset-like extension is not a plain file name
        assertEquals("https://gw.example.com/token/<redacted>",
                CheckoutDebug.describeUrl("https://gw.example.com/token/a1b2c3d4e5f6a7b8c9d0e1f2a3b4c5d6"));
    }
}
