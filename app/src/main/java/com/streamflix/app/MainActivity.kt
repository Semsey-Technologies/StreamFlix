package com.streamflix.app

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Bundle
import android.text.format.Formatter
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private var webServer: LocalWebServer? = null
    private lateinit var webView: WebView

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Start Local Web Server inside Android App listening on 0.0.0.0:9090
        try {
            webServer = LocalWebServer(this, 9090)
            webServer?.start()
            val ipAddress = getDeviceIpAddress()
            Toast.makeText(this, "StreamFlix Running at http://$ipAddress:9090", Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            e.printStackTrace()
        }

        // Initialize Native WebView
        webView = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.databaseEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
            settings.useWideViewPort = true
            settings.loadWithOverviewMode = true
            settings.cacheMode = WebSettings.LOAD_NO_CACHE
            clearCache(true)

            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                    return false // Keep all internal video embeds inside WebView
                }
            }
            webChromeClient = WebChromeClient()

            // Add JavaScript Interface for Email Reporting & GitHub Updates
            addJavascriptInterface(AndroidBridge(this@MainActivity), "AndroidApp")
        }

        setContentView(webView)

        // Load Local Netflix Dashboard
        webView.loadUrl("http://localhost:9090/")
    }

    private fun getDeviceIpAddress(): String {
        return try {
            val wifiManager = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            Formatter.formatIpAddress(wifiManager.connectionInfo.ipAddress)
        } catch (e: Exception) {
            "192.168.1.64"
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        webServer?.stop()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        // Evaluate JavaScript back handler to close modals or go back in page history
        webView.evaluateJavascript("window.handleAndroidBack ? window.handleAndroidBack() : 'false'") { result ->
            val handled = result?.trim()?.replace("\"", "") == "true"
            if (!handled) {
                if (webView.canGoBack()) {
                    webView.goBack()
                } else {
                    super.onBackPressed()
                }
            }
        }
    }

    inner class AndroidBridge(private val context: Context) {

        @JavascriptInterface
        fun reportBrokenLink(title: String, url: String, sourceType: String) {
            val dateTime = SimpleDateFormat("yyyy-MM-dd HH:mm:ss z", Locale.getDefault()).format(Date())
            val subject = "Broken Link Report: $title"
            val body = """
                Show/Movie Title: $title
                Broken Link URL: $url
                Source Type: $sourceType
                Date & Time Detected: $dateTime
                Device Info: ${android.os.Build.MODEL} (Android ${android.os.Build.VERSION.RELEASE})
            """.trimIndent()

            val intent = Intent(Intent.ACTION_SENDTO).apply {
                data = Uri.parse("mailto:dsemsey@proton.me")
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, body)
            }

            try {
                context.startActivity(Intent.createChooser(intent, "Send Broken Link Report"))
            } catch (e: Exception) {
                Toast.makeText(context, "No email client found. Report sent to dsemsey@proton.me", Toast.LENGTH_LONG).show()
            }
        }

        @JavascriptInterface
        fun openGitHubRelease(url: String) {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            context.startActivity(intent)
        }

        @JavascriptInterface
        fun getAppVersion(): String {
            return "1.0.0"
        }
    }
}
