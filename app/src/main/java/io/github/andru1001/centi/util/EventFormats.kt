package io.github.andru1001.centi.util

import io.github.andru1001.centi.data.Event

/** "15 % · nota de EVC" o null. Separado de ValueFormats para que éste siga siendo puro. */
fun Event.valueLabel(): String? = ValueFormats.label(valueKind, value, valueOf)
