# Design deviations

Where the Android build differs from the Claude Design canvas, and why. Prototype-only aids on
the canvas (PROTOTYPE strips, variant toggles, "Refill" buttons) are not listed: they were review
aids and are intentionally not shipped (see DESIGN_AUDIT.md, note 2).

| Screen | Design | Build | Why |
|---|---|---|---|
| All | Fixed 800×360 frame | Scaled to the safe area; backgrounds stay full-bleed | Phones have cutouts and other aspect ratios; content never sits under a notch. |
| S12 Edit profile | Titles listed in full | Earned titles plus the next one to unlock | The full endless title ladder does not fit above the Save button. |
| S62 Arena | "Preview a rank change" link under the rank card | Peak rating and win/loss record | The link was a prototype shortcut to S63; the real S63 appears after a fight that changes rank. |
| S62 Arena | "Buy 5 extra tickets for 50 Gems" toast | "+" opens the ticket exchange (S85) | One price source: the shop exchange (balance `economy.arenaTicketGems`, `arena.ticketPack`). |
| S63 Rank change | Three ranks per tier (III, II, I) in one variant's copy | Two divisions per tier (II, I), then Legend N | Matches the rank bands in balance.json; the design showed both forms. |
| S66 Training | Battle in a 480 dp panel with only Attack and Skill buttons; settings always visible on the right | Full-screen battle with the normal controls; the same options in a panel that opens on entry and from "Training options", pausing the fight while open | The real control layout (stick, guard, two skills, Ultimate, tag) does not fit in 480 dp, and practice needs the same controls as a real battle. |
| S90 Settings · Audio | "Voices: battle shouts and announcer" | "Voices: fighter battle shouts" | Shouts are synthesized offline (tools/sfx); there is no recorded announcer. |
| Battle pause → Settings | Navigates to S90 | S90 opens as an overlay over the paused battle | Leaving the battle screen would end the fight. |
| S70 Season | PROTOTYPE links to S74/S75 in the header | Not shipped | S74 and S75 appear on their own when a season ends. |
| S74 Season end | "Arena rating eases back to 1,200" | "Ratings above 1,000 ease halfway back" | Matches the soft reset in balance.json (`arena.softResetFactor`, `arena.startRating`). |
| S74 Season end | "Ember Rift badge" | "Ember Rift Veteran" title, selectable on S12 | Profiles already show a title; a separate badge system would duplicate it. |
