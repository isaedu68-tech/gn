package com.example.fitcoach

data class Exercise(
    val name: String,
    val icon: Int,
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
    /** Tổng thời gian ước tính (phút). */
    fun minutes(): Int {
        val perRound = items.size * (workSec + restSec)
        return (perRound * rounds / 60).coerceAtLeast(1)
    }
}

object ExerciseData {

    private val JUMPING_JACKS = Exercise("Jumping Jacks", R.drawable.ic_ex_jump,
        listOf("Đứng thẳng, hai chân chụm, tay thả xuôi.",
            "Bật nhảy: dang chân rộng bằng vai, đồng thời đưa hai tay lên cao chạm nhau.",
            "Bật về tư thế ban đầu. Lặp lại nhịp nhàng."),
        "Giữ nhịp thở đều, tiếp đất bằng nửa bàn chân trước cho nhẹ gối.")

    private val HIGH_KNEES = Exercise("Chạy nâng cao gối", R.drawable.ic_ex_jump,
        listOf("Đứng thẳng, mắt nhìn trước.",
            "Chạy tại chỗ, nâng đầu gối lên ngang hông luân phiên.",
            "Tay vung tự nhiên theo nhịp chân."),
        "Siết nhẹ bụng, không ngả người ra sau.")

    private val SQUAT = Exercise("Squat (ngồi xổm)", R.drawable.ic_ex_squat,
        listOf("Đứng hai chân rộng bằng vai, mũi chân hơi hướng ra.",
            "Đẩy hông ra sau và hạ xuống như ngồi ghế, gối không vượt quá mũi chân.",
            "Xuống đến khi đùi gần song song sàn, rồi đạp gót đứng lên."),
        "Giữ lưng thẳng, trọng tâm dồn vào gót chân.")

    private val LUNGE = Exercise("Lunge (chùng chân)", R.drawable.ic_ex_lunge,
        listOf("Đứng thẳng, bước một chân ra trước một bước dài.",
            "Hạ thấp người đến khi cả hai gối gập ~90°.",
            "Đạp chân trước đứng lên, đổi bên."),
        "Thân trên giữ thẳng, gối trước thẳng hàng với mũi chân.")

    private val REVERSE_LUNGE = Exercise("Lunge lùi sau", R.drawable.ic_ex_lunge,
        listOf("Đứng thẳng, bước một chân ra sau một bước dài.",
            "Hạ gối sau gần chạm sàn, gối trước gập ~90°.",
            "Đạp về tư thế đứng, đổi bên."),
        "Nhẹ gối hơn lunge tiến, hợp với người mới.")

    private val PUSHUP = Exercise("Chống đẩy", R.drawable.ic_ex_pushup,
        listOf("Chống hai tay rộng hơn vai, thân thẳng từ đầu đến gót.",
            "Hạ người đến khi ngực gần chạm sàn, khuỷu tay hướng chéo sau.",
            "Đẩy người lên về tư thế ban đầu."),
        "Nếu khó, chống gối xuống sàn (knee push-up) vẫn rất hiệu quả.")

    private val PLANK = Exercise("Plank", R.drawable.ic_ex_plank,
        listOf("Chống hai cẳng tay và mũi chân, khuỷu dưới vai.",
            "Giữ thân thẳng một đường từ đầu đến gót.",
            "Siết bụng và mông, giữ yên suốt thời gian."),
        "Không võng lưng hay chổng mông. Thở đều, đừng nín thở.")

    private val MOUNTAIN_CLIMBER = Exercise("Leo núi (Mountain Climbers)", R.drawable.ic_ex_plank,
        listOf("Vào tư thế chống đẩy tay thẳng, thân thẳng.",
            "Kéo luân phiên từng gối về phía ngực nhanh.",
            "Giữ hông thấp, không nhổm lên."),
        "Càng nhanh càng đốt nhiều năng lượng, nhưng giữ đúng form.")

    private val CRUNCH = Exercise("Gập bụng (Crunch)", R.drawable.ic_ex_core,
        listOf("Nằm ngửa, gập gối, bàn chân đặt sàn.",
            "Siết bụng nâng vai và lưng trên khỏi sàn.",
            "Hạ xuống chậm, không giật cổ."),
        "Mắt nhìn lên trần, tay đỡ nhẹ sau đầu chứ không kéo cổ.")

    private val GLUTE_BRIDGE = Exercise("Cầu mông (Glute Bridge)", R.drawable.ic_ex_core,
        listOf("Nằm ngửa, gập gối, chân đặt sàn rộng bằng hông.",
            "Siết mông đẩy hông lên đến khi thân thẳng từ gối đến vai.",
            "Giữ 1 giây rồi hạ xuống chậm."),
        "Dồn lực vào gót chân và cơ mông, không ưỡn lưng.")

    val library = listOf(
        JUMPING_JACKS, HIGH_KNEES, SQUAT, LUNGE, REVERSE_LUNGE,
        PUSHUP, PLANK, MOUNTAIN_CLIMBER, CRUNCH, GLUTE_BRIDGE
    )

    val levelNames = listOf("Người mới", "Trung bình", "Nâng cao · Tăng tốc")

    fun workoutFor(level: Int): Workout = when (level.coerceIn(0, 2)) {
        0 -> Workout(0, "Khởi động giảm mỡ", rounds = 2, workSec = 30, restSec = 20,
            items = listOf(JUMPING_JACKS, SQUAT, REVERSE_LUNGE, PUSHUP, GLUTE_BRIDGE, PLANK))
        1 -> Workout(1, "Đốt mỡ toàn thân", rounds = 3, workSec = 40, restSec = 15,
            items = listOf(JUMPING_JACKS, SQUAT, LUNGE, PUSHUP, MOUNTAIN_CLIMBER, CRUNCH, GLUTE_BRIDGE, PLANK))
        else -> Workout(2, "HIIT tăng tốc", rounds = 3, workSec = 45, restSec = 10,
            items = listOf(HIGH_KNEES, JUMPING_JACKS, SQUAT, LUNGE, REVERSE_LUNGE,
                PUSHUP, MOUNTAIN_CLIMBER, CRUNCH, GLUTE_BRIDGE, PLANK))
    }
}
