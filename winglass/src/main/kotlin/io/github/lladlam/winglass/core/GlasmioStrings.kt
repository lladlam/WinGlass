package io.github.lladlam.winglass.core

import java.util.ResourceBundle

internal fun glasmioString(name: String): String =
    ResourceBundle.getBundle("winglass.strings").getString(name)
