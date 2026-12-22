package com.example.game.engine

import com.example.game.model.MapId
import kotlin.math.abs

/**
 * Generates crisp procedural 64x64 ARGB wall & floor textures per map theme
 * so the 3D raycaster renders rich tactical environments with zero bundled bloat.
 */
class TextureAtlas(val mapId: MapId) {
    val size = 64
    // Wall types 1..4 indexed at 0..3
    val walls = Array(4) { IntArray(size * size) }
    val floor = IntArray(size * size)

    init {
        when (mapId) {
            MapId.KILLHOUSE -> buildKillhouseTextures()
            MapId.OUTPOST -> buildOutpostTextures()
            MapId.NIGHT_DOCK -> buildNightDockTextures()
        }
    }

    private fun hash(x: Int, y: Int, seed: Int): Int {
        var h = x * 374761393 + y * 668265263 + seed * 1442695041
        h = (h xor (h ushr 13)) * 1274126177
        return (h xor (h ushr 16)) and 0xFF
    }

    private fun rgb(r: Int, g: Int, b: Int): Int =
        (0xFF shl 24) or (r.coerceIn(0, 255) shl 16) or (g.coerceIn(0, 255) shl 8) or b.coerceIn(0, 255)

    private fun buildKillhouseTextures() {
        for (y in 0 until size) {
            for (x in 0 until size) {
                val n = (hash(x, y, 11) - 128) / 14
                val idx = y * size + x

                // Wall 1: Reinforced Cinderblock Concrete + top/bottom trim
                val mortar = (y % 16 == 0) || ((x + (y / 16) * 16) % 32 == 0)
                val baseC = when {
                    y < 4 || y > 59 -> 54
                    mortar -> 62
                    else -> 112 + n
                }
                walls[0][idx] = rgb(baseC, baseC + 2, baseC + 6)

                // Wall 2: Industrial Hazard Stripe Band
                val band = y in 44..54
                val stripe = ((x + y) / 6) % 2 == 0
                walls[1][idx] = if (band) {
                    if (stripe) rgb(225 + n / 2, 160 + n / 2, 30) else rgb(36 + n / 2, 38 + n / 2, 42)
                } else {
                    val v = if (y % 32 == 0 || x % 32 == 0) 48 else 88 + n
                    rgb(v + 4, v + 4, v + 10)
                }

                // Wall 3: Steel Tactical Shipping Crate (olive-slate corrugated)
                val rib = ((x % 8) < 2)
                val frame = x < 4 || x > 59 || y < 4 || y > 59
                val rivet = frame && (x % 12 == 2 || y % 12 == 2)
                val rBase = when {
                    rivet -> 140
                    frame -> 48
                    rib -> 66 + n / 2
                    else -> 88 + n / 2
                }
                walls[2][idx] = rgb(rBase - 4, rBase + 6, rBase + 4)

                // Wall 4: Concrete + Lit Warehouse Slit Window
                val inWindow = y in 18..28 && x in 10..53
                walls[3][idx] = if (inWindow) {
                    val pane = (x % 11 == 0)
                    if (pane) rgb(38, 42, 46) else rgb(230, 210, 165)
                } else {
                    val v = 96 + n
                    rgb(v, v + 2, v + 6)
                }

                // Floor: Warehouse poured concrete with grid expansion joints
                val joint = (x % 32 == 0) || (y % 32 == 0)
                val fc = if (joint) 46 else 68 + n / 2
                val yellowLine = (y in 2..3) && (x % 16 < 10)
                floor[idx] = if (yellowLine) rgb(175, 132, 44) else rgb(fc, fc + 2, fc + 5)
            }
        }
    }

