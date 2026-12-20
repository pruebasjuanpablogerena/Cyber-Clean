package com.cybercleaner.app.service

import android.app.Service
import android.content.Intent
import android.os.IBinder
import androidx.work.WorkManager
import com.cybercleaner.app.worker.PhotoAnalysisWorker

/**
 * Se inicia junto con el análisis de fotos. Si el usuario cierra la app deslizándola desde "recientes",
 * Android avisa aquí y el análisis se cancela (en vez de seguir invisible en segundo plano).
 */
class AnalysisTaskWatcherService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_NOT_STICKY

    override fun onTaskRemoved(rootIntent: Intent?) {
        WorkManager.getInstance(applicationContext).cancelUniqueWork(PhotoAnalysisWorker.UNIQUE_NAME)
        stopSelf()
        super.onTaskRemoved(rootIntent)
    }
}
