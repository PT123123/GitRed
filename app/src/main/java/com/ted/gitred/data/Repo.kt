package com.ted.gitred.data

import org.json.JSONArray
import org.json.JSONObject

/**
 * 一条「笔记」其实就是 GitHub 上的一个仓库。
 */
data class Repo(
    val id: Long,
    val fullName: String,
    val owner: String,
    val name: String,
    val description: String,
    val stars: Int,
    val forks: Int,
    val openIssues: Int,
    val language: String,
    val avatarUrl: String,
    val htmlUrl: String,
    val topics: List<String>,
    val updatedAt: String,
    val archived: Boolean,
    val sizeKb: Long,
    val license: String
) {
    /** GitHub 官方 OpenGraph 卡片，正好当「笔记封面」用。 */
    val coverUrl: String
        get() = "https://opengraph.githubassets.com/gitred-v1/$owner/$name"

    val seed: Int
        get() = (fullName.hashCode() and 0x7fffffff)

    /** 瀑布流里高低错落：封面高度 = 宽度 × ratio。 */
    val ratio: Float
        get() = 1.00f + (seed % 38) / 100f
}

fun repoFromJson(o: JSONObject): Repo {
    val ownerObj = o.optJSONObject("owner")
    val topicsArr: JSONArray? = o.optJSONArray("topics")
    val topics = ArrayList<String>()
    if (topicsArr != null) {
        for (i in 0 until topicsArr.length()) topics.add(topicsArr.optString(i))
    }
    val licenseObj = o.optJSONObject("license")
    return Repo(
        id = o.optLong("id"),
        fullName = o.optString("full_name"),
        owner = ownerObj?.optString("login").orEmpty(),
        name = o.optString("name"),
        description = if (o.isNull("description")) "" else o.optString("description"),
        stars = o.optInt("stargazers_count"),
        forks = o.optInt("forks_count"),
        openIssues = o.optInt("open_issues_count"),
        language = if (o.isNull("language")) "" else o.optString("language"),
        avatarUrl = ownerObj?.optString("avatar_url").orEmpty(),
        htmlUrl = o.optString("html_url"),
        topics = topics,
        updatedAt = o.optString("pushed_at").take(10),
        archived = o.optBoolean("archived"),
        sizeKb = o.optLong("size"),
        license = licenseObj?.optString("spdx_id").orEmpty().ifEmpty { "NOASSERTION" }
    )
}

/** 「源码与动态」里的一条更新：最近提交或 Release。 */
data class RepoUpdate(
    val kind: String,
    val title: String,
    val date: String,
    val url: String,
    val author: String
)

class ApiException(val code: Int, message: String) : Exception(message)
