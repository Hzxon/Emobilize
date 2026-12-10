package ayodong.emobilize.feature.tasks

import ayodong.emobilize.feature.tasks.ui.ticketNumber
import org.junit.Assert.assertEquals
import org.junit.Test

class TicketNumberTest {
    @Test
    fun epochIdsShowTheirLastSixDigits() {
        assertEquals("123456", ticketNumber(1_765_000_123_456L))
    }

    @Test
    fun smallIdsArePadded() {
        assertEquals("0007", ticketNumber(7L))
    }
}
