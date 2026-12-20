package io.github.zennmn.fluentplayer.core

import org.junit.Assert.assertEquals
import org.junit.Test
import java.nio.charset.Charset

class LegacyTagTextRepairTest {

    @Test
    fun repairsGbkMojibakeDecodedAsLatin1() {
        val original = "该死的温柔"
        val gbkBytes = original.toByteArray(Charset.forName("GBK"))
        val mojibake = String(gbkBytes, Charset.forName("ISO-8859-1"))
        assertEquals(original, LegacyTagTextRepair.repairLatin1DecodedGbkText(mojibake))
    }

    @Test
    fun preservesRealLatin1AndAsciiAndUtf8() {
        assertEquals("Björk", LegacyTagTextRepair.repairLatin1DecodedGbkText("Björk"))
        assertEquals("Café", LegacyTagTextRepair.repairLatin1DecodedGbkText("Café"))
        assertEquals("Hello World", LegacyTagTextRepair.repairLatin1DecodedGbkText("Hello World"))
        assertEquals("夜空に流れる風", LegacyTagTextRepair.repairLatin1DecodedGbkText("夜空に流れる風"))
    }
}
