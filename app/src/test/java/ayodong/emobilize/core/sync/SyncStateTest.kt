package ayodong.emobilize.core.sync

import org.junit.Assert.assertEquals
import org.junit.Test

class SyncStateTest {
    private val signedIn = SyncState(signedIn = true)

    @Test
    fun guestStaysLocalWhateverElseHappens() =
        assertEquals(SyncStatus.LocalOnly, SyncState(signedIn = false, online = false, failed = true, pending = 3).status)

    @Test
    fun offlineWinsOverPendingAndFailure() =
        assertEquals(SyncStatus.Offline, signedIn.copy(online = false, failed = true, pending = 2).status)

    @Test
    fun runningSyncShowsSyncing() = assertEquals(SyncStatus.Syncing, signedIn.copy(running = true, pending = 2).status)

    @Test
    fun failureShowsUntilASyncSucceeds() = assertEquals(SyncStatus.Failed, signedIn.copy(failed = true, pending = 2).status)

    @Test
    fun unsyncedRowsShowPending() {
        val state = signedIn.copy(pending = 2)
        assertEquals(SyncStatus.Pending, state.status)
        assertEquals("2 changes wait to sync", state.label())
    }

    @Test
    fun nothingLeftShowsSynced() = assertEquals(SyncStatus.Synced, signedIn.status)
}
