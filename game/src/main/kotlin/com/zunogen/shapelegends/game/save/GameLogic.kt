package com.zunogen.shapelegends.game.save

import com.zunogen.shapelegends.game.balance.Balance
import com.zunogen.shapelegends.game.balance.RewardSpec
import com.zunogen.shapelegends.game.model.Element
import com.zunogen.shapelegends.game.model.Formulas
import com.zunogen.shapelegends.game.model.Rarity
import com.zunogen.shapelegends.game.model.ShapeClass
import com.zunogen.shapelegends.game.procgen.Genome
import com.zunogen.shapelegends.game.procgen.GenomeGenerator
import com.zunogen.shapelegends.game.procgen.ShapeData

/** Starter Shapes, exactly as the design's S04 offers them. */
data class Starter(val seed: Long, val element: Element, val shapeClass: ShapeClass, val style: String, val hp: Int, val atk: Int, val spd: Int) {
    val genome: Genome get() = GenomeGenerator.generate(seed, element, shapeClass, Rarity.Epic)
}

object Starters {
    val ALL = listOf(
        Starter(2012, Element.Fire, ShapeClass.Blitz, "fast combos", 55, 85, 90),
        Starter(2401, Element.Water, ShapeClass.Guardian, "tough", 95, 55, 40),
        Starter(2402, Element.Air, ShapeClass.Mystic, "ranged", 60, 75, 70),
    )
}

/** Exactly-once bookkeeping for the claim ledger. */
object Claims {
    /** The ledger keeps the most recent ids; older ids belong to days, battles or seasons that can no longer be claimed. */
    const val MAX = 4000

    fun has(s: SaveState, id: String): Boolean = id in s.claims

    fun record(s: SaveState, id: String): SaveState =
        s.copy(claims = if (s.claims.size >= MAX) (s.claims.drop(s.claims.size - MAX + 1) + id) else s.claims + id)
}

object GameLogic {
    val NAME_IDEAS = listOf("Kairo", "Lumen", "Pixa", "Sable", "Orin", "Juno", "Tarek", "Mira", "Zed", "Rook", "Ember", "Vale")

    fun newGame(salt: Long, now: Long, b: Balance): SaveState = SaveState(
        installSalt = salt,
        createdAt = now,
        wallet = Wallet(
            coins = b.economy.startCoins, gems = b.economy.startGems, essence = b.economy.startEssence,
            cores = b.economy.startCores, tickets = b.arena.ticketsPerDay.toLong(),
        ),
        slots = b.economy.inventorySlots,
        arena = ArenaState(rating = b.arena.startRating, peak = b.arena.startRating),
    )

    fun addShape(s: SaveState, genome: Genome, now: Long, level: Int = 1): Pair<SaveState, OwnedShape> {
        val shape = OwnedShape(id = s.nextShapeId, genome = genome, level = level, createdAt = now)
        val key = discoveryKey(genome)
        return s.copy(shapes = s.shapes + shape, nextShapeId = s.nextShapeId + 1, discovered = s.discovered + key) to shape
    }

    /** Shapedex entries: one per body shape and element. */
    fun discoveryKey(g: Genome): String = "${g.body}:${g.element.label}"

    fun chooseStarter(s: SaveState, index: Int, now: Long): SaveState {
        if (s.ftue.starterChosen) return s
        val starter = Starters.ALL[index]
        val (s2, shape) = addShape(s, starter.genome, now)
        return s2.copy(
            team = listOf(shape.id),
            profile = s2.profile.copy(avatarShapeId = shape.id, frame = ShapeData.EPI_E.getValue(starter.element.label)[0]),
            ftue = s2.ftue.copy(starterChosen = true),
        )
    }

    /** Hero name rules from S05: 3–12 characters, letters, numbers and spaces, not on the blocklist. */
    enum class NameCheck(val ok: Boolean) { Ok(true), TooShort(false), TooLong(false), BadChars(false), Blocked(false) }

