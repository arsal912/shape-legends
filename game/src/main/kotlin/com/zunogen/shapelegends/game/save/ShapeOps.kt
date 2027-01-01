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
import com.zunogen.shapelegends.game.procgen.SplitMix64

/** Outcome of an action that can be refused (not enough currency, locked Shape…). */
sealed class OpResult {
    data class Ok(val state: SaveState) : OpResult()
    data class Refused(val reason: Reason) : OpResult()
}

enum class Reason { NotEnoughCoins, NotEnoughEssence, NotEnoughGems, NotEnoughCores, AtCap, Locked, InTeam, NotFound, InventoryFull, SameShape, StarsTooLow, Empty }

/** Every Shape upgrade, Forge, Fusion and Recycle rule. Pure functions over [SaveState]. */
object ShapeOps {
    private fun update(s: SaveState, id: Long, f: (OwnedShape) -> OwnedShape) = s.copy(shapes = s.shapes.map { if (it.id == id) f(it) else it })

    fun levelUp(s: SaveState, id: Long, n: Int, b: Balance, day: Long, week: Long): OpResult {
        val sh = s.shape(id) ?: return OpResult.Refused(Reason.NotFound)
        val room = sh.levelCap(b) - sh.level
        if (room <= 0) return OpResult.Refused(Reason.AtCap)
        val k = n.coerceIn(1, room)
        val cost = Formulas.levelCost(sh.level, k, b)
        if (s.wallet.coins < cost) return OpResult.Refused(Reason.NotEnoughCoins)
        var x = update(s.copy(wallet = s.wallet.pay(Cost(coins = cost))), id) { it.copy(level = it.level + k, isNew = false) }
        x = x.copy(stats = x.stats.copy(levelsGained = x.stats.levelsGained + k))
        x = Progress.track(x, Metric.LEVELS, k.toLong(), day, week)
        return OpResult.Ok(Progress.track(x, Metric.COINS_SPENT, cost, day, week))
    }

    /** How many levels [coins] can buy right now (at least 1 when below cap, for the Max button). */
    fun affordableLevels(sh: OwnedShape, coins: Long, b: Balance): Int {
        val room = sh.levelCap(b) - sh.level
        var lo = 0; var hi = room
        while (lo < hi) {
            val mid = (lo + hi + 1) / 2
            if (Formulas.levelCost(sh.level, mid, b) <= coins) lo = mid else hi = mid - 1
        }
        return lo
    }

    fun ascend(s: SaveState, id: Long, b: Balance): OpResult {
        val sh = s.shape(id) ?: return OpResult.Refused(Reason.NotFound)
        val cost = Formulas.ascendCost(sh.stars, b)
        if (s.wallet.essence < cost) return OpResult.Refused(Reason.NotEnoughEssence)
        val x = update(s.copy(wallet = s.wallet.pay(Cost(essence = cost))), id) { it.copy(stars = it.stars + 1, isNew = false) }
        return OpResult.Ok(x.copy(stats = x.stats.copy(ascensions = x.stats.ascensions + 1)))
    }

    fun upgradeSkill(s: SaveState, id: Long, slot: Int, b: Balance, day: Long, week: Long): OpResult {
        val sh = s.shape(id) ?: return OpResult.Refused(Reason.NotFound)
        val lv = sh.skillLevels.getOrElse(slot) { 1 }
        if (lv >= sh.skillCap(b)) return OpResult.Refused(Reason.AtCap)
        val (coins, essence) = Formulas.skillCost(lv, b)
        if (s.wallet.coins < coins) return OpResult.Refused(Reason.NotEnoughCoins)
        if (s.wallet.essence < essence) return OpResult.Refused(Reason.NotEnoughEssence)
        var x = update(s.copy(wallet = s.wallet.pay(Cost(coins = coins, essence = essence))), id) { sh2 ->
            sh2.copy(skillLevels = sh2.skillLevels.mapIndexed { i, l -> if (i == slot) l + 1 else l })
        }
        x = x.copy(stats = x.stats.copy(skillsUpgraded = x.stats.skillsUpgraded + 1))
        return OpResult.Ok(Progress.track(x, Metric.SKILLS, 1, day, week))
    }

