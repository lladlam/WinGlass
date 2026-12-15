plugins {
    kotlin("jvm")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.compose")
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    implementation(project(":winglass"))
    implementation(compose.desktop.currentOs)
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.10.2")
    testImplementation(kotlin("test-junit"))
    testRuntimeOnly(compose.desktop.currentOs)
}

compose.desktop {
    application {
        mainClass = "io.github.lladlam.winglass.sample.MainKt"
    }
}
