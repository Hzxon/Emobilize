package ayodong.emobilize.core.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import ayodong.emobilize.EmobilizeApplication

/**
 * Syncs once the network is back, even when the app was closed in the meantime. SyncManager
 * enqueues it after a failed sync; while the app runs, its own retries usually get there first.
 */
class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result =
        if ((applicationContext as EmobilizeApplication).container.sync.syncNow()) Result.success() else Result.retry()
}
