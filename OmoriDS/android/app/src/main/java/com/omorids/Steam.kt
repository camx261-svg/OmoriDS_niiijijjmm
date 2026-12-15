package com.omorids

import android.content.Context
import android.os.Build
import android.util.Log
import `in`.dragonbra.javasteam.base.ClientMsgProtobuf
import `in`.dragonbra.javasteam.base.IPacketMsg
import `in`.dragonbra.javasteam.depotdownloader.DepotDownloader
import `in`.dragonbra.javasteam.depotdownloader.IDownloadListener
import `in`.dragonbra.javasteam.depotdownloader.data.AppItem
import `in`.dragonbra.javasteam.depotdownloader.data.DownloadItem
import `in`.dragonbra.javasteam.enums.EDepotFileFlag
import `in`.dragonbra.javasteam.enums.EMsg
import `in`.dragonbra.javasteam.enums.EOSType
import `in`.dragonbra.javasteam.enums.EResult
import `in`.dragonbra.javasteam.protobufs.steamclient.SteammessagesClientserverUserstats.CMsgClientStoreUserStats2
import `in`.dragonbra.javasteam.protobufs.steamclient.SteammessagesClientserverUserstats.CMsgClientStoreUserStatsResponse
import `in`.dragonbra.javasteam.steam.authentication.AuthPollResult
import `in`.dragonbra.javasteam.steam.authentication.AuthSessionDetails
import `in`.dragonbra.javasteam.steam.authentication.AuthenticationException
import `in`.dragonbra.javasteam.steam.authentication.IAuthenticator
import `in`.dragonbra.javasteam.steam.authentication.IChallengeUrlChanged
import `in`.dragonbra.javasteam.steam.handlers.ClientMsgHandler
import `in`.dragonbra.javasteam.steam.handlers.steamapps.GamePlayedInfo
import `in`.dragonbra.javasteam.steam.handlers.steamapps.License
import `in`.dragonbra.javasteam.steam.handlers.steamapps.PICSRequest
import `in`.dragonbra.javasteam.steam.handlers.steamapps.SteamApps
import `in`.dragonbra.javasteam.steam.handlers.steamapps.callback.LicenseListCallback
import `in`.dragonbra.javasteam.steam.handlers.steamuser.LogOnDetails
import `in`.dragonbra.javasteam.steam.handlers.steamuser.SteamUser
import `in`.dragonbra.javasteam.steam.handlers.steamuser.callback.LoggedOffCallback
import `in`.dragonbra.javasteam.steam.handlers.steamuser.callback.LoggedOnCallback
import `in`.dragonbra.javasteam.steam.handlers.steamuser.callback.PlayingSessionStateCallback
import `in`.dragonbra.javasteam.steam.handlers.steamuserstats.SteamUserStats
import `in`.dragonbra.javasteam.steam.steamclient.SteamClient
import `in`.dragonbra.javasteam.steam.steamclient.callbackmgr.CallbackManager
import `in`.dragonbra.javasteam.steam.steamclient.callbacks.ConnectedCallback
import `in`.dragonbra.javasteam.steam.steamclient.callbacks.DisconnectedCallback
import `in`.dragonbra.javasteam.types.DepotManifest
import `in`.dragonbra.javasteam.types.KeyValue
import `in`.dragonbra.javasteam.types.SteamID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.future.await
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.CompletableFuture
import kotlin.concurrent.thread
import kotlin.coroutines.coroutineContext

/**
 * Everything Steam, all optional except the one-time key lookup:
 *
 *  - Game key: OMORI's files are unlocked with the launch argument Steam gives the game. Steam
 *    hands that out to anonymous clients, so first-time setup needs internet once but no account.
 *  - Sign-in (QR code from the Steam app, or username/password + Steam Guard). Only the refresh
 *    token is kept, encrypted on this device (see [SecureStore]).
 *  - Download: the English Windows depot, into the app's game folder, then every file is
 *    checked against Steam's manifest (the downloader can silently drop failed chunks).
 *  - Achievements: the game records unlocks locally (nwshim.js); when signed in they're pushed
 *    to Steam, including ones earned before signing in.
 *
 * Nothing here logs tokens, passwords or Steam Guard codes.
 */
object Steam {
    const val APP_ID = 1150690
    const val DEPOT_ID = 1150694                 // OMORI: English, Windows
    private const val TAG = "OmoriSteam"
    private const val FALLBACK_INSTALL = 2_039_368_158L
    private const val FALLBACK_DOWNLOAD = 1_747_243_040L
    private const val SPACE_MARGIN = 300L * 1024 * 1024

    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var app: Context

    init {
        // JavaSteam asks for the "BC" crypto provider (SHA-1, AES, ...). Android ships its own
        // cut-down "BC" (no SHA-1 etc.), which would be picked instead of the full BouncyCastle
        // we bundle. Swap it for the full one before JavaSteam's crypto loads.
        runCatching {
            java.security.Security.removeProvider("BC")
            java.security.Security.insertProviderAt(org.bouncycastle.jce.provider.BouncyCastleProvider(), 1)
        }
    }

    class SteamError(val kind: Kind, message: String) : Exception(message) {
        enum class Kind { OFFLINE, UNREACHABLE, AUTH, NOT_OWNED, SPACE, FAILED }
    }

    // ------------------------------------------------------------------ UI state

    enum class Login { SIGNED_OUT, SIGNING_IN, SIGNED_IN, OFFLINE }
    enum class KeyState { IDLE, FETCHING, OK, ERROR }
    enum class Dl { IDLE, PREPARING, READY, DOWNLOADING, VERIFYING, DONE, ERROR }
    enum class Ach { IDLE, SYNCING, DONE, WAITING, ERROR }

    @Volatile var login = Login.SIGNED_OUT; private set
    @Volatile var account: String? = null; private set
    @Volatile private var loginMessage = ""
    @Volatile private var guardKind: String? = null      // "device" | "email" | "confirm" while Steam Guard waits
    @Volatile private var guardWrong = false
    @Volatile private var guardHint: String? = null

    @Volatile var keyState = KeyState.IDLE; private set
    @Volatile private var keyMessage = ""
    @Volatile private var keyOffline = false

