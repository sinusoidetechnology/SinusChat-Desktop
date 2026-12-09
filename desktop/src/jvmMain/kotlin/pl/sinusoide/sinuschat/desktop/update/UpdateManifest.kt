package pl.sinusoide.sinuschat.desktop.update

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.security.KeyFactory
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.util.Base64

@Serializable
data class UpdatePackage(
    val url: String,
    val sha256: String,
    val size: Long,
    val name: String = ""
)

@Serializable
data class UpdateManifest(
    val app: String,
    val version: String,
    val published: Long = 0L,
    val changelog: String? = null,
    val packages: Map<String, UpdatePackage> = emptyMap()
)

object UpdateManifests {

    const val APP = "SinusChat-Desktop"
    const val PUBLIC_KEY = "MCowBQYDK2VwAyEAPiRafwKKWSIc/2FVznp0GgoKmS+lPZAzcanPRVPdIrI="
    const val PQ_PUBLIC_KEY = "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"
    const val MAX_PACKAGE_BYTES = 800L * 1024 * 1024

    private val json = Json { ignoreUnknownKeys = true }
    private val SHA = Regex("^[0-9a-f]{64}$")

    private val bc by lazy { org.bouncycastle.jce.provider.BouncyCastleProvider() }

    fun verifyPq(data: ByteArray, signature: String, publicKey: String = PQ_PUBLIC_KEY): Boolean = runCatching {
        val key = KeyFactory.getInstance("ML-DSA", bc).generatePublic(X509EncodedKeySpec(Base64.getDecoder().decode(publicKey)))
        val sig = Signature.getInstance("ML-DSA", bc)
        sig.initVerify(key)
        sig.update(data)
        sig.verify(Base64.getDecoder().decode(signature.trim()))
    }.getOrDefault(false)

    fun verify(data: ByteArray, signature: String, publicKey: String = PUBLIC_KEY): Boolean = runCatching {
        val key = KeyFactory.getInstance("Ed25519").generatePublic(X509EncodedKeySpec(Base64.getDecoder().decode(publicKey)))
        val sig = Signature.getInstance("Ed25519")
        sig.initVerify(key)
        sig.update(data)
        sig.verify(Base64.getDecoder().decode(signature.trim()))
    }.getOrDefault(false)

    fun parse(
        data: ByteArray,
        signature: String,
        pqSignature: String,
        publicKey: String = PUBLIC_KEY,
        pqPublicKey: String = PQ_PUBLIC_KEY
    ): UpdateManifest? {
        if (!verify(data, signature, publicKey) || !verifyPq(data, pqSignature, pqPublicKey)) return null
        val manifest = runCatching { json.decodeFromString(UpdateManifest.serializer(), String(data, Charsets.UTF_8)) }.getOrNull() ?: return null
        if (manifest.app != APP || parts(manifest.version) == null) return null
        val packages = manifest.packages.filterValues { p ->
            p.url.startsWith("https://") && SHA.matches(p.sha256.lowercase()) && p.size in 1..MAX_PACKAGE_BYTES
        }
        return manifest.copy(packages = packages)
    }

    private fun parts(v: String): List<Int>? {
        val raw = v.trim().split('.')
        if (raw.isEmpty() || raw.size > 4) return null
        return raw.map { it.toIntOrNull()?.takeIf { n -> n >= 0 } ?: return null }
    }

    fun compare(a: String, b: String): Int {
        val pa = parts(a) ?: return 0
        val pb = parts(b) ?: return 0
        for (i in 0 until maxOf(pa.size, pb.size)) {
            val c = pa.getOrElse(i) { 0 }.compareTo(pb.getOrElse(i) { 0 })
            if (c != 0) return c
        }
        return 0
    }

    fun isNewer(remote: String, local: String): Boolean = parts(remote) != null && compare(remote, local) > 0

    fun platformKeys(
        os: String = System.getProperty("os.name", ""),
        arch: String = System.getProperty("os.arch", ""),
        hasDpkg: Boolean = File("/usr/bin/dpkg").exists(),
        hasRpm: Boolean = File("/usr/bin/rpm").exists(),
        setupInstalled: Boolean = installedBySetup()
    ): List<String> {
        val o = os.lowercase()
        val arm = arch.lowercase().let { it == "aarch64" || it == "arm64" }
        return when {
            o.startsWith("windows") -> if (setupInstalled) listOf("windows-x64-setup") else listOf("windows-x64")
            o.startsWith("mac") || o.contains("darwin") -> if (arm) listOf("mac-arm64", "mac-x64") else listOf("mac-x64")
            o.contains("linux") -> {
                val cpu = if (arm) "arm64" else "x64"
                val order = when {
                    hasDpkg -> listOf("deb", "rpm")
                    hasRpm -> listOf("rpm", "deb")
                    else -> listOf("deb", "rpm")
                }
                order.map { "linux-$cpu-$it" }
            }
            else -> emptyList()
        }
    }

    fun installedBySetup(): Boolean = runCatching {
        val dir = System.getProperty("jpackage.app-path")?.let { File(it).absoluteFile.parentFile } ?: return false
        pl.sinusoide.sinuschat.desktop.installer.InstallerCore.isInstalledBySetup(dir)
    }.getOrDefault(false)

    fun packageFor(manifest: UpdateManifest, keys: List<String> = platformKeys()): UpdatePackage? =
        keys.firstNotNullOfOrNull { manifest.packages[it] }
}
