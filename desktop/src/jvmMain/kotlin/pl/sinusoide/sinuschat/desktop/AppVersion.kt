package pl.sinusoide.sinuschat.desktop

import java.util.Properties

object AppVersion {
    private val props: Properties by lazy {
        runCatching {
            AppVersion::class.java.getResourceAsStream("/sinuschat-version.properties")?.use { input -> Properties().apply { load(input) } }
        }.getOrNull() ?: Properties()
    }
    val name: String by lazy { props.getProperty("version")?.trim()?.ifEmpty { null } ?: "0" }
    val build: Int by lazy { props.getProperty("build")?.trim()?.toIntOrNull() ?: 0 }
}
