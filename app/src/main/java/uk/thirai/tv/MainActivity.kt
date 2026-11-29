package uk.thirai.tv

import android.annotation.SuppressLint
import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.Toast

class MainActivity : Activity() {

    companion object {
        private const val START_URL = "https://thirai.uk/androidtv/"
        private const val MIN_SPLASH_MS = 1800L      // logo is always shown at least this long
        private const val MAX_SPLASH_MS = 15000L     // never get stuck on the splash
        private const val SEEK_SECONDS = 10
    }

    private lateinit var root: FrameLayout
    private lateinit var webView: WebView
    private lateinit var splash: View

    private val handler = Handler(Looper.getMainLooper())
    private var splashStart = 0L
    private var splashScheduled = false
    private var onErrorPage = false
    private var lastBackPress = 0L

    private var customView: View? = null
    private var customViewCallback: WebChromeClient.CustomViewCallback? = null

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContentView(R.layout.activity_main)

        root = findViewById(R.id.root)
        webView = findViewById(R.id.webview)
        splash = findViewById(R.id.splash)
        splashStart = SystemClock.uptimeMillis()

        webView.setBackgroundColor(Color.BLACK)
        webView.isFocusable = true
        webView.isFocusableInTouchMode = true

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            cacheMode = WebSettings.LOAD_DEFAULT
            allowFileAccess = false
            userAgentString = "$userAgentString ThiraiTV/1.0 AndroidTV"
        }

        webView.webViewClient = object : WebViewClient() {
            override fun onPageStarted(view: WebView, url: String, favicon: android.graphics.Bitmap?) {
                if (url.startsWith("http")) onErrorPage = false
            }

            override fun onPageFinished(view: WebView, url: String) {
                dismissSplash()
            }

            @Suppress("OVERRIDE_DEPRECATION", "DEPRECATION")
            override fun onReceivedError(
                view: WebView, errorCode: Int, description: String?, failingUrl: String?
            ) {
                // Main-frame failures only (e.g. no internet): show a retry page
                showErrorPage()
            }

            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val scheme = request.url.scheme ?: return true
                // Keep http(s) inside the app; block intent:/market:/etc.
                return scheme != "http" && scheme != "https"
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onShowCustomView(view: View, callback: CustomViewCallback) {
                if (customView != null) {
                    callback.onCustomViewHidden()
                    return
                }
                customView = view
                customViewCallback = callback
                view.setBackgroundColor(Color.BLACK)
                root.addView(
                    view,
                    FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                )
                webView.visibility = View.INVISIBLE
            }

            override fun onHideCustomView() {
                val v = customView ?: return
                root.removeView(v)
                customView = null
                customViewCallback?.onCustomViewHidden()
                customViewCallback = null
                webView.visibility = View.VISIBLE
                webView.requestFocus()
            }

            override fun onPermissionRequest(request: PermissionRequest) {
                // Only allow DRM (protected media) for thirai.uk
                val host = request.origin.host ?: ""
                val ours = host == "thirai.uk" || host.endsWith(".thirai.uk")
                val allowed = request.resources
                    .filter { it == PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID }
                    .toTypedArray()
                if (ours && allowed.isNotEmpty()) request.grant(allowed) else request.deny()
            }
        }

        webView.loadUrl(START_URL)
        handler.postDelayed({ dismissSplash() }, MAX_SPLASH_MS)
    }

    // ---- Splash ---------------------------------------------------------

    private fun dismissSplash() {
        if (splashScheduled) return
        splashScheduled = true
        val elapsed = SystemClock.uptimeMillis() - splashStart
        val wait = (MIN_SPLASH_MS - elapsed).coerceAtLeast(0L)
        handler.postDelayed({
            splash.animate()
                .alpha(0f)
                .setDuration(450)
                .withEndAction {
                    splash.visibility = View.GONE
                    webView.requestFocus()
                }
                .start()
        }, wait)
    }

    // ---- Offline page -----------------------------------------------------

    private fun showErrorPage() {
        onErrorPage = true
        val html = """
            <html><head><meta name="viewport" content="width=device-width, initial-scale=1">
            <style>
              html,body{margin:0;height:100%;background:#000;color:#fff;font-family:sans-serif}
              .c{height:100%;display:flex;flex-direction:column;align-items:center;justify-content:center;text-align:center}
              h1{font-size:44px;margin:0 0 12px}
              p{font-size:26px;color:#aaa;margin:0 0 36px}
              button{font-size:28px;padding:16px 48px;border-radius:12px;border:3px solid transparent;background:#222;color:#fff}
              button:focus{outline:none;border-color:#fff;background:#333}
            </style></head><body><div class="c">
              <h1>Can't reach Thirai</h1>
              <p>Check your internet connection, then try again.</p>
              <button id="r" autofocus onclick="location.href='$START_URL'">Try again</button>
            </div><script>document.getElementById('r').focus()</script></body></html>
        """.trimIndent()
        webView.loadDataWithBaseURL(null, html, "text/html", "utf-8", null)
        dismissSplash()
    }

    // ---- Remote control -------------------------------------------------

    private fun runVideoJs(body: String) {
        webView.evaluateJavascript(
            "(function(){var v=document.querySelector('video');if(!v)return;$body})();", null
        )
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val js = when (event.keyCode) {
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> "if(v.paused){v.play()}else{v.pause()}"
            KeyEvent.KEYCODE_MEDIA_PLAY -> "v.play()"
            KeyEvent.KEYCODE_MEDIA_PAUSE -> "v.pause()"
            KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> "v.currentTime+=$SEEK_SECONDS"
            KeyEvent.KEYCODE_MEDIA_REWIND -> "v.currentTime-=$SEEK_SECONDS"
            else -> null
        }
        if (js != null) {
            if (event.action == KeyEvent.ACTION_DOWN) runVideoJs(js)
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    @Suppress("OVERRIDE_DEPRECATION", "DEPRECATION")
    override fun onBackPressed() {
        // 1) Close fullscreen video first
        if (customView != null) {
            webView.webChromeClient?.onHideCustomView()
            return
        }
        // 2) Let the site handle Back if it defines window.onTvBack() returning true
        webView.evaluateJavascript(
            "(typeof window.onTvBack==='function')?!!window.onTvBack():false"
        ) { handled ->
            if (handled == "true") return@evaluateJavascript
            if (webView.canGoBack() && !onErrorPage) {
                webView.goBack()
            } else {
                // 3) At the root: press Back twice to exit
                val now = SystemClock.uptimeMillis()
                if (now - lastBackPress < 2000) {
                    finish()
                } else {
                    lastBackPress = now
                    Toast.makeText(this, "Press Back again to exit", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    // ---- Lifecycle --------------------------------------------------------

    @Suppress("DEPRECATION")
    private fun hideSystemUi() {
        window.decorView.systemUiVisibility = (View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_FULLSCREEN
                or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemUi()
    }

    override fun onResume() {
        super.onResume()
        hideSystemUi()
        webView.onResume()
    }

    override fun onPause() {
        // Stop playback when the user leaves the app (e.g. presses Home)
        runVideoJs("v.pause()")
        super.onPause()
    }

    override fun onStop() {
        webView.onPause()
        super.onStop()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        root.removeView(webView)
        webView.destroy()
        super.onDestroy()
    }
}
