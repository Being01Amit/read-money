package me.amitportfolio.readmoney.alerts

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.CancellationException
import me.amitportfolio.readmoney.ReadMoneyApp
import java.util.concurrent.TimeUnit

/** Runs the check for missed payments in the background, also while the app is closed. Android may delay it to save battery. */
class MessageCheckWorker(context: Context, parameters: WorkerParameters) :
    CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result = try {
        (applicationContext as ReadMoneyApp).checkForMissed()
        Result.success()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        // Only the kind of failure is logged. A message could contain alert text.
        Log.w("ReadMoney", "Checking messages failed: ${e.javaClass.simpleName}")
        Result.retry()
    }

    companion object {
        const val NAME = "check-messages"

        /** The shortest time Android allows for repeating work. */
        const val MINUTES = 15L

        /** Safe to call at every start: work already planned keeps its time. */
        fun schedule(context: Context) {
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<MessageCheckWorker>(MINUTES, TimeUnit.MINUTES).build()
            )
        }
    }
}