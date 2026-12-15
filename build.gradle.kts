plugins {
    kotlin("jvm") version "2.4.21" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.21" apply false
    id("org.jetbrains.compose") version "1.13.0" apply false
}

allprojects {
    group = "io.github.lladlam.winglass"
    version = "0.1.0-SNAPSHOT"
}