    @Volatile var dl = Dl.IDLE; private set
    @Volatile private var dlMessage = ""
    @Volatile private var dlSpace = false
    @Volatile private var dlDone = 0L
    @Volatile private var dlTotal = FALLBACK_DOWNLOAD
    @Volatile private var dlInstall = FALLBACK_INSTALL
    @Volatile private var dlNeed = 0L
    @Volatile private var dlFree = 0L
    @Volatile private var dlVerify = 0f
    @Volatile private var dlNote = ""
    private var dlJob: Job? = null

    @Volatile private var ach = Ach.IDLE
    @Volatile private var achMessage = ""
    @Volatile private var achLocal = 0
    @Volatile private var achSteam = -1
    @Volatile private var achTotal = 0

    /** The launcher page listens here (events + "refresh"). */
    @Volatile var listener: ((JSONObject) -> Unit)? = null
    @Volatile private var lastNotify = 0L

    private fun notifyUi(evt: JSONObject? = null) {
        lastNotify = System.currentTimeMillis()
        listener?.invoke(evt ?: JSONObject().put("type", "refresh"))
    }

    private fun notifyThrottled() {
        if (System.currentTimeMillis() - lastNotify >= 250) notifyUi()
    }

    val busyDownloading get() = dl == Dl.DOWNLOADING || dl == Dl.VERIFYING || dl == Dl.PREPARING

    fun snapshot(): JSONObject = JSONObject()
        .put("login", login.name.lowercase())
        .put("account", account ?: JSONObject.NULL)
        .put("loginMessage", loginMessage)
        .put("guard", guardKind ?: JSONObject.NULL)
        .put("guardWrong", guardWrong)
        .put("guardHint", guardHint ?: JSONObject.NULL)
        .put("key", JSONObject().put("state", keyState.name.lowercase()).put("message", keyMessage).put("offline", keyOffline))
        .put("dl", JSONObject()
            .put("state", dl.name.lowercase()).put("message", dlMessage).put("space", dlSpace)
            .put("done", dlDone).put("total", dlTotal).put("install", dlInstall)
            .put("need", dlNeed).put("free", dlFree).put("verify", dlVerify.toDouble()).put("note", dlNote))
        .put("ach", JSONObject()
            .put("state", ach.name.lowercase()).put("message", achMessage)
            .put("local", achLocal).put("steam", achSteam).put("total", achTotal))

    /** Called once per process (launcher start). Signs back in quietly if there's a saved session. */
    fun start(ctx: Context) {
        if (::app.isInitialized) return
        app = ctx.applicationContext
        achLocal = readLocalAchievements().size
        val saved = SecureStore.load(app) ?: return
        account = saved.account
        login = Login.OFFLINE
        scope.launch {
            runCatching { userSession() }
            if (login == Login.SIGNED_IN) syncAchievementsNow()
            notifyUi()
        }
    }

    // ------------------------------------------------------------------ connection

    private val sessionLock = Mutex()
    @Volatile private var client: SteamClient? = null
    @Volatile private var statsHandler: StoreStatsHandler? = null
    @Volatile private var connectWait: CompletableDeferred<Unit>? = null
    @Volatile private var logonWait: CompletableDeferred<LoggedOnCallback>? = null
    @Volatile private var loggedOn = false
    @Volatile private var anon = false
    @Volatile private var licenses: List<License> = emptyList()
    @Volatile private var licensesWait = CompletableDeferred<List<License>>()
    @Volatile private var playingBlocked = false
    @Volatile private var playing = false
    private var anonDrop: Job? = null

    private val AUTH_FAILURES = setOf(
        EResult.InvalidPassword, EResult.AccessDenied, EResult.Expired, EResult.Revoked,
        EResult.AccountDisabled, EResult.AccountLogonDenied, EResult.InvalidSignature,
        EResult.AccountLoginDeniedNeedTwoFactor,
    )

    private fun checkOnline() {
        if (!Net.online(app)) throw SteamError(SteamError.Kind.OFFLINE, "No internet connection. Connect to Wi-Fi and try again.")
    }

    private fun deviceName() = "OmoriDS (${Build.MODEL})"

    private fun newClient(): SteamClient {
        dropClient()
        val c = SteamClient()
        val stats = StoreStatsHandler()
        c.addHandler(stats)
        val m = CallbackManager(c)
        m.subscribe(ConnectedCallback::class.java) { connectWait?.complete(Unit) }
        m.subscribe(DisconnectedCallback::class.java) { onDisconnected(c) }
        m.subscribe(LoggedOnCallback::class.java) { logonWait?.complete(it) }
        m.subscribe(LoggedOffCallback::class.java) { onLoggedOff(c, it.result) }
        m.subscribe(LicenseListCallback::class.java) {
            if (it.result == EResult.OK) { licenses = it.licenseList; licensesWait.complete(it.licenseList) }
        }
        m.subscribe(PlayingSessionStateCallback::class.java) { playingBlocked = it.isPlayingBlocked }
        client = c
        statsHandler = stats
        thread(name = "steam-callbacks", isDaemon = true) {
            while (client === c) {
                try { m.runWaitCallbacks(1000L) } catch (e: Exception) { Log.w(TAG, "callback loop: ${e.javaClass.simpleName}") }
            }
        }
        return c
    }

    private fun dropClient() {
        val c = client ?: return
        client = null
        statsHandler = null
        loggedOn = false
        anon = false
        val gone = SteamError(SteamError.Kind.UNREACHABLE, "Lost the connection to Steam.")
        connectWait?.completeExceptionally(gone)
        logonWait?.completeExceptionally(gone)
        runCatching { c.disconnect() }
    }

    private fun onDisconnected(c: SteamClient) {
        if (client !== c) return
        val gone = SteamError(SteamError.Kind.UNREACHABLE, "Couldn't reach Steam. Check your internet connection.")
        connectWait?.completeExceptionally(gone)
        logonWait?.completeExceptionally(gone)
        loggedOn = false
        client = null
        if (login == Login.SIGNED_IN) { login = Login.OFFLINE; notifyUi() }
    }

    private fun onLoggedOff(c: SteamClient, result: EResult) {
        if (client !== c) return
        loggedOn = false
        if (!anon && result in AUTH_FAILURES) forgetSession("Steam signed you out. Sign in again.")
        else if (login == Login.SIGNED_IN) login = Login.OFFLINE
        notifyUi()
    }