    fun checkName(raw: String): NameCheck {
        val t = raw.trim()
        val low = t.lowercase()
        return when {
            t.length < 3 -> NameCheck.TooShort
            t.length > 12 -> NameCheck.TooLong
            !t.all { it in 'A'..'Z' || it in 'a'..'z' || it in '0'..'9' || it == ' ' } -> NameCheck.BadChars
            ShapeData.BANNED.any { low.contains(it) } -> NameCheck.Blocked
            else -> NameCheck.Ok
        }
    }

    /** Skip on S05 keeps a generated name so the profile is never blank. */
    fun setName(s: SaveState, name: String?): SaveState {
        val chosen = name?.trim()?.takeIf { checkName(it).ok } ?: NAME_IDEAS[(s.installSalt and 0x7fffffff).toInt() % NAME_IDEAS.size]
        return s.copy(profile = s.profile.copy(name = chosen), ftue = s.ftue.copy(named = true))
    }

    /** S07: starter rewards plus the two starters that were not picked. Claim id "ftue:rewards". */
    val TUTORIAL_REWARD = RewardSpec(coins = 1_000, gems = 50, cores = 3)

    fun tutorialRewards(s: SaveState, now: Long, b: Balance): SaveState {
        var x = grant(s, TUTORIAL_REWARD, b)
        val owned = x.shapes.map { it.genome.seed }.toSet()
        val added = ArrayList<Long>()
        for (st in Starters.ALL) if (st.seed !in owned) {
            val (x2, shape) = addShape(x, st.genome, now)
            x = x2; added += shape.id
        }
        return x.copy(team = (x.team + added).distinct().take(3))
    }

    /** A battle still marked as running when the app starts was abandoned: count it as a loss, no rewards. */
    fun resolveAbandoned(s: SaveState): SaveState {
        val p = s.pendingBattle ?: return s
        var x = s.copy(pendingBattle = null, stats = s.stats.copy(battles = s.stats.battles + 1, losses = s.stats.losses + 1))
        if (p.mode == "campaign") p.key.toLongOrNull()?.let { x = Results.campaignLoss(x, it) }
        return x
    }

    /** Marks a battle as running and returns its id. */
    fun startBattle(s: SaveState, mode: String, key: String, now: Long): Pair<SaveState, Long> {
        val id = maxOf(s.lastResult?.id ?: 0, s.pendingBattle?.id ?: 0, s.stats.battles) + 1
        return s.copy(pendingBattle = PendingBattle(id, mode, key, now)) to id
    }

    fun finishTutorial(s: SaveState, skipped: Boolean): SaveState =
        s.copy(ftue = s.ftue.copy(tutorialDone = !skipped || s.ftue.tutorialDone, tutorialSkipped = skipped))

    /** Applies a reward to the wallet and account XP. */
    fun grant(s: SaveState, r: RewardSpec, b: Balance): SaveState {
        var st = s.copy(wallet = s.wallet.add(r), stats = s.stats.copy(coinsEarned = Wallet.sat(s.stats.coinsEarned, r.coins)))
        if (r.playerXp > 0) st = addPlayerXp(st, r.playerXp, b)
        if (r.seasonXp > 0) st = st.copy(season = st.season.copy(xp = Wallet.sat(st.season.xp, r.seasonXp)))
        return st
    }

    fun addPlayerXp(s: SaveState, xp: Long, b: Balance): SaveState {
        var level = s.profile.level
        var cur = Wallet.sat(s.profile.xp, xp)
        var guard = 0
        while (cur >= Formulas.playerXpToNext(level, b) && guard < 10_000) {
            cur -= Formulas.playerXpToNext(level, b); level++; guard++
        }
        return s.copy(profile = s.profile.copy(level = level, xp = cur))
    }

    /** Runs [f] once per [claimId]; a repeated id returns the state unchanged. */
    inline fun claim(s: SaveState, claimId: String, f: (SaveState) -> SaveState): SaveState =
        if (Claims.has(s, claimId)) s else Claims.record(f(s), claimId)
}
