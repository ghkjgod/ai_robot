package com.ghkjgod.service.reminder;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

/**
 * 提醒广播接收器
 * 接收AlarmManager触发的提醒事件
 */
public class ReminderBroadcastReceiver extends BroadcastReceiver {
    private static final String TAG = "ReminderReceiver";
    
    public static final String ACTION_REMINDER = "com.ghkjgod.service.reminder.ACTION_REMINDER";
    public static final String EXTRA_REMINDER_ID = "reminder_id";
    public static final String EXTRA_REMINDER_MESSAGE = "reminder_message";
    
    @Override
    public void onReceive(Context context, Intent intent) {
        long receiveTime = System.currentTimeMillis();
        String receiveTimeStr = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", java.util.Locale.getDefault()).format(new java.util.Date(receiveTime));

        Log.i(TAG, "========== 收到提醒广播 ==========");
        Log.i(TAG, "接收时间: " + receiveTime + " (" + receiveTimeStr + ")");

        if (intent == null) {
            Log.e(TAG, "❌ Intent为null，忽略");
            return;
        }

        String action = intent.getAction();
        Log.i(TAG, "Action: " + action);

        if (!ACTION_REMINDER.equals(action)) {
            Log.w(TAG, "⚠️ Action不匹配，期望: " + ACTION_REMINDER + ", 实际: " + action);
            return;
        }

        String reminderId = intent.getStringExtra(EXTRA_REMINDER_ID);
        String message = intent.getStringExtra(EXTRA_REMINDER_MESSAGE);

        Log.i(TAG, "提醒ID: " + reminderId);
        Log.i(TAG, "提醒消息: " + message);

        if (reminderId == null || message == null) {
            Log.e(TAG, "❌ 提醒数据不完整，忽略");
            Log.e(TAG, "  reminderId: " + reminderId);
            Log.e(TAG, "  message: " + message);
            return;
        }

        // 通知ReminderService处理提醒
        Log.i(TAG, "获取ReminderService实例...");
        ReminderService service = ReminderService.getInstance(context);
        if (service != null) {
            Log.i(TAG, "✅ ReminderService实例获取成功，调用handleReminderTriggered");
            service.handleReminderTriggered(reminderId, message);
        } else {
            Log.e(TAG, "❌ ReminderService未初始化，无法处理提醒");
        }

        Log.i(TAG, "广播处理完成");
    }
}