    private suspend fun connect(c: SteamClient) {
        if (c.isConnected) return
        val wait = CompletableDeferred<Unit>()
        connectWait = wait
        c.connect()
        try {
            withTimeout(25_000) { wait.await() }
        } catch (e: TimeoutCancellationException) {
            dropClient()
            throw SteamError(SteamError.Kind.UNREACHABLE, "Couldn't reach Steam. Check your internet connection.")
        }
    }

    private suspend fun awaitLogon(wait: CompletableDeferred<LoggedOnCallback>): LoggedOnCallback = try {
        withTimeout(30_000) { wait.await() }
    } catch (e: TimeoutCancellationException) {
        dropClient()
        throw SteamError(SteamError.Kind.UNREACHABLE, "Steam didn't answer. Try again in a minute.")
    }

    private suspend fun logOnAnonLocked(): SteamClient {
        checkOnline()
        val c = newClient()
        connect(c)
        val wait = CompletableDeferred<LoggedOnCallback>()
        logonWait = wait
        c.getHandler(SteamUser::class.java)!!.logOnAnonymous()
        val r = awaitLogon(wait)
        if (r.result != EResult.OK) {
            dropClient()
            throw SteamError(SteamError.Kind.UNREACHABLE, "Steam is busy right now (${r.result}). Try again in a minute.")
        }
        anon = true
        loggedOn = true
        return c
    }

    private suspend fun logOnUserLocked(s: SecureStore.Session, renew: Boolean = true): SteamClient {
        checkOnline()
        val c = newClient()
        connect(c)
        licensesWait = CompletableDeferred()
        val wait = CompletableDeferred<LoggedOnCallback>()
        logonWait = wait
        c.getHandler(SteamUser::class.java)!!.logOn(LogOnDetails().apply {
            username = s.account
            accessToken = s.refreshToken            // (JavaSteam calls the refresh token "accessToken" here)
            shouldRememberPassword = true
            loginID = SecureStore.loginId(app)
            clientOSType = EOSType.WinUnknown
            machineName = deviceName()
        })
        val r = awaitLogon(wait)
        if (r.result != EResult.OK) {
            dropClient()
            if (r.result in AUTH_FAILURES) {
                forgetSession("Your Steam sign-in expired. Sign in again.")
                throw SteamError(SteamError.Kind.AUTH, "Your Steam sign-in expired. Sign in again.")
            }
            login = Login.OFFLINE
            throw SteamError(SteamError.Kind.UNREACHABLE, "Steam couldn't sign you in right now (${r.result}). Try again later.")
        }
        anon = false
        loggedOn = true
        account = s.account
        login = Login.SIGNED_IN
        loginMessage = ""
        if (renew) renewToken(c, s)
        if (playing && !playingBlocked) setGamesPlayed(c, true)
        notifyUi()
        return c
    }

    /** Signed-in session (signs in with the saved token if needed). */
    private suspend fun userSession(): SteamClient = sessionLock.withLock {
        client?.takeIf { it.isConnected && loggedOn && !anon }?.let { return it }
        val saved = SecureStore.load(app) ?: throw SteamError(SteamError.Kind.AUTH, "Sign in to Steam first.")
        logOnUserLocked(saved)
    }

    /** Any session: the signed-in one if there is one, otherwise anonymous. */
    private suspend fun anySession(): SteamClient = sessionLock.withLock {
        anonDrop?.cancel()
        client?.takeIf { it.isConnected && loggedOn }?.let { return it }
        SecureStore.load(app)?.let { saved ->
            try { return logOnUserLocked(saved) } catch (e: SteamError) {
                if (e.kind == SteamError.Kind.OFFLINE) throw e
            }
        }
        logOnAnonLocked()
    }

    /** Anonymous sessions are only for the key lookup; close them shortly after. */
    private fun releaseAnon() {
        anonDrop?.cancel()
        anonDrop = scope.launch {
            delay(15_000)
            sessionLock.withLock { if (anon) dropClient() }
        }
    }

    /** Asks Steam to refresh the sign-in token now and then, so it doesn't expire while in use. */
    private fun renewToken(c: SteamClient, s: SecureStore.Session) = scope.launch {
        runCatching {
            val sid = c.steamID ?: return@launch
            val r = c.authentication.generateAccessTokenForApp(sid, s.refreshToken, true).await()
            if (r.refreshToken.isNotEmpty() && r.refreshToken != s.refreshToken &&
                login == Login.SIGNED_IN && account == s.account && SecureStore.has(app)) {
                SecureStore.save(app, SecureStore.Session(s.account, r.refreshToken, sid.convertToUInt64()))
            }
        }
    }

    private fun forgetSession(message: String) {
        SecureStore.clear(app)
        account = null
        login = Login.SIGNED_OUT
        loginMessage = message
        ach = Ach.IDLE
        achSteam = -1
    }

    // ------------------------------------------------------------------ app info & the key

    internal class AppInfo(val key: String?, val installBytes: Long, val downloadBytes: Long, val manifestId: Long)

    private val KEY_ARG = Regex("""--([0-9A-Za-z]{32})(?![0-9A-Za-z])""")

    /** Reads the launch key and the English Windows depot's sizes from OMORI's PICS app info. */
    internal fun parseAppInfo(appKv: KeyValue): AppInfo {
        var kv = appKv
        if (kv["config"] === KeyValue.INVALID && kv["appinfo"] !== KeyValue.INVALID) kv = kv["appinfo"]
        val launches = kv["config"]["launch"].children
        val key = (launches.filter { it["config"]["oslist"].value.orEmpty().contains("windows") } + launches)
            .firstNotNullOfOrNull { KEY_ARG.find(it["arguments"].value.orEmpty())?.groupValues?.get(1) }
        val pub = kv["depots"][DEPOT_ID.toString()]["manifests"]["public"]
        return AppInfo(
            key,
            pub["size"].asLong(FALLBACK_INSTALL).takeIf { it > 0 } ?: FALLBACK_INSTALL,
            pub["download"].asLong(FALLBACK_DOWNLOAD).takeIf { it > 0 } ?: FALLBACK_DOWNLOAD,
            pub["gid"].asLong(0L),
        )
    }

