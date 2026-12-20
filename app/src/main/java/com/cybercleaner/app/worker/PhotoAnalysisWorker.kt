package com.cybercleaner.app.worker

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.cybercleaner.app.data.repository.PhotoAnalysisRepository
import com.cybercleaner.app.domain.model.PhotoAnalysisState
import com.cybercleaner.app.service.AnalysisTaskWatcherService
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * Análisis de galería. Corre en primer plano con una notificación que muestra el progreso REAL y un botón
 * «Cancelar». Solo se ejecuta si el usuario lo pidió en la sesión actual: si Android reinicia la app y
 * WorkManager intenta relanzar un trabajo antiguo, no hace nada.
 */
@HiltWorker
class PhotoAnalysisWorker @AssistedInject constructor(
    @Assisted private val appContext: Context,
    @Assisted params: WorkerParameters,
    private val repository: PhotoAnalysisRepository,
) : CoroutineWorker(appContext, params) {

    override suspend fun getForegroundInfo(): ForegroundInfo = foregroundInfo("Preparando…", 0, 0)

    override suspend fun doWork(): Result {
        if (!repository.consumeRequest()) return Result.success() // relanzado por WorkManager tras cerrar la app

        runCatching { setForeground(foregroundInfo("Preparando…", 0, 0)) }
        val folders = inputData.getStringArray(KEY_FOLDERS)?.toList().orEmpty()
        val includeSub = inputData.getBoolean(KEY_SUBFOLDERS, true)
        val startedAt = System.currentTimeMillis()
        val nm = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        return try {
            coroutineScope {
                val progress = launch {
                    var last = 0L
                    repository.state.collect { s ->
                        val now = System.currentTimeMillis()
                        if (s is PhotoAnalysisState.Running && s.total > 0 && now - last >= 800) {
                            last = now
                            val eta = if (s.done >= 10) {
                                val remainingMs = (now - startedAt) / s.done * (s.total - s.done)
                                " · ~${(remainingMs / 60_000L + 1)} min restantes"
                            } else ""
                            nm.notify(NOTIFICATION_ID, notification("${s.phase}: ${s.done} de ${s.total}$eta", s.done, s.total))
                        }
                    }
                }
                try {
                    repository.analyze(folders = folders, includeSubfolders = includeSub)
                } finally {
                    progress.cancel()
                }
            }
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            repository.fail(e.message ?: e.javaClass.simpleName)
            Result.failure()
        } finally {
            appContext.stopService(Intent(appContext, AnalysisTaskWatcherService::class.java))
        }
    }

    private fun foregroundInfo(text: String, done: Int, total: Int): ForegroundInfo {
        val n = notification(text, done, total)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(NOTIFICATION_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(NOTIFICATION_ID, n)
        }
    }

    private fun notification(text: String, done: Int, total: Int): Notification {
        val nm = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL_ID, "Análisis de fotos", NotificationManager.IMPORTANCE_LOW))
        }
        val cancel = WorkManager.getInstance(appContext).createCancelPendingIntent(id)
        val open = appContext.packageManager.getLaunchIntentForPackage(appContext.packageName)?.let {
            PendingIntent.getActivity(appContext, 0, it, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        }
        return NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setContentTitle("CyberClean · Analizando fotos")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(open)
            .setProgress(total, done, total <= 0)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Cancelar", cancel)
            .build()
    }

    companion object {
        const val UNIQUE_NAME = "photo_analysis"
        private const val CHANNEL_ID = "photo_analysis"
        private const val NOTIFICATION_ID = 43
        private const val KEY_FOLDERS = "folders"
        private const val KEY_SUBFOLDERS = "subfolders"

        /** [folders] vacío = toda la galería. */
        fun enqueue(context: Context, folders: List<String> = emptyList(), includeSubfolders: Boolean = true) {
            val data = Data.Builder()
                .putStringArray(KEY_FOLDERS, folders.toTypedArray())
                .putBoolean(KEY_SUBFOLDERS, includeSubfolders)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                UNIQUE_NAME,
                ExistingWorkPolicy.REPLACE,
                OneTimeWorkRequestBuilder<PhotoAnalysisWorker>().setInputData(data).build()
            )
            runCatching { context.startService(Intent(context, AnalysisTaskWatcherService::class.java)) }
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_NAME)
            context.stopService(Intent(context, AnalysisTaskWatcherService::class.java))
        }
    }
}
