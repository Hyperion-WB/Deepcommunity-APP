package top.deepcommunity.app.ui.farm

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PawnColdStartTest {
    @Test fun loadsRealPackagedRulesAndClosesFirstShift() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val rules = PawnNativeRules.connect(context)
        try {
            val first = rules.open("shop", 1, null, "smoke-ledger", null)
            val view = first["view"] as JsonObject
            assertEquals("1", (view["day"] as JsonPrimitive).content)
            val closed = rules.propose(JsonObject(mapOf("type" to JsonPrimitive("close_day"))))
            assertTrue((closed["save"] as JsonPrimitive).content.isNotEmpty())
            rules.commit()
        } finally {
            rules.close()
        }
    }
}