    private suspend fun appInfo(): AppInfo {
        val c = anySession()
        try {
            val res = withTimeout(30_000) {
                c.getHandler(SteamApps::class.java)!!
                    .picsGetProductInfo(listOf(PICSRequest(APP_ID)), emptyList(), false).await()
            }
            val info = res.results.flatMap { it.apps.values }.firstOrNull { it.id == APP_ID }
                ?: throw SteamError(SteamError.Kind.FAILED, "Steam didn't send OMORI's details. Try again.")
            return parseAppInfo(info.keyValues)
        } catch (e: TimeoutCancellationException) {
            throw SteamError(SteamError.Kind.UNREACHABLE, "Steam didn't answer. Try again in a minute.")
        } finally {
            if (anon) releaseAnon()
        }
    }

    /**
     * Makes sure the game's key is saved and opens the files. Needs internet (once) when it
     * isn't saved yet. Safe to call often; does nothing while a lookup is running.
     */
    fun ensureKey(ctx: Context, force: Boolean = false) {
        if (!::app.isInitialized) start(ctx)
        if (!GameSession.hasGame(app)) { keyState = KeyState.IDLE; return }
        if (!force && GameSession.keyWorks(app)) { keyState = KeyState.OK; return }
        if (keyState == KeyState.FETCHING) return
        keyState = KeyState.FETCHING
        keyMessage = ""
        keyOffline = false
        notifyUi()
        scope.launch {
            try {
                val key = appInfo().key
                    ?: throw SteamError(SteamError.Kind.FAILED, "Steam didn't include OMORI's key. Try again later.")
                if (GameSession.saveKey(app, key)) {
                    keyState = KeyState.OK
                } else {
                    keyState = KeyState.ERROR
                    keyMessage = "These game files didn't open with OMORI's Steam key. Make sure it's the Steam version of OMORI and the whole folder was copied, then copy it again."
                }
            } catch (e: SteamError) {
                keyState = KeyState.ERROR
                keyOffline = e.kind == SteamError.Kind.OFFLINE || e.kind == SteamError.Kind.UNREACHABLE
                keyMessage = e.message ?: "Couldn't reach Steam."
            } catch (e: Exception) {
                Log.w(TAG, "key lookup failed: ${e.javaClass.simpleName}")
                keyState = KeyState.ERROR
                keyOffline = !Net.online(app)
                keyMessage = if (keyOffline) "No internet connection. Connect to Wi-Fi and try again."
                    else "Couldn't get the key from Steam. Try again."
            }
            notifyUi()
        }
    }

    // ------------------------------------------------------------------ sign-in

    private var authJob: Job? = null
    @Volatile private var codeFuture: CompletableFuture<String>? = null

    private val guardAuth = object : IAuthenticator {
        override fun getDeviceCode(previousCodeWasIncorrect: Boolean) = askCode("device", previousCodeWasIncorrect, null)
        override fun getEmailCode(email: String?, previousCodeWasIncorrect: Boolean) = askCode("email", previousCodeWasIncorrect, email)
        override fun acceptDeviceConfirmation(): CompletableFuture<Boolean> {
            guardKind = "confirm"; guardWrong = false; guardHint = null
            notifyUi(JSONObject().put("type", "guard"))
            return CompletableFuture.completedFuture(true)   // wait for approval in the Steam app
        }
    }

    private fun askCode(kind: String, wrong: Boolean, hint: String?): CompletableFuture<String> {
        val f = CompletableFuture<String>()
        codeFuture = f
        guardKind = kind; guardWrong = wrong; guardHint = hint
        notifyUi(JSONObject().put("type", "guard"))
        return f
    }

    fun submitGuardCode(code: String) {
        val c = code.trim().uppercase()
        if (c.isEmpty()) return
        codeFuture?.complete(c)
        codeFuture = null
        guardKind = null
        notifyUi()
    }

    private fun canStartAuth(): Boolean {
        if (busyDownloading) { loginMessage = "Wait for the download to finish first."; notifyUi(); return false }
        return true
    }

    fun startQrLogin() {
        if (!canStartAuth()) return
        cancelLogin(quiet = true)
        login = Login.SIGNING_IN
        loginMessage = ""
        notifyUi()
        authJob = scope.launch {
            try {
                val c = sessionLock.withLock { checkOnline(); newClient().also { connect(it) } }
                val details = AuthSessionDetails().apply {
                    deviceFriendlyName = deviceName()
                    clientOSType = EOSType.WinUnknown
                    persistentSession = true
                }
                val session = c.authentication.beginAuthSessionViaQR(details).await()
                session.challengeUrlChanged = IChallengeUrlChanged { s -> s?.let { pushQr(it.challengeUrl) } }
                pushQr(session.challengeUrl)
                var result: AuthPollResult? = null
                val interval = (session.pollingInterval * 1000).toLong().coerceAtLeast(1000)
                while (result == null) {
                    delay(interval)
                    result = session.pollAuthSessionStatus().await()
                }
                finishLogin(result.accountName, result.refreshToken)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                loginFailed(e, qr = true)
            }
        }
    }

    fun startPasswordLogin(user: String, password: String) {
        if (!canStartAuth()) return
        if (user.isBlank() || password.isEmpty()) {
            loginMessage = "Enter your Steam username and password."
            notifyUi(JSONObject().put("type", "login").put("ok", false))
            return
        }
        cancelLogin(quiet = true)
        login = Login.SIGNING_IN
        loginMessage = ""
        notifyUi()
        authJob = scope.launch {
            try {
                val c = sessionLock.withLock { checkOnline(); newClient().also { connect(it) } }
                val details = AuthSessionDetails().apply {
                    username = user.trim()
                    this.password = password
                    persistentSession = true
                    deviceFriendlyName = deviceName()
                    clientOSType = EOSType.WinUnknown
                    authenticator = guardAuth
                }
                val session = c.authentication.beginAuthSessionViaCredentials(details).await()
                val result = session.pollingWaitForResult().await()
                finishLogin(result.accountName, result.refreshToken)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                loginFailed(e, qr = false)
            }
        }
    }

    private fun pushQr(url: String) {
        val m = runCatching { Qr.encode(url) }.getOrNull() ?: return
        notifyUi(JSONObject().put("type", "qr").put("size", m.first).put("bits", m.second))
    }

