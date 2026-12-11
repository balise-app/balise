package app.balise.ui.run

import app.balise.core.fake.Fakes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RunUiTest {
    @Test fun secondRunHasItsJumpsAndPosition() {
        val ui = runUi(Fakes.dayDetail, 1)
        assertEquals("Piste 12", ui.run!!.piste.label)
        assertEquals(6, ui.runCount)
        assertEquals(1, ui.jumps.size) // 09:32 falls in 09:31-09:36
        assertEquals(ui.jumps.map { it.position }, ui.track)
    }

    @Test fun missingRunIsEmptyNotLoading() {
        val ui = runUi(Fakes.dayDetail, 99)
        assertNull(ui.run)
        assertEquals(false, ui.loading)
    }
}
