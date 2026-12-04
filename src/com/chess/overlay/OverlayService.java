package com.chess.overlay;

import android.app.Activity;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.Bitmap;
import android.graphics.PixelFormat;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.Image;
import android.media.ImageReader;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.view.WindowManager;
import java.nio.ByteBuffer;
import java.util.concurrent.atomic.AtomicBoolean;

public class OverlayService extends Service {

    public static final String CHANNEL_ID = "chess_overlay_channel";
    public static final int NOTIF_ID = 1001;

    private WindowManager windowManager;
    private OverlayCanvasView overlayView;

    private final BoardDetector detector = new BoardDetector();
    private final BrilliantEngine engine = new BrilliantEngine();

    private HandlerThread workerThread;
    private Handler workerHandler;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private MediaProjection mediaProjection;
    private VirtualDisplay virtualDisplay;
    private ImageReader imageReader;

    private int screenWidth = 1080;
    private int screenHeight = 1920;
    private int screenDensity = DisplayMetrics.DENSITY_DEFAULT;

    private volatile boolean running = false;
    private boolean projectionInitialized = false;
    private final AtomicBoolean frameBusy = new AtomicBoolean(false);

    private final MediaProjection.Callback projectionCallback = new MediaProjection.Callback() {
        @Override
        public void onStop() {
            running = false;
            if (workerHandler != null) {
                workerHandler.removeCallbacks(analyzeRunnable);
            }
            mainHandler.post(new Runnable() {
                @Override
                public void run() {
                    tearDownProjection();
                    stopSelf();
                }
            });
        }
    };

    private final Runnable analyzeRunnable = new Runnable() {
        @Override
        public void run() {
            if (!running) return;

            if (frameBusy.compareAndSet(false, true)) {
                try {
                    Bitmap frame = captureLatestBitmap();
                    if (frame != null) {
                        try {
                            final BoardDetector.Result det = detector.detectBoard(frame);
                            if (det.justDetected) {
                                AppPrefs.playBoardFoundSound(OverlayService.this);
                            }

                            final BrilliantEngine.Analysis analysis = (det.found && det.boardRect != null)
                                ? engine.analyzeFrame(frame, det.boardRect)
                                : null;

                            mainHandler.post(new Runnable() {
                                @Override
                                public void run() {
                                    if (overlayView != null && overlayView.isAttachedToWindow()) {
                                        overlayView.updateState(det.boardRect, analysis, det.justDetected);
                                    }
                                }
                            });
                        } finally {
                            frame.recycle();
                        }
                    }
                } finally {
                    frameBusy.set(false);
                }
            }

            if (running && workerHandler != null) {
                workerHandler.postDelayed(this, 160L);
            }
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        createNotificationChannel();
        startForegroundCompat(buildNotification());

        readDisplayMetrics();
        setupOverlayWindow();

        workerThread = new HandlerThread("ChessOverlayWorker");
        workerThread.start();
        workerHandler = new Handler(workerThread.getLooper());
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        startForegroundCompat(buildNotification());

        int resultCode = (intent != null)
            ? intent.getIntExtra("resultCode", Activity.RESULT_CANCELED)
            : Activity.RESULT_CANCELED;

        Intent captureData = null;
        if (intent != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                captureData = intent.getParcelableExtra("data", Intent.class);
            } else {
                @SuppressWarnings("deprecation")
                Intent legacy = intent.getParcelableExtra("data");
                captureData = legacy;
            }
        }

        if (!projectionInitialized && resultCode == Activity.RESULT_OK && captureData != null) {
            initMediaProjection(resultCode, captureData);
        }

        if (!running && workerHandler != null) {
            running = true;
            workerHandler.removeCallbacks(analyzeRunnable);
            workerHandler.post(analyzeRunnable);
        }

        return START_STICKY;
    }

