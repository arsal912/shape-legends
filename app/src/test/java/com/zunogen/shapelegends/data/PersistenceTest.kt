package com.zunogen.shapelegends.data

import androidx.test.core.app.ApplicationProvider
import com.zunogen.shapelegends.game.balance.Balance
import com.zunogen.shapelegends.game.balance.RewardSpec
import com.zunogen.shapelegends.game.save.GameLogic
import com.zunogen.shapelegends.game.util.FixedTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

@RunWith(RobolectricTestRunner::class)
class PersistenceTest {
    private val context get() = ApplicationProvider.getApplicationContext<android.app.Application>()
    private val b = Balance()
    private val time = FixedTime(1_798_000_000_000)
    private val dir get() = File(context.filesDir, "save")

    private fun store() = GameStore(context, b, time, Dispatchers.Unconfined)

    @Before fun clean() { dir.deleteRecursively() }
    @After fun cleanUp() { dir.deleteRecursively() }

    @Test
    fun atomicFileRoundTripsAndDetectsDamage() {
        val f = AtomicJsonFile(dir, "doc")
        f.write("""{"a":1}""")
        assertEquals("""{"a":1}""", f.read())
        f.write("""{"a":2}""")
        assertEquals("""{"a":2}""", f.read())
        // A torn or edited file fails its checksum and reads as missing.
        File(dir, "doc.json").writeText("""{"a":""")
        assertNull(f.read())
        // Leftover temp files from a crash mid-write never replace the real file.
        f.write("""{"a":3}""")
        File(dir, "tmp/doc.json.tmp").writeText("garbage")
        assertEquals("""{"a":3}""", f.read())
    }

    @Test
    fun saveSurvivesRestartAndClaimsRunOnce() = runBlocking {
        val s1 = store()
        s1.load()
        var runs = 0
        assertTrue(s1.claim("gift:1") { runs++; GameLogic.grant(it, RewardSpec(gems = 50), b) })
        assertFalse(s1.claim("gift:1") { runs++; GameLogic.grant(it, RewardSpec(gems = 50), b) })
        val gems = s1.current.wallet.gems
        // A new process reads the same save and still refuses the claim.
        val s2 = store()
        s2.load()
        assertEquals(gems, s2.current.wallet.gems)
        assertFalse(s2.claim("gift:1") { runs++; it })
        assertEquals(1, runs)
    }

    @Test
    fun damagedSaveIsRestoredFromSnapshot() = runBlocking {
        val s1 = store()
        s1.load()
        s1.update { GameLogic.grant(it, RewardSpec(coins = 777), b) }
        val coins = s1.current.wallet.coins
        File(dir, "save.json").writeText("{ not json")
        val s2 = store()
        val loaded = s2.load()
        assertEquals(GameStore.LoadProblem.RestoredFromSnapshot, s2.loadProblem.value)
        assertTrue(loaded.wallet.coins in setOf(coins, coins - 777))
    }

    @Test
    fun exportImportKeepsTheSaveAndRejectsTampering() = runBlocking {
        val st = store()
        st.load()
        st.update { GameLogic.grant(it, RewardSpec(gems = 1234), b) }
        val text = SaveTransfer.export(st, st.current, time.now())
        val ok = SaveTransfer.parse(st, text)
        assertTrue(ok is SaveTransfer.ImportResult.Ok)
        assertEquals(st.current.wallet.gems, (ok as SaveTransfer.ImportResult.Ok).save.wallet.gems)
        // The save is embedded as an escaped JSON string; bump the Gems inside it.
        val tampered = text.replace("\\\"gems\\\":", "\\\"gems\\\":9")
        assertTrue("tamper changed the file", tampered != text)
        assertTrue(SaveTransfer.parse(st, tampered) is SaveTransfer.ImportResult.Damaged)
        assertTrue(SaveTransfer.parse(st, "hello") is SaveTransfer.ImportResult.NotASave)
    }
}
