package com.auratron.eduwand

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.Log

// Meta's WhatsApp OTP Android SDK 1.0.0 (com.whatsapp.otp:whatsapp-otp-android-sdk, Maven Central).
// Package and method signatures checked against the SDK in the GitHub build (Dec 2026).
import com.whatsapp.otp.android.sdk.WhatsAppOtpHandler
import com.whatsapp.otp.android.sdk.WhatsAppOtpIncomingIntentHandler

/**
 * WhatsApp login codes that fill themselves in:
 *  1. Before the server sends the code, the app does a "handshake" with WhatsApp (start()).
 *  2. The server sends an approved AUTHENTICATION template with a zero-tap / one-tap button
 *     whose package_name = com.auratron.auraxpress and signature_hash = this app's 11-character hash.
 *  3. WhatsApp hands the code to OtpCodeReceiver (zero-tap) or OtpCodeActivity (one-tap),
 *     which pass it to the web page (window.EduWandOnOtp) - the login continues by itself.
 * Without WhatsApp on the phone, or on iPhone/laptop, the teacher simply types the code.
 */
object WhatsAppOtp {
    private const val TAG = "AuraXPressOtp"
    @Volatile private var handshakeId: String? = null

    // The SDK uses Java 8 function types that exist only from Android 7.0 (API 24)
    private val supported get() = Build.VERSION.SDK_INT >= 24

    fun start(context: Context) {
        if (!supported) return
        try {
            val handler = WhatsAppOtpHandler()
            if (!handler.isWhatsAppInstalled(context)) return
            handshakeId = handler.sendOtpIntentToWhatsApp(context).toString()
        } catch (t: Throwable) {
            Log.w(TAG, "WhatsApp handshake failed", t)
        }
    }

    fun handle(intent: Intent) {
        if (!supported) return
        val expected = handshakeId ?: return
        try {
            WhatsAppOtpIncomingIntentHandler().processOtpCode(
                intent,
                expected,
                { code -> MainActivity.deliverOtp(code) },
                { error, exception -> Log.w(TAG, "WhatsApp OTP error: $error", exception) }
            )
        } catch (t: Throwable) {
            Log.w(TAG, "WhatsApp OTP intent could not be read", t)
        }
    }
}

/** Zero-tap: WhatsApp broadcasts the code. */
class OtpCodeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = WhatsAppOtp.handle(intent)
}

/** One-tap: the teacher taps "Autofill" in WhatsApp, which opens this invisible screen. */
class OtpCodeActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WhatsAppOtp.handle(intent)
        startActivity(Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_SINGLE_TOP))
        finish()
    }
}
