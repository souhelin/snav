package io.github.souhelin.snav;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;
import java.lang.ref.WeakReference;

/** Lifecycle/notification only. GeckoSessions stay owned by GeckoEngineController. */
public final class PrivateBrowsingService extends Service {
    interface Owner { void closePrivateBrowsing(); }
    static final String CHANNEL = "snav_private_browsing";
    static final int NOTIFICATION_ID = 6101;
    private static PrivateBrowsingService instance;
    private static long ownerGeneration;
    private long attachedGeneration;
    private static WeakReference<Owner> owner = new WeakReference<>(null);

    static boolean canNotify(Context context) {
        if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) return false;
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false;
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (manager == null) return false;
        manager.createNotificationChannel(new NotificationChannel(CHANNEL, "Navegação anônima", NotificationManager.IMPORTANCE_LOW));
        NotificationChannel channel = manager.getNotificationChannel(CHANNEL);
        return channel != null && channel.getImportance() != NotificationManager.IMPORTANCE_NONE;
    }

    static void start(Context context, Owner current) {
        ownerGeneration++;
        owner = new WeakReference<>(current);
        try { ContextCompat.startForegroundService(context, new Intent(context, PrivateBrowsingService.class)); }
        catch (RuntimeException error) { owner.clear(); throw error; }
    }

    static void stop(Context context) {
        owner.clear();
        ownerGeneration++;
        // Never cancel a not-yet-created startForegroundService request. Android
        // can still enforce its foreground deadline after such a cancellation.
        // onCreate/onStartCommand must acknowledge it, then stop if owner is gone.
        if (instance != null) instance.stopSelf();
        context.getSystemService(NotificationManager.class).cancel(NOTIFICATION_ID);
    }

    private static void end(Context context) {
        Owner current = owner.get();
        owner.clear(); // Clear first: closing the last tab also stops this service.
        if (current != null) current.closePrivateBrowsing();
        stop(context);
    }

    @Override public void onCreate() {
        super.onCreate();
        instance = this;
        promote();
    }

    private boolean promote() {
        // Promotion comes before owner validation, including an immediately
        // cancelled launch. It fulfills Android's foreground-service handshake.
        NotificationManager manager = getSystemService(NotificationManager.class);
        manager.createNotificationChannel(new NotificationChannel(CHANNEL, "Navegação anônima", NotificationManager.IMPORTANCE_LOW));
        Intent close = new Intent(this, CloseReceiver.class);
        PendingIntent action = PendingIntent.getBroadcast(this, 0, close,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification notification = new NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ms_domino_mask)
            .setContentTitle("Navegação anônima ativa")
            .setContentText("Toque para encerrar a sessão e fechar todas as abas anônimas")
            .setContentIntent(action).setDeleteIntent(action)
            .setOngoing(true).setOnlyAlertOnce(true).setSilent(true)
            .setVisibility(NotificationCompat.VISIBILITY_SECRET)
            .setCategory(NotificationCompat.CATEGORY_SERVICE).build();
        try {
            if (Build.VERSION.SDK_INT >= 34) startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
            else startForeground(NOTIFICATION_ID, notification);
            return true;
        } catch (RuntimeException error) { end(this); return false; }
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        attachedGeneration = ownerGeneration;
        if (!promote() || owner.get() == null || !canNotify(this)) end(this);
        return START_NOT_STICKY; // Never resurrect a private session after process death.
    }

    @Override public void onTaskRemoved(Intent rootIntent) { end(this); }
    @Override public void onDestroy() {
        if (attachedGeneration == ownerGeneration) end(this);
        stopForeground(STOP_FOREGROUND_REMOVE);
        if (instance == this) instance = null;
        super.onDestroy();
    }
    @Override public IBinder onBind(Intent intent) { return null; }

    /** Explicit immutable PendingIntent only; not callable by other apps. */
    public static final class CloseReceiver extends BroadcastReceiver {
        @Override public void onReceive(Context context, Intent intent) { end(context); }
    }
}
