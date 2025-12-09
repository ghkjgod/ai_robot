package com.ghkjgod.service.reminder;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.util.Log;

/**
 * 提醒调度器
 * 使用AlarmManager实现精准的定时提醒
 */
public class ReminderScheduler {
    private static final String TAG = "ReminderScheduler";
    
    private Context context;
    private AlarmManager alarmManager;
    
    public ReminderScheduler(Context context) {
        this.context = context.getApplicationContext();
        this.alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
    }
    
    /**
     * 调度提醒
     * @param reminder 提醒对象
     */
    public void scheduleReminder(Reminder reminder) {
        if (reminder == null) {
            Log.e(TAG, "❌ 提醒对象为空，无法调度");
            return;
        }

        long triggerTime = reminder.getNextTriggerTime();
        long now = System.currentTimeMillis();
        long delayMillis = triggerTime - now;

        String triggerTimeStr = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault()).format(new java.util.Date(triggerTime));
        String nowStr = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault()).format(new java.util.Date(now));

        if (triggerTime <= now) {
            Log.w(TAG, "⚠️ 提醒时间已过期，跳过调度");
            Log.w(TAG, "  提醒ID: " + reminder.getId());
            Log.w(TAG, "  触发时间: " + triggerTime + " (" + triggerTimeStr + ")");
            Log.w(TAG, "  当前时间: " + now + " (" + nowStr + ")");
            Log.w(TAG, "  已过期: " + (now - triggerTime) + " 毫秒");
            return;
        }

        Log.i(TAG, "========== 调度提醒到AlarmManager ==========");
        Log.i(TAG, "提醒ID: " + reminder.getId());
        Log.i(TAG, "提醒消息: " + reminder.getMessage());
        Log.i(TAG, "提醒类型: " + reminder.getType());
        Log.i(TAG, "当前时间: " + now + " (" + nowStr + ")");
        Log.i(TAG, "触发时间: " + triggerTime + " (" + triggerTimeStr + ")");
        Log.i(TAG, "延迟时间: " + delayMillis + " 毫秒 (" + (delayMillis / 1000) + " 秒)");
        Log.i(TAG, "Android版本: " + Build.VERSION.SDK_INT);

        PendingIntent pendingIntent = createPendingIntent(reminder);
        Log.i(TAG, "PendingIntent创建成功，requestCode: " + reminder.getId().hashCode());

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                // Android 6.0+ 使用 setExactAndAllowWhileIdle 确保精准触发
                Log.i(TAG, "使用 setExactAndAllowWhileIdle 方法调度（Android 6.0+）");
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerTime,
                    pendingIntent
                );
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
                // Android 4.4+ 使用 setExact
                Log.i(TAG, "使用 setExact 方法调度（Android 4.4+）");
                alarmManager.setExact(
                    AlarmManager.RTC_WAKEUP,
                    triggerTime,
                    pendingIntent
                );
            } else {
                // Android 4.4以下使用 set
                Log.i(TAG, "使用 set 方法调度（Android 4.4以下）");
                alarmManager.set(
                    AlarmManager.RTC_WAKEUP,
                    triggerTime,
                    pendingIntent
                );
            }

            Log.i(TAG, "✅ 提醒已成功调度到AlarmManager");
            Log.i(TAG, "==========================================");

        } catch (Exception e) {
            Log.e(TAG, "❌ 调度提醒失败", e);
            Log.e(TAG, "  提醒ID: " + reminder.getId());
            Log.e(TAG, "  错误信息: " + e.getMessage());
        }
    }
    
    /**
     * 取消提醒
     * @param reminder 提醒对象
     */
    public void cancelReminder(Reminder reminder) {
        if (reminder == null) {
            Log.e(TAG, "提醒对象为空，无法取消");
            return;
        }
        
        Log.i(TAG, "========== 取消提醒 ==========");
        Log.i(TAG, "提醒ID: " + reminder.getId());
        
        PendingIntent pendingIntent = createPendingIntent(reminder);
        
        try {
            alarmManager.cancel(pendingIntent);
            pendingIntent.cancel();
            Log.i(TAG, "✅ 提醒已取消");
        } catch (Exception e) {
            Log.e(TAG, "取消提醒失败", e);
        }
    }
    
    /**
     * 创建PendingIntent
     */
    private PendingIntent createPendingIntent(Reminder reminder) {
        Intent intent = new Intent(context, ReminderBroadcastReceiver.class);
        intent.setAction(ReminderBroadcastReceiver.ACTION_REMINDER);
        intent.putExtra(ReminderBroadcastReceiver.EXTRA_REMINDER_ID, reminder.getId());
        intent.putExtra(ReminderBroadcastReceiver.EXTRA_REMINDER_MESSAGE, reminder.getMessage());
        
        // 使用提醒ID的hashCode作为requestCode，确保每个提醒有唯一的PendingIntent
        int requestCode = reminder.getId().hashCode();
        
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }
        
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            flags
        );
    }
}

