package com.quadpay.quadpay;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.webkit.JavaScriptReplyProxy;
import androidx.webkit.WebMessageCompat;
import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;

import java.util.Collections;

/** Hosts the v2 checkout WebView for {@link QuadPay#startVirtualCheckoutV2}. */
public class QuadPayResultCheckoutActivity extends QuadPayActivity
        implements QuadPayJSMessageListener, QuadPayWebViewClient.WebViewClientCallbacks {

    static final String CHECKOUT_ID_EXTRA = "QUADPAY_CHECKOUT_ID_EXTRA";

    private QuadPayCheckoutSession session;

    static void start(@NonNull Activity activity, @NonNull String url, @NonNull String checkoutId) {
        Intent intent = new Intent(activity, QuadPayResultCheckoutActivity.class);
        intent.putExtra(QuadPay.QUADPAY_ACTIVITY_EXTRA, url);
        intent.putExtra(CHECKOUT_ID_EXTRA, checkoutId);
        activity.startActivity(intent);
    }

    @Override
    void initViews() {
        session = QuadPayCheckoutSession.find(getIntent().getStringExtra(CHECKOUT_ID_EXTRA));
        if (session == null) {
            // No active attempt (e.g. process was recreated): nothing to report to.
            finish();
            return;
        }
        session.setReleaseAction(new Runnable() {
            @Override
            public void run() {
                finish();
            }
        });
        String origin = trustedOrigin(session.getTrustedBaseUrl());
        if (origin == null || !WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) {
            // Cannot verify the sender's origin and frame: fail closed rather than expose the bridge.
            CheckoutDebug.d("origin-aware bridge unavailable -> CHECKOUT_FAILED");
            session.fail(QuadPayCheckoutErrorCode.CHECKOUT_FAILED);
            finish();
            return;
        }
        // Only the main frame of the gateway origin may reach the bridge (iframes are rejected).
        WebViewCompat.addWebMessageListener(webView, "quadpay", Collections.singleton(origin),
                new WebViewCompat.WebMessageListener() {
                    @Override
                    public void onPostMessage(@NonNull WebView view, @NonNull WebMessageCompat message,
                                              @NonNull Uri sourceOrigin, boolean isMainFrame,
                                              @NonNull JavaScriptReplyProxy replyProxy) {
                        if (!isMainFrame) {
                            CheckoutDebug.d("bridge message dropped: not from main frame");
                            return;
                        }
                        receiveMessage(message.getData());
                    }
                });
        CheckoutDebug.d("v2 checkout started checkoutId=" + session.checkoutId
                + " url=" + CheckoutDebug.describeUrl(getIntent().getStringExtra(QuadPay.QUADPAY_ACTIVITY_EXTRA)));
        webView.setWebViewClient(new QuadPayWebViewClient(this) {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                CheckoutDebug.d("request " + request.getMethod()
                        + (request.isForMainFrame() ? " [main-frame] " : " ")
                        + CheckoutDebug.describeUrl(request.getUrl().toString()));
                return super.shouldInterceptRequest(view, request);
            }

            @Override
            public void onPageStarted(WebView view, String url, android.graphics.Bitmap favicon) {
                CheckoutDebug.d("page started " + CheckoutDebug.describeUrl(url));
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                CheckoutDebug.d("page finished " + CheckoutDebug.describeUrl(url));
            }

            @Override
            public void onReceivedHttpError(WebView view, WebResourceRequest request,
                                            WebResourceResponse errorResponse) {
                if (!request.isForMainFrame()) {
                    CheckoutDebug.d("sub-resource HTTP " + errorResponse.getStatusCode() + " "
                            + request.getMethod() + " " + CheckoutDebug.describeUrl(request.getUrl().toString()));
                }
                if (request.isForMainFrame()) {
                    CheckoutDebug.d("main-frame HTTP " + errorResponse.getStatusCode() + " "
                            + CheckoutDebug.describeUrl(request.getUrl().toString()));
                    onWebViewError("http " + errorResponse.getStatusCode());
                }
            }
        });
    }

    /** scheme://host[:port] of the gateway, or null unless it is https. */
    @Nullable
    private static String trustedOrigin(@Nullable String baseUrl) {
        if (baseUrl == null) {
            return null;
        }
        Uri uri = Uri.parse(baseUrl);
        if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null) {
            return null;
        }
        return "https://" + uri.getHost() + (uri.getPort() != -1 ? ":" + uri.getPort() : "");
    }

    private void cancelCheckout() {
        CheckoutDebug.d("native cancel (back) requested");
        if (session != null) {
            session.cancel();
        }
        if (!isFinishing()) {
            finish();
        }
    }

    @Override
    public void onBackPressed() {
        cancelCheckout();
    }

    /** Called on a WebView bridge thread; hop to the UI thread before touching the WebView. */
    @Override
    public void receiveMessage(final String message) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                if (session == null || webView == null) {
                    CheckoutDebug.d("bridge message dropped: no session/webview");
                    return;
                }
                CheckoutDebug.d("bridge message received on page " + CheckoutDebug.describeUrl(webView.getUrl())
                        + " message=" + CheckoutDebug.describeMessage(message));
                session.handleBridgeMessage(webView.getUrl(), message);
            }
        });
    }

    @Override
    public void onWebViewError(@NonNull String error) {
        CheckoutDebug.d("web view error -> CHECKOUT_FAILED (" + error + ")");
        // Upstream error text is intentionally not surfaced to the merchant.
        if (session != null) {
            session.fail(QuadPayCheckoutErrorCode.CHECKOUT_FAILED);
        }
    }

    @Override
    protected void onDestroy() {
        if (session != null) {
            session.setReleaseAction(null);
            if (isFinishing()) {
                session.cancel(); // no-op if already completed
            }
        }
        if (webView != null) {
            webView.stopLoading();
        }
        super.onDestroy();
    }
}
