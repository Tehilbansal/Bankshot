package com.example.game.model

/**
 * Selectable difficulty presets that tune physics, aim assistance, target geometry,
 * shot allowance, and scoring multipliers.
 */
enum class Difficulty(
    val displayName: String,
    val subtitle: String,
    val launchSpeedScale: Float,
    val linearDampingPerSec: Float,
    val wallRestitution: Float,
    val bumperBoost: Float,
    val maxPreviewBounces: Int,
    val previewMaxLength: Float,
    val targetRadiusScale: Float,
    val exitPullRadius: Float,
    val extraShots: Int,
    val scoreMultiplier: Float,
    val seedSalt: Long
) {
    CHILL(
        displayName = "Chill",
        subtitle = "2-bank aim guide, generous targets, +2 shots",
        launchSpeedScale = 0.90f,
        linearDampingPerSec = 0.42f,
        wallRestitution = 0.93f,
        bumperBoost = 1.08f,
        maxPreviewBounces = 2,
        previewMaxLength = 980f,
        targetRadiusScale = 1.18f,
        exitPullRadius = 112f,
        extraShots = 2,
        scoreMultiplier = 0.85f,
        seedSalt = 0x101A_55E1L
    ),
    STANDARD(
        displayName = "Standard",
        subtitle = "Balanced arcade bounce, 1-bank guide",
        launchSpeedScale = 1.00f,
        linearDampingPerSec = 0.35f,
        wallRestitution = 0.95f,
        bumperBoost = 1.15f,
        maxPreviewBounces = 1,
        previewMaxLength = 690f,
        targetRadiusScale = 1.00f,
        exitPullRadius = 92f,
        extraShots = 0,
        scoreMultiplier = 1.00f,
        seedSalt = 0x202B_77C3L
    ),
    EXPERT(
        displayName = "Expert",
        subtitle = "High-velocity ricochets, short cue, 1.5x score",
        launchSpeedScale = 1.18f,
        linearDampingPerSec = 0.27f,
        wallRestitution = 0.98f,
        bumperBoost = 1.24f,
        maxPreviewBounces = 0,
        previewMaxLength = 320f,
        targetRadiusScale = 0.86f,
        exitPullRadius = 74f,
        extraShots = -1,
        scoreMultiplier = 1.50f,
        seedSalt = 0x303C_99F7L
    );

    companion object {
        fun fromNameSafe(name: String?): Difficulty =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: STANDARD
    }
}
