package com.ted.gitred.data

/**
 * GitHub 访问加速：所有 GitHub 域名资源都套同一个前缀。
 * 镜像失败会自动回退直连，所以前缀坏了也不会让 App 变成白屏。
 */
object Mirror {

    val presets: List<Pair<String, String>> = listOf(
        "直连" to "",
        "gh-proxy.com" to "https://gh-proxy.com/",
        "gh-proxy.org" to "https://gh-proxy.org/",
        "v6 节点" to "https://v6.gh-proxy.org/"
    )

    @Volatile
    var prefix: String = ""

    fun install(prefs: Prefs) {
        prefix = normalize(prefs.mirrorPrefix)
    }

    fun normalize(raw: String): String {
        val v = raw.trim()
        if (v.isEmpty()) return ""
        if (!v.startsWith("http://") && !v.startsWith("https://")) return ""
        return v.trimEnd('/') + "/"
    }

    /** API 请求候选：先镜像后直连。 */
    fun apiCandidates(url: String): List<String> {
        if (prefix.isEmpty() || !url.startsWith("https://api.github.com/")) return listOf(url)
        return listOf(prefix + url.removePrefix("https://"), url)
    }

    /** 图片候选：只代理 GitHub 系域名，第三方图不动。 */
    fun imageCandidates(url: String): List<String> {
        if (prefix.isEmpty() || !isGithubAsset(url)) return listOf(url)
        return listOf(prefix + url.removePrefix("https://"), url)
    }

    fun imageUrl(url: String): String = imageCandidates(url).first()

    private fun isGithubAsset(url: String): Boolean {
        val host = runCatching { java.net.URI(url).host }.getOrDefault("").lowercase()
        return host == "api.github.com" || host == "github.com" ||
            host.endsWith(".githubusercontent.com") || host == "githubassets.com" ||
            host.endsWith(".githubassets.com")
    }
}
