package com.quadpay.quadpay;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.net.URI;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * One startVirtualCheckoutV2 attempt. Owns the opaque checkoutId, validates bridge messages
 * against the active attempt and trusted page, and delivers at most one terminal callback on the
 * main thread.
 */
final class QuadPayCheckoutSession {
    private static final Object LOCK = new Object();
    private static QuadPayCheckoutSession active;

    final String checkoutId;
    private final QuadPayCheckoutResultCallback callback;
    private final String trustedBaseUrl;
    private final Executor mainExecutor;
    private final AtomicBoolean completed = new AtomicBoolean(false);
    private volatile Runnable releaseAction;

    QuadPayCheckoutSession(@NonNull String checkoutId,
                           @NonNull QuadPayCheckoutResultCallback callback,
                           @NonNull String trustedBaseUrl,
                           @NonNull Executor mainExecutor) {
        this.checkoutId = checkoutId;
        this.callback = callback;
        this.trustedBaseUrl = trustedBaseUrl;
        this.mainExecutor = mainExecutor;
    }

    static Executor mainThreadExecutor() {
        final Handler handler = new Handler(Looper.getMainLooper());
        return new Executor() {
            @Override
            public void execute(Runnable command) {
                handler.post(command);
            }
        };
    }

    /** Registers a new active attempt, or returns null when one is already in progress. */
    @Nullable
    static QuadPayCheckoutSession begin(@NonNull QuadPayCheckoutResultCallback callback,
                                        @NonNull String trustedBaseUrl) {
        synchronized (LOCK) {
            if (active != null) {
                return null;
            }
            active = new QuadPayCheckoutSession(UUID.randomUUID().toString(), callback,
                    trustedBaseUrl, mainThreadExecutor());
            return active;
        }
    }

    @Nullable
    static QuadPayCheckoutSession find(@Nullable String checkoutId) {
        synchronized (LOCK) {
            if (active != null && active.checkoutId.equals(checkoutId) && !active.completed.get()) {
                return active;
            }
            return null;
        }
    }

    /** Test hook. */
    static void reset() {
        synchronized (LOCK) {
            active = null;
        }
    }

    /** Called on the main thread when the attempt finishes, to release the WebView/activity. */
    void setReleaseAction(@Nullable Runnable releaseAction) {
        this.releaseAction = releaseAction;
    }

    String getTrustedBaseUrl() {
        return trustedBaseUrl;
    }

    boolean isCompleted() {
        return completed.get();
    }

    /**
     * @param currentPageUrl URL of the document currently loaded in the main frame
     * @return true if the message completed the attempt
     */
    boolean handleBridgeMessage(@Nullable String currentPageUrl, @Nullable String raw) {
        if (completed.get()) {
            CheckoutDebug.d("bridge message ignored: attempt already completed");
            return false;
        }
        if (!isTrustedPage(currentPageUrl, trustedBaseUrl)) {
            CheckoutDebug.d("bridge message ignored: untrusted page " + CheckoutDebug.describeUrl(currentPageUrl)
                    + " (trusted base " + CheckoutDebug.describeUrl(trustedBaseUrl) + ")");
            return false;
        }
        QuadPayCheckoutResult result = CheckoutResultParser.parse(raw, checkoutId);
        if (result == null && CheckoutResultParser.isLegacyCancel(raw)) {
            CheckoutDebug.d("legacy cancel message from trusted page -> CHECKOUT_CANCELLED");
            result = QuadPayCheckoutResult.cancelled(checkoutId, null);
        }
        if (result == null) {
            CheckoutDebug.dMessage("bridge message ignored: not v2 JSON for checkoutId=" + checkoutId
                    + " message=", raw);
            return false;
        }
        CheckoutDebug.dMessage("bridge message accepted: " + result + " message=", raw);
        return complete(result);
    }

    void cancel() {
        complete(QuadPayCheckoutResult.cancelled(checkoutId, null));
    }

    void fail(@NonNull QuadPayCheckoutErrorCode code) {
        complete(QuadPayCheckoutResult.failure(checkoutId, null, code, null));
    }

    private boolean complete(@NonNull final QuadPayCheckoutResult result) {
        if (!completed.compareAndSet(false, true)) {
            return false;
        }
        // `active` stays reserved until the main-thread release has run, so a second checkout
        // cannot reuse this attempt's (singleTop) activity and then have it closed under it.
        mainExecutor.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    Runnable release = releaseAction;
                    releaseAction = null;
                    if (release != null) {
                        release.run();
                    }
                } finally {
                    synchronized (LOCK) {
                        if (active == QuadPayCheckoutSession.this) {
                            active = null;
                        }
                    }
                    logOutcome(result);
                    callback.onResult(result);
                }
            }
        });
        return true;
    }

    private static void logOutcome(QuadPayCheckoutResult result) {
        try {
            Log.i("QuadPaySDK", "checkout outcome=" + result.getStatus()
                    + " code=" + (result.getError() != null ? result.getError().getCode() : "none")
                    + " platform=android sdk=" + BuildConfig.VERSION_NAME
                    + " checkoutId=" + result.getCheckoutId());
        } catch (RuntimeException ignored) {
            // android.util.Log unavailable (plain JVM unit tests)
        }
    }

    /** True when the page is https on exactly the gateway origin. */
    static boolean isTrustedPage(@Nullable String pageUrl, @NonNull String baseUrl) {
        if (pageUrl == null) {
            return false;
        }
        try {
            URI page = new URI(pageUrl);
            URI base = new URI(baseUrl);
            return page.getScheme() != null && base.getScheme() != null
                    && "https".equalsIgnoreCase(page.getScheme())
                    && page.getScheme().equalsIgnoreCase(base.getScheme())
                    && page.getHost() != null && base.getHost() != null
                    && page.getHost().equalsIgnoreCase(base.getHost())
                    && effectivePort(page) == effectivePort(base);
        } catch (Exception e) {
            return false;
        }
    }

    private static int effectivePort(URI uri) {
        return uri.getPort() != -1 ? uri.getPort() : 443;
    }
}