    fun equipSkin(s: SaveState, id: Long, skin: Int): OpResult {
        val sh = s.shape(id) ?: return OpResult.Refused(Reason.NotFound)
        if (sh.stars < Formulas.SKIN_STARS[skin.coerceIn(0, 3)]) return OpResult.Refused(Reason.StarsTooLow)
        return OpResult.Ok(update(s, id) { it.copy(skin = skin) })
    }

    fun toggleLock(s: SaveState, id: Long): SaveState = update(s, id) { it.copy(locked = !it.locked) }

    fun setAvatar(s: SaveState, id: Long): SaveState = if (s.shape(id) != null) s.copy(profile = s.profile.copy(avatarShapeId = id)) else s

    fun markSeen(s: SaveState, id: Long): SaveState = if (s.shape(id)?.isNew == true) update(s, id) { it.copy(isNew = false) } else s

    // ---- Recycle --------------------------------------------------------------------------------

    fun recyclable(s: SaveState, sh: OwnedShape): Boolean = !sh.locked && sh.id !in s.team && sh.id != s.profile.avatarShapeId

    fun recycleValue(s: SaveState, ids: Collection<Long>, b: Balance): Long =
        ids.mapNotNull { s.shape(it) }.filter { recyclable(s, it) }.sumOf { Formulas.recycleValue(it.genome.rarity, it.stars, it.level, b) }

    fun recycle(s: SaveState, ids: Collection<Long>, b: Balance): OpResult {
        val ok = ids.mapNotNull { s.shape(it) }.filter { recyclable(s, it) }
        if (ok.isEmpty()) return OpResult.Refused(Reason.Empty)
        val gain = ok.sumOf { Formulas.recycleValue(it.genome.rarity, it.stars, it.level, b) }
        val gone = ok.map { it.id }.toSet()
        val x = s.copy(
            shapes = s.shapes.filter { it.id !in gone },
            presets = s.presets.map { p -> p.copy(ids = p.ids.filter { it !in gone }) },
            wallet = s.wallet.add(RewardSpec(essence = gain)),
            stats = s.stats.copy(recycled = s.stats.recycled + ok.size),
        )
        return OpResult.Ok(x)
    }

    // ---- Forge ----------------------------------------------------------------------------------

    fun freeForgeAvailable(s: SaveState, day: Long): Boolean = s.forge.freeDay != day

    /** Rolls a rarity from the configured rates (the same numbers S55 shows). */
    fun rollRarity(r: SplitMix64, b: Balance): Rarity {
        val rates = b.forge.rates
        val roll = r.nextDouble() * rates.sum()
        var acc = 0.0
        for (i in rates.indices) { acc += rates[i]; if (roll < acc) return Rarity.entries[i] }
        return Rarity.Mythic
    }

    /**
     * Forges [count] Shapes (1 or 10) using one free forge or Forge Cores. Pity: a Legendary or
     * better is guaranteed within [com.zunogen.shapelegends.game.balance.ForgeBalance.pity] forges.
     */
    fun forge(s: SaveState, count: Int, free: Boolean, day: Long, week: Long, now: Long, b: Balance): OpResult {
        if (s.shapes.size + count > s.slots) return OpResult.Refused(Reason.InventoryFull)
        val cost = if (free) 0L else if (count >= 10) b.economy.forgeTenCoreCost else b.economy.forgeCoreCost * count
        if (free && !freeForgeAvailable(s, day)) return OpResult.Refused(Reason.NotEnoughCores)
        if (s.wallet.cores < cost) return OpResult.Refused(Reason.NotEnoughCores)
        var x = s.copy(wallet = s.wallet.pay(Cost(cores = cost)), forge = if (free) s.forge.copy(freeDay = day) else s.forge)
        val ids = ArrayList<Long>()
        for (k in 0 until count) {
            val idx = x.forge.total
            val r = SplitMix64(SplitMix64.seedFor(x.installSalt, "forge", idx, 1))
            var rarity = rollRarity(r, b)
            if (x.forge.pity + 1 >= b.forge.pity && rarity.ordinal < Rarity.Legendary.ordinal) rarity = Rarity.Legendary
            val g = GenomeGenerator.generate(r.nextSeed32(), forceRarity = rarity)
            val (x2, shape) = GameLogic.addShape(x, g, now)
            ids += shape.id
            val pity = if (rarity.ordinal >= Rarity.Legendary.ordinal) 0 else x2.forge.pity + 1
            x = x2.copy(forge = x2.forge.copy(total = x2.forge.total + 1, pity = pity))
        }
        x = x.copy(lastForged = ids, stats = x.stats.copy(forged = x.stats.forged + count))
        return OpResult.Ok(Progress.track(x, Metric.FORGED, count.toLong(), day, week))
    }

