package com.omorids

import android.annotation.SuppressLint
import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.WindowManager
import android.webkit.ConsoleMessage
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import org.json.JSONObject

/**
 * Message bus between the game (top WebView) and the companion (bottom WebView).
 *   game  -> companion : state snapshots (JSON), pushed by companion-game.js via NodeBridge
 *   companion -> game  : actions (JSON), e.g. {"type":"useItem","itemId":2,"actorId":1}
 */
object CompanionBus {
    private val main = Handler(Looper.getMainLooper())
    @Volatile private var lastState: String? = null
    var game: WebView? = null          // main thread only
    var companion: WebView? = null     // main thread only
    var companionActivity: Activity? = null
    var gameActivity: GameActivity? = null

    /** Companion "QUIT TO LAUNCHER": close the game; the launcher underneath comes back. */
    fun quitToLauncher() = main.post { gameActivity?.quitToLauncher() }

    /** The game is gone: the bottom screen goes back to "waiting for game". */
    fun gameEnded() {
        lastState = null
        lastMap = null
        main.post {
            companion?.evaluateJavascript("window.onGameState&&onGameState({playing:false});window.onBattle&&onBattle(null)", null)
        }
    }

    fun publishState(json: String) {
        lastState = json
        main.post { companion?.evaluateJavascript("window.onGameState&&onGameState($json)", null) }
    }

    @Volatile private var lastMap: String? = null

    fun publishBattle(json: String) {
        main.post { companion?.evaluateJavascript("window.onBattle&&onBattle($json)", null) }
    }

    fun publishPos(json: String) {
        main.post { companion?.evaluateJavascript("window.onPlayerPos&&onPlayerPos($json)", null) }
    }

    fun publishMap(json: String) {
        lastMap = json
        main.post { companion?.evaluateJavascript("window.onGameMap&&onGameMap($json)", null) }
    }

    fun resendState() {
        val s = lastState ?: return
        main.post { companion?.evaluateJavascript("window.onGameState&&onGameState($s)", null) }
        val m = lastMap ?: return
        main.post { companion?.evaluateJavascript("window.onGameMap&&onGameMap($m)", null) }
    }

    fun sendAction(json: String) {
        // Re-serialize so only well-formed JSON ever reaches the game's JS.
        val safe = runCatching { JSONObject(json).toString() }.getOrNull() ?: return
        main.post { game?.evaluateJavascript("window.__dsCompanionAction&&__dsCompanionAction($safe)", null) }
    }

    fun sendResult(json: String) {
        main.post { companion?.evaluateJavascript("window.onActionResult&&onActionResult($json)", null) }
    }
}

/**
 * The bottom screen. Shows the OMORI-style menu (assets/ds/companion/) with live game data.
 * Like the Skyrim app: it starts focusable, then drops focus so the controller keeps driving
 * the game on the top screen. Touch still works.
 */
class CompanionActivity : Activity() {

    private var web: WebView? = null

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val server = GameSession.server(this)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val wv = WebView(this)
        web = wv
        wv.setBackgroundColor(Color.BLACK)
        wv.defaultFocusHighlightEnabled = false
        wv.overScrollMode = android.view.View.OVER_SCROLL_NEVER
        @Suppress("DEPRECATION")
        window.statusBarColor = Color.BLACK
        @Suppress("DEPRECATION")
        window.navigationBarColor = Color.BLACK
        wv.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            cacheMode = WebSettings.LOAD_NO_CACHE
            allowFileAccess = false
            allowContentAccess = false
            setSupportZoom(false)
        }
        wv.addJavascriptInterface(Bridge(), "__dsCompanion")
        wv.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
                GameSession.server(this@CompanionActivity).handle(request)
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) = true
        }
        wv.webChromeClient = object : WebChromeClient() {
            override fun onConsoleMessage(m: ConsoleMessage): Boolean {
                if (BuildConfig.DEBUG) Log.i(TAG, "${m.message()} (${m.sourceId()?.substringAfterLast('/')}:${m.lineNumber()})")
                return true
            }
        }
        setContentView(wv)
        CompanionBus.companion = wv
        CompanionBus.companionActivity = this
        wv.loadUrl(START_URL)

        window.decorView.post { window.addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE) }
    }

    override fun onDestroy() {
        if (CompanionBus.companion === web) CompanionBus.companion = null
        if (CompanionBus.companionActivity === this) CompanionBus.companionActivity = null
        web?.destroy()
        web = null
        super.onDestroy()
    }

    private inner class Bridge {
        @JavascriptInterface fun ready() = CompanionBus.resendState()
        @JavascriptInterface fun action(json: String) = CompanionBus.sendAction(json)

        /** For the "waiting for game" screen: the art key (to draw the logo) and whether a game is running. */
        @JavascriptInterface fun launcherInfo(): String = JSONObject()
            .put("imageKey", GameSession.imageKey(this@CompanionActivity) ?: JSONObject.NULL)
            .put("inGame", CompanionBus.gameActivity != null)
            .toString()

        @JavascriptInterface fun quitToLauncher() = CompanionBus.quitToLauncher()

        @JavascriptInterface fun reportBug() = BugReport.open(this@CompanionActivity)

        /** Steam achievements (names, icons, unlocked) for the achievements list. */
        @JavascriptInterface fun achievements(): String = Steam.achievementsJson(this@CompanionActivity)
    }

    companion object {
        const val TAG = "OmoriCompanion"
        const val START_URL = "https://${GameServer.HOST}/__ds/companion/index.html"
    }
}

/** Invisible; finishing at once on the top display gives that display focus back (from the Skyrim app). */
class FocusTrampolineActivity : Activity() {
    override fun onResume() {
        super.onResume()
        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }
}
