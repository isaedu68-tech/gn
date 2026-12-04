package com.example.jobmatch

/** Khớp CV với job hoàn toàn trên máy, không cần mạng cho bước này. */
object Matcher {

    // Từ điển kỹ năng/từ khoá phổ biến (có cả cụm nhiều chữ). Thêm bớt tuỳ ý.
    private val SKILLS = listOf(
        "java", "kotlin", "swift", "python", "javascript", "typescript", "php", "c++", "c#", "go", "rust", "ruby",
        "android", "ios", "flutter", "react native", "react", "vue", "angular", "node", "node.js", "spring", "spring boot",
        ".net", "laravel", "django", "flask", "express", "sql", "mysql", "postgresql", "mongodb", "redis", "firebase",
        "aws", "azure", "gcp", "docker", "kubernetes", "linux", "git", "ci/cd", "rest", "graphql", "microservices",
        "machine learning", "deep learning", "data science", "data analysis", "nlp", "computer vision", "tensorflow", "pytorch",
        "excel", "power bi", "tableau", "figma", "photoshop", "illustrator", "ui", "ux", "ui/ux",
        "marketing", "seo", "content", "copywriting", "sales", "business development", "accounting", "finance",
        "project management", "scrum", "agile", "product management", "qa", "testing", "automation testing",
        "customer service", "human resources", "recruitment", "logistics", "supply chain",
        "english", "tiếng anh", "communication", "teamwork", "leadership", "problem solving"
    )

    private val STOPWORDS = setOf(
        "the", "and", "for", "with", "you", "your", "our", "are", "will", "have", "has", "that", "this", "from",
        "các", "và", "của", "cho", "với", "được", "một", "những", "trong", "theo", "khi", "là", "có", "không",
        "work", "working", "team", "company", "job", "role", "experience", "year", "years", "skills", "skill"
    )

    /** Rút kỹ năng + từ khoá đáng chú ý từ CV. */
    fun extractKeywords(cv: String): List<String> {
        val lower = cv.lowercase()
        val found = linkedSetOf<String>()

        // 1) Kỹ năng trong từ điển (ưu tiên, giữ cụm nhiều chữ)
        for (s in SKILLS) if (lower.contains(s)) found.add(s)

        // 2) Từ đơn nổi bật xuất hiện nhiều lần
        val freq = HashMap<String, Int>()
        for (tok in lower.split(Regex("[^\\p{L}\\p{N}+#.]+"))) {
            val t = tok.trim('.', '+', '#')
            if (t.length < 3 || t.length > 20) continue
            if (t.all { it.isDigit() }) continue
            if (t in STOPWORDS) continue
            freq[t] = (freq[t] ?: 0) + 1
        }
        freq.entries.filter { it.value >= 2 }
            .sortedByDescending { it.value }
            .take(25)
            .forEach { found.add(it.key) }

        return found.toList()
    }

    /** Xếp hạng job theo mức khớp với bộ từ khoá của CV. */
    fun rank(cvKeywords: List<String>, jobs: List<Job>): List<Match> {
        if (cvKeywords.isEmpty()) return emptyList()
        val matches = jobs.map { job ->
            val hay = buildString {
                append(job.title.lowercase()).append(' ')
                append(job.tags.joinToString(" ").lowercase()).append(' ')
                append(job.description.lowercase())
            }
            val titleTags = (job.title + " " + job.tags.joinToString(" ")).lowercase()

            var raw = 0.0
            val hit = linkedSetOf<String>()
            for (kw in cvKeywords) {
                if (hay.contains(kw)) {
                    hit.add(kw)
                    raw += if (titleTags.contains(kw)) 2.0 else 1.0
                }
            }
            // Chuẩn hoá: so với số kỹ năng CV có (giới hạn để % không quá loãng)
            val denom = minOf(cvKeywords.size, 12).coerceAtLeast(1) * 2.0
            val pct = (raw / denom * 100).toInt().coerceIn(0, 100)
            Match(job, pct, hit.toList())
        }
        return matches.filter { it.score > 0 }.sortedByDescending { it.score }
    }
}