    // ---- Fusion ---------------------------------------------------------------------------------

    @Suppress("UNUSED_PARAMETER")
    fun fusionCost(a: OwnedShape, c: OwnedShape, b: Balance): Long = b.fusion.coinCost

    /** The probabilities S53 shows. */
    data class FusionOdds(val element: List<Pair<Element?, Double>>, val shapeClass: List<Pair<ShapeClass?, Double>>, val rarity: List<Pair<Rarity, Double>>, val bodies: List<String>)

    fun odds(a: Genome, c: Genome, b: Balance): FusionOdds {
        val m = b.fusion.mutationChance
        fun <T> pair(x: T, y: T): List<Pair<T?, Double>> =
            if (x == y) listOf(x to 1 - m, null to m) else listOf(x to (1 - m) / 2, y to (1 - m) / 2, null to m)
        val top = maxOf(a.rarity.ordinal, c.rarity.ordinal)
        val rarity = if (a.rarity == c.rarity && top < 4) listOf(Rarity.entries[top] to 1 - b.fusion.sameRarityUpChance, Rarity.entries[top + 1] to b.fusion.sameRarityUpChance)
        else listOf(Rarity.entries[top] to 1.0)
        val bodies = (ShapeData.BODIES.getValue(a.shapeClass.label) + if (a.shapeClass == c.shapeClass) emptyList() else ShapeData.BODIES.getValue(c.shapeClass.label))
        return FusionOdds(pair(a.element, c.element), pair(a.shapeClass, c.shapeClass), rarity, bodies)
    }

