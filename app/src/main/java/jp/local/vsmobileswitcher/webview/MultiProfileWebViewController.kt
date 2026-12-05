package jp.local.vsmobileswitcher.webview

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.webkit.ProfileStore
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import jp.local.vsmobileswitcher.model.PageScanResult
import jp.local.vsmobileswitcher.model.VsMobilePageParser
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json

data class WebViewUiState(
    val activeProfileId: String? = null,
    val currentUrl: String = "",
    val pageTitle: String = "",
    val progress: Int = 0,
    val isLoading: Boolean = false,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val isOnBnidLoginPage: Boolean = false,
    val isOnVsMobilePage: Boolean = false,
    val pageScanResult: PageScanResult = PageScanResult(),
    val lastScannedPageText: String = "",
    val lastError: String? = null,
)

class MultiProfileWebViewController {
    val isMultiProfileSupported: Boolean by lazy {
        runCatching {
            WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)
        }.getOrDefault(false)
    }

    var uiState by mutableStateOf(WebViewUiState())
        private set

    private var container: FrameLayout? = null
    private var activeWebView: WebView? = null
    private var activeProfileId: String? = null
    private val jsJson = Json { ignoreUnknownKeys = true }

    var onPageScanned: ((profileId: String, result: PageScanResult) -> Unit)? = null
    var onBnidLoginPageReady: ((profileId: String, pageKey: String) -> Unit)? = null
    private var lastAutoLoginPageKey: String? = null

    fun attachContainer(frameLayout: FrameLayout) {
        if (container === frameLayout) return
        container = frameLayout
        val existing = activeWebView
        if (existing != null) {
            (existing.parent as? ViewGroup)?.removeView(existing)
            frameLayout.removeAllViews()
            frameLayout.addView(
                existing,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                ),
            )
        }
    }

    fun detachContainer(frameLayout: FrameLayout) {
        if (container === frameLayout) {
            activeWebView?.let { webView ->
                (webView.parent as? ViewGroup)?.removeView(webView)
            }
            container = null
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    fun switchToProfile(profileId: String, startUrl: String, forceReload: Boolean = false) {
        val targetContainer = container ?: return
        val normalizedUrl = normalizeUrl(startUrl)

        if (!forceReload && activeProfileId == profileId && activeWebView != null) {
            return
        }

        destroyActiveWebView()

        val webView = WebView(targetContainer.context).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
        }

        // CRITICAL: setProfile MUST be called before accessing settings/profile or loading any URL.
        if (WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) {
            try {
                WebViewCompat.setProfile(webView, profileId)
            } catch (t: Throwable) {
                uiState = uiState.copy(lastError = "プロファイル切替に失敗しました: ${t.message}")
            }
        }

        configureCookies(webView)
        configureSettings(webView)
        configureClients(webView)

        targetContainer.removeAllViews()
        targetContainer.addView(webView)

        activeWebView = webView
        activeProfileId = profileId
        lastAutoLoginPageKey = null
        uiState = WebViewUiState(
            activeProfileId = profileId,
            currentUrl = normalizedUrl,
            pageTitle = "",
            progress = 10,
            isLoading = true,
            canGoBack = false,
            canGoForward = false,
            isOnBnidLoginPage = isBnidAuthUrl(normalizedUrl),
            isOnVsMobilePage = isVsMobileUrl(normalizedUrl),
            pageScanResult = PageScanResult(),
            lastScannedPageText = "",
            lastError = null,
        )

        webView.loadUrl(normalizedUrl)
    }

    fun runBnidAutoFill(
        email: String,
        password: String,
        autoSubmit: Boolean,
        onResult: ((AutoFillOutcome) -> Unit)? = null,
    ) {
        val webView = activeWebView ?: run {
            onResult?.invoke(AutoFillOutcome())
            return
        }
        val script = BnidAutoFillScript.buildScript(
            email = email,
            password = password,
            autoSubmit = autoSubmit,
        )
        runCatching {
            webView.evaluateJavascript(script) { raw ->
                val outcome = BnidAutoFillScript.parseJsOutcome(raw)
                onResult?.invoke(outcome)
            }
        }.onFailure {
            onResult?.invoke(AutoFillOutcome())
        }
    }

    fun scanCurrentPage(onDone: ((PageScanResult) -> Unit)? = null) {
        val webView = activeWebView ?: run {
            onDone?.invoke(PageScanResult())
            return
        }
        val profileId = activeProfileId ?: return
        val script = "(function(){return document.body ? document.body.innerText : '';})();"
        runCatching {
            webView.evaluateJavascript(script) { raw ->
                if (activeWebView !== webView || activeProfileId != profileId) return@evaluateJavascript
                val decoded = decodeJsString(raw)
                val scanResult = VsMobilePageParser.parsePageText(decoded)
                uiState = uiState.copy(
                    pageScanResult = scanResult,
                    lastScannedPageText = decoded.take(3000),
                )
                if (scanResult.statsCandidates.isNotEmpty() || scanResult.detectedCardNumber != null) {
                    onPageScanned?.invoke(profileId, scanResult)
                }
                onDone?.invoke(scanResult)
            }
        }.onFailure {
            onDone?.invoke(PageScanResult())
        }
    }

    private fun decodeJsString(raw: String?): String {
        if (raw.isNullOrBlank() || raw == "null") return ""
        return runCatching {
            jsJson.decodeFromString<String>(raw)
        }.getOrElse {
            raw.trim('"')
        }
    }

    fun loadUrl(url: String) {
        val normalized = normalizeUrl(url)
        activeWebView?.loadUrl(normalized)
    }

    fun reload() {
        activeWebView?.reload()
    }

    fun goBack(): Boolean {
        val webView = activeWebView ?: return false
        return if (webView.canGoBack()) {
            webView.goBack()
            true
        } else {
            false
        }
    }

    fun goForward() {
        val webView = activeWebView ?: return
        if (webView.canGoForward()) {
            webView.goForward()
        }
    }

    fun flushActiveCookies() {
        val webView = activeWebView ?: return
        runCatching {
            if (WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) {
                WebViewCompat.getProfile(webView).cookieManager.flush()
            } else {
                CookieManager.getInstance().flush()
            }
        }
    }

    fun clearProfileCookies(profileId: String, reloadUrlIfActive: String? = null) {
        runCatching {
            if (WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) {
                val profile = if (activeProfileId == profileId && activeWebView != null) {
                    WebViewCompat.getProfile(activeWebView!!)
                } else {
                    ProfileStore.getInstance().getProfile(profileId)
                }
                profile?.let { targetProfile ->
                    targetProfile.cookieManager.removeAllCookies {
                        targetProfile.cookieManager.flush()
                    }
                    targetProfile.webStorage.deleteAllData()
                }
            } else {
                val cm = CookieManager.getInstance()
                cm.removeAllCookies { cm.flush() }
            }
        }
        if (activeProfileId == profileId && reloadUrlIfActive != null) {
            activeWebView?.clearCache(true)
            activeWebView?.loadUrl(normalizeUrl(reloadUrlIfActive))
        }
    }

    fun deleteProfileStorage(profileId: String) {
        if (activeProfileId == profileId) {
            destroyActiveWebView()
        }
        if (WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) {
            runCatching {
                ProfileStore.getInstance().deleteProfile(profileId)
            }
        }
    }

    fun destroyActiveWebView() {
        flushActiveCookies()
        val old = activeWebView
        activeWebView = null
        activeProfileId = null
        if (old != null) {
            runCatching {
                old.stopLoading()
                old.webViewClient = WebViewClient()
                old.webChromeClient = null
                (old.parent as? ViewGroup)?.removeView(old)
                old.removeAllViews()
                old.destroy()
            }
        }
        uiState = WebViewUiState()
    }

    private fun configureCookies(webView: WebView) {
        runCatching {
            if (WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) {
                val cookieManager = WebViewCompat.getProfile(webView).cookieManager
                cookieManager.setAcceptCookie(true)
                cookieManager.setAcceptThirdPartyCookies(webView, true)
            } else {
                val cookieManager = CookieManager.getInstance()
                cookieManager.setAcceptCookie(true)
                cookieManager.setAcceptThirdPartyCookies(webView, true)
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun configureSettings(webView: WebView) {
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            loadWithOverviewMode = true
            useWideViewPort = true
            builtInZoomControls = true
            displayZoomControls = false
            javaScriptCanOpenWindowsAutomatically = true
            setSupportMultipleWindows(false)
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            cacheMode = WebSettings.LOAD_DEFAULT
        }
    }

    private fun configureClients(webView: WebView) {
        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?,
            ): Boolean {
                val uri = request?.url ?: return false
                val scheme = uri.scheme?.lowercase()
                if (scheme == "http" || scheme == "https") {
                    // Keep all HTTP/HTTPS navigations (including BNID SSO redirects) inside this profile WebView.
                    return false
                }
                val ctx = view?.context ?: return true
                return runCatching {
                    val intent = Intent(Intent.ACTION_VIEW, uri)
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    ctx.startActivity(intent)
                    true
                }.getOrDefault(true)
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                val safeUrl = url ?: uiState.currentUrl
                uiState = uiState.copy(
                    currentUrl = safeUrl,
                    isLoading = true,
                    canGoBack = view?.canGoBack() ?: false,
                    canGoForward = view?.canGoForward() ?: false,
                    isOnBnidLoginPage = isBnidAuthUrl(safeUrl),
                    isOnVsMobilePage = isVsMobileUrl(safeUrl),
                    pageScanResult = PageScanResult(),
                    lastError = null,
                )
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                val safeUrl = url ?: uiState.currentUrl
                val onVsMobile = isVsMobileUrl(safeUrl)
                val onBnidLogin = isBnidAuthUrl(safeUrl)
                uiState = uiState.copy(
                    currentUrl = safeUrl,
                    pageTitle = view?.title.orEmpty(),
                    progress = 100,
                    isLoading = false,
                    canGoBack = view?.canGoBack() ?: false,
                    canGoForward = view?.canGoForward() ?: false,
                    isOnBnidLoginPage = onBnidLogin,
                    isOnVsMobilePage = onVsMobile,
                )
                flushActiveCookies()
                val currentProfId = activeProfileId
                if (onBnidLogin && view != null && currentProfId != null) {
                    val uri = runCatching { Uri.parse(safeUrl) }.getOrNull()
                    val pageKey = "$currentProfId|${uri?.host.orEmpty()}|${uri?.path.orEmpty()}"
                    if (pageKey != lastAutoLoginPageKey) {
                        lastAutoLoginPageKey = pageKey
                        view.postDelayed({
                            if (activeWebView === view && activeProfileId == currentProfId) {
                                onBnidLoginPageReady?.invoke(currentProfId, pageKey)
                            }
                        }, 450L)
                    }
                }
                if (onVsMobile && view != null) {
                    scanCurrentPage()
                    view.postDelayed({
                        if (activeWebView === view) {
                            scanCurrentPage()
                        }
                    }, 650L)
                }
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                uiState = uiState.copy(
                    progress = newProgress,
                    isLoading = newProgress < 100,
                    canGoBack = view?.canGoBack() ?: false,
                    canGoForward = view?.canGoForward() ?: false,
                )
            }

            override fun onReceivedTitle(view: WebView?, title: String?) {
                if (!title.isNullOrBlank()) {
                    uiState = uiState.copy(pageTitle = title)
                }
            }
        }
    }

    private fun isBnidAuthUrl(url: String): Boolean {
        val host = runCatching { Uri.parse(url).host?.lowercase().orEmpty() }.getOrDefault("")
        val lower = url.lowercase()
        return host.contains("bandainamcoid") ||
            host.contains("bnid") ||
            lower.contains("/login") ||
            lower.contains("oauth")
    }

    private fun isVsMobileUrl(url: String): Boolean {
        val host = runCatching { Uri.parse(url).host?.lowercase().orEmpty() }.getOrDefault("")
        return host.contains("vsmobile.jp") || host.contains("gundam-vs.jp")
    }

    private fun normalizeUrl(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return "https://vsmobile.jp/"
        return if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            trimmed
        } else {
            "https://$trimmed"
        }
    }
}
