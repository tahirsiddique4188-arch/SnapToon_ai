package com.SnapToonAI.tahir.ui.components

import android.annotation.SuppressLint
import android.graphics.Color
import android.util.Base64
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.SnapToonAI.tahir.engine.SnapToonStageBuilder
import com.SnapToonAI.tahir.model.CartoonProject
import com.SnapToonAI.tahir.model.VideoFormat
import com.SnapToonAI.tahir.ui.theme.LightBorder
import com.SnapToonAI.tahir.ui.theme.PureWhite
import org.json.JSONObject
import java.io.File

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun DynamicStagePreview(
    project: CartoonProject,
    selectedSceneIndex: Int,
    modifier: Modifier = Modifier,
    fillParent: Boolean = false,
    revision: Int = 0
) {
    val context = LocalContext.current
    val html = remember(project.id, project.format, project.mode, project.scenes.size, revision) {
        SnapToonStageBuilder.buildStageHtml(context, project, previewAutoPlay = true)
    }

    val stageFile = remember(html) {
        try {
            File(context.cacheDir, "snaptoon_stage_${project.id}.html").apply {
                writeText(html, Charsets.UTF_8)
            }
        } catch (_: Exception) {
            null
        }
    }

    val scene = project.scenes.getOrNull(selectedSceneIndex)
    val firstLine = scene?.lines?.firstOrNull()
    val speakerId = firstLine?.speakerId ?: ""
    val subtitle = firstLine?.text ?: ""
    val emotion = firstLine?.emotion ?: "happy"
    val ratio = if (project.format == VideoFormat.SHORTS) 9f / 16f else 16f / 9f

    var pageReady by remember(html) { mutableStateOf(false) }
    var debugError by remember(html) { mutableStateOf<String?>(null) }

    val stateJs = "if (window.setPreviewState) window.setPreviewState($selectedSceneIndex, " +
        "${JSONObject.quote(speakerId)}, ${JSONObject.quote(subtitle)}, ${JSONObject.quote(emotion)});"

    val boxModifier = if (fillParent) {
        modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(20.dp))
            .background(PureWhite)
            .border(1.5.dp, LightBorder, RoundedCornerShape(20.dp))
    } else {
        modifier
            .fillMaxWidth(if (project.format == VideoFormat.SHORTS) 0.68f else 1f)
            .aspectRatio(ratio)
            .clip(RoundedCornerShape(20.dp))
            .background(PureWhite)
            .border(1.5.dp, LightBorder, RoundedCornerShape(20.dp))
    }

    fun loadStage(wv: WebView) {
        wv.tag = html
        if (stageFile != null && stageFile.exists()) {
            wv.loadUrl("file://${stageFile.absolutePath}")
        } else {
            val b64 = Base64.encodeToString(html.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
            wv.loadData(b64, "text/html; charset=utf-8", "base64")
        }
    }

    Box(modifier = boxModifier) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                WebView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    setBackgroundColor(Color.parseColor("#E0F2FE"))
                    isVerticalScrollBarEnabled = false
                    isHorizontalScrollBarEnabled = false
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.allowFileAccess = true
                    settings.allowContentAccess = true
                    settings.useWideViewPort = true
                    settings.loadWithOverviewMode = true
                    webChromeClient = object : WebChromeClient() {
                        override fun onConsoleMessage(cm: ConsoleMessage?): Boolean {
                            if (cm != null && cm.messageLevel() == ConsoleMessage.MessageLevel.ERROR) {
                                debugError = "JS: ${cm.message()} (L${cm.lineNumber()})"
                            }
                            return super.onConsoleMessage(cm)
                        }
                    }
                    webViewClient = object : WebViewClient() {
                        override fun onReceivedError(
                            view: WebView?,
                            request: WebResourceRequest?,
                            error: WebResourceError?
                        ) {
                            super.onReceivedError(view, request, error)
                            if (request?.isForMainFrame == true) {
                                debugError = "WebView: ${error?.description}"
                            }
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            pageReady = true
                            view?.evaluateJavascript(stateJs, null)
                            view?.evaluateJavascript(
                                "try { window.renderFrame($selectedSceneIndex, 0.3, 0.15, 0.25, ${JSONObject.quote(emotion)}, ${JSONObject.quote(speakerId)}, ${JSONObject.quote(subtitle)}); } catch(e) { 'ERR:' + e.message; }"
                            ) { res ->
                                if (res != null && res.contains("ERR:")) {
                                    debugError = res.trim('"')
                                }
                            }
                        }
                    }
                    loadStage(this)
                }
            },
            update = { wv ->
                if (wv.tag != html) {
                    pageReady = false
                    debugError = null
                    loadStage(wv)
                } else if (pageReady) {
                    wv.evaluateJavascript(stateJs, null)
                }
            }
        )

        if (!debugError.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(androidx.compose.ui.graphics.Color(0xE6B91C1C))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(
                    debugError ?: "",
                    color = androidx.compose.ui.graphics.Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}
