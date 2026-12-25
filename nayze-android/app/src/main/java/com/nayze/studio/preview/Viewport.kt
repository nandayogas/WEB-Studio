package com.nayze.studio.preview

/** Preset ukuran layar untuk device frame. Ukuran dalam dp (CSS pixel). */
data class Viewport(val name: String, val widthDp: Int, val heightDp: Int) {
    companion object {
        val PRESETS: List<Viewport> = listOf(
            Viewport("iPhone SE", 375, 667),
            Viewport("iPhone 15", 393, 852),
            Viewport("Pixel 8", 412, 915),
            Viewport("Galaxy S24", 360, 780),
            Viewport("iPad", 820, 1180),
            Viewport("Tablet", 768, 1024),
        )
    }
}

/** Batas dan langkah zoom untuk preview. */
object ZoomRange {
    const val MIN = 0.5f
    const val MAX = 2f
    const val STEP = 0.25f

    fun clamp(value: Float): Float = value.coerceIn(MIN, MAX)
}
