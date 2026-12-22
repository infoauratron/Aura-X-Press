package com.auratron.eduwand

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import java.lang.ref.WeakReference

/**
 * Aura-X-Press app = the school server's web app inside a WebView, plus what a browser cannot do:
 *  - WhatsApp OTP one-tap / zero-tap autofill (see WhatsAppOtp.kt)
 *  - remembering the school server address (assets/setup.html on first start)
 *  - class-display mode on a TV / projector phone (screen stays on, full screen)
 *  - choosing CSV files for import and saving CSV exports to Downloads
 */
class MainActivity : AppCompatActivity() {

    lateinit var web: WebView
    val prefs by lazy { getSharedPreferences("eduwand", MODE_PRIVATE) }
    private var fileCallback: ValueCallback<Array<Uri>>? = null

    private val pickFile = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        fileCallback?.onReceiveValue(if (uri != null) arrayOf(uri) else null)
        fileCallback = null
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        current = WeakReference(this)
        web = WebView(this)
        // Android 15+ draws apps behind the status and navigation bars: keep the page (and the keyboard) clear of them
        val root = FrameLayout(this)
        root.setBackgroundColor(ContextCompat.getColor(this, R.color.brand_dark))
        root.addView(web)
        setContentView(root)
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, ins ->
            val b = ins.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout() or WindowInsetsCompat.Type.ime())
            v.setPadding(b.left, b.top, b.right, b.bottom)
            WindowInsetsCompat.CONSUMED
        }
        WebView.setWebContentsDebuggingEnabled(BuildConfig.DEBUG)

        with(web.settings) {
            javaScriptEnabled = true
            domStorageEnabled = true                  // login token + class-display pairing live in localStorage
            mediaPlaybackRequiresUserGesture = false
            setSupportZoom(false)
            userAgentString = "$userAgentString EduWandApp/${BuildConfig.VERSION_NAME}"
        }
        web.addJavascriptInterface(NativeBridge(this), "EduWandNative")

        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                keepInApp(request.url)

            // Android 5 and 6 call this older version instead
            @Suppress("OVERRIDE_DEPRECATION", "DEPRECATION")
            override fun shouldOverrideUrlLoading(view: WebView, url: String): Boolean =
                keepInApp(Uri.parse(url))

            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                if (request.isForMainFrame) view.loadUrl(OFFLINE_PAGE)
            }

            // Android 5 calls this older version instead
            @Suppress("OVERRIDE_DEPRECATION", "DEPRECATION")
            override fun onReceivedError(view: WebView, errorCode: Int, description: String?, failingUrl: String?) {
                if (Build.VERSION.SDK_INT < 23) view.loadUrl(OFFLINE_PAGE)
            }
        }

        web.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(
                view: WebView, callback: ValueCallback<Array<Uri>>, params: FileChooserParams
            ): Boolean {
                fileCallback?.onReceiveValue(null)
                fileCallback = callback
                return try {
                    pickFile.launch(arrayOf("text/*", "text/csv", "text/comma-separated-values", "application/vnd.ms-excel", "*/*"))
                    true
                } catch (e: Exception) {
                    fileCallback = null
                    false
                }
            }
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                web.evaluateJavascript("(window.EduWandOnBack && window.EduWandOnBack()) ? 'y' : 'n'") { r ->
                    if (r != null && r.contains("y")) return@evaluateJavascript
                    if (web.canGoBack()) web.goBack() else finish()
                }
            }
        })

        if (savedInstanceState != null) web.restoreState(savedInstanceState) else openStart()
    }

    /** true = the link opens outside the app. Only the school server's pages stay inside the app,
     *  so the native bridge is never available to other sites (e.g. a hub's own page opens in the browser). */
    private fun keepInApp(url: Uri): Boolean {
        if (url.scheme == "file") return false
        val srv = serverUrl()?.let { Uri.parse(it) }
        if (srv != null && url.host == srv.host && url.port == srv.port) return false
        try { startActivity(Intent(Intent.ACTION_VIEW, url)) } catch (_: Exception) { }
        return true
    }

    fun serverUrl(): String? {
        val saved = prefs.getString("server", null)
        if (!saved.isNullOrBlank()) return saved
        return BuildConfig.DEFAULT_SERVER.takeIf { it.isNotBlank() }
    }

    fun openStart() {
        val s = serverUrl()
        web.loadUrl(if (s == null) "file:///android_asset/setup.html" else "$s/app/")
    }

    fun injectOtp(code: String) {
        val safe = code.filter { it.isLetterOrDigit() }.take(15)
        web.evaluateJavascript("window.EduWandOnOtp && window.EduWandOnOtp('$safe')", null)
    }

    fun setDisplayMode(on: Boolean) {
        val ctl = WindowCompat.getInsetsController(window, window.decorView)
        if (on) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            ctl.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            ctl.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            ctl.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    override fun onResume() {
        super.onResume()
        current = WeakReference(this)
        pendingOtp?.let { pendingOtp = null; injectOtp(it) }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        web.saveState(outState)
    }

    companion object {
        const val OFFLINE_PAGE = "file:///android_asset/offline.html"
        @Volatile var current: WeakReference<MainActivity>? = null
        @Volatile var pendingOtp: String? = null

        /** Called by the WhatsApp OTP receiver / activity with the code from WhatsApp. */
        fun deliverOtp(code: String) {
            val a = current?.get()
            if (a == null || a.isFinishing) { pendingOtp = code; return }
            a.runOnUiThread { a.injectOtp(code) }
        }
    }
}
