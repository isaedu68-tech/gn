package com.example.jobmatch

/** Một tin tuyển dụng đã chuẩn hoá từ nhiều nguồn khác nhau. */
data class Job(
    val title: String,
    val company: String,
    val location: String,
    val description: String,   // đã bỏ thẻ HTML
    val tags: List<String>,
    val url: String,
    val source: String,
    val applyEmail: String?,
)

/** Kết quả khớp CV ↔ job. */
data class Match(
    val job: Job,
    val score: Int,                 // phần trăm 0..100
    val matchedSkills: List<String>,
)
