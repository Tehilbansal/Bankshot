package com.example.game.input

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import com.example.game.model.ArenaBounds
import com.example.game.model.Vec2
import kotlin.math.min

/**
 * Maps normalized 1000x1600 arena coordinates to the available Compose Canvas size
 * while preserving exact 5:8 aspect ratio on phones, foldables, and tablets.
 */
data class ArenaViewport(
    val scale: Float,
    val offsetX: Float,
    val offsetY: Float,
    val boardWidthPx: Float,
    val boardHeightPx: Float
) {
    fun worldToScreen(world: Vec2): Offset =
        Offset(offsetX + world.x * scale, offsetY + world.y * scale)

    fun screenToWorld(screen: Offset): Vec2 =
        Vec2((screen.x - offsetX) / scale, (screen.y - offsetY) / scale)

    fun worldLengthToPx(worldLen: Float): Float = worldLen * scale

    fun screenDeltaToWorld(delta: Offset): Vec2 =
        Vec2(delta.x / scale, delta.y / scale)

    companion object {
        fun compute(canvasSize: Size, horizontalPaddingPx: Float = 16f, verticalPaddingPx: Float = 12f): ArenaViewport {
            val availW = (canvasSize.width - horizontalPaddingPx * 2f).coerceAtLeast(1f)
            val availH = (canvasSize.height - verticalPaddingPx * 2f).coerceAtLeast(1f)
            val scale = min(availW / ArenaBounds.WORLD_WIDTH, availH / ArenaBounds.WORLD_HEIGHT)
            val boardW = ArenaBounds.WORLD_WIDTH * scale
            val boardH = ArenaBounds.WORLD_HEIGHT * scale
            val ox = (canvasSize.width - boardW) * 0.5f
            val oy = (canvasSize.height - boardH) * 0.5f
            return ArenaViewport(
                scale = scale,
                offsetX = ox,
                offsetY = oy,
                boardWidthPx = boardW,
                boardHeightPx = boardH
            )
        }
    }
}

/**
 * Tracks a single slingshot drag gesture in world coordinates.
 * Allows pulling from the launcher or comfortably from anywhere on the playfield so
 * the player's thumb never blocks the aim line.
 */
class SlingshotGestureTracker {
    private var dragOriginWorld: Vec2? = null
    private var currentPullWorld: Vec2 = Vec2.ZERO

    fun onDragStart(startScreen: Offset, viewport: ArenaViewport): Vec2 {
        dragOriginWorld = viewport.screenToWorld(startScreen)
        currentPullWorld = Vec2.ZERO
        return currentPullWorld
    }

    fun onDragMove(currentScreen: Offset, viewport: ArenaViewport): Vec2 {
        val origin = dragOriginWorld ?: return Vec2.ZERO
        val current = viewport.screenToWorld(currentScreen)
        currentPullWorld = current - origin
        return currentPullWorld
    }

    fun onDragEnd(): Vec2 {
        val pull = currentPullWorld
        dragOriginWorld = null
        currentPullWorld = Vec2.ZERO
        return pull
    }

    fun onDragCancel() {
        dragOriginWorld = null
        currentPullWorld = Vec2.ZERO
    }
}
