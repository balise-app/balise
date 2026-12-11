package app.balise.ui.day

import app.balise.core.model.Units
import org.junit.Assert.assertEquals
import org.junit.Test

class FmtTest {
    @Test fun countIsSingularForOne() {
        assertEquals("1 run", Fmt.count(1, "run"))
        assertEquals("0 runs", Fmt.count(0, "run"))
    }

    @Test fun imperialConversions() {
        assertEquals("−974 ft", Fmt.drop(297.0, Units.Imperial))
        assertEquals("43", Fmt.speed(70.0, Units.Imperial))
        assertEquals("23", Fmt.temp(-5.0, Units.Imperial))
        assertEquals("9", Fmt.snow(22.0, Units.Imperial))
    }
}
