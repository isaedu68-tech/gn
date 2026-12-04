package com.example.jobmatch

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Lấy việc làm từ NHIỀU nguồn công khai (mỗi nguồn là một API/feed JSON mở, hợp lệ).
 * Mỗi nguồn bọc try/catch riêng để một nguồn lỗi không làm hỏng cả danh sách.
 */
object JobRepository {

    data class Source(val name: String, val fetch: () -> List<Job>)

    private val remoteSources = listOf(
        Source("RemoteOK") { remoteOk() },
        Source("Remotive") { remotive() },
        Source("Arbeitnow") { arbeitnow() },
        Source("Jobicy") { jobicy() },
    )

    /**
     * Gộp các nguồn. Nếu có [careerjetAffid] thì thêm nguồn Việt Nam (Careerjet),
     * dùng [cvKeywords] làm từ khoá tìm để ra tin VN sát hơn.
     */
    fun fetchAll(
        cvKeywords: List<String> = emptyList(),
        careerjetAffid: String = "",
        onProgress: (String) -> Unit = {},
    ): List<Job> {
        val all = ArrayList<Job>()

        if (careerjetAffid.isNotBlank()) {
            try {
                onProgress("Đang lấy việc Việt Nam (Careerjet)…")
                all.addAll(careerjet(careerjetAffid, cvKeywords))
            } catch (_: Exception) { /* bỏ qua nếu lỗi */ }
        }

        for (s in remoteSources) {
            try {
                onProgress("Đang lấy từ ${s.name}…")
                all.addAll(s.fetch())
            } catch (_: Exception) { /* bỏ qua nguồn lỗi */ }
        }
        val seen = HashSet<String>()
        return all.filter { seen.add((it.title + "|" + it.company).lowercase()) }
    }

    private fun publicIp(): String = try {
        JSONObject(get("https://api.ipify.org?format=json")).optString("ip").ifBlank { "203.0.113.1" }
    } catch (_: Exception) { "203.0.113.1" }

    /** Nguồn việc Việt Nam qua Careerjet (locale vi_VN). Cần affiliate ID miễn phí của người dùng. */
    private fun careerjet(affid: String, cvKeywords: List<String>): List<Job> {
        val kw = cvKeywords.take(3).joinToString(" ")
        val enc = { s: String -> URLEncoder.encode(s, "UTF-8") }
        val url = "https://search.api.careerjet.net/v4/query?" +
            "locale_code=vi_VN&location=${enc("Việt Nam")}&keywords=${enc(kw)}" +
            "&affid=${enc(affid)}&user_ip=${enc(publicIp())}&user_agent=${enc("JobFit-Android/1.0")}" +
            "&pagesize=50&page=1&contenttype=application/json"
        val root = JSONObject(get(url))
        val jobs = root.optJSONArray("jobs") ?: return emptyList()
        val out = ArrayList<Job>()
        for (i in 0 until jobs.length()) {
            val o = jobs.optJSONObject(i) ?: continue
            out.add(Job(
                title = o.optString("title"),
                company = o.optString("company"),
                location = o.optString("locations").ifBlank { "Việt Nam" },
                description = stripHtml(o.optString("description")),
                tags = emptyList(),
                url = o.optString("url"),
                source = "Careerjet VN",
                applyEmail = null,
            ))
        }
        return out
    }

    // ---------- HTTP ----------

    private fun get(urlStr: String): String {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15000
            readTimeout = 20000
            // Một số API (RemoteOK) chặn nếu thiếu User-Agent
            setRequestProperty("User-Agent", "JobFit-Android/1.0")
            setRequestProperty("Accept", "application/json")
        }
        conn.inputStream.use { return it.readBytes().toString(Charsets.UTF_8) }
    }

    private fun stripHtml(s: String): String =
        s.replace(Regex("(?s)<[^>]*>"), " ")
            .replace("&nbsp;", " ").replace("&amp;", "&").replace("&lt;", "<")
            .replace("&gt;", ">").replace("&quot;", "\"").replace("&#39;", "'")
            .replace(Regex("\\s+"), " ").trim()

    private fun tagsOf(obj: JSONObject, key: String): List<String> {
        val arr = obj.optJSONArray(key) ?: return emptyList()
        val out = ArrayList<String>()
        for (i in 0 until arr.length()) arr.optString(i)?.takeIf { it.isNotBlank() }?.let { out.add(it) }
        return out
    }

    // ---------- Các nguồn ----------

    private fun remoteOk(): List<Job> {
        val arr = JSONArray(get("https://remoteok.com/api"))
        val out = ArrayList<Job>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val title = o.optString("position").ifBlank { o.optString("title") }
            if (title.isBlank()) continue   // phần tử đầu là ghi chú pháp lý
            out.add(Job(
                title = title,
                company = o.optString("company"),
                location = o.optString("location").ifBlank { "Remote" },
                description = stripHtml(o.optString("description")),
                tags = tagsOf(o, "tags"),
                url = o.optString("url"),
                source = "RemoteOK",
                applyEmail = null,
            ))
        }
        return out
    }

    private fun remotive(): List<Job> {
        val jobs = JSONObject(get("https://remotive.com/api/remote-jobs?limit=50")).optJSONArray("jobs") ?: return emptyList()
        val out = ArrayList<Job>()
        for (i in 0 until jobs.length()) {
            val o = jobs.optJSONObject(i) ?: continue
            out.add(Job(
                title = o.optString("title"),
                company = o.optString("company_name"),
                location = o.optString("candidate_required_location").ifBlank { "Remote" },
                description = stripHtml(o.optString("description")),
                tags = tagsOf(o, "tags"),
                url = o.optString("url"),
                source = "Remotive",
                applyEmail = null,
            ))
        }
        return out
    }

    private fun arbeitnow(): List<Job> {
        val data = JSONObject(get("https://www.arbeitnow.com/api/job-board-api")).optJSONArray("data") ?: return emptyList()
        val out = ArrayList<Job>()
        for (i in 0 until data.length()) {
            val o = data.optJSONObject(i) ?: continue
            out.add(Job(
                title = o.optString("title"),
                company = o.optString("company_name"),
                location = o.optString("location").ifBlank { "Remote" },
                description = stripHtml(o.optString("description")),
                tags = tagsOf(o, "tags"),
                url = o.optString("url"),
                source = "Arbeitnow",
                applyEmail = null,
            ))
        }
        return out
    }

    private fun jobicy(): List<Job> {
        val jobs = JSONObject(get("https://jobicy.com/api/v2/remote-jobs?count=50")).optJSONArray("jobs") ?: return emptyList()
        val out = ArrayList<Job>()
        for (i in 0 until jobs.length()) {
            val o = jobs.optJSONObject(i) ?: continue
            out.add(Job(
                title = o.optString("jobTitle"),
                company = o.optString("companyName"),
                location = o.optString("jobGeo").ifBlank { "Remote" },
                description = stripHtml(o.optString("jobDescription")),
                tags = tagsOf(o, "jobIndustry"),
                url = o.optString("url"),
                source = "Jobicy",
                applyEmail = null,
            ))
        }
        return out
    }
}