    private suspend fun finishLogin(accountName: String, refreshToken: String) {
        if (accountName.isEmpty() || refreshToken.isEmpty())
            throw SteamError(SteamError.Kind.AUTH, "Steam didn't finish the sign-in. Try again.")
        guardKind = null
        val c = sessionLock.withLock { logOnUserLocked(SecureStore.Session(accountName, refreshToken, 0L), renew = false) }
        // Saved only after Steam accepted it.
        SecureStore.save(app, SecureStore.Session(accountName, refreshToken, c.steamID?.convertToUInt64() ?: 0L))
        loginMessage = ""
        notifyUi(JSONObject().put("type", "login").put("ok", true))
        requestAchievementSync()
    }

    private fun loginFailed(e: Exception, qr: Boolean) {
        val cause = (e as? java.util.concurrent.CompletionException)?.cause ?: e
        val msg = when (cause) {
            is SteamError -> cause.message
            is AuthenticationException -> when (cause.result) {
                EResult.InvalidPassword -> "Wrong username or password."
                EResult.RateLimitExceeded, EResult.AccountLoginDeniedThrottle -> "Too many tries. Wait a few minutes and try again."
                EResult.Expired, EResult.FileNotFound -> if (qr) "The QR code expired. Try again." else "The sign-in timed out. Try again."
                else -> "Steam didn't accept the sign-in (${cause.result ?: "error"})."
            }
            else -> {
                Log.w(TAG, "sign-in failed: ${cause.javaClass.simpleName}")
                if (!Net.online(app)) "No internet connection." else "Couldn't sign in to Steam. Try again."
            }
        }
        guardKind = null
        codeFuture?.cancel(true)
        codeFuture = null
        scope.launch { sessionLock.withLock { if (!loggedOn) dropClient() } }
        login = if (SecureStore.has(app)) Login.OFFLINE else Login.SIGNED_OUT
        loginMessage = msg ?: "Couldn't sign in."
        notifyUi(JSONObject().put("type", "login").put("ok", false))
    }

    fun cancelLogin(quiet: Boolean = false) {
        authJob?.cancel()
        authJob = null
        codeFuture?.cancel(true)
        codeFuture = null
        guardKind = null
        if (login == Login.SIGNING_IN) {
            login = if (SecureStore.has(app)) Login.OFFLINE else Login.SIGNED_OUT
            scope.launch { sessionLock.withLock { if (!loggedOn) dropClient() } }
        }
        if (!quiet) notifyUi()
    }

    fun signOut() {
        if (busyDownloading) { loginMessage = "Wait for the download to finish first."; notifyUi(); return }
        cancelLogin(quiet = true)
        val c = client
        val wasUser = loggedOn && !anon
        forgetSession("Signed out. Your Steam sign-in was deleted from this device.")
        scope.launch {
            sessionLock.withLock {
                if (c != null && client === c) {
                    if (wasUser) runCatching { setGamesPlayed(c, false); c.getHandler(SteamUser::class.java)?.logOff() }
                    dropClient()
                }
            }
        }
        notifyUi()
    }

    /** Tries the saved sign-in again (e.g. after being offline). */
    fun reconnect() {
        if (!SecureStore.has(app) || login == Login.SIGNED_IN || login == Login.SIGNING_IN) return
        scope.launch {
            try { userSession(); syncAchievementsNow() } catch (e: SteamError) { loginMessage = e.message ?: "" }
            notifyUi()
        }
    }

    // ------------------------------------------------------------------ download

    /** Checks the account owns OMORI and there's room, then waits for the user to press DOWNLOAD. */
    fun prepareDownload() {
        if (busyDownloading) return
        dl = Dl.PREPARING
        dlMessage = ""; dlSpace = false; dlNote = ""
        notifyUi()
        dlJob = scope.launch {
            try {
                val c = userSession()
                checkOwnership(c)
                val info = appInfo()
                dlInstall = info.installBytes
                dlTotal = info.downloadBytes
                checkSpace()
                dl = Dl.READY
            } catch (e: Exception) {
                failDownload(e)
            }
            notifyUi()
        }
    }

    private suspend fun checkOwnership(c: SteamClient) {
        val r = withTimeoutOrNull(20_000) { c.getHandler(SteamApps::class.java)!!.getAppOwnershipTicket(APP_ID).await() }
            ?: throw SteamError(SteamError.Kind.UNREACHABLE, "Steam didn't answer. Try again in a minute.")
        if (r.result != EResult.OK)
            throw SteamError(SteamError.Kind.NOT_OWNED, "This Steam account doesn't own OMORI. Sign in with the account that has it.")
    }

    private fun checkSpace() {
        val dir = GameSession.gameDir(app)
        dlNeed = (dlInstall + SPACE_MARGIN - Disk.used(dir)).coerceAtLeast(SPACE_MARGIN)
        dlFree = Disk.free(dir)
        if (dlFree < dlNeed) {
            dlSpace = true
            throw SteamError(SteamError.Kind.SPACE,
                "Not enough space. OMORI needs ${Disk.gb(dlNeed)} free and this device has ${Disk.gb(dlFree)}. Free up some space and try again.")
        }
    }

    fun startDownload() {
        if (busyDownloading) return
        if (GameSession.importing) { dl = Dl.ERROR; dlMessage = "Wait for the folder copy to finish first."; notifyUi(); return }
        dl = Dl.DOWNLOADING
        dlMessage = ""; dlSpace = false; dlDone = 0; dlVerify = 0f; dlNote = "Connecting..."
        notifyUi()
        DownloadService.start(app)
        dlJob = scope.launch {
            try {
                runDownload()
                dl = Dl.DONE
                dlNote = ""
                GameSession.refresh(app)
                ensureKey(app)
            } catch (e: CancellationException) {
                dl = Dl.IDLE
                dlNote = "Paused. Press DOWNLOAD to continue where it stopped."
            } catch (e: Exception) {
                failDownload(e)
            } finally {
                DownloadService.stop(app)
                notifyUi()
            }
        }
    }

    fun cancelDownload() {
        dlJob?.cancel()
    }

    private fun failDownload(e: Exception) {
        val cause = (e as? java.util.concurrent.CompletionException)?.cause ?: e
        dl = Dl.ERROR
        dlMessage = when (cause) {
            is SteamError -> cause.message ?: "Download failed."
            else -> {
                Log.w(TAG, "download failed: ${cause.javaClass.simpleName}: ${cause.message}")
                when {
                    !Net.online(app) -> "Lost the internet connection. Reconnect and press DOWNLOAD to continue."
                    Disk.free(GameSession.gameDir(app)) < 64L * 1024 * 1024 -> "The device ran out of space. Free up some space and press DOWNLOAD to continue."
                    else -> "The download stopped (${cause.message ?: cause.javaClass.simpleName}). Press DOWNLOAD to continue."
                }
            }
        }
    }

