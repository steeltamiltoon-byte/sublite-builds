package app.sublite.wrapper;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.BitmapFactory;
import android.os.Build;

final class AppNotifications {
  private static final String CHANNEL = "sublite_messages_v1";
  private static final java.util.LinkedHashMap<String, Long> RECENT = new java.util.LinkedHashMap<String, Long>() {
    @Override protected boolean removeEldestEntry(java.util.Map.Entry<String, Long> eldest) { return size() > 64; }
  };

  static boolean show(Context context, String title, String body, String tag) {
    if (body == null || body.trim().isEmpty()) return false;
    if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
        != PackageManager.PERMISSION_GRANTED) return false;
    NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
    if (manager == null) return false;
    if (Build.VERSION.SDK_INT >= 24 && !manager.areNotificationsEnabled()) return false;
    try {
      if (Build.VERSION.SDK_INT >= 26) {
        NotificationChannel channel = new NotificationChannel(CHANNEL, "App messages", NotificationManager.IMPORTANCE_HIGH);
        channel.setDescription("Alerts from this app");
        channel.enableVibration(!F.NO_VIBRATION);
        manager.createNotificationChannel(channel);
        NotificationChannel existing = manager.getNotificationChannel(CHANNEL);
        if (existing != null && existing.getImportance() == NotificationManager.IMPORTANCE_NONE) return false;
      }
      String appName = context.getString(R.string.app_name);
      String safeTitle = title == null || title.trim().isEmpty() ? appName : title;
      safeTitle = safeTitle.substring(0, Math.min(safeTitle.length(), 160));
      body = body.substring(0, Math.min(body.length(), 4000));
      String safeTag = tag == null ? "" : tag.substring(0, Math.min(tag.length(), 120));
      String fingerprint = safeTag.isEmpty() ? safeTitle + "|" + body : safeTag;
      long now = System.currentTimeMillis();
      synchronized (RECENT) {
        Long previous = RECENT.get(fingerprint);
        if (previous != null && now - previous < 5000) return true;
        RECENT.put(fingerprint, now);
      }
      int id = safeTag.isEmpty() ? (int) (System.currentTimeMillis() & 0x7fffffff) : safeTag.hashCode() & 0x7fffffff;
      Intent intent = new Intent(context, MainActivity.class);
      intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
      PendingIntent tap = PendingIntent.getActivity(context, id, intent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
      Notification.Builder builder = Build.VERSION.SDK_INT >= 26
        ? new Notification.Builder(context, CHANNEL) : new Notification.Builder(context);
      builder.setSmallIcon(R.drawable.ic_notification)
        .setLargeIcon(BitmapFactory.decodeResource(context.getResources(), R.mipmap.ic_launcher))
        .setContentTitle(safeTitle).setContentText(body)
        .setStyle(new Notification.BigTextStyle().bigText(body))
        .setContentIntent(tap).setAutoCancel(true)
        .setCategory(Notification.CATEGORY_MESSAGE)
        .setVisibility(Notification.VISIBILITY_PRIVATE);
      if (Build.VERSION.SDK_INT < 26) {
        builder.setPriority(Notification.PRIORITY_HIGH)
          .setDefaults(Notification.DEFAULT_SOUND | (F.NO_VIBRATION ? 0 : Notification.DEFAULT_VIBRATE));
      }
      manager.notify(id, builder.build());
      return true;
    } catch (Exception ignored) { return false; }
  }
}
