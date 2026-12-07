package com.quadpay.quadpay;

import static org.junit.Assert.*;

import org.junit.Test;

public class UrlBuilderTest {
    @Test
    public void v2UrlHasV2PathCheckoutIdAndQaFrontendsInDebug() {
        QuadPay.initialize(new QuadPay.Configuration.Builder("m-1")
                .setEnvironment(QuadPay.Environment.CI)
                .setLocale(QuadPay.Locale.US)
                .build());
        QuadPayCheckoutDetails details = new QuadPayCheckoutDetails();
        details.amount = "100";
        String url = QuadPayURLBuilder.buildResultCheckoutURL(details, "attempt-1");
        assertTrue(url, url.contains("/mobile/virtual/v2/authorize/?"));
        assertTrue(url, url.contains("&metadata.checkoutId=attempt-1"));
        assertTrue(url, url.contains("MerchantId=m-1"));
        assertEquals(BuildConfig.DEBUG, url.contains("&useQaFrontends=true"));
        assertFalse(url, url.contains("newcdn"));
    }

    @Test
    public void legacyUrlsAreUnchanged() {
        QuadPay.initialize(new QuadPay.Configuration.Builder("m-1")
                .setEnvironment(QuadPay.Environment.CI)
                .setLocale(QuadPay.Locale.US)
                .build());
        QuadPayCheckoutDetails details = new QuadPayCheckoutDetails();
        String url = QuadPayURLBuilder.buildVirtualCheckoutURL(details);
        assertTrue(url.contains("/mobile/virtual/authorize/?"));
        assertFalse(url.contains("newcdn"));
        assertFalse(url.contains("checkoutId"));
    }
}