    private suspend fun runDownload() {
        val dir = GameSession.gameDir(app)
        dir.mkdirs()
        checkSpace()
        GameSession.setDownloading(app, true)
        val c0 = userSession()
        checkOwnership(c0)
        val info = appInfo()
        dlInstall = info.installBytes
        dlTotal = info.downloadBytes
        for (attempt in 1..3) {
            coroutineContext.ensureActive()
            checkOnline()
            val c = userSession()
            val lic = withTimeoutOrNull(15_000) { licensesWait.await() } ?: licenses
            dl = Dl.DOWNLOADING
            dlNote = if (attempt == 1) "" else "Fixing files that didn't download right..."
            downloadOnce(c, lic, dir)
            dl = Dl.VERIFYING
            dlVerify = 0f
            notifyUi()
            val manifest = findManifest(dir, info.manifestId)
                ?: throw SteamError(SteamError.Kind.FAILED, "Steam didn't send OMORI's file list. Try again.")
            val bad = verify(dir, manifest)
            if (bad == 0) {
                GameSession.setDownloading(app, false)
                return
            }
            Log.w(TAG, "verify: $bad file(s) bad after attempt $attempt")
        }
        throw SteamError(SteamError.Kind.FAILED, "Some files kept failing to download. Check your connection and press DOWNLOAD to try again.")
    }

    private suspend fun downloadOnce(c: SteamClient, lic: List<License>, dir: File) {
        val finished = CompletableDeferred<Unit>()
        val parent = Job(coroutineContext[Job])
        val d = DepotDownloader(c, lic, false, false, 8, 4, 1, false, parent)
        d.addListener(object : IDownloadListener {
            override fun onDownloadCompleted(item: DownloadItem) { finished.complete(Unit) }
            override fun onDownloadFailed(item: DownloadItem, error: Throwable) { finished.completeExceptionally(error) }
            override fun onStatusUpdate(message: String) {
                if (message.startsWith("Validating")) { dlNote = "Checking files already on the device..."; notifyThrottled() }
            }
            override fun onChunkCompleted(depotId: Int, depotPercentComplete: Float, compressedBytes: Long, uncompressedBytes: Long) {
                dlDone = compressedBytes
                if (dlNote.isNotEmpty() && !dlNote.startsWith("Fixing")) dlNote = ""
                DownloadService.progress(app, (depotPercentComplete * 100).toInt())
                notifyThrottled()
            }
        })
        try {
            d.add(AppItem(
                appId = APP_ID,
                installToGameNameDirectory = false,
                installDirectory = dir.absolutePath,
                os = "windows",
                language = "english",
                depot = listOf(DEPOT_ID),
            ))
            d.finishAdding()
            finished.await()
        } finally {
            runCatching { d.close() }
            parent.cancel()
        }
    }

    private fun findManifest(dir: File, gid: Long): DepotManifest? {
        val cfg = File(dir, DepotDownloader.CONFIG_DIR)
        val exact = File(cfg, "${DEPOT_ID}_$gid.manifest").takeIf { gid != 0L && it.isFile }
        val file = exact ?: cfg.listFiles { f -> f.name.startsWith("${DEPOT_ID}_") && f.name.endsWith(".manifest") }
            ?.maxByOrNull { it.lastModified() } ?: return null
        return runCatching { DepotManifest.loadFromFile(file.path) }.getOrNull()
    }

    /** SHA-1 of every file against Steam's manifest; deletes the bad ones (the next pass re-downloads them). */
    private suspend fun verify(dir: File, manifest: DepotManifest): Int {
        val files = manifest.files.filter {
            !it.flags.contains(EDepotFileFlag.Directory) && !it.flags.contains(EDepotFileFlag.Symlink)
        }
        val total = files.sumOf { it.totalSize }.coerceAtLeast(1)
        var done = 0L
        var bad = 0
        val buf = ByteArray(1 shl 20)
        val sha = MessageDigest.getInstance("SHA-1")
        for (f in files) {
            coroutineContext.ensureActive()
            val file = File(dir, f.fileName.replace('\\', '/'))
            val hashKnown = f.fileHash.isNotEmpty() && f.fileHash.any { it != 0.toByte() }
            val ok = file.isFile && file.length() == f.totalSize && (!hashKnown || f.totalSize == 0L || run {
                sha.reset()
                file.inputStream().use { input ->
                    while (true) { val n = input.read(buf); if (n < 0) break; sha.update(buf, 0, n) }
                }
                sha.digest().contentEquals(f.fileHash)
            })
            if (!ok) { bad++; file.delete() }
            done += f.totalSize
            dlVerify = done.toFloat() / total
            notifyThrottled()
        }
        return bad
    }

    // ------------------------------------------------------------------ achievements

    private val achLock = Mutex()
    private var achPending: Job? = null

    private fun achievementsFile() = File(GameSession.gameDir(app), ".appdata/achievements.json")

    internal fun readLocalAchievements(): Map<String, Long> = runCatching {
        val o = JSONObject(achievementsFile().readText())
        o.keys().asSequence().associateWith { o.optLong(it) }
    }.getOrDefault(emptyMap())

    /** Pushes local unlocks to Steam (after [delayMs], merging bursts). No-op when signed out. */
    fun requestAchievementSync(delayMs: Long = 0) {
        if (!::app.isInitialized) return
        achLocal = readLocalAchievements().size
        if (!SecureStore.has(app)) { notifyUi(); return }
        achPending?.cancel()
        achPending = scope.launch {
            delay(delayMs)
            syncAchievementsNow()
        }
    }

