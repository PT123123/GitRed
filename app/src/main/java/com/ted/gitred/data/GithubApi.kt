package com.ted.gitred.data

import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * 只用 GitHub 公开 REST 接口，没有账号也能跑（限流 60 次/小时）。
 * 在「我的」里填一个 Personal Access Token 后额度提升到 5000 次/小时，并能读到自己的资料。
 */
class GithubApi {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    @Volatile
    var token: String? = null

    private fun raw(url: String, accept: String): String {
        val candidates = Mirror.apiCandidates(url)
        var lastError: Throwable? = null
        for ((index, candidate) in candidates.withIndex()) {
            try {
                val builder = Request.Builder()
                    .url(candidate)
                    .header("Accept", accept)
                    .header("User-Agent", "GitRed-Android/1.0")
                    .header("X-GitHub-Api-Version", "2022-11-28")
                token?.takeIf { it.isNotBlank() }?.let { builder.header("Authorization", "Bearer $it") }
                client.newCall(builder.build()).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        val msg = try {
                            JSONObject(body).optString("message", "HTTP ${resp.code}")
                        } catch (e: Exception) {
                            "HTTP ${resp.code}"
                        }
                        throw ApiException(resp.code, msg)
                    }
                    return body
                }
            } catch (e: ApiException) {
                // 资源确实不存在（404）就不折腾了；限流/服务端错误才换线路
                if (e.code == 404 || index == candidates.lastIndex) throw e
                lastError = e
            } catch (e: IOException) {
                if (index == candidates.lastIndex) throw e
                lastError = e
            }
        }
        throw lastError ?: IOException("所有线路都不可用")
    }

    fun searchRepos(query: String, page: Int, perPage: Int = 20): List<Repo> {
        val q = URLEncoder.encode(query, "UTF-8")
        val url = "https://api.github.com/search/repositories?q=$q&sort=stars&order=desc&page=$page&per_page=$perPage"
        val arr = JSONObject(raw(url, "application/vnd.github+json")).optJSONArray("items") ?: JSONArray()
        val out = ArrayList<Repo>(arr.length())
        for (i in 0 until arr.length()) out.add(repoFromJson(arr.getJSONObject(i)))
        return out
    }

    fun getRepo(fullName: String): Repo =
        repoFromJson(JSONObject(raw("https://api.github.com/repos/$fullName", "application/vnd.github+json")))

    fun getReadme(fullName: String): String = try {
        raw("https://api.github.com/repos/$fullName/readme", "application/vnd.github.raw")
    } catch (e: ApiException) {
        if (e.code == 404) "" else throw e
    }

    /** 详情页「源码与动态」：最近 3 次提交 + 最近 1 个 Release，失败时静默降级。 */
    fun recentUpdates(fullName: String): List<RepoUpdate> {
        val out = ArrayList<RepoUpdate>()
        runCatching {
            val arr = JSONArray(raw("https://api.github.com/repos/$fullName/commits?per_page=3", "application/vnd.github+json"))
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val commit = item.optJSONObject("commit") ?: continue
                val title = commit.optString("message").lineSequence().firstOrNull().orEmpty().ifBlank { "一次提交" }
                out.add(
                    RepoUpdate(
                        kind = "提交",
                        title = title,
                        date = commit.optJSONObject("author")?.optString("date").orEmpty().take(10),
                        url = item.optString("html_url"),
                        author = item.optJSONObject("author")?.optString("login").orEmpty()
                    )
                )
            }
        }
        runCatching {
            val arr = JSONArray(raw("https://api.github.com/repos/$fullName/releases?per_page=1", "application/vnd.github+json"))
            if (arr.length() > 0) {
                val item = arr.optJSONObject(0)!!
                out.add(
                    RepoUpdate(
                        kind = "Release",
                        title = item.optString("name").ifBlank { item.optString("tag_name") },
                        date = item.optString("published_at").take(10),
                        url = item.optString("html_url"),
                        author = item.optJSONObject("author")?.optString("login").orEmpty()
                    )
                )
            }
        }
        return out.sortedByDescending { it.date }.take(4)
    }

    fun getMe(): JSONObject = JSONObject(raw("https://api.github.com/user", "application/vnd.github+json"))

    /** 某个作者最近 push 的仓库，用于「关注」频道和详情页的「TA 的其他项目」。 */
    fun userRepos(login: String, perPage: Int = 6): List<Repo> {
        val url = "https://api.github.com/users/$login/repos?sort=pushed&direction=desc&per_page=$perPage"
        val arr = JSONArray(raw(url, "application/vnd.github+json"))
        val out = ArrayList<Repo>(arr.length())
        for (i in 0 until arr.length()) out.add(repoFromJson(arr.getJSONObject(i)))
        return out
    }


    fun rateLimit(): Int = try {
        val body = raw("https://api.github.com/rate_limit", "application/vnd.github+json")
        JSONObject(body).optJSONObject("rate")?.optInt("remaining") ?: -1
    } catch (e: Exception) {
        -1
    }
}
