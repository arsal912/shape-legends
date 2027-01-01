package com.zunogen.shapelegends.feature.common

import com.zunogen.shapelegends.game.balance.RewardSpec
import com.zunogen.shapelegends.ui.components.Currency

/** The non-zero parts of a reward, in display order. */
fun RewardSpec.items(): List<Pair<Currency, Long>> = buildList {
    if (coins > 0) add(Currency.Coins to coins)
    if (playerXp > 0) add(Currency.Xp to playerXp)
    if (essence > 0) add(Currency.Essence to essence)
    if (gems > 0) add(Currency.Gems to gems)
    if (cores > 0) add(Currency.Cores to cores)
    if (tickets > 0) add(Currency.Tickets to tickets)
    if (seasonXp > 0) add(Currency.SeasonXp to seasonXp)
    if (chests + legendaryChests + bonusChests > 0) add(Currency.Chest to (chests + legendaryChests + bonusChests).toLong())
}
