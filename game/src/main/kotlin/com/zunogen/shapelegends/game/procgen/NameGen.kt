package com.zunogen.shapelegends.game.procgen

/** Generated player names for rivals and arena opponents. Filtered by the design's blocklist. */
object NameGen {
    private val A = listOf("Kai", "Zen", "Nova", "Rex", "Lumi", "Taro", "Mika", "Juno", "Orin", "Pixa", "Sable", "Vale", "Rook", "Aria", "Dax", "Ivy", "Jax", "Kit", "Lyra", "Moss", "Nyx", "Oz", "Quin", "Rue", "Sol", "Tess", "Uma", "Vex", "Wren", "Yara")
    private val B = listOf("", "", "", "bolt", "fox", "star", "byte", "wing", "storm", "blade", "spark", "shade", "flare", "frost", "rush")
    private val C = listOf("", "", "", "", "7", "9", "42", "88", "99", "X", "Z", "Prime", "Jr")

    fun player(r: SplitMix64): String {
        repeat(6) {
            val b = B[r.nextInt(B.size)]
            val name = A[r.nextInt(A.size)] + (if (b.isEmpty()) "" else b.replaceFirstChar { it.uppercase() }) + C[r.nextInt(C.size)]
            val low = name.lowercase()
            if (ShapeData.BANNED.none { low.contains(it) }) return name
        }
        return "Player"
    }
}
