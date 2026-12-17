package io.github.lladlam.winglass.sample

import java.io.InputStream
import java.util.Properties

internal const val GlasmioReferenceVersion = "0.1.6"
internal const val GlasmioReferenceRevision = "c0c1950"

internal object CatalogBuildInfo {
    val version: String? by lazy {
        runCatching { readCatalogBuildVersion(javaClass.getResourceAsStream("/winglass-build.properties")) }.getOrNull()
    }
}

internal fun readCatalogBuildVersion(stream: InputStream?): String? = stream?.use {
    Properties().apply { load(it) }.getProperty("version")?.trim()
        ?.takeIf { candidate -> candidate.isNotEmpty() && !candidate.contains('$') }
}
