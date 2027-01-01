package com.zunogen.shapelegends.game.balance

import com.zunogen.shapelegends.game.balance.Balance.Companion.toJson
import java.io.File

/** Entry point for `./gradlew :game:writeBalance`. */
fun main(args: Array<String>) {
    val out = File(args.firstOrNull() ?: "balance_v1.json")
    out.parentFile?.mkdirs()
    out.writeText(Balance().toJson() + "\n")
    println("wrote ${out.absolutePath}")
}
