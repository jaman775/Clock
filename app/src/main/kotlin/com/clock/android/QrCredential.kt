package com.clock.android

import android.content.Context
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import android.util.Base64

/**
 * The ONE universal QR credential used by every alarm in QR mode. A single storage slot means
 * registering a new credential invalidates the previous one for all alarms. The value is
 * encrypted with an Android Keystore key (see [SecureStore]), never stored as plain text.
 */
object QrCredential {
    private const val KEY = "qr_credential_v1"
    const val GENERATED_PREFIX = "CLOCK-QR1:"
    const val MAX_LENGTH = 1024

    /** Pure comparison: SHA-256 digests compared in constant time. */
    fun matches(registered: String?, scanned: String): Boolean {
        if (registered == null || scanned.isEmpty()) return false
        val a = MessageDigest.getInstance("SHA-256").digest(scanned.toByteArray(Charsets.UTF_8))
        val b = MessageDigest.getInstance("SHA-256").digest(registered.toByteArray(Charsets.UTF_8))
        return MessageDigest.isEqual(a, b)
    }

    private fun load(ctx: Context): JSONObject? = try {
        SecureStore.read(ctx, KEY)?.let { JSONObject(it) }
    } catch (e: Exception) { null }

    fun value(ctx: Context): String? = load(ctx)?.optString("v", "")?.ifEmpty { null }
    fun has(ctx: Context) = value(ctx) != null
    fun registeredAt(ctx: Context): Long? = load(ctx)?.optLong("t")
    fun isGenerated(ctx: Context) = load(ctx)?.optString("s") == "generated"

    fun verify(ctx: Context, scanned: String) = matches(value(ctx), scanned)

    /** Creates a random 256-bit credential and registers it. */
    fun generate(ctx: Context): String {
        val bytes = ByteArray(32).also { SecureRandom().nextBytes(it) }
        val v = GENERATED_PREFIX + Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
        store(ctx, v, "generated")
        return v
    }

    /** Registers the content of an existing QR code. */
    fun register(ctx: Context, scanned: String) {
        require(scanned.isNotEmpty() && scanned.length <= MAX_LENGTH) { "This QR code cannot be used as a credential." }
        store(ctx, scanned, "scanned")
    }

    private fun store(ctx: Context, value: String, source: String) {
        SecureStore.write(
            ctx, KEY,
            JSONObject().put("v", value).put("t", System.currentTimeMillis()).put("s", source).toString()
        )
    }
}
