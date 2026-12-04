package com.example.jobmatch

/** Soạn sẵn email/đơn ứng tuyển để người dùng xem lại rồi mới bấm gửi. */
object CoverLetter {

    fun subject(job: Job): String =
        "Ứng tuyển vị trí ${job.title}" + if (job.company.isNotBlank()) " — ${job.company}" else ""

    fun body(name: String, job: Job, matchedSkills: List<String>): String {
        val me = name.ifBlank { "[Tên của bạn]" }
        val company = job.company.ifBlank { "Quý công ty" }
        val skills = matchedSkills.take(6).joinToString(", ").ifBlank { "các kỹ năng phù hợp với mô tả công việc" }
        return """
Kính gửi bộ phận tuyển dụng $company,

Tôi là $me, viết thư này để ứng tuyển vị trí ${job.title} mà tôi thấy phù hợp với kinh nghiệm của mình.

Qua mô tả công việc, tôi nhận thấy mình đáp ứng tốt ở: $skills. Tôi mong muốn được đóng góp cho đội ngũ và sẵn sàng trao đổi thêm vào thời gian thuận tiện cho quý công ty.

CV chi tiết của tôi được đính kèm. Cảm ơn quý công ty đã dành thời gian xem xét.

Trân trọng,
$me
        """.trimIndent()
    }
}
