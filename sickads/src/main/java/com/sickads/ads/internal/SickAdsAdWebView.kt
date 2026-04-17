package com.sickads.ads.internal

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Message
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView

@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun SickAdsAdWebView(
    startUri: Uri,
    onLoadingStateChange: (Boolean) -> Unit,
    onMainFrameNavigation: (Uri?) -> Unit,
    onMailOrTel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AndroidView(
        factory = { context ->
            WebView(context).apply {
                val host = this

                fun forwardPopupToHost(popup: WebView, url: Uri): Boolean {
                    val scheme = url.scheme?.lowercase()
                    if (scheme == "mailto" || scheme == "tel" || scheme == "telprompt") {
                        onMailOrTel()
                        popup.destroy()
                        return true
                    }
                    if (scheme == "http" || scheme == "https") {
                        host.loadUrl(url.toString())
                        popup.destroy()
                        return true
                    }
                    return false
                }

                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.mediaPlaybackRequiresUserGesture = false
                settings.setSupportMultipleWindows(true)
                settings.javaScriptCanOpenWindowsAutomatically = true
                isNestedScrollingEnabled = true

                webViewClient = object : WebViewClient() {
                    @Deprecated("Deprecated in Java")
                    override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
                        if (view == null || url == null) return false
                        return handleUrl(view, Uri.parse(url), isForMainFrame = true)
                    }

                    override fun shouldOverrideUrlLoading(
                        view: WebView,
                        request: WebResourceRequest,
                    ): Boolean {
                        val isMainFrame =
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) request.isForMainFrame
                            else true
                        return handleUrl(view, request.url, isMainFrame)
                    }

                    private fun handleUrl(view: WebView, url: Uri, isForMainFrame: Boolean): Boolean {
                        val scheme = url.scheme?.lowercase()
                        if (scheme == "mailto" || scheme == "tel" || scheme == "telprompt") {
                            onMailOrTel()
                            return false
                        }
                        if (isForMainFrame) {
                            onLoadingStateChange(true)
                            return false
                        }
                        if (scheme == "http" || scheme == "https") {
                            onLoadingStateChange(true)
                            view.loadUrl(url.toString())
                            return true
                        }
                        return false
                    }

                    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                        super.onPageStarted(view, url, favicon)
                        onLoadingStateChange(true)
                        if (url.isNullOrEmpty()) return
                        val uri = Uri.parse(url)
                        val scheme = uri.scheme?.lowercase()
                        if (scheme == "http" || scheme == "https") {
                            onMainFrameNavigation(uri)
                        }
                    }

                    override fun onPageFinished(view: WebView?, url: String?) {
                        super.onPageFinished(view, url)
                        onLoadingStateChange(false)
                    }

                    override fun onReceivedError(
                        view: WebView,
                        errorCode: Int,
                        description: String?,
                        failingUrl: String?,
                    ) {
                        super.onReceivedError(view, errorCode, description, failingUrl)
                        onLoadingStateChange(false)
                    }
                }

                webChromeClient = object : WebChromeClient() {
                    override fun onCreateWindow(
                        view: WebView,
                        isDialog: Boolean,
                        isUserGesture: Boolean,
                        resultMsg: Message,
                    ): Boolean {
                        val popup = WebView(view.context)
                        popup.settings.javaScriptEnabled = true
                        popup.settings.domStorageEnabled = true
                        popup.isNestedScrollingEnabled = true
                        popup.webViewClient = object : WebViewClient() {
                            @Deprecated("Deprecated in Java")
                            override fun shouldOverrideUrlLoading(v: WebView?, url: String?): Boolean {
                                if (v == null || url == null) return false
                                return forwardPopupToHost(v, Uri.parse(url))
                            }

                            override fun shouldOverrideUrlLoading(
                                v: WebView,
                                request: WebResourceRequest,
                            ): Boolean = forwardPopupToHost(v, request.url)
                        }
                        val transport = resultMsg.obj as WebView.WebViewTransport
                        transport.webView = popup
                        resultMsg.sendToTarget()
                        return true
                    }

                    override fun onCloseWindow(window: WebView?) {
                        super.onCloseWindow(window)
                        window?.destroy()
                    }
                }

                loadUrl(startUri.toString())
            }
        },
        modifier = modifier,
    )
}
