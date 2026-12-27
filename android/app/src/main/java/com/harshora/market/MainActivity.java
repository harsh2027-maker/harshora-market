package com.harshora.market;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.Window;
import android.webkit.SafeBrowsingResponse;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

public final class MainActivity extends Activity {
    private static final String SITE_URL =
            "https://harsh2027-maker.github.io/harshora-market/";
    private static final String SITE_HOST = "harsh2027-maker.github.io";
    private static final String STORE_UPI_ID = "poonam9650@naviaxis";

    private WebView webView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Window window = getWindow();
        window.setStatusBarColor(Color.rgb(31, 25, 20));
        window.setNavigationBarColor(Color.rgb(31, 25, 20));

        webView = new WebView(this);
        webView.setBackgroundColor(Color.WHITE);
        webView.getSettings().setJavaScriptEnabled(true);
        webView.getSettings().setDomStorageEnabled(true);
        webView.getSettings().setMixedContentMode(
                android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        webView.setWebViewClient(new StoreWebViewClient());
        webView.setWebChromeClient(new WebChromeClient());
        setContentView(webView);

        if (savedInstanceState == null) {
            webView.loadUrl(SITE_URL);
        } else {
            webView.restoreState(savedInstanceState);
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        webView.saveState(outState);
        super.onSaveInstanceState(outState);
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }

    private final class StoreWebViewClient extends WebViewClient {
        @Override
        public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
            Uri uri = request.getUrl();
            if ("https".equalsIgnoreCase(uri.getScheme())
                    && SITE_HOST.equalsIgnoreCase(uri.getHost())) {
                return false;
            }

            if ("https".equalsIgnoreCase(uri.getScheme())) {
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, uri));
                } catch (ActivityNotFoundException exception) {
                    Toast.makeText(MainActivity.this, "No browser app is available.", Toast.LENGTH_SHORT)
                            .show();
                }
            } else if ("upi".equalsIgnoreCase(uri.getScheme())
                    && "pay".equalsIgnoreCase(uri.getHost())
                    && STORE_UPI_ID.equals(uri.getQueryParameter("pa"))) {
                try {
                    Intent paymentIntent = new Intent(Intent.ACTION_VIEW, uri);
                    startActivity(Intent.createChooser(paymentIntent, "Pay with UPI app"));
                } catch (ActivityNotFoundException exception) {
                    Toast.makeText(MainActivity.this, "No UPI app is available.", Toast.LENGTH_SHORT)
                            .show();
                }
            }
            return true;
        }

        @Override
        public void onSafeBrowsingHit(
                WebView view,
                WebResourceRequest request,
                int threatType,
                SafeBrowsingResponse callback) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                callback.backToSafety(true);
            } else {
                super.onSafeBrowsingHit(view, request, threatType, callback);
            }
        }
    }
}
