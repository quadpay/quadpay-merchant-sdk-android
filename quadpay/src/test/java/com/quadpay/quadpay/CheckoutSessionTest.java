package com.quadpay.quadpay;

import static org.junit.Assert.*;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;

public class CheckoutSessionTest {
    static final String BASE = "https://gateway.example.com";
    static final String GOOD_PAGE = "https://gateway.example.com/mobile/virtual/v2/callback";
    final List<QuadPayCheckoutResult> results = new ArrayList<>();
    int releases = 0;

    QuadPayCheckoutSession newSession() {
        QuadPayCheckoutSession s = new QuadPayCheckoutSession(CheckoutResultParserTest.ID,
                new QuadPayCheckoutResultCallback() {
                    @Override
                    public void onResult(QuadPayCheckoutResult result) {
                        results.add(result);
                    }
                }, BASE, new Executor() {
                    @Override
                    public void execute(Runnable command) {
                        command.run();
                    }
                });
        s.setReleaseAction(new Runnable() {
            @Override
            public void run() {
                releases++;
            }
        });
        return s;
    }

    @Test
    public void completesOnceAndReleases() {
        QuadPayCheckoutSession s = newSession();
        String msg = CheckoutResultParserTest.tokenized("");
        assertTrue(s.handleBridgeMessage(GOOD_PAGE, msg));
        assertFalse(s.handleBridgeMessage(GOOD_PAGE, msg)); // duplicate
        s.cancel();                                          // late event
        s.fail(QuadPayCheckoutErrorCode.CHECKOUT_FAILED);
        assertEquals(1, results.size());
        assertEquals(QuadPayCheckoutResult.Status.SUCCESS, results.get(0).getStatus());
        assertEquals(1, releases);
    }

    @Test
    public void untrustedPageOrWrongAttemptDoesNotComplete() {
        QuadPayCheckoutSession s = newSession();
        String msg = CheckoutResultParserTest.tokenized("");
        assertFalse(s.handleBridgeMessage("https://evil.example.com/x", msg));
        assertFalse(s.handleBridgeMessage("http://gateway.example.com/x", msg));
        assertFalse(s.handleBridgeMessage("https://gateway.example.com.evil.com/x", msg));
        assertFalse(s.handleBridgeMessage("https://gateway.example.com:8443/x", msg));
        assertFalse(s.handleBridgeMessage(null, msg));
        assertFalse(s.handleBridgeMessage(GOOD_PAGE, msg.replace(CheckoutResultParserTest.ID, "other")));
        assertFalse(s.handleBridgeMessage(GOOD_PAGE, "garbage"));
        assertEquals(0, results.size());
        assertFalse(s.isCompleted());
        // still completable by the real thing
        assertTrue(s.handleBridgeMessage(GOOD_PAGE, msg));
    }

    @Test
    public void malformedMessageForThisAttemptYieldsInvalidResult() {
        QuadPayCheckoutSession s = newSession();
        String msg = CheckoutResultParserTest.tokenized("").replace("\"schemaVersion\":2", "\"schemaVersion\":9");
        assertTrue(s.handleBridgeMessage(GOOD_PAGE, msg));
        assertEquals(QuadPayCheckoutErrorCode.INVALID_RESULT, results.get(0).getError().getCode());
    }

    @Test
    public void cancelProducesCancelledOnce() {
        QuadPayCheckoutSession s = newSession();
        s.cancel();
        s.cancel();
        assertEquals(1, results.size());
        assertEquals(QuadPayCheckoutResult.Status.CANCELLED, results.get(0).getStatus());
    }

    @Test
    public void failProducesSafeFailure() {
        QuadPayCheckoutSession s = newSession();
        s.fail(QuadPayCheckoutErrorCode.CHECKOUT_FAILED);
        assertEquals(QuadPayCheckoutErrorCode.CHECKOUT_FAILED, results.get(0).getError().getCode());
    }

    @Test
    public void legacyCancelFromTrustedPageCancels() {
        QuadPayCheckoutSession s = newSession();
        assertTrue(s.handleBridgeMessage(GOOD_PAGE, "{\"messageType\":\"CheckoutCancelledMessage\"}"));
        assertEquals(QuadPayCheckoutResult.Status.CANCELLED, results.get(0).getStatus());
        assertEquals(1, releases);
    }

    @Test
    public void legacyCancelFromUntrustedPageIgnored() {
        QuadPayCheckoutSession s = newSession();
        assertFalse(s.handleBridgeMessage("https://evil.example.com/x", "{\"messageType\":\"CheckoutCancelledMessage\"}"));
        assertEquals(0, results.size());
    }

    @Test
    public void legacySuccessIsNeverAccepted() {
        QuadPayCheckoutSession s = newSession();
        assertFalse(s.handleBridgeMessage(GOOD_PAGE,
                "{\"messageType\":\"VirtualCheckoutSuccessfulMessage\",\"message\":{}}"));
        assertEquals(0, results.size());
    }
}
