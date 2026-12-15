plugins {
    `java-library`
    kotlin("jvm")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.compose")
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    api(compose.runtime)
    api(compose.foundation)
    api(compose.material3)
    api(compose.ui)
    testImplementation(kotlin("test-junit"))
    testRuntimeOnly(compose.desktop.currentOs)
}

tasks.jar {
    from(rootProject.files("LICENSE", "NOTICE")) {
        into("META-INF")
    }
}
