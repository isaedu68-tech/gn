package com.example.fitcoach

data class Exercise(
    val name: String,
    val asset: String,   // thư mục ảnh thật trong assets/ex/<asset>/0.jpg,1.jpg
    val icon: Int,       // ảnh vector dự phòng
    val steps: List<String>,
    val tip: String,
)

data class Workout(
    val level: Int,
    val title: String,
    val rounds: Int,
    val workSec: Int,
    val restSec: Int,
    val items: List<Exercise>,
) {
    fun minutes(): Int {
        val perRound = items.size * (workSec + restSec)
        return (perRound * rounds / 60).coerceAtLeast(1)
    }
}

object ExerciseData {

    private val STAR = Exercise("Jumping Jack", "starjump", R.drawable.ic_ex_jump,
        listOf("Đứng thẳng, hai chân chụm, tay xuôi.",
            "Bật nhảy dang rộng chân, đồng thời đưa hai tay lên cao.",
            "Bật về tư thế ban đầu, lặp lại nhịp nhàng."),
        "Tiếp đất bằng nửa bàn chân trước cho nhẹ gối, thở đều.")

    private val JUMP_SQUAT = Exercise("Squat bật nhảy", "jumpsquat", R.drawable.ic_ex_squat,
        listOf("Hạ người xuống tư thế squat.",
            "Dùng lực chân bật nhảy lên mạnh, tay vung hỗ trợ.",
            "Tiếp đất nhẹ, gập gối hạ ngay vào squat tiếp."),
        "Động tác cường độ cao — tiếp đất mềm, giữ lưng thẳng.")

    private val SQUAT = Exercise("Squat (ngồi xổm)", "squat", R.drawable.ic_ex_squat,
        listOf("Đứng hai chân rộng bằng vai, mũi chân hơi hướng ra.",
            "Đẩy hông ra sau, hạ xuống như ngồi ghế.",
            "Xuống đến khi đùi gần song song sàn rồi đạp gót đứng lên."),
        "Giữ lưng thẳng, trọng tâm dồn vào gót chân.")

    private val LUNGE = Exercise("Lunge (chùng chân)", "lunge", R.drawable.ic_ex_lunge,
        listOf("Bước một chân ra trước một bước dài.",
            "Hạ thấp đến khi hai gối gập ~90°.",
            "Đạp chân trước đứng lên, đổi bên."),
        "Thân trên thẳng, gối trước thẳng hàng mũi chân.")

    private val REV_LUNGE = Exercise("Lunge lùi sau", "revlunge", R.drawable.ic_ex_lunge,
        listOf("Bước một chân ra sau một bước dài.",
            "Hạ gối sau gần chạm sàn, gối trước gập ~90°.",
            "Đạp về tư thế đứng, đổi bên."),
        "Nhẹ gối hơn lunge tiến, hợp cho người mới.")

    private val PUSHUP = Exercise("Chống đẩy", "pushup", R.drawable.ic_ex_pushup,
        listOf("Chống tay rộng hơn vai, thân thẳng từ đầu đến gót.",
            "Hạ người đến khi ngực gần chạm sàn.",
            "Đẩy lên về tư thế ban đầu."),
        "Nếu khó, chống gối xuống sàn vẫn rất hiệu quả.")

    private val PLANK = Exercise("Plank", "plank", R.drawable.ic_ex_plank,
        listOf("Chống hai cẳng tay và mũi chân, khuỷu dưới vai.",
            "Giữ thân thẳng một đường từ đầu đến gót.",
            "Siết bụng và mông, giữ yên."),
        "Không võng lưng hay chổng mông. Thở đều.")

    private val CLIMBER = Exercise("Leo núi (Mountain Climbers)", "climber", R.drawable.ic_ex_plank,
        listOf("Vào tư thế chống đẩy tay thẳng.",
            "Kéo luân phiên từng gối về phía ngực nhanh.",
            "Giữ hông thấp, không nhổm lên."),
        "Càng nhanh càng đốt năng lượng, nhưng giữ đúng form.")

    private val CRUNCH = Exercise("Gập bụng (Crunch)", "crunch", R.drawable.ic_ex_core,
        listOf("Nằm ngửa, gập gối, bàn chân đặt sàn.",
            "Siết bụng nâng vai và lưng trên khỏi sàn.",
            "Hạ xuống chậm, không giật cổ."),
        "Tay đỡ nhẹ sau đầu chứ không kéo cổ.")

    private val BRIDGE = Exercise("Cầu mông (Glute Bridge)", "bridge", R.drawable.ic_ex_core,
        listOf("Nằm ngửa, gập gối, chân đặt sàn rộng bằng hông.",
            "Siết mông đẩy hông lên đến khi thân thẳng.",
            "Giữ 1 giây rồi hạ xuống chậm."),
        "Dồn lực vào gót chân và cơ mông, không ưỡn lưng.")

    val library = listOf(STAR, JUMP_SQUAT, SQUAT, LUNGE, REV_LUNGE, PUSHUP, PLANK, CLIMBER, CRUNCH, BRIDGE)

    val levelNames = listOf("Người mới", "Trung bình", "Nâng cao · Tăng tốc")

    fun workoutFor(level: Int): Workout = when (level.coerceIn(0, 2)) {
        0 -> Workout(0, "Khởi động giảm mỡ", 2, 30, 20,
            listOf(STAR, SQUAT, REV_LUNGE, PUSHUP, BRIDGE, PLANK))
        1 -> Workout(1, "Đốt mỡ toàn thân", 3, 40, 15,
            listOf(STAR, SQUAT, LUNGE, PUSHUP, CLIMBER, CRUNCH, BRIDGE, PLANK))
        else -> Workout(2, "HIIT tăng tốc", 3, 45, 10,
            listOf(STAR, JUMP_SQUAT, SQUAT, LUNGE, REV_LUNGE, PUSHUP, CLIMBER, CRUNCH, BRIDGE, PLANK))
    }
}
