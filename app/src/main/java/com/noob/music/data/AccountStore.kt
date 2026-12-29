package com.noob.music.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** What the Accounts page shows; never contains a token, password or cookie. */
data class AccountsUi(
    val scrobbling: Boolean = false,
    val listenBrainzConnected: Boolean = false,
    val listenBrainzUser: String = "",
    val pendingListens: Int = 0,
    val subsonicConfigured: Boolean = false,
    val subsonicHost: String = "",
    val subsonicUser: String = "",
    val youTubeSignedIn: Boolean = false,
    /** A connection test or an import is running. */
    val busy: Boolean = false,
)

/**
 * F-217: the owner's accounts and servers (ListenBrainz token, Subsonic server, YouTube session cookies).
 *
 * Kept in its own preferences file (`accounts.xml`, excluded from backup exports and with `allowBackup="false"`).
 * Secrets (`lb_token`, `sub_pass`, `yt_cookie`) are encrypted at rest with an Android Keystore AES-256-GCM key
 * using zero external dependencies. Legacy plaintext entries still read seamlessly and encrypt on next write.
 */
class AccountStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences("accounts", Context.MODE_PRIVATE)

    var scrobbling: Boolean
        get() = prefs.getBoolean("scrobbling", false)
        set(v) = prefs.edit().putBoolean("scrobbling", v).apply()

    var listenBrainzToken: String
        get() = readSecret("lb_token")
        set(v) = writeSecret("lb_token", v.trim())

    var listenBrainzUser: String
        get() = prefs.getString("lb_user", "").orEmpty()
        set(v) = prefs.edit().putString("lb_user", v).apply()

    var subsonicUrl: String
        get() = prefs.getString("sub_url", "").orEmpty()
        set(v) = prefs.edit().putString("sub_url", v.trim()).apply()

    var subsonicUser: String
        get() = prefs.getString("sub_user", "").orEmpty()
        set(v) = prefs.edit().putString("sub_user", v).apply()

    var subsonicPassword: String
        get() = readSecret("sub_pass")
        set(v) = writeSecret("sub_pass", v)

    /** The "name=value; name=value" cookie header of the signed-in YouTube Music session; empty = signed out. */
    var youTubeCookie: String
        get() = readSecret("yt_cookie")
        set(v) = writeSecret("yt_cookie", v)

    var youTubeName: String
        get() = prefs.getString("yt_name", "").orEmpty()
        set(v) = prefs.edit().putString("yt_name", v).apply()

    /** Scrobbles that could not be sent yet (one listen JSON per line), oldest first. */
    var pendingListens: List<String>
        get() = prefs.getString("lb_pending", "").orEmpty().lines().filter { it.isNotBlank() }
        set(v) = prefs.edit().putString("lb_pending", v.takeLast(MAX_PENDING).joinToString("\n")).apply()

    val scrobblingReady: Boolean get() = scrobbling && listenBrainzToken.isNotBlank()
    val subsonicConfigured: Boolean get() = subsonicUrl.isNotBlank() && subsonicUser.isNotBlank() && subsonicPassword.isNotEmpty()
    val youTubeSignedIn: Boolean get() = youTubeCookie.isNotBlank()

    fun snapshot(busy: Boolean = false) = AccountsUi(
        scrobbling = scrobbling,
        listenBrainzConnected = listenBrainzToken.isNotBlank(),
        listenBrainzUser = listenBrainzUser,
        pendingListens = pendingListens.size,
        subsonicConfigured = subsonicConfigured,
        subsonicHost = subsonicUrl.removePrefix("https://").removePrefix("http://").trimEnd('/'),
        subsonicUser = subsonicUser,
        youTubeSignedIn = youTubeSignedIn,
        busy = busy,
    )

    fun signOutYouTube() {
        prefs.edit().remove("yt_cookie").remove("yt_name").apply()
    }

    fun clearSubsonic() {
        prefs.edit().remove("sub_url").remove("sub_user").remove("sub_pass").apply()
    }

    fun clearListenBrainz() {
        prefs.edit().remove("lb_token").remove("lb_user").remove("lb_pending").putBoolean("scrobbling", false).apply()
    }

    private fun readSecret(key: String): String {
        val raw = prefs.getString(key, "").orEmpty()
        if (raw.isEmpty()) return ""
        if (!raw.startsWith(ENC_PREFIX)) return raw
        return runCatching {
            val payload = raw.removePrefix(ENC_PREFIX)
            val sep = payload.indexOf(':')
            if (sep <= 0) return@runCatching ""
            val iv = Base64.decode(payload.substring(0, sep), Base64.NO_WRAP)
            val cipherBytes = Base64.decode(payload.substring(sep + 1), Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
        }.getOrDefault("")
    }

    private fun writeSecret(key: String, value: String) {
        if (value.isEmpty()) {
            prefs.edit().remove(key).apply()
            return
        }
        val stored = runCatching {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
            val iv = Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
            val enc = Base64.encodeToString(cipher.doFinal(value.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
            "$ENC_PREFIX$iv:$enc"
        }.getOrDefault(value)
        prefs.edit().putString(key, stored).apply()
    }

    private fun getOrCreateKey(): SecretKey {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (ks.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        gen.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return gen.generateKey()
    }

    private companion object {
        const val MAX_PENDING = 200
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "namaste_accounts_aes_v1"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val GCM_TAG_BITS = 128
        const val ENC_PREFIX = "enc:v1:"
    }
}
