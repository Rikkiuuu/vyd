package com.rikkiuuu.vyd.engine

private val urlRegex = Regex("""https?://[^\s<>"']+""", RegexOption.IGNORE_CASE)

/**
 * Finds the first web address in some text, such as a share message or what was pasted.
 * A bare "site.com/video" with no spaces also counts.
 */
fun extractUrl(text: String): String? {
    val trimmed = text.trim()
    urlRegex.find(trimmed)?.let { return it.value.trimEnd('.', ',', ')', ']', '!', '?') }
    val looksBare = trimmed.isNotEmpty() && ' ' !in trimmed && '\n' !in trimmed &&
        '.' in trimmed && !trimmed.startsWith(".") && !trimmed.endsWith(".")
    return if (looksBare) "https://$trimmed" else null
}

fun hostOf(url: String): String =
    url.substringAfter("://").substringBefore('/').substringBefore('?').removePrefix("www.").ifBlank { url }

/**
 * Cleans up links that downloaders handle badly. A YouTube Music link such as
 * music.youtube.com/watch?v=ID&list=...&si=... becomes plain youtube.com/watch?v=ID.
 */
fun normalizeUrl(url: String): String {
    val host = hostOf(url).lowercase()
    if (host == "music.youtube.com" || host == "m.youtube.com") {
        val query = url.substringAfter('?', "")
        val id = query.split('&').firstOrNull { it.startsWith("v=") }?.removePrefix("v=")
        if (!id.isNullOrBlank()) return "https://www.youtube.com/watch?v=$id"
    }
    return url
}
