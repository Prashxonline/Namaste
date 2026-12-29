package com.noob.music

import android.app.Activity
import android.net.Uri
import android.net.http.SslError
import android.os.Build
import android.os.Bundle
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.SslErrorHandler
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import com.noob.music.data.AccountStore
import com.noob.music.data.YouTubeAccount

/**
 * F-221: Google's own sign-in page in a WebView. NoobMusic never sees the password; when the page lands on
 * YouTube Music and a session cookie exists, that cookie is kept ([AccountStore.youTubeCookie]) and the screen
 * closes. Unverified against the live page: Google may refuse embedded sign-in on some devices or at some times.
 */
class YouTubeSignInActivity : Activity() {

    private lateinit var web: WebView
    private var backCallback: OnBackInvokedCallback? = null

    @Suppress("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = FrameLayout(this).apply { fitsSystemWindows = true }
        web = WebView(this).apply {
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            // Google refuses sign-in in a WebView that says so in its user agent ("; wv").
            settings.userAgentString = settings.userAgentString.replace("; wv", "")
        }
        root.addView(web)
        setContentView(root)
        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(web, true)
        }
        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val uri = request.url ?: return true
                if (!uri.scheme.equals("https", ignoreCase = true)) return true
                val host = uri.host?.lowercase().orEmpty()
                return !isAllowedAuthHost(host)
            }

            override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, error: SslError) {
                handler.cancel()
            }

            override fun onPageFinished(view: WebView, url: String?) {
                val host = url?.let { runCatching { Uri.parse(it).host?.lowercase() }.getOrNull() }
                if (host != "music.youtube.com") return
                val cookie = CookieManager.getInstance().getCookie(YouTubeAccount.ORIGIN).orEmpty()
                if (YouTubeAccount.isSignedIn(cookie)) {
                    AccountStore(this@YouTubeSignInActivity).youTubeCookie = cookie
                    CookieManager.getInstance().flush()
                    setResult(RESULT_OK)
                    finish()
                }
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val cb = OnBackInvokedCallback {
                if (web.canGoBack()) web.goBack() else finish()
            }
            backCallback = cb
            onBackInvokedDispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, cb)
        }
        web.loadUrl(YouTubeAccount.SIGN_IN_URL)
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (web.canGoBack()) web.goBack() else super.onBackPressed()
    }

    override fun onDestroy() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            backCallback?.let { onBackInvokedDispatcher.unregisterOnBackInvokedCallback(it) }
            backCallback = null
        }
        // The WebView must not outlive the activity: it holds the page and its script engine.
        (web.parent as? ViewGroup)?.removeView(web)
        web.destroy()
        super.onDestroy()
    }

    companion object {
        private val ALLOWED_AUTH_HOSTS = setOf(
            "music.youtube.com",
            "www.youtube.com",
            "youtube.com",
            "accounts.youtube.com",
            "accounts.google.com",
            "myaccount.google.com",
            "ssl.gstatic.com",
            "www.gstatic.com",
            "fonts.gstatic.com",
            "lh3.googleusercontent.com",
        )

        private fun isAllowedAuthHost(host: String): Boolean {
            if (host.isBlank()) return false
            return host in ALLOWED_AUTH_HOSTS
        }

        /** Forgets the web session too, so the next sign-in starts clean. */
        fun clearWebSession() {
            CookieManager.getInstance().removeAllCookies(null)
            CookieManager.getInstance().flush()
        }
    }
}
