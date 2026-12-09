package dev.masterdm

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.util.Base64
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.io.File
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore

enum class Trust { OFFICIAL, UNOFFICIAL, UNKNOWN }

/** Result of comparing this app's own signing certificate with the published official one. */
data class TrustInfo(val trust: Trust, val certSha256: String, val note: String)

/**
 * Warn-only integrity checks. Nothing here ever blocks a download: a modified copy of the app can simply
 * remove these checks, so their job is to tell an honest user "this is not the official build".
 * The part that really protects people is [verifyBundle]: engine updates are only accepted when they carry a
 * signature made with a private key that exists only in the owner's GitHub secrets.
 */
object Integrity {
    private fun asset(ctx: Context, name: String): String? =
        runCatching { ctx.assets.open("official/$name").bufferedReader().use { it.readText() } }.getOrNull()

    /** SHA-256 of this app's signing certificate, lowercase hex. */
    @Suppress("DEPRECATION")
    fun ownCertSha256(ctx: Context): String? = runCatching {
        val pi = ctx.packageManager.getPackageInfo(ctx.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
        val info = pi.signingInfo ?: return null
        val sigs = if (info.hasMultipleSigners()) info.apkContentsSigners else info.signingCertificateHistory
        val first = sigs?.firstOrNull() ?: return null
        MessageDigest.getInstance("SHA-256").digest(first.toByteArray()).joinToString("") { "%02x".format(it) }
    }.getOrNull()

    fun check(ctx: Context): TrustInfo {
        val own = ownCertSha256(ctx) ?: return TrustInfo(Trust.UNKNOWN, "", "Could not read this app's signature.")
        val debuggable = (ctx.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        val want = asset(ctx, "cert_fp.txt")?.filter { it.isLetterOrDigit() }?.lowercase().orEmpty()
        return when {
            want.isEmpty() || want == "unset" ->
                TrustInfo(Trust.UNKNOWN, own, "This build has no official fingerprint inside it (a test build).")
            own == want && !debuggable -> TrustInfo(Trust.OFFICIAL, own, "Signed by the official Master DM key.")
            own == want -> TrustInfo(Trust.UNOFFICIAL, own, "Official key, but this is a debug build.")
            else -> TrustInfo(Trust.UNOFFICIAL, own, "Not signed by the official Master DM key. It may have been modified.")
        }
    }

    private fun publicKeyPem(ctx: Context): ByteArray? {
        val pem = asset(ctx, "bundle_pub.pem") ?: return null
        val b64 = pem.lines().filter { !it.startsWith("-----") }.joinToString("")
        if (b64.isBlank()) return null
        return runCatching { Base64.decode(b64, Base64.DEFAULT) }.getOrNull()
    }

    /** True only if [sig] is a valid ECDSA (P-256, SHA-256) signature of [file] made by the official bundle key. */
    fun verifyBundle(ctx: Context, file: File, sig: ByteArray): Boolean = runCatching {
        val der = publicKeyPem(ctx) ?: return false
        val key = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(der))
        val v = Signature.getInstance("SHA256withECDSA")
        v.initVerify(key)
        file.inputStream().use { i ->
            val buf = ByteArray(65536)
            while (true) {
                val n = i.read(buf)
                if (n < 0) break
                v.update(buf, 0, n)
            }
        }
        v.verify(sig)
    }.getOrDefault(false)

    private fun certHex(sigs: Array<android.content.pm.Signature>?): String? =
        sigs?.firstOrNull()?.let { MessageDigest.getInstance("SHA-256").digest(it.toByteArray()).joinToString("") { b -> "%02x".format(b) } }

    @Suppress("DEPRECATION")
    private fun signerOf(info: android.content.pm.PackageInfo?): String? {
        val si = info?.signingInfo ?: return null
        return certHex(if (si.hasMultipleSigners()) si.apkContentsSigners else si.signingCertificateHistory)
    }

    /**
     * One line about a downloaded APK: its package, who signed it, and whether that is the same signer as the app
     * already installed under that name. A different signer means Android will refuse it as an update, and is a warning sign.
     */
    fun describeApk(ctx: Context, path: String): String? = runCatching {
        val pm = ctx.packageManager
        val arch = pm.getPackageArchiveInfo(path, PackageManager.GET_SIGNING_CERTIFICATES) ?: return null
        val signer = signerOf(arch) ?: return null
        val installed = runCatching { pm.getPackageInfo(arch.packageName, PackageManager.GET_SIGNING_CERTIFICATES) }.getOrNull()
        val inst = signerOf(installed)
        val tail = when {
            inst == null -> "not installed yet. Compare the signer with the developer's published fingerprint."
            inst == signer -> "same signer as the installed copy."
            else -> "DIFFERENT signer from the installed copy. Do not install unless you know why."
        }
        "APK ${arch.packageName}: signer ${signer.take(16)}..., $tail"
    }.getOrNull()

    fun hasBundleKey(ctx: Context) = publicKeyPem(ctx) != null
}

/**
 * Keeps small secrets (the optional GitHub token) encrypted with a key that lives in the Android Keystore,
 * so they are not readable from a copy of the app's files.
 */
object SecureStore {
    private const val ALIAS = "masterdm_store"

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val g = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        g.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return g.generateKey()
    }

    fun encrypt(plain: String): String {
        if (plain.isEmpty()) return ""
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, key())
        val ct = c.doFinal(plain.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(c.iv, Base64.NO_WRAP) + ":" + Base64.encodeToString(ct, Base64.NO_WRAP)
    }

    fun decrypt(stored: String): String {
        if (stored.isEmpty() || ':' !in stored) return ""
        return runCatching {
            val iv = Base64.decode(stored.substringBefore(':'), Base64.NO_WRAP)
            val ct = Base64.decode(stored.substringAfter(':'), Base64.NO_WRAP)
            val c = Cipher.getInstance("AES/GCM/NoPadding")
            c.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv))
            String(c.doFinal(ct), Charsets.UTF_8)
        }.getOrDefault("")
    }
}

/** Hides passwords and tokens before a command line or log line is shown or saved. */
fun redact(s: String): String = s
    .replace(Regex("""(://[^/\s:@]+:)[^@\s/]+@"""), "$1***@")
    .replace(Regex("""(--http-passw(?:or)?d=)\S+"""), "$1***")
    .replace(Regex("""(--(?:all-)?proxy=\S*://[^/\s:@]*:)[^@\s]+@"""), "$1***@")
    .replace(Regex("""(Authorization:\s*\S+\s+)\S+""", RegexOption.IGNORE_CASE), "$1***")
    .replace(Regex("""(Cookie:\s*)[^"']+""", RegexOption.IGNORE_CASE), "$1***")
