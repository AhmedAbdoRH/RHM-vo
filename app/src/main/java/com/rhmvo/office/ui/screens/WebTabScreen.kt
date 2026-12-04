package com.rhmvo.office.ui.screens

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.os.Message
import android.view.MotionEvent
import android.view.ViewGroup
import android.webkit.JsResult
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.rhmvo.office.R
import com.rhmvo.office.model.WebViewUrlValidator
import com.rhmvo.office.ui.theme.RhmVoTheme
import com.rhmvo.office.ui.theme.SlateBackgroundDark

private sealed class PendingJsDialog(
    open val message: String,
    open val result: JsResult
) {
    data class Alert(
        override val message: String,
        override val result: JsResult
    ) : PendingJsDialog(message, result)

    data class Confirm(
        override val message: String,
        override val result: JsResult
    ) : PendingJsDialog(message, result)
}

@SuppressLint("ViewConstructor")
class ScrollAwareWebView(context: Context) : WebView(context) {
    private var initialTouchX = 0f
    private var initialTouchY = 0f

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                initialTouchX = event.x
                initialTouchY = event.y
                parent?.requestDisallowInterceptTouchEvent(event.pointerCount > 1)
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                // Multi-touch gestures (e.g. pinch-to-zoom) must never switch tabs
                parent?.requestDisallowInterceptTouchEvent(true)
            }
            MotionEvent.ACTION_MOVE -> {
                if (event.pointerCount > 1) {
                    parent?.requestDisallowInterceptTouchEvent(true)
                } else {
                    val dx = event.x - initialTouchX
                    val dy = event.y - initialTouchY
                    val absDx = kotlin.math.abs(dx)
                    val absDy = kotlin.math.abs(dy)

                    if (absDx > absDy) {
                        // Horizontal drag
                        // dx < 0 means finger moving left -> scrolls content right -> canScrollHorizontally(1)
                        // dx > 0 means finger moving right -> scrolls content left -> canScrollHorizontally(-1)
                        val canScroll = if (dx < 0f) {
                            canScrollHorizontally(1)
                        } else {
                            canScrollHorizontally(-1)
                        }
                        if (canScroll) {
                            // Let WebView keep the gesture when content can still scroll (carousels, wide tables)
                            parent?.requestDisallowInterceptTouchEvent(true)
                        } else {
                            // Reached the end of horizontal scrolling; allow parent pager to take it
                            parent?.requestDisallowInterceptTouchEvent(false)
                        }
                    } else {
                        // Vertical scrolling inside WebView must be preserved
                        parent?.requestDisallowInterceptTouchEvent(true)
                    }
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
            }
        }
        return super.dispatchTouchEvent(event)
    }
}

