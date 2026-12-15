package io.github.andru1001.centi.centi

enum class Hat { NONE, CAP, HARD_HAT, MORTARBOARD }

data class Accessories(val hat: Hat, val glasses: Boolean)

/** Accesorios por hitos: 25 gorra, 50 casco, 75 lentes, 100 birrete. */
fun accessoriesFor(legs: Int): Accessories = Accessories(
    hat = when {
        legs >= 100 -> Hat.MORTARBOARD
        legs >= 50 -> Hat.HARD_HAT
        legs >= 25 -> Hat.CAP
        else -> Hat.NONE
    },
    glasses = legs >= 75,
)
