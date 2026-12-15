package io.github.andru1001.centi.centi

enum class TapReaction { NONE, TICKLE, ANGRY }

data class TapResult(val reaction: TapReaction, val count: Int)

/** Cuenta toques sobre Centi: >= 4 en la ventana cosquillas, 10 lo enojan (con enfriamiento). */
class TapCounter(
    val windowMs: Long = 5_000,
    val angryAt: Int = 10,
    val tickleFrom: Int = 4,
    val cooldownMs: Long = 3_000,
) {
    private val taps = ArrayList<Long>()
    private var cooldownUntil = Long.MIN_VALUE

    fun register(nowMs: Long): TapResult {
        if (nowMs < cooldownUntil) return TapResult(TapReaction.NONE, 0)
        taps.removeAll { nowMs - it > windowMs }
        taps.add(nowMs)
        val count = taps.size
        return when {
            count >= angryAt -> {
                taps.clear()
                cooldownUntil = nowMs + cooldownMs
                TapResult(TapReaction.ANGRY, count)
            }
            count >= tickleFrom -> TapResult(TapReaction.TICKLE, count)
            else -> TapResult(TapReaction.NONE, count)
        }
    }
}

object CentiTapPhrases {
    val ANGRY = listOf("¡Cha, qué pasa, chochera!", "¡Oe, oe, chochera, ya pe!", "¡Habla, causa! Ya me mareaste.")
    val TICKLE = listOf("Jaja, cosquillas", "Oe…", "Jaja, ya, ya", "Oe, tranqui", "¡Jaja, para!", "Oe, oe…")
    fun angry(seq: Int): String = ANGRY[Math.floorMod(seq, ANGRY.size)]
    fun tickle(count: Int): String = TICKLE[Math.floorMod(count - 4, TICKLE.size)]
}