    private suspend fun syncAchievementsNow() = achLock.withLock {
        val local = readLocalAchievements()
        achLocal = local.size
        ach = Ach.SYNCING
        achMessage = ""
        notifyUi()
        try {
            val c = userSession()
            val sid: SteamID = c.steamID ?: throw SteamError(SteamError.Kind.UNREACHABLE, "Not connected to Steam.")
            val stats = withTimeoutOrNull(20_000) { c.getHandler(SteamUserStats::class.java)!!.getUserStats(APP_ID, sid).await() }
                ?: throw SteamError(SteamError.Kind.UNREACHABLE, "Steam didn't answer. Achievements will sync later.")
            if (stats.result != EResult.OK)
                throw SteamError(SteamError.Kind.FAILED, "Steam couldn't load your OMORI achievements (${stats.result}).")

            // The game's achievement list (names, text, icons) from its stats schema.
            val defs = parseSchema(stats)
            if (BuildConfig.DEBUG) {
                Log.i(TAG, "achievement schema: ${defs.size} achievements, ${stats.schema.size()} bytes, root=${stats.schemaKeyValues.name} kids=${stats.schemaKeyValues.children.take(6).map { it.name }}")
            }
            val bits = defs.associate { it.api to (it.block to it.bit) }
            achTotal = bits.size
            val current = stats.stats.associate { it.statId to it.statValue }.toMutableMap()
            val changed = HashMap<Int, Int>()
            for (name in local.keys) {
                val (block, bit) = bits[name] ?: continue
                val v = changed[block] ?: current[block] ?: 0
                if (v and (1 shl bit) == 0) changed[block] = v or (1 shl bit)
            }
            if (changed.isNotEmpty()) {
                if (playingBlocked) {
                    ach = Ach.WAITING
                    achMessage = "OMORI is open on another device. Achievements will sync after it's closed."
                    achSteam = countUnlocked(bits, current)
                    return@withLock
                }
                val wasPlaying = playing
                if (!wasPlaying) setGamesPlayed(c, true)
                try { storeStats(c, sid, stats.crcStats, changed) } finally { if (!wasPlaying && !playing) setGamesPlayed(c, false) }
                current.putAll(changed)
            }
            achSteam = countUnlocked(bits, current)
            val times = HashMap<String, Int>()
            for (blk in stats.achievementBlocks) for (d in defs) if (d.block == blk.achievementId && d.bit < blk.unlockTime.size) times[d.api] = blk.unlockTime[d.bit]
            saveAchievementCache(defs, current, times)
            downloadIcons(defs)
            ach = Ach.DONE
        } catch (e: SteamError) {
            ach = if (e.kind == SteamError.Kind.OFFLINE || e.kind == SteamError.Kind.UNREACHABLE) Ach.WAITING else Ach.ERROR
            achMessage = e.message ?: ""
        } catch (e: Exception) {
            Log.w(TAG, "achievement sync failed: ${e.javaClass.simpleName}")
            ach = Ach.ERROR
            achMessage = "Couldn't sync achievements. They'll be tried again later."
        } finally {
            notifyUi()
        }
    }

    private fun countUnlocked(bits: Map<String, Pair<Int, Int>>, values: Map<Int, Int>) =
        bits.values.count { (block, bit) -> (values[block] ?: 0) and (1 shl bit) != 0 }

    // ------------------------------------------------------------------ achievement list (for display)

    class AchDef(val api: String, val block: Int, val bit: Int, val name: String, val desc: String,
                 val hidden: Boolean, val icon: String, val iconGray: String)

    /** Reads the achievement list from the stats schema. The schema's top level is sometimes the
     *  app id with "stats" inside it, sometimes "stats" directly: look in both. */
    private fun parseSchema(stats: `in`.dragonbra.javasteam.steam.handlers.steamuserstats.callback.UserStatsCallback): List<AchDef> {
        var root = stats.schemaKeyValues
        if (root.children.isEmpty() && stats.schema.size() > 0) {
            root = KeyValue()
            runCatching { java.io.ByteArrayInputStream(stats.schema.toByteArray()).use { root.tryReadAsBinary(it) } }
        }
        val statsKv = sequenceOf(root, *root.children.toTypedArray())
            .map { it["stats"] }.firstOrNull { it !== KeyValue.INVALID && it.children.isNotEmpty() } ?: return emptyList()
        val out = ArrayList<AchDef>()
        for (block in statsKv.children) {
            val blockId = block.name?.toIntOrNull() ?: continue
            for (b in block["bits"].children) {
                val api = b["name"].value ?: continue
                // The bit number is the entry's key ("0", "1", ...); some schemas also give it as "bit".
                val bit = b["bit"].asInteger(b.name?.toIntOrNull() ?: -1)
                if (bit !in 0..31) continue
                val disp = b["display"]
                fun text(k: String) = disp[k]["english"].value ?: disp[k].value ?: ""
                out.add(AchDef(api, blockId, bit, text("name").ifEmpty { api }, text("desc"),
                    disp["hidden"].asInteger(0) == 1, disp["icon"].value ?: "", disp["icon_gray"].value ?: ""))
            }
        }
        return out
    }

    private fun achCacheFile() = File(app.filesDir, "achievements-steam.json")
    private fun iconDir() = File(app.filesDir, "achicons").apply { mkdirs() }

    /** Steam's list and your unlock state, kept so the list shows offline too (nothing private in it). */
    private fun saveAchievementCache(defs: List<AchDef>, values: Map<Int, Int>, times: Map<String, Int>) {
        val arr = org.json.JSONArray()
        for (d in defs) arr.put(JSONObject()
            .put("api", d.api).put("name", d.name).put("desc", d.desc).put("hidden", d.hidden)
            .put("icon", d.icon).put("iconGray", d.iconGray)
            .put("steam", (values[d.block] ?: 0) and (1 shl d.bit) != 0)
            .put("time", times[d.api] ?: 0))
        runCatching { achCacheFile().writeText(JSONObject().put("list", arr).toString()) }
    }

    private fun downloadIcons(defs: List<AchDef>) = scope.launch {
        val dir = iconDir()
        for (d in defs) for (f in listOf(d.icon, d.iconGray)) {
            if (f.isEmpty() || !f.matches(Regex("[0-9A-Za-z_.-]+"))) continue
            val name = if (f.contains('.')) f else "$f.jpg"
            val out = File(dir, name)
            if (out.isFile && out.length() > 0) continue
            runCatching {
                val conn = java.net.URL("https://cdn.cloudflare.steamstatic.com/steamcommunity/public/images/apps/$APP_ID/$name")
                    .openConnection() as java.net.HttpURLConnection
                conn.connectTimeout = 10_000; conn.readTimeout = 15_000
                if (conn.responseCode == 200) {
                    val tmp = File(dir, "$name.part")
                    conn.inputStream.use { i -> tmp.outputStream().use { o -> i.copyTo(o) } }
                    tmp.renameTo(out)
                }
                conn.disconnect()
            }
        }
        notifyUi()
    }

