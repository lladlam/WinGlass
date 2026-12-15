package io.github.lladlam.winglass.icons

/** Names and code points for a host-provided symbol font. The resource contains no outline data. */
object SfSymbolCatalog {
    private val codePoints: Map<String, Int> by lazy {
        requireNotNull(javaClass.getResourceAsStream("/winglass/sf-symbols.tsv")).bufferedReader().useLines { lines ->
            buildMap {
                for (line in lines) {
                    if (line.isEmpty() || line.startsWith('#')) continue
                    val separator = line.indexOf('\t')
                    put(line.substring(0, separator), line.substring(separator + 1).toInt(16))
                }
            }
        }
    }

    val systemNames: Set<String> get() = codePoints.keys
    fun codePointOrNull(systemName: String): Int? = codePoints[systemName]
    fun codePoint(systemName: String): Int = requireNotNull(codePointOrNull(systemName)) {
        "Unresolved SF Symbol: $systemName"
    }
}
