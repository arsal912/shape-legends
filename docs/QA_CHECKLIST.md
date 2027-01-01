# QA checklist

Run on the Android emulator (Pixel-class, 2400×1080, API 36) and the owner's phone (debug build),
2 January 2027.

| Check | Result |
|---|---|
| Fresh install → splash → welcome → starter → name → tutorial battle (debug and minified release) | ✅ No errors in logcat; screenshots taken during development. |
| Home, Profile, Edit profile, Settings (all tabs), button layout editor | ✅ |
| Campaign stage → team → versus → battle → victory / defeat / time up | ✅ |
| Tower climb (floor 1 cleared, next floor offered, cleared floors cannot be replayed) | ✅ |
| Arena (tickets, opponents, quit costs rating, battle log) | ✅ |
| Challenges list and detail | ✅ |
| Training (dummy modes, hitboxes, input log, infinite energy, reset, exit) | ✅ |
| Season hub, pass, missions, rivals | ✅ Season end and new season are covered by unit tests; not yet seen on a device because a season needs to end. |
| Feature unlock announcements (one at a time, once each) | ✅ |
| Settings from the pause menu keeps the battle | ✅ |
| Airplane mode | ✅ The app has no internet permission at all. |
| Kill the app during reward claims: no duplicates, no loss | ✅ Covered by `PersistenceTest` (exactly-once across restart); a battle left by killing the app counts as a loss on next launch. |
| Background mid-battle pauses it | ✅ |
| Rotation | Locked to landscape (sensorLandscape); flipping 180° is supported. |
| Fold / resize / tablet sizes | ⏳ Not run yet. |
| Low storage | ⏳ Not run yet. |
| Monkey, 30,000 events | ✅ Run 1 stopped at 3,492 events (ANR in Android's screenshot tool, triggered by system keys). Run 2 found a **game ANR** at 20,473 events (battle texture thrash, fixed). Run 3 on the fix: 24,987 events, 0 game crashes, 0 game ANRs; it ended when the emulator's launcher crashed. |
| LeakCanary | ⏳ Not set up yet. |
| Lint | ✅ 0 errors, 13 style warnings. |
