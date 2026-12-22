package com.auratron.eduwand

import android.content.ContentValues
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import android.webkit.JavascriptInterface
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.SocketTimeoutException
import java.net.URL
import kotlin.concurrent.thread

/** Functions the web app can call as window.EduWandNative.xxx() - only pages of the school server get here. */
class NativeBridge(private val a: MainActivity) {

    @JavascriptInterface
    fun appVersion(): String = BuildConfig.VERSION_NAME

    /** Must run BEFORE the server sends the WhatsApp code (Meta's "handshake"). */
    @JavascriptInterface
    fun startWhatsAppOtp() = WhatsAppOtp.start(a.applicationContext)

    @JavascriptInterface
    fun getServerUrl(): String = a.serverUrl() ?: ""

    @JavascriptInterface
    fun changeServer() = a.runOnUiThread {
        a.prefs.edit().remove("server").apply()
        a.web.loadUrl("file:///android_asset/setup.html")
    }

    /** From assets/setup.html: test http(s)://host:port/health, save, open the app. */
    @JavascriptInterface
    fun connectServer(raw: String) {
        var url = raw.trim().trimEnd('/')
        if (url.endsWith("/app")) url = url.removeSuffix("/app")
        if (!url.startsWith("http://") && !url.startsWith("https://")) url = "http://$url"
        // people often type only the numbers: 192.168.1.23 -> http://192.168.1.23:8080
        if (Regex("^http://\\d{1,3}(\\.\\d{1,3}){3}$").matches(url)) url += ":8080"
        thread {
            val err = try {
                val c = URL("$url/health").openConnection() as HttpURLConnection
                c.connectTimeout = 6000
                c.readTimeout = 6000
                val ok = c.responseCode == 200 && c.inputStream.bufferedReader().readText().contains("\"ok\"")
                c.disconnect()
                if (ok) null else "This address answered, but it is not an Aura-X-Press server."
            } catch (e: Exception) {
                "Cannot reach $url. Check the address and that this phone is on the school Wi-Fi."
            }
            a.runOnUiThread {
                if (err == null) {
                    a.prefs.edit().putString("server", url).apply()
                    a.web.loadUrl("$url/app/")
                } else {
                    val msg = err.replace("\\", "\\\\").replace("'", "\\'")
                    a.web.evaluateJavascript("window.onConnectResult && window.onConnectResult(false, '$msg')", null)
                }
            }
        }
    }

    /** "Find my school": asks every device on the Wi-Fi; Aura-X-Press servers answer with school name and port. */
    @JavascriptInterface
    fun findServers() {
        thread {
            val found = LinkedHashMap<String, String>()
            try {
                DatagramSocket().use { s ->
                    s.broadcast = true
                    s.soTimeout = 300
                    val ask = "EDUWAND?".toByteArray()
                    val targets = mutableSetOf(InetAddress.getByName("255.255.255.255"))
                    for (nif in NetworkInterface.getNetworkInterfaces()) {
                        if (nif.isUp && !nif.isLoopback) nif.interfaceAddresses.mapNotNullTo(targets) { it.broadcast }
                    }
                    val end = System.currentTimeMillis() + 2600
                    var nextAsk = 0L
                    val buf = ByteArray(600)
                    while (System.currentTimeMillis() < end) {
                        if (System.currentTimeMillis() >= nextAsk) {
                            nextAsk = System.currentTimeMillis() + 700
                            for (t in targets) try { s.send(DatagramPacket(ask, ask.size, t, 8079)) } catch (_: Exception) { }
                        }
                        try {
                            val p = DatagramPacket(buf, buf.size)
                            s.receive(p)
                            val o = JSONObject(String(p.data, 0, p.length))
                            val port = o.optInt("port")
                            if (o.optInt("eduwand") == 1 && port in 1..65535)
                                found["http://${p.address.hostAddress}:$port"] = o.optString("name").take(80)
                        } catch (_: SocketTimeoutException) {
                        } catch (_: JSONException) {
                        }
                    }
                }
            } catch (_: Exception) { }
            val out = JSONArray()
            for ((url, name) in found) out.put(JSONObject().put("url", url).put("name", name))
            val js = out.toString().replace("\u2028", " ").replace("\u2029", " ")
            a.runOnUiThread { a.web.evaluateJavascript("window.onServersFound && window.onServersFound($js)", null) }
        }
    }

    /** Class display: keep the screen on and hide the status / navigation bars. */
    @JavascriptInterface
    fun setDisplayMode(on: Boolean) = a.runOnUiThread { a.setDisplayMode(on) }

    /** CSV exports (WebView cannot download blob: links). Saved to Downloads/Aura-X-Press. */
    @JavascriptInterface
    fun saveFile(name: String, base64: String, mime: String) {
        val safeName = name.replace(Regex("[^A-Za-z0-9._-]"), "_").take(80)
        val bytes = Base64.decode(base64, Base64.DEFAULT)
        val where = try {
            if (Build.VERSION.SDK_INT >= 29) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, safeName)
                    put(MediaStore.Downloads.MIME_TYPE, mime)
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Aura-X-Press")
                }
                val uri = a.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: throw IllegalStateException("no uri")
                a.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                "Downloads/Aura-X-Press/$safeName"
            } else {
                val dir = a.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                val f = File(dir, safeName)
                f.writeBytes(bytes)
                f.absolutePath
            }
        } catch (e: Exception) {
            null
        }
        a.runOnUiThread {
            Toast.makeText(a, if (where != null) "Saved: $where" else "Could not save the file", Toast.LENGTH_LONG).show()
        }
    }
}
