package io.github.andru1001.centi.util

import io.github.andru1001.centi.data.Event

fun Event.valueLabel(): String? = ValueFormats.label(valueKind, value, valueOf)
