package com.ted.gitred.data

import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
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
        val builder = Request.Builder()
            .url(url)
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
