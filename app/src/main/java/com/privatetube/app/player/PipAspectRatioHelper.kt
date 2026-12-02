package com.privatetube.app.player

import android.util.Rational

object PipAspectRatioHelper {
    private const val MIN_NUMERATOR = 100
    private const val MAX_NUMERATOR = 239
    private const val MIN_RATIO = 100f / 239f // ~0.4184 (1 : 2.39)
    private const val MAX_RATIO = 239f / 100f // 2.39 (2.39 : 1)

    fun computeSafeRatioPair(width: Int, height: Int): Pair<Int, Int> {
        if (width <= 0 || height <= 0) return 16 to 9
        val ratio = width.toFloat() / height.toFloat()
        return when {
            ratio > MAX_RATIO -> MAX_NUMERATOR to MIN_NUMERATOR
            ratio < MIN_RATIO -> MIN_NUMERATOR to MAX_NUMERATOR
            else -> width to height
        }
    }

    fun toSafeRational(width: Int, height: Int): Rational {
        val (safeW, safeH) = computeSafeRatioPair(width, height)
        return Rational(safeW, safeH)
    }
}
