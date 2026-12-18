package com.ted.gitred.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.graphics.Color
import com.ted.gitred.data.Repo
import java.util.Locale

fun formatCount(n: Int): String = when {
    n >= 100_000_000 -> String.format(Locale.CHINA, "%.1f亿", n / 100_000_000.0)
    n >= 10_000 -> String.format(Locale.CHINA, "%.1fw", n / 10_000.0)
    n >= 1_000 -> String.format(Locale.CHINA, "%.1fk", n / 1_000.0)
    else -> n.toString()
}

fun languageColor(lang: String): Color = when (lang.lowercase(Locale.ROOT)) {
    "kotlin" -> Color(0xFFA97BFF)
    "java" -> Color(0xFFB07219)
    "python" -> Color(0xFF3572A5)
    "javascript" -> Color(0xFFF1E05A)
    "typescript" -> Color(0xFF3178C6)
    "go" -> Color(0xFF00ADD8)
    "rust" -> Color(0xFFDEA584)
    "c" -> Color(0xFF555555)
    "c++" -> Color(0xFFF34B7D)
    "c#" -> Color(0xFF178600)
    "swift" -> Color(0xFFF05138)
    "ruby" -> Color(0xFF701516)
    "php" -> Color(0xFF4F5D95)
    "dart" -> Color(0xFF00B4AB)
    "shell" -> Color(0xFF89E051)
    "html" -> Color(0xFFE34C26)
    "css" -> Color(0xFF563D7C)
    "vue" -> Color(0xFF41B883)
    "zig" -> Color(0xFFEC915C)
    else -> Color(0xFF8A8A94)
}

fun openUrl(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Exception) {
    }
}

/**
 * README 是 Markdown，这里做一层极简清洗，让它在信息流里读起来像正文而不是源码。
 */
fun cleanMarkdown(md: String): String {
    if (md.isBlank()) return ""
    var s = md
    s = s.replace(Regex("<!--[\\s\\S]*?-->"), "")
    s = s.replace(Regex("<(img|br|p|div)[^>]*>", RegexOption.IGNORE_CASE), "\n")
    s = s.replace(Regex("<[^>]+>"), "")
    s = s.replace(Regex("!\\[[^\\]]*\\]\\([^)]*\\)"), "")
    s = s.replace(Regex("\\[([^\\]]*)\\]\\([^)]*\\)"), "$1")
    s = s.replace(Regex("(?m)^\\s*```.*$"), "")
    s = s.replace(Regex("(?m)^\\s*#{1,6}\\s*"), "")
    s = s.replace(Regex("(?m)^\\s*[-*+]\\s+"), "· ")
    s = s.replace(Regex("(?m)^\\s*>\\s?"), "")
    s = s.replace(Regex("[*_~]{1,3}"), "")
    s = s.replace(Regex("`"), "")
    s = s.replace(Regex("\\n{3,}"), "\n\n")
    s = s.replace(Regex("[ \\t]{2,}"), " ")
    return s.trim()
}

fun initialOf(text: String): String {
    val c = text.trim().firstOrNull() ?: '?'
    return c.uppercaseChar().toString()
}

/**
 * README 摘要：跳过徽章、图片、标题和陈词滥调，取开头几段真正介绍项目的文字。
 * 放在详情页正文里，避免用户往下翻一大截才看到「这玩意干嘛的」。
 */
fun readmeSummary(raw: String, repo: Repo): String {
    if (raw.isBlank()) return repo.description
    val skipWords = listOf("installation", "usage", "license", "contributing", "table of contents", "quick start")
    val lines = raw.lines()
        .map { it.trim() }
        .filter { line ->
            line.length > 3 &&
                !line.startsWith("#") && !line.startsWith("![") && !line.startsWith("[![") &&
                !line.startsWith("<img") && !line.startsWith("<a") && !line.startsWith("|") &&
                !line.startsWith("```") && !line.startsWith("---") && !line.startsWith("===") &&
                !line.startsWith("http") && !line.contains("shields.io") &&
                !line.contains("badge") && !line.startsWith("> [!") &&
                skipWords.none { line.lowercase(Locale.ROOT).startsWith(it) }
        }
    val joined = lines.joinToString("\n").trim()
    if (joined.isBlank()) return repo.description
    return if (joined.length > 420) joined.take(420).trimEnd() + "…" else joined
}

/** 从 README 里挑出可以直接显示的图片，给详情页做图集。 */
fun markdownImages(markdown: String, max: Int = 6): List<String> {
    if (markdown.isBlank()) return emptyList()
    val out = LinkedHashSet<String>()
    Regex("!\\[[^\\]]*\\]\\(([^)\\s]+)").findAll(markdown).forEach { m ->
        val url = m.groupValues[1].trim()
        if (url.startsWith("http://") || url.startsWith("https://")) out.add(url)
    }
    Regex("<img[^>]+src=[\"']([^\"']+)[\"']").findAll(markdown).forEach { m ->
        val url = m.groupValues[1].trim()
        if (url.startsWith("http://") || url.startsWith("https://")) out.add(url)
    }
    return out.take(max)
}

/** 系统分享，而不是只在 App 里复制。 */
fun shareText(context: Context, text: String, subject: String = "GitRed") {
    try {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
            putExtra(Intent.EXTRA_SUBJECT, subject)
        }
        context.startActivity(
            Intent.createChooser(send, "分享").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    } catch (_: Exception) {
    }
}
