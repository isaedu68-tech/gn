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

    // ----- Bài tập TĨNH (isometric – giữ yên tư thế) -----

    private val SIDE_PLANK = Exercise("Plank nghiêng (giữ)", "sideplank", R.drawable.ic_ex_plank,
        listOf("Nằm nghiêng, chống một cẳng tay, khuỷu dưới vai.",
            "Nâng hông lên cho thân thẳng một đường.",
            "GIỮ YÊN. Hết nửa thời gian thì đổi bên."),
        "Siết hông sườn và bụng. Đây là bài rất tốt cho cơ bụng bên.")

    private val PLANK_HOLD = Exercise("Plank giữ", "plank", R.drawable.ic_ex_plank,
        listOf("Chống hai cẳng tay và mũi chân, thân thẳng.",
            "Siết chặt bụng và mông.",
            "GIỮ YÊN suốt thời gian, thở đều."),
        "Không võng lưng, không chổng mông. Nền tảng cho bụng phẳng.")

    private val BRIDGE_HOLD = Exercise("Cầu mông (giữ)", "bridge", R.drawable.ic_ex_core,
        listOf("Nằm ngửa, gập gối, chân đặt sàn.",
            "Siết mông đẩy hông lên cao đến khi thân thẳng.",
            "GIỮ YÊN ở đỉnh, siết chặt mông và bụng dưới."),
        "Dồn lực vào gót chân, giữ bụng siết để ổn định cột sống.")

    private val SUPERMAN = Exercise("Superman (giữ)", "superman", R.drawable.ic_ex_core,
        listOf("Nằm sấp, duỗi thẳng tay ra trước.",
            "Nâng đồng thời tay, ngực và chân khỏi sàn.",
            "GIỮ YÊN, siết cơ lưng và mông."),
        "Cân bằng cơ lưng với cơ bụng, giúp giữ dáng thẳng.")

    private val DEAD_BUG = Exercise("Dead Bug (giữ)", "deadbug", R.drawable.ic_ex_core,
        listOf("Nằm ngửa, tay vươn lên trần, gối gập 90°.",
            "Ép lưng dưới sát sàn, siết bụng.",
            "Duỗi chậm một tay + chân đối diện rồi giữ, đổi bên."),
        "Giữ lưng dưới luôn chạm sàn — đây là chìa khóa cho bụng dưới.")

    private val HIP_RAISE = Exercise("Nâng hông (giữ)", "hipraise", R.drawable.ic_ex_core,
        listOf("Nằm ngửa, tay xuôi, gập gối nhẹ.",
            "Dùng cơ bụng dưới cuộn hông nâng lên.",
            "GIỮ ở đỉnh rồi hạ chậm, không lấy đà."),
        "Tập trung vào vùng bụng dưới — nơi mỡ bụng hay đọng.")

    private val SQUAT_HOLD = Exercise("Squat tĩnh (giữ tư thế)", "squat", R.drawable.ic_ex_squat,
        listOf("Hạ xuống tư thế squat, đùi gần song song sàn.",
            "Lưng thẳng, trọng tâm ở gót.",
            "GIỮ YÊN tư thế suốt thời gian (giống wall sit)."),
        "Đốt năng lượng mạnh mà khớp gối ít chịu sốc.")

    val library = listOf(
        STAR, JUMP_SQUAT, SQUAT, LUNGE, REV_LUNGE, PUSHUP, PLANK, CLIMBER, CRUNCH, BRIDGE,
        PLANK_HOLD, SIDE_PLANK, BRIDGE_HOLD, SUPERMAN, DEAD_BUG, HIP_RAISE, SQUAT_HOLD
    )

    val levelNames = listOf("Người mới", "Trung bình", "Nâng cao · Tăng tốc")

    fun workoutFor(level: Int): Workout = when (level.coerceIn(0, 2)) {
        0 -> Workout(0, "Khởi động giảm mỡ", 2, 30, 20,
            listOf(STAR, SQUAT, REV_LUNGE, PUSHUP, BRIDGE, PLANK))
        1 -> Workout(1, "Đốt mỡ toàn thân", 3, 40, 15,
            listOf(STAR, SQUAT, LUNGE, PUSHUP, CLIMBER, CRUNCH, BRIDGE, PLANK))
        else -> Workout(2, "HIIT tăng tốc", 3, 45, 10,
            listOf(STAR, JUMP_SQUAT, SQUAT, LUNGE, REV_LUNGE, PUSHUP, CLIMBER, CRUNCH, BRIDGE, PLANK))
    }

    /** Bài TĨNH (isometric) – giữ tư thế lâu, ít nhảy, thiên về bụng/lõi. */
    fun isoWorkoutFor(level: Int): Workout = when (level.coerceIn(0, 2)) {
        0 -> Workout(0, "Lõi tĩnh – người mới", 2, 25, 20,
            listOf(PLANK_HOLD, BRIDGE_HOLD, DEAD_BUG, SQUAT_HOLD))
        1 -> Workout(1, "Lõi tĩnh – trung bình", 3, 35, 18,
            listOf(PLANK_HOLD, SIDE_PLANK, BRIDGE_HOLD, HIP_RAISE, SUPERMAN, SQUAT_HOLD))
        else -> Workout(2, "Lõi tĩnh – nâng cao", 3, 45, 15,
            listOf(PLANK_HOLD, SIDE_PLANK, BRIDGE_HOLD, DEAD_BUG, HIP_RAISE, SUPERMAN, SQUAT_HOLD))
    }
}
