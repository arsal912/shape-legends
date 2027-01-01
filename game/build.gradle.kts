plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation(libs.kotlinx.serialization.json)
    testImplementation(libs.junit)
}

tasks.test {
    // Golden files produced by tools/procgen_golden.mjs from the design's JS reference.
    systemProperty("golden.dir", rootProject.file("game/src/test/resources/golden").absolutePath)
}
