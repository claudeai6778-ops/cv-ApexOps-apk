package com.example.game.model

data class Vec2(val x: Float, val y: Float)

data class ArenaMap(
    val id: MapId,
    val width: Int,
    val height: Int,
    val grid: IntArray, // 0 = floor, 1..5 = wall material types
    val alphaSpawns: List<Vec2>,
    val bravoSpawns: List<Vec2>,
    val waypoints: List<Vec2>,
    val skyTopColor: Int,
    val skyBottomColor: Int,
    val fogColor: Int,
    val fogDensity: Float,
    val ambientLight: Float,
    val isOutdoor: Boolean,
    val floorColorA: Int,
    val floorColorB: Int,
    val ceilingColor: Int,
    val accentGlowColor: Int
) {
    fun wallAt(gx: Int, gy: Int): Int {
        if (gx < 0 || gy < 0 || gx >= width || gy >= height) return 1
        return grid[gy * width + gx]
    }

    fun isSolid(gx: Int, gy: Int): Boolean = wallAt(gx, gy) > 0

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ArenaMap) return false
        return id == other.id
    }

    override fun hashCode(): Int = id.hashCode()
}

object MapDefinitions {
    // 1 = Primary Concrete/Brick, 2 = Hazard/Reinforced Accent, 3 = Steel Crate/Container, 4 = Tactical Pillar/Panel
    private val killhouseRows = arrayOf(
        "111111111111111111",
        "100000002000000001",
        "103300000000003301",
        "103000010010000301",
        "100000010010000001",
        "100022000000220001",
        "100000003300000001",
        "120100003300001021",
        "100100000000001001",
        "100100000000001001",
        "120100003300001021",
        "100000003300000001",
        "100022000000220001",
        "100000010010000001",
        "103000010010000301",
        "103300000000003301",
        "100000002000000001",
        "111111111111111111"
    )

    private val outpostRows = arrayOf(
        "111111111111111111",
        "100000000000000001",
        "102200100001002201",
        "102000100001000201",
        "100000003300000001",
        "100110000000011001",
        "100100004400001001",
        "100000300003000001",
        "100000302203000001",
        "100000002200000001",
        "100000300003000001",
        "100100004400001001",
        "100110000000011001",
        "100000003300000001",
        "102000100001000201",
        "102200100001002201",
        "100000000000000001",
        "111111111111111111"
    )

    private val nightDockRows = arrayOf(
        "111111111111111111",
        "100000000000000001",
        "103330004000333001",
        "100000000000000001",
        "100220030030022001",
        "100200030030002001",
        "100000000000000001",
        "103000440044000301",
        "103000000000000301",
        "103000000000000301",
        "103000440044000301",
        "100000000000000001",
        "100200030030002001",
        "100220030030022001",
        "100000000000000001",
        "103330004000333001",
        "100000000000000001",
        "111111111111111111"
    )

    private fun parseGrid(rows: Array<String>): IntArray {
        val h = rows.size
        val w = rows[0].length
        val arr = IntArray(w * h)
        for (y in 0 until h) {
            for (x in 0 until w) {
                arr[y * w + x] = rows[y][x] - '0'
            }
        }
        return arr
    }

    val killhouse = ArenaMap(
        id = MapId.KILLHOUSE,
        width = 18,
        height = 18,
        grid = parseGrid(killhouseRows),
        alphaSpawns = listOf(Vec2(1.8f, 1.8f), Vec2(4.5f, 1.8f), Vec2(1.8f, 4.5f), Vec2(13.5f, 1.8f)),
        bravoSpawns = listOf(Vec2(16.2f, 16.2f), Vec2(13.5f, 16.2f), Vec2(16.2f, 13.5f), Vec2(4.5f, 16.2f)),
        waypoints = listOf(
            Vec2(5.5f, 3.5f), Vec2(12.5f, 3.5f), Vec2(8.8f, 4.2f),
            Vec2(2.5f, 9.0f), Vec2(6.5f, 9.0f), Vec2(11.5f, 9.0f), Vec2(15.5f, 9.0f),
            Vec2(8.8f, 13.5f), Vec2(5.5f, 14.5f), Vec2(12.5f, 14.5f)
        ),
        skyTopColor = 0xFF1F2733.toInt(),
        skyBottomColor = 0xFF39424E.toInt(),
        fogColor = 0xFF1C2026.toInt(),
        fogDensity = 0.085f,
        ambientLight = 0.92f,
        isOutdoor = false,
        floorColorA = 0xFF3F454C.toInt(),
        floorColorB = 0xFF33393F.toInt(),
        ceilingColor = 0xFF232931.toInt(),
        accentGlowColor = 0xFFFFA726.toInt()
    )