    /** Child genome: each trait from parent A or B, each with a mutation chance; compatibility rules enforced. */
    fun childGenome(a: Genome, c: Genome, seed: Long, b: Balance): Genome {
        val r = SplitMix64(seed)
        val m = b.fusion.mutationChance
        fun <T> pick(x: T, y: T, random: () -> T): T = if (r.nextDouble() < m) random() else if (r.nextBoolean(0.5)) x else y
        val element = pick(a.element, c.element) { Element.entries[r.nextInt(6)] }
        val klass = pick(a.shapeClass, c.shapeClass) { ShapeClass.entries[r.nextInt(4)] }
        val top = maxOf(a.rarity.ordinal, c.rarity.ordinal)
        val rarity = if (a.rarity == c.rarity && top < 4 && r.nextDouble() < b.fusion.sameRarityUpChance) Rarity.entries[top + 1] else Rarity.entries[top]
        val classBodies = ShapeData.BODIES.getValue(klass.label)
        val bodyCands = listOf(a.body, c.body).filter { it in classBodies }
        val body = if (bodyCands.isNotEmpty() && r.nextDouble() >= m) bodyCands[r.nextInt(bodyCands.size)] else classBodies[r.nextInt(4)]
        val pattern = pick(a.pattern, c.pattern) { if (r.nextDouble() < 0.65) r.nextInt(8) else -1 }
        val eyes = pick(a.eyes, c.eyes) { r.nextInt(12) }
        val mouth = pick(a.mouth, c.mouth) { r.nextInt(8) }
        var limb = pick(a.limb, c.limb) { r.nextInt(6) }
        if (limb == 3 && (klass == ShapeClass.Guardian || klass == ShapeClass.Mystic)) limb = 0
        var head = pick(a.head, c.head) { r.nextInt(12) }
        val allowed = ShapeData.HEAD_ALLOWED[rarity.ordinal]
        if (head >= allowed) head %= allowed
        var back = pick(a.back, c.back) { r.nextInt(5) }
        if (rarity.ordinal < 2) back = -1
        if (rarity == Rarity.Mythic && back < 0) back = r.nextInt(5)
        val weapons = ShapeData.CLASS_WEAPONS.getValue(klass.label)
        val weaponPick = pick(a.weapon, c.weapon) { if (r.nextBoolean(0.5)) weapons[r.nextInt(2)] else null }
        val weapon = weaponPick?.takeIf { it in weapons } ?: if (weaponPick != null) weapons[r.nextInt(2)] else null
        val palette = pick(a.palette, c.palette) { r.nextInt(4) }
        val size = ((a.size + c.size) / 2 * 100).toLong() / 100.0
        // Name: first half of one parent plus the ending of the other, checked against the blocklist.
        var name = a.name.take((a.name.length + 1) / 2) + c.name.drop(c.name.length / 2)
        if (ShapeData.BANNED.any { name.lowercase().contains(it) }) name = c.name.take((c.name.length + 1) / 2) + a.name.drop(a.name.length / 2)
        return Genome(
            seed = r.nextSeed32(), element = element, shapeClass = klass, rarity = rarity, body = body, pattern = pattern, eyes = eyes, mouth = mouth,
            limb = limb, head = head, back = back, weapon = weapon, palette = palette, size = size.coerceIn(0.9, 1.1), name = name.replaceFirstChar { it.uppercase() },
            epithetElement = r.nextInt(4), epithetClass = r.nextInt(4),
        )
    }

    fun fuse(s: SaveState, aId: Long, cId: Long, now: Long, b: Balance, day: Long = -1, week: Long = -1): OpResult {
        if (aId == cId) return OpResult.Refused(Reason.SameShape)
        val a = s.shape(aId) ?: return OpResult.Refused(Reason.NotFound)
        val c = s.shape(cId) ?: return OpResult.Refused(Reason.NotFound)
        if (a.locked || c.locked) return OpResult.Refused(Reason.Locked)
        if (a.id in s.team || c.id in s.team) return OpResult.Refused(Reason.InTeam)
        val cost = fusionCost(a, c, b)
        if (s.wallet.coins < cost) return OpResult.Refused(Reason.NotEnoughCoins)
        val seed = SplitMix64.seedFor(s.installSalt, "fusion", s.forge.fusions, 1)
        val child = childGenome(a.genome, c.genome, seed, b)
        var x = s.copy(
            wallet = s.wallet.pay(Cost(coins = cost)),
            shapes = s.shapes.filter { it.id != aId && it.id != cId },
            presets = s.presets.map { p -> p.copy(ids = p.ids.filter { it != aId && it != cId }) },
            forge = s.forge.copy(fusions = s.forge.fusions + 1),
            stats = s.stats.copy(fused = s.stats.fused + 1),
        )
        if (x.profile.avatarShapeId == aId || x.profile.avatarShapeId == cId) x = x.copy(profile = x.profile.copy(avatarShapeId = 0))
        val (x2, shape) = GameLogic.addShape(x, child, now)
        val withStars = x2.copy(shapes = x2.shapes.map { if (it.id == shape.id) it.copy(stars = maxOf(a.stars, c.stars) / 2) else it })
        val done = withStars.copy(lastFused = shape.id, lastFusedParents = listOf(a.genome, c.genome))
        return OpResult.Ok(if (day >= 0) Progress.track(done, Metric.FUSED, 1, day, week) else done)
    }
}
