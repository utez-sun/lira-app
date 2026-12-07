package com.lira.tracker.ui

import android.annotation.SuppressLint
import android.os.Bundle
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import com.lira.tracker.data.preferences.AppPreferences
import java.util.regex.Pattern

class YandexAuthActivity : ComponentActivity() {

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val webView = WebView(this)
        setContentView(webView)

        webView.settings.javaScriptEnabled = true
        webView.settings.domStorageEnabled = true

        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val url = request?.url?.toString() ?: return false
                if (tryExtractToken(url)) return true
                return false
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                super.onPageStarted(view, url, favicon)
                if (url != null) {
                    tryExtractToken(url)
                }
            }
        }

        webView.loadUrl(OAUTH_URL)
    }

    private fun tryExtractToken(url: String): Boolean {
        val matcher = Pattern.compile("access_token=([^&]+)").matcher(url)
        if (matcher.find()) {
            val token = matcher.group(1)
            if (!token.isNullOrBlank()) {
                AppPreferences(this).yandexToken = token
                setResult(RESULT_OK)
                finish()
                return true
            }
        }
        return false
    }

    companion object {
        private const val OAUTH_URL =
            "https://oauth.yandex.ru/authorize?response_type=token&client_id=23cabbbdc6cd418abb4b39c32c41195d"
    }
}