    private void startForegroundCompat(Notification notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
        } else {
            startForeground(NOTIF_ID, notification);
        }
    }

    private void readDisplayMetrics() {
        WindowManager wm = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && wm != null) {
            android.graphics.Rect bounds = wm.getMaximumWindowMetrics().getBounds();
            screenWidth = Math.max(320, bounds.width());
            screenHeight = Math.max(480, bounds.height());
            screenDensity = getResources().getConfiguration().densityDpi;
        } else if (wm != null) {
            @SuppressWarnings("deprecation")
            DisplayMetrics dm = new DisplayMetrics();
            @SuppressWarnings("deprecation")
            android.view.Display d = wm.getDefaultDisplay();
            if (d != null) d.getRealMetrics(dm);
            screenWidth = Math.max(320, dm.widthPixels);
            screenHeight = Math.max(480, dm.heightPixels);
            screenDensity = dm.densityDpi;
        }
    }

    private void setupOverlayWindow() {
        windowManager = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
        overlayView = new OverlayCanvasView(this);

        int layoutType = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            : WindowManager.LayoutParams.TYPE_PHONE;

        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            layoutType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        );

        if (windowManager != null) {
            windowManager.addView(overlayView, params);
        }
    }

    private void initMediaProjection(int resultCode, Intent data) {
        MediaProjectionManager mpm = (MediaProjectionManager) getSystemService(Context.MEDIA_PROJECTION_SERVICE);
        if (mpm == null) return;

        MediaProjection mp = mpm.getMediaProjection(resultCode, data);
        if (mp == null) return;

        mp.registerCallback(projectionCallback, workerHandler != null ? workerHandler : mainHandler);

        ImageReader reader = ImageReader.newInstance(
            screenWidth,
            screenHeight,
            PixelFormat.RGBA_8888,
            2
        );

        VirtualDisplay vd = mp.createVirtualDisplay(
            "ChessOverlayCapture",
            screenWidth,
            screenHeight,
            screenDensity,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            reader.getSurface(),
            null,
            workerHandler
        );

        this.mediaProjection = mp;
        this.imageReader = reader;
        this.virtualDisplay = vd;
        this.projectionInitialized = true;
    }

    private Bitmap captureLatestBitmap() {
        ImageReader reader = this.imageReader;
        if (reader == null) return null;

        Image latest = null;
        try {
            while (true) {
                Image next = reader.acquireLatestImage();
                if (next == null) break;
                if (latest != null) {
                    latest.close();
                }
                latest = next;
            }
            if (latest == null) return null;

            Image.Plane[] planes = latest.getPlanes();
            if (planes.length == 0) return null;
            Image.Plane plane = planes[0];
            ByteBuffer buffer = plane.getBuffer();

            int width = latest.getWidth();
            int height = latest.getHeight();
            int pixelStride = plane.getPixelStride();
            int rowStride = plane.getRowStride();
            int rowPadding = rowStride - pixelStride * width;

            Bitmap rawBitmap = Bitmap.createBitmap(
                width + rowPadding / pixelStride,
                height,
                Bitmap.Config.ARGB_8888
            );
            rawBitmap.copyPixelsFromBuffer(buffer);

            if (rowPadding == 0) {
                return rawBitmap;
            } else {
                Bitmap cropped = Bitmap.createBitmap(rawBitmap, 0, 0, width, height);
                rawBitmap.recycle();
                return cropped;
            }
        } catch (Throwable ignored) {
            return null;
        } finally {
            if (latest != null) {
                try { latest.close(); } catch (Throwable ignored) {}
            }
        }
    }

    private void tearDownProjection() {
        projectionInitialized = false;
        if (virtualDisplay != null) {
            try { virtualDisplay.release(); } catch (Throwable ignored) {}
            virtualDisplay = null;
        }
        if (imageReader != null) {
            try { imageReader.close(); } catch (Throwable ignored) {}
            imageReader = null;
        }
        if (mediaProjection != null) {
            try {
                mediaProjection.unregisterCallback(projectionCallback);
                mediaProjection.stop();
            } catch (Throwable ignored) {}
            mediaProjection = null;
        }
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) {
                NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    getString(R.string.app_name),
                    NotificationManager.IMPORTANCE_LOW
                );
                nm.createNotificationChannel(channel);
            }
        }
    }

    private Notification buildNotification() {
        Notification.Builder builder = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            ? new Notification.Builder(this, CHANNEL_ID)
            : new Notification.Builder(this);

        return builder
            .setContentTitle(getString(R.string.overlay_notif_title))
            .setContentText(getString(R.string.overlay_notif_text))
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .build();
    }

    @Override
    public void onDestroy() {
        running = false;
        if (workerHandler != null) {
            workerHandler.removeCallbacks(analyzeRunnable);
        }
        tearDownProjection();

        if (workerThread != null) {
            try { workerThread.quitSafely(); } catch (Throwable ignored) {}
            workerThread = null;
            workerHandler = null;
        }

        if (overlayView != null && overlayView.isAttachedToWindow() && windowManager != null) {
            try { windowManager.removeView(overlayView); } catch (Throwable ignored) {}
        }

        AppPrefs.playDeactivateSound(this);
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