    private fun buildOutpostTextures() {
        for (y in 0 until size) {
            for (x in 0 until size) {
                val n = (hash(x, y, 29) - 128) / 12
                val idx = y * size + x

                // Wall 1: Sun-baked Desert Sandstone Masonry
                val seam = (y % 12 == 0) || ((x + (y / 12) * 14) % 28 == 0)
                val r1 = if (seam) 128 else 194 + n
                val g1 = if (seam) 104 else 160 + n
                val b1 = if (seam) 76 else 118 + n
                walls[0][idx] = rgb(r1, g1, b1)

                // Wall 2: Fortified Tan Bastion + Dark Steel Band
                val band = y in 26..34
                walls[1][idx] = if (band) {
                    rgb(72 + n / 2, 68 + n / 2, 62 + n / 2)
                } else {
                    val weathered = if (y > 52) -22 else 0
                    rgb(176 + n + weathered, 146 + n + weathered, 108 + n + weathered)
                }

                // Wall 3: Desert Camo Supply Container
                val rib = (x % 6) < 2
                val frame = x < 4 || x > 59 || y < 4 || y > 59
                val mod = when {
                    frame -> -35
                    rib -> -14
                    else -> 8
                }
                walls[2][idx] = rgb(146 + mod + n / 2, 124 + mod + n / 2, 88 + mod + n / 2)

                // Wall 4: Concrete Arch + Dark Interior Slit
                val slit = x in 18..45 && y in 16..34
                walls[3][idx] = if (slit) {
                    rgb(28, 26, 24)
                } else {
                    rgb(168 + n, 140 + n, 104 + n)
                }

                // Floor: Sun-dusted sand ripples + stone paving
                val ripple = (abs(((x + y / 2) % 16) - 8) < 2)
                val fr = if (ripple) 172 + n / 2 else 184 + n / 2
                val fg = if (ripple) 144 + n / 2 else 154 + n / 2
                val fb = if (ripple) 104 + n / 2 else 112 + n / 2
                floor[idx] = rgb(fr, fg, fb)
            }
        }
    }

    private fun buildNightDockTextures() {
        for (y in 0 until size) {
            for (x in 0 until size) {
                val n = (hash(x, y, 53) - 128) / 14
                val idx = y * size + x

                // Wall 1: Dark Wet Concrete Sea Wall
                val seam = y % 16 == 0 || x % 32 == 0
                val v = if (seam) 26 else 48 + n
                walls[0][idx] = rgb(v, v + 8, v + 18)

                // Wall 2: Cyan Neon Beacon Harbor Panel
                val beacon = y in 12..18 && x in 8..55
                val trim = y in 46..50
                walls[1][idx] = when {
                    beacon -> rgb(62, 210, 255)
                    trim -> rgb(235, 148, 42)
                    else -> rgb(36 + n / 2, 46 + n / 2, 60 + n / 2)
                }

                // Wall 3: Deep Crimson/Blue Steel Shipping Container
                val rib = (x % 6) < 2
                val frame = x < 3 || x > 60 || y < 3 || y > 60
                walls[2][idx] = when {
                    frame -> rgb(22, 32, 46)
                    rib -> rgb(38 + n / 2, 62 + n / 2, 92 + n / 2)
                    else -> rgb(48 + n / 2, 78 + n / 2, 114 + n / 2)
                }

                // Wall 4: Amber Dock Floodlight Tower Wall
                val light = y in 8..16 && x in 20..43
                walls[3][idx] = if (light) {
                    rgb(255, 200, 108)
                } else {
                    val c = if (y % 20 == 0) 24 else 44 + n
                    rgb(c, c + 6, c + 14)
                }

                // Floor: Rain-slicked asphalt with faint wet specular highlights
                val joint = x % 32 == 0 || y % 32 == 0
                val sheen = (hash(x / 2, y / 2, 71) > 228)
                floor[idx] = when {
                    joint -> rgb(16, 22, 30)
                    sheen -> rgb(48, 66, 86)
                    else -> rgb(28 + n / 2, 38 + n / 2, 50 + n / 2)
                }
            }
        }
    }
}
