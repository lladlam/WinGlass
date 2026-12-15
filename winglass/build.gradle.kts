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
    implementation("io.github.kyant0:shapes-desktop:1.2.1")
    implementation("org.jetbrains.compose.material:material-icons-extended-desktop:1.7.3")
    implementation("sh.calvin.reorderable:reorderable:3.1.0")
    api("androidx.navigation3:navigation3-runtime-desktop:1.2.0")
    api("androidx.navigationevent:navigationevent-compose-desktop:1.1.2")
    api("top.yukonga.miuix.kmp:miuix-navigation3-ui-desktop:0.9.3")
    testImplementation(kotlin("test-junit"))
    testRuntimeOnly(compose.desktop.currentOs)
}

tasks.jar {
    from(rootProject.files("LICENSE", "NOTICE")) {
        into("META-INF")
    }
}