@SuppressLint("SetJavaScriptEnabled")
fun createConfiguredWebView(
    context: Context,
    initialUrl: String
): ScrollAwareWebView {
    return ScrollAwareWebView(context).apply {
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        setBackgroundColor(SlateBackgroundDark.toArgb())

        settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            setSupportMultipleWindows(true)
            javaScriptCanOpenWindowsAutomatically = true
            allowFileAccess = false
            allowContentAccess = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            useWideViewPort = true
            loadWithOverviewMode = true
            setSupportZoom(true)
            builtInZoomControls = true
            displayZoomControls = false
        }

        if (WebViewUrlValidator.isAllowedHttpsUrl(initialUrl)) {
            loadUrl(initialUrl)
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebTabScreen(
    url: String,
    tabTitle: String,
    isVisible: Boolean,
    testTagPrefix: String,
    modifier: Modifier = Modifier,
    webView: WebView? = null
) {
    val context = LocalContext.current
    val actualWebView = webView ?: remember(context, url) {
        createConfiguredWebView(context, url)
    }

    var loadingProgress by remember(actualWebView) { mutableIntStateOf(actualWebView.progress) }
    var isPageLoading by remember(actualWebView) { mutableStateOf(actualWebView.progress in 1..99) }
    var canGoBack by remember(actualWebView) { mutableStateOf(actualWebView.canGoBack()) }
    var pendingDialog by remember(actualWebView) { mutableStateOf<PendingJsDialog?>(null) }

    LaunchedEffect(actualWebView, url) {
        val currentUrl = actualWebView.url ?: actualWebView.originalUrl
        val hasUrl = !currentUrl.isNullOrBlank() && currentUrl != "about:blank"
        if (!hasUrl && WebViewUrlValidator.isAllowedHttpsUrl(url)) {
            actualWebView.loadUrl(url)
        }
    }

    DisposableEffect(actualWebView) {
        actualWebView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val targetUrl = request?.url?.toString()
                return !WebViewUrlValidator.isAllowedHttpsUrl(targetUrl)
            }

            override fun onPageStarted(view: WebView?, pageUrl: String?, favicon: Bitmap?) {
                super.onPageStarted(view, pageUrl, favicon)
                isPageLoading = true
                canGoBack = view?.canGoBack() == true
            }

            override fun onPageFinished(view: WebView?, pageUrl: String?) {
                super.onPageFinished(view, pageUrl)
                isPageLoading = false
                loadingProgress = 100
                canGoBack = view?.canGoBack() == true

                // Set overflow-x: hidden on both html (documentElement) and body
                view?.evaluateJavascript(
                    """
                    (function() {
                        try {
                            if (document.documentElement) {
                                document.documentElement.style.overflowX = 'hidden';
                            }
                            if (document.body) {
                                document.body.style.overflowX = 'hidden';
                            }
                        } catch (e) {}
                    })();
                    """.trimIndent(),
                    null
                )
            }

            override fun doUpdateVisitedHistory(
                view: WebView?,
                historyUrl: String?,
                isReload: Boolean
            ) {
                super.doUpdateVisitedHistory(view, historyUrl, isReload)
                canGoBack = view?.canGoBack() == true
            }
        }

        actualWebView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                loadingProgress = newProgress
                if (newProgress >= 100) {
                    isPageLoading = false
                }
            }

            override fun onCreateWindow(
                view: WebView?,
                isDialog: Boolean,
                isUserGesture: Boolean,
                resultMsg: Message?
            ): Boolean {
                val parentView = view ?: return false
                val hitExtra = parentView.hitTestResult.extra
                if (WebViewUrlValidator.isAllowedHttpsUrl(hitExtra)) {
                    parentView.loadUrl(hitExtra!!)
                    return false
                }

                val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                val tempWebView = WebView(parentView.context).apply {
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(
                            tmpView: WebView?,
                            request: WebResourceRequest?
                        ): Boolean {
                            val targetUrl = request?.url?.toString()
                            if (WebViewUrlValidator.isAllowedHttpsUrl(targetUrl)) {
                                parentView.loadUrl(targetUrl!!)
                            }
                            tmpView?.destroy()
                            return true
                        }
                    }
                }
                transport.webView = tempWebView
                resultMsg.sendToTarget()
                return true
            }

            override fun onJsAlert(
                view: WebView?,
                pageUrl: String?,
                message: String?,
                result: JsResult?
            ): Boolean {
                if (result == null) return false
                pendingDialog?.result?.cancel()
                pendingDialog = PendingJsDialog.Alert(
                    message = message.orEmpty(),
                    result = result
                )
                return true
            }

            override fun onJsConfirm(
                view: WebView?,
                pageUrl: String?,
                message: String?,
                result: JsResult?
            ): Boolean {
                if (result == null) return false
                pendingDialog?.result?.cancel()
                pendingDialog = PendingJsDialog.Confirm(
                    message = message.orEmpty(),
                    result = result
                )
                return true
            }
        }

        if (actualWebView.progress >= 100) {
            actualWebView.evaluateJavascript(
                """
                (function() {
                    try {
                        if (document.documentElement) {
                            document.documentElement.style.overflowX = 'hidden';
                        }
                        if (document.body) {
                            document.body.style.overflowX = 'hidden';
                        }
                    } catch (e) {}
                })();
                """.trimIndent(),
                null
            )
        }

        onDispose {
            pendingDialog?.result?.cancel()
            pendingDialog = null
        }
    }

    BackHandler(enabled = isVisible && canGoBack) {
        if (actualWebView.canGoBack()) {
            actualWebView.goBack()
        }
    }

    RhmVoTheme(darkTheme = true) {
        pendingDialog?.let { dialog ->
            when (dialog) {
                is PendingJsDialog.Alert -> {
                    AlertDialog(
                        onDismissRequest = {
                            dialog.result.confirm()
                            pendingDialog = null
                        },
                        title = { Text(text = tabTitle) },
                        text = { Text(text = dialog.message) },
                        confirmButton = {
                            Button(
                                onClick = {
                                    dialog.result.confirm()
                                    pendingDialog = null
                                },
                                modifier = Modifier.testTag("${testTagPrefix}_js_alert_ok")
                            ) {
                                Text(text = stringResource(R.string.webview_dialog_ok))
                            }
                        }
                    )
                }

                is PendingJsDialog.Confirm -> {
                    AlertDialog(
                        onDismissRequest = {
                            dialog.result.cancel()
                            pendingDialog = null
                        },
                        title = { Text(text = tabTitle) },
                        text = { Text(text = dialog.message) },
                        confirmButton = {
                            Button(
                                onClick = {
                                    dialog.result.confirm()
                                    pendingDialog = null
                                },
                                modifier = Modifier.testTag("${testTagPrefix}_js_confirm_ok")
                            ) {
                                Text(text = stringResource(R.string.webview_dialog_confirm))
                            }
                        },
                        dismissButton = {
                            TextButton(
                                onClick = {
                                    dialog.result.cancel()
                                    pendingDialog = null
                                },
                                modifier = Modifier.testTag("${testTagPrefix}_js_confirm_cancel")
                            ) {
                                Text(text = stringResource(R.string.webview_dialog_cancel))
                            }
                        }
                    )
                }
            }
        }

        Box(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .clipToBounds()
                .statusBarsPadding()
                .testTag("${testTagPrefix}_container")
        ) {
            AndroidView(
                factory = { _ ->
                    (actualWebView.parent as? ViewGroup)?.removeView(actualWebView)
                    actualWebView
                },
                update = { view ->
                    canGoBack = view.canGoBack()
                },
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("${testTagPrefix}_webview")
            )

            if (isVisible && (isPageLoading || loadingProgress in 1..99)) {
                val indicatorModifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .align(Alignment.TopCenter)
                    .testTag("${testTagPrefix}_loading_indicator")
                if (loadingProgress in 1..99) {
                    LinearProgressIndicator(
                        progress = { loadingProgress / 100f },
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = SlateBackgroundDark,
                        modifier = indicatorModifier
                    )
                } else {
                    LinearProgressIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = SlateBackgroundDark,
                        modifier = indicatorModifier
                    )
                }
            }
        }
    }
}
