package com.smartisan.music.ui.online

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.smartisan.music.data.online.NeteaseCrypto

/**
 * 网易云扫码/账号登录页：沿用原 APK 的做法，用 WebView 登录后从 CookieManager 取 cookie。
 * 登录成功与否完全由 cookie 决定，调用方拿到 cookie 后交给 NeteaseRepository.signInWithCookie 校验。
 */
class NeteaseWebLoginActivity : AppCompatActivity() {

    private lateinit var webView: WebView
    private lateinit var doneView: TextView

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val density = resources.displayMetrics.density
        val barHeight = (48 * density).toInt()
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.WHITE)
            setPadding((12 * density).toInt(), 0, (12 * density).toInt(), 0)
        }
        val cancelView =
            TextView(this).apply {
                text = "取消"
                textSize = 16f
                setTextColor(Color.parseColor("#CC000000"))
                setPadding(0, 0, (16 * density).toInt(), 0)
                setOnClickListener { finish() }
            }
        val titleView =
            TextView(this).apply {
                text = "登录网易云音乐"
                textSize = 17f
                setTextColor(Color.parseColor("#000000"))
                gravity = Gravity.CENTER
            }
        doneView =
            TextView(this).apply {
                text = "完成"
                textSize = 16f
                setTextColor(Color.parseColor("#C14352"))
                setPadding((16 * density).toInt(), 0, 0, 0)
                setOnClickListener { finishWithCookie() }
            }
        bar.addView(cancelView)
        bar.addView(
            titleView,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f),
        )
        bar.addView(doneView)

        CookieManager.getInstance().setAcceptCookie(true)
        webView =
            WebView(this).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.cacheMode = WebSettings.LOAD_DEFAULT
                settings.userAgentString = NeteaseCrypto.UserAgent
                webViewClient =
                    object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            updateDoneState()
                        }
                    }
            }
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true)

        val root =
            LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setBackgroundColor(Color.WHITE)
                addView(bar, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, barHeight))
                addView(
                    webView,
                    LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    ),
                )
            }
        setContentView(root)
        webView.loadUrl(LoginUrl)
        updateDoneState()
    }

    private fun updateDoneState() {
        doneView.alpha = if (currentCookie().orEmpty().contains("MUSIC_U=")) 1f else 0.55f
    }

    private fun currentCookie(): String? {
        return CookieManager.getInstance().getCookie(CookieUrl)
    }

    private fun finishWithCookie() {
        val cookie = currentCookie()
        if (cookie.isNullOrBlank()) {
            setResult(RESULT_CANCELED)
        } else {
            setResult(RESULT_OK, Intent().putExtra(ExtraCookie, cookie))
        }
        finish()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (this::webView.isInitialized && webView.canGoBack()) {
            webView.goBack()
        } else {
            @Suppress("DEPRECATION")
            super.onBackPressed()
        }
    }

    override fun onDestroy() {
        if (this::webView.isInitialized) {
            webView.stopLoading()
            webView.destroy()
        }
        super.onDestroy()
    }

    companion object {
        const val ExtraCookie = "com.smartisan.music.extra.NETEASE_COOKIE"
        private const val LoginUrl = "https://music.163.com/#/login"
        private const val CookieUrl = "https://music.163.com"

        fun createIntent(context: Context): Intent = Intent(context, NeteaseWebLoginActivity::class.java)

        fun cookieFromResult(data: Intent?): String? =
            data?.getStringExtra(ExtraCookie)?.takeIf { it.isNotBlank() }
    }
}
