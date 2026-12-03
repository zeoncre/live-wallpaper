package com.zeoncre.livewallpaper

import kotlin.random.Random

/** モデルのアニメーション番号に変換済みの行動。 */
data class ResolvedAction(
    val animationIndex: Int,
    val duration: Float,
    val seconds: Float,
    val loop: Boolean,
)

/** 今のフレームで再生するポーズ。prevIndex >= 0 なら前の動きから滑らかにつなぐ。 */
data class Pose(
    val index: Int,
    val time: Float,
    val prevIndex: Int,
    val prevTime: Float,
    val fadeAlpha: Float,
)

/**
 * 行動リストを順番（またはランダム）に再生していく係。
 * 描画とは切り離してあるので、行動の種類を増やすときはここと config.json を触ればよい。
 */
class ActionPlayer(
    private val actions: List<ResolvedAction>,
    private val randomOrder: Boolean,
    private val crossFadeSeconds: Float,
    private val random: Random = Random.Default,
) {
    private var current = 0
    private var elapsed = 0f
    private var prevIndex = -1
    private var prevTime = 0f
    private var sinceSwitch = Float.MAX_VALUE

    val isEmpty get() = actions.isEmpty()

    fun update(dt: Float): Pose? {
        if (actions.isEmpty()) return null
        elapsed += dt
        sinceSwitch += dt
        var a = actions[current]
        if (elapsed >= a.seconds) {
            prevIndex = a.animationIndex
            prevTime = timeIn(a, a.seconds)
            current = nextIndex()
            elapsed = 0f
            sinceSwitch = 0f
            a = actions[current]
        }
        val alpha = if (crossFadeSeconds > 0f) sinceSwitch / crossFadeSeconds else 1f
        return Pose(
            index = a.animationIndex,
            time = timeIn(a, elapsed),
            prevIndex = if (alpha < 1f) prevIndex else -1,
            prevTime = prevTime,
            fadeAlpha = alpha.coerceIn(0f, 1f),
        )
    }

    private fun timeIn(a: ResolvedAction, t: Float): Float =
        if (a.duration <= 0f) 0f
        else if (a.loop) t % a.duration
        else t.coerceAtMost(a.duration)

    private fun nextIndex(): Int {
        if (actions.size == 1) return 0
        if (!randomOrder) return (current + 1) % actions.size
        var n: Int
        do { n = random.nextInt(actions.size) } while (n == current)
        return n
    }

    companion object {
        /**
         * config の行動リストを、モデルに入っているアニメーションと照らし合わせる。
         * 名前が見つからない行動は飛ばす。1つも残らなければ最初のアニメーションをくり返す。
         */
        fun resolve(specs: List<ActionSpec>, names: List<String>, durations: List<Float>): List<ResolvedAction> {
            if (names.isEmpty()) return emptyList()
            val resolved = specs.mapNotNull { s ->
                val i = names.indexOfFirst { it.equals(s.animation, ignoreCase = true) }
                if (i < 0) return@mapNotNull null
                val d = durations[i]
                ResolvedAction(i, d, s.seconds ?: d.coerceAtLeast(0.1f), s.loop)
            }
            return resolved.ifEmpty {
                listOf(ResolvedAction(0, durations[0], durations[0].coerceAtLeast(0.1f) * 1000f, true))
            }
        }
    }
}
