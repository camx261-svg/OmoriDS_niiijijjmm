package com.omorids

import android.annotation.SuppressLint
import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.util.Log
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.content.Intent


/**
 * Runs OMORI full-screen on the top display in a WebView (started by the launcher once the
 * game files are on the device and the key opens them).
 */
class GameActivity : Activity() {

    private var web: WebView? = null
    private lateinit var pad: Pad

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.attributes.layoutInDisplayCutoutMode =
            WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES

        // The launcher only starts us once the game and key are ready; if not, go back to it.
        if (!GameSession.hasGame(this) || !GameSession.keyWorks(this)) {
            startActivity(Intent(this, LauncherActivity::class.java))
            finish()
            return
        }
        val fs = GameSession.gameFs(this)
        val server = GameSession.refresh(this)
        CompanionBus.gameActivity = this
        Steam.start(this)
        Steam.gameStarted()

        WebView.setWebContentsDebuggingEnabled(BuildConfig.DEBUG) // chrome://inspect in debug builds only
        val wv = WebView(this)
        web = wv
        pad = Pad { js -> wv.evaluateJavascript(js, null) }

        wv.setBackgroundColor(Color.BLACK)
        // No system tints over the game: focus highlight, overscroll glow, bar colours.
        wv.defaultFocusHighlightEnabled = false
        wv.overScrollMode = android.view.View.OVER_SCROLL_NEVER
        @Suppress("DEPRECATION")
        window.statusBarColor = Color.BLACK
        @Suppress("DEPRECATION")
        window.navigationBarColor = Color.BLACK
        wv.isFocusable = true
        wv.isFocusableInTouchMode = true
        wv.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
            allowFileAccess = false
            allowContentAccess = false
            cacheMode = WebSettings.LOAD_NO_CACHE
            useWideViewPort = false
            loadWithOverviewMode = false
            setSupportZoom(false)
            builtInZoomControls = false
            displayZoomControls = false
            // RPG Maker treats "Android" in the UA as mobile and would ask for .m4a audio
            // and mobile-only behaviour. OMORI on PC is Chromium on Windows: look like that.
            userAgentString = desktopUserAgent(WebSettings.getDefaultUserAgent(this@GameActivity))
        }
        wv.addJavascriptInterface(NodeBridge(this, fs), "__dsNative")
        wv.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
                server.handle(request)

            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                request.url.host != GameServer.HOST
        }
        wv.webChromeClient = object : WebChromeClient() {
            override fun onConsoleMessage(m: ConsoleMessage): Boolean {
                val line = "${m.message()} (${m.sourceId()?.substringAfterLast('/')}:${m.lineNumber()})"
                when (m.messageLevel()) {
                    ConsoleMessage.MessageLevel.ERROR -> { Log.e(TAG, line); DsLog.write("ERROR $line") }
                    ConsoleMessage.MessageLevel.WARNING -> { Log.w(TAG, line); DsLog.write("WARN  $line") }
                    else -> Log.i(TAG, line)
                }
                return true
            }
        }

        setContentView(wv)
        hideSystemBars()
        CompanionBus.game = wv
        wv.loadUrl(GameServer.START_URL)
        wv.requestFocus()
        wv.postDelayed({ BottomScreen.open(this) }, 1500)
    }

    /** Companion "QUIT TO LAUNCHER" (unsaved progress is lost; the companion asks first). */
    fun quitToLauncher() {
        startActivity(Intent(this, LauncherActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
        finish()
    }

    private fun hideSystemBars() {
        window.setDecorFitsSystemWindows(false)
        window.insetsController?.let {
            it.hide(WindowInsets.Type.systemBars())
            it.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (web != null && pad.onKey(event)) return true
        return super.dispatchKeyEvent(event)
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        if (web != null && pad.onMotion(event)) return true
        return super.dispatchGenericMotionEvent(event)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars() else if (web != null) pad.reset()
    }

    // Pause = the game leaves the screen (home, app switch, screen off). The short focus
    // trampoline at startup also pauses us briefly; that's harmless.
    override fun onPause() {
        super.onPause()
        web?.evaluateJavascript("window.__dsAppPause&&__dsAppPause(true)", null)
        web?.onPause()
    }

    override fun onResume() {
        super.onResume()
        web?.onResume()
        web?.evaluateJavascript("window.__dsAppPause&&__dsAppPause(false)", null)
    }

    override fun onDestroy() {
        if (web != null) Steam.gameStopped()
        if (CompanionBus.game === web) CompanionBus.game = null
        if (CompanionBus.gameActivity === this) { CompanionBus.gameActivity = null; CompanionBus.gameEnded() }
        web?.apply { (parent as? android.view.ViewGroup)?.removeView(this); destroy() }
        web = null
        super.onDestroy()
    }

    companion object {
        const val TAG = "OmoriGame"

        fun desktopUserAgent(default: String): String {
            val chrome = Regex("""Chrome/[\d.]+""").find(default)?.value ?: "Chrome/120.0.0.0"
            return "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) $chrome Safari/537.36 OmoriDS"
        }
    }
}
