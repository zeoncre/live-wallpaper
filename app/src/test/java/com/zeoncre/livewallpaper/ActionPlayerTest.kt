package com.zeoncre.livewallpaper

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ActionPlayerTest {
    private val names = listOf("Idle", "Wave", "Sitting")
    private val durations = listOf(2f, 1f, 3f)

    @Test
    fun unknownAnimationsAreSkipped() {
        val r = ActionPlayer.resolve(
            listOf(ActionSpec("Idle", 5f, true), ActionSpec("ReadBook"), ActionSpec("wave")),
            names, durations,
        )
        assertEquals(listOf(0, 1), r.map { it.animationIndex })
        assertEquals(1f, r[1].seconds) // seconds 省略 → 1回分
    }

    @Test
    fun fallsBackToFirstAnimation() {
        val r = ActionPlayer.resolve(listOf(ActionSpec("Nothing")), names, durations)
        assertEquals(1, r.size)
        assertEquals(0, r[0].animationIndex)
        assertTrue(r[0].loop)
    }

    @Test
    fun playsInOrderWithCrossFade() {
        val r = ActionPlayer.resolve(
            listOf(ActionSpec("Idle", 3f, true), ActionSpec("Sitting", 5f, false)), names, durations,
        )
        val p = ActionPlayer(r, randomOrder = false, crossFadeSeconds = 0.5f)
        var pose = p.update(2.5f)!!
        assertEquals(0, pose.index)
        assertEquals(0.5f, pose.time, 1e-4f) // ループして 2.5 % 2
        pose = p.update(0.6f)!! // 3.1 秒 → 次の行動へ
        assertEquals(2, pose.index)
        assertEquals(0, pose.prevIndex)
        pose = p.update(0.6f)!!
        assertEquals(-1, pose.prevIndex) // つなぎ終わり
        pose = p.update(3.0f)!!
        assertEquals(3f, pose.time, 1e-4f) // 最後のポーズで止まる
    }
}