    val outpost = ArenaMap(
        id = MapId.OUTPOST,
        width = 18,
        height = 18,
        grid = parseGrid(outpostRows),
        alphaSpawns = listOf(Vec2(1.8f, 1.8f), Vec2(8.5f, 1.8f), Vec2(16.2f, 1.8f), Vec2(1.8f, 8.5f)),
        bravoSpawns = listOf(Vec2(16.2f, 16.2f), Vec2(9.5f, 16.2f), Vec2(1.8f, 16.2f), Vec2(16.2f, 9.5f)),
        waypoints = listOf(
            Vec2(5.5f, 3.5f), Vec2(12.5f, 3.5f), Vec2(8.8f, 2.5f),
            Vec2(2.5f, 6.5f), Vec2(15.5f, 6.5f), Vec2(5.2f, 9.0f), Vec2(12.8f, 9.0f),
            Vec2(2.5f, 11.5f), Vec2(15.5f, 11.5f), Vec2(8.8f, 15.0f)
        ),
        skyTopColor = 0xFF2C6AA0.toInt(),
        skyBottomColor = 0xFFE8C89E.toInt(),
        fogColor = 0xFFCDB18B.toInt(),
        fogDensity = 0.055f,
        ambientLight = 1.05f,
        isOutdoor = true,
        floorColorA = 0xFFB89B72.toInt(),
        floorColorB = 0xFFA2855F.toInt(),
        ceilingColor = 0xFF8AA8C7.toInt(),
        accentGlowColor = 0xFFFFCC66.toInt()
    )

    val nightDock = ArenaMap(
        id = MapId.NIGHT_DOCK,
        width = 18,
        height = 18,
        grid = parseGrid(nightDockRows),
        alphaSpawns = listOf(Vec2(1.8f, 1.8f), Vec2(6.5f, 1.8f), Vec2(11.5f, 1.8f), Vec2(16.2f, 1.8f)),
        bravoSpawns = listOf(Vec2(16.2f, 16.2f), Vec2(11.5f, 16.2f), Vec2(6.5f, 16.2f), Vec2(1.8f, 16.2f)),
        waypoints = listOf(
            Vec2(6.5f, 3.5f), Vec2(11.5f, 3.5f), Vec2(2.5f, 7.0f), Vec2(15.5f, 7.0f),
            Vec2(5.5f, 9.0f), Vec2(9.0f, 9.0f), Vec2(12.5f, 9.0f),
            Vec2(2.5f, 11.5f), Vec2(15.5f, 11.5f), Vec2(9.0f, 14.5f)
        ),
        skyTopColor = 0xFF07101C.toInt(),
        skyBottomColor = 0xFF172D45.toInt(),
        fogColor = 0xFF0D1B2A.toInt(),
        fogDensity = 0.095f,
        ambientLight = 0.80f,
        isOutdoor = true,
        floorColorA = 0xFF1F2B38.toInt(),
        floorColorB = 0xFF19222E.toInt(),
        ceilingColor = 0xFF0C1826.toInt(),
        accentGlowColor = 0xFF29B6F6.toInt()
    )

    fun mapById(id: MapId): ArenaMap = when (id) {
        MapId.KILLHOUSE -> killhouse
        MapId.OUTPOST -> outpost
        MapId.NIGHT_DOCK -> nightDock
    }
}