    private fun iconUrl(f: String): String {
        if (f.isEmpty()) return ""
        val name = if (f.contains('.')) f else "$f.jpg"
        return if (File(iconDir(), name).isFile) "/__ach/$name" else ""
    }

    /** All achievements for the launcher / companion: Steam's list merged with this device's unlocks. */
    fun achievementsJson(ctx: Context): String {
        if (!::app.isInitialized) app = ctx.applicationContext
        val local = readLocalAchievements()
        val list = org.json.JSONArray()
        val cached = runCatching { JSONObject(achCacheFile().readText()).getJSONArray("list") }.getOrNull()
        var unlocked = 0
        if (cached != null) {
            for (i in 0 until cached.length()) {
                val o = cached.getJSONObject(i)
                val api = o.optString("api")
                val localTime = local[api] ?: 0L
                val got = o.optBoolean("steam") || localTime > 0
                if (got) unlocked++
                list.put(JSONObject()
                    .put("id", api).put("name", o.optString("name")).put("desc", o.optString("desc"))
                    .put("hidden", o.optBoolean("hidden")).put("unlocked", got)
                    .put("time", if (o.optInt("time") > 0) o.optInt("time") * 1000L else localTime)
                    .put("icon", iconUrl(o.optString("icon"))).put("iconGray", iconUrl(o.optString("iconGray"))))
            }
        } else {
            // Never signed in: only what was unlocked on this device, by its internal name.
            for ((api, t) in local) { unlocked++; list.put(JSONObject().put("id", api).put("name", api).put("desc", "")
                .put("hidden", false).put("unlocked", true).put("time", t).put("icon", "").put("iconGray", "")) }
        }
        return JSONObject().put("list", list).put("unlocked", unlocked).put("total", list.length())
            .put("fromSteam", cached != null).put("signedIn", login == Login.SIGNED_IN).toString()
    }

    /** For the in-game pop-up: what to show for a fresh unlock, or null if Steam already had it. */
    fun achievementPopup(ctx: Context, api: String): String? {
        if (!::app.isInitialized) app = ctx.applicationContext
        val cached = runCatching { JSONObject(achCacheFile().readText()).getJSONArray("list") }.getOrNull()
        if (cached != null) for (i in 0 until cached.length()) {
            val o = cached.getJSONObject(i)
            if (o.optString("api") != api) continue
            if (o.optBoolean("steam")) return null
            return JSONObject().put("name", o.optString("name")).put("desc", o.optString("desc"))
                .put("icon", iconUrl(o.optString("icon"))).toString()
        }
        return JSONObject().put("name", api).put("desc", "").put("icon", "").toString()
    }

    fun iconFile(ctx: Context, name: String): File? {
        if (!name.matches(Regex("[0-9A-Za-z_.-]+"))) return null
        return File(File(ctx.filesDir, "achicons"), name).takeIf { it.isFile }
    }

    private suspend fun storeStats(c: SteamClient, sid: SteamID, crc: Int, values: Map<Int, Int>) {
        val handler = statsHandler ?: throw SteamError(SteamError.Kind.UNREACHABLE, "Not connected to Steam.")
        val wait = CompletableDeferred<CMsgClientStoreUserStatsResponse>()
        handler.pending = wait
        val msg = ClientMsgProtobuf<CMsgClientStoreUserStats2.Builder>(CMsgClientStoreUserStats2::class.java, EMsg.ClientStoreUserStats2)
        msg.sourceJobID = c.getNextJobID()
        msg.body.setGameId(APP_ID.toLong())
            .setSettorSteamId(sid.convertToUInt64())
            .setSetteeSteamId(sid.convertToUInt64())
            .setCrcStats(crc)
            .setExplicitReset(false)
        for ((id, v) in values) msg.body.addStats(CMsgClientStoreUserStats2.Stats.newBuilder().setStatId(id).setStatValue(v).build())
        c.send(msg)
        val r = withTimeoutOrNull(20_000) { wait.await() }
            ?: throw SteamError(SteamError.Kind.UNREACHABLE, "Steam didn't confirm the achievements. They'll be tried again later.")
        val res = EResult.from(r.eresult)
        if (res != EResult.OK) throw SteamError(SteamError.Kind.FAILED, "Steam didn't accept the achievements ($res).")
    }

    /** "Playing OMORI" on the user's Steam profile (needed to store achievements). */
    private fun setGamesPlayed(c: SteamClient, on: Boolean) {
        val apps = c.getHandler(SteamApps::class.java) ?: return
        val list = if (on) listOf(GamePlayedInfo(
            gameId = APP_ID.toLong(),
            processId = android.os.Process.myPid(),
            ownerId = (c.steamID?.accountID ?: 0L).toInt(),
            gameBuildId = 0,
        )) else emptyList()
        runCatching { apps.notifyGamesPlayed(list, EOSType.WinUnknown) }
    }

    /** The game started / stopped (GameActivity). */
    fun gameStarted() {
        playing = true
        if (!::app.isInitialized || !SecureStore.has(app)) return
        scope.launch {
            val c = runCatching { userSession() }.getOrNull() ?: return@launch
            if (!playingBlocked) setGamesPlayed(c, true)
            syncAchievementsNow()
        }
    }

    fun gameStopped() {
        playing = false
        if (!::app.isInitialized || !SecureStore.has(app)) return
        scope.launch {
            client?.takeIf { loggedOn && !anon }?.let { setGamesPlayed(it, false) }
            syncAchievementsNow()
        }
    }

    /** The game unlocked an achievement (nwshim.js -> NodeBridge). */
    fun achievementUnlocked() = requestAchievementSync(3000)

    /** Receives ClientStoreUserStatsResponse, which JavaSteam's SteamUserStats doesn't handle. */
    private class StoreStatsHandler : ClientMsgHandler() {
        @Volatile var pending: CompletableDeferred<CMsgClientStoreUserStatsResponse>? = null
        override fun handleMsg(packetMsg: IPacketMsg) {
            if (packetMsg.msgType != EMsg.ClientStoreUserStatsResponse) return
            val m = ClientMsgProtobuf<CMsgClientStoreUserStatsResponse.Builder>(CMsgClientStoreUserStatsResponse::class.java, packetMsg)
            pending?.complete(m.body.build())
        }
    }
}
