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
    systemProperty("balance.asset", rootProject.file("app/src/main/assets/balance/balance_v1.json").absolutePath)
}

// Writes the default balance to the app's assets: ./gradlew :game:writeBalance
tasks.register<JavaExec>("writeBalance") {
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("com.zunogen.shapelegends.game.balance.WriteBalanceKt")
    args(rootProject.file("app/src/main/assets/balance/balance_v1.json").absolutePath)
}

// Economy simulator CLI: ./gradlew :game:economySim --args="2000 25"
tasks.register<JavaExec>("economySim") {
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("com.zunogen.shapelegends.game.balance.EconomySimKt")
}
