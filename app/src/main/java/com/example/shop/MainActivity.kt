package com.example.shop

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions

class MainActivity : ComponentActivity() {
    private lateinit var web: WebView
    private var pendingScan = false

    private val cameraPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) launchScanner() else sendToPage("cameraDenied")
    }
    private val barcodeLauncher = registerForActivityResult(ScanContract()) { result ->
        val value = result.contents
        if (value != null) sendBarcode(value) else sendToPage("scanCancelled")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        web = WebView(this)
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.webViewClient = WebViewClient()
        web.webChromeClient = WebChromeClient()
        web.addJavascriptInterface(Bridge(), "AndroidApp")
        setContentView(web)
        web.loadUrl("file:///android_asset/index.html")
    }

    inner class Bridge {
        @JavascriptInterface fun scanBarcode() {
            runOnUiThread {
                if (ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                    launchScanner()
                } else cameraPermission.launch(Manifest.permission.CAMERA)
            }
        }
        @JavascriptInterface fun exportBackup(data: String) {
            runOnUiThread {
                val intent = android.content.Intent(android.content.Intent.ACTION_CREATE_DOCUMENT).apply {
                    addCategory(android.content.Intent.CATEGORY_OPENABLE)
                    type = "application/json"
                    putExtra(android.content.Intent.EXTRA_TITLE, "shop-backup.json")
                }
                backupData = data
                backupLauncher.launch(intent)
            }
        }
    }

    private var backupData: String = ""
    private val backupLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK) {
            result.data?.data?.let { uri ->
                contentResolver.openOutputStream(uri)?.use { it.write(backupData.toByteArray(Charsets.UTF_8)) }
                sendToPage("backupSaved")
            }
        }
    }

    private fun launchScanner() {
        val options = ScanOptions().setPrompt("ส่องบาร์โค้ดสินค้า").setBeepEnabled(false).setOrientationLocked(true)
        barcodeLauncher.launch(options)
    }
    private fun sendBarcode(value: String) {
        val quoted = org.json.JSONObject.quote(value)
        web.evaluateJavascript("window.onNativeBarcode($quoted)", null)
    }
    private fun sendToPage(event: String) { web.evaluateJavascript("window.onNativeEvent('$event')", null) }
}
