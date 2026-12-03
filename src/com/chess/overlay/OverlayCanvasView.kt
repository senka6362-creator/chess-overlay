package com.chess.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.Looper
import android.view.WindowManager

class OverlayService : Service() {

    companion object {
        const val CHANNEL_ID = "chess_overlay_channel"
        const val NOTIF_ID = 1001
    }

    private lateinit var windowManager: WindowManager
    private lateinit var overlayView: OverlayCanvasView
    private val detector = BoardDetector()
    private val engine = BrilliantEngine()

    private var workerThread: HandlerThread? = null
    private var workerHandler: Handler? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var running = false

    private val loopRunnable = object : Runnable {
        override fun run() {
            if (!running) return
            val frame = acquireScreenFrame()
            if (frame != null) {
                val det = detector.detectBoard(frame)
                val analysis = if (det.found && det.boardRect != null) {
                    engine.analyzeFrame(frame, det.boardRect)
                } else {
                    null
                }
                mainHandler.post {
                    overlayView.updateState(det.boardRect, analysis, det.justDetected)
                }
                frame.recycle()
            }
            workerHandler?.postDelayed(this, 450L)
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        startForeground(NOTIF_ID, buildNotification())

        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        overlayView = OverlayCanvasView(this)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )

        windowManager.addView(overlayView, params)

        workerThread = HandlerThread("ChessEngineWorker").apply { start() }
        workerHandler = Handler(workerThread!!.looper)
        running = true
        workerHandler?.post(loopRunnable)
    }

    // Заглушка источника кадра: сюда подключается ImageReader от MediaProjection
    private fun acquireScreenFrame(): Bitmap? {
        return null
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.app_name),
                NotificationManager.IMPORTANCE_LOW
            )
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        return builder
            .setContentTitle(getString(R.string.overlay_notif_title))
            .setContentText(getString(R.string.overlay_notif_text))
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .build()
    }

    override fun onDestroy() {
        running = false
        workerHandler?.removeCallbacks(loopRunnable)
        workerThread?.quitSafely()
        if (overlayView.isAttachedToWindow) {
            windowManager.removeView(overlayView)
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
