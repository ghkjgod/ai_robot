package com.ghkjgod.service.reminder;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import com.ghkjgod.service.OfflineTTSService;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * 提醒服务
 * 负责管理所有提醒，包括创建、删除、触发等
 */
public class ReminderService {
    private static final String TAG = "ReminderService";
    private static final String PREFS_NAME = "reminders";
    private static final String KEY_REMINDERS = "reminder_list";

    private static ReminderService instance;

    private Context context;
    private ReminderScheduler scheduler;
    private List<Reminder> reminders;
    private Gson gson;
    private SharedPreferences prefs;

    // TTS消息发送器（RTC TTS，聊天时使用）
    private TTSMessageSender ttsMessageSender;

    // 离线TTS服务（聊天结束后使用）
    private OfflineTTSService offlineTTSService;
    
    /**
     * TTS消息发送器接口
     */
    public interface TTSMessageSender {
        void sendTTSMessage(String content, int interruptMode);
    }
    
    /**
     * 获取单例实例
     */
    public static synchronized ReminderService getInstance(Context context) {
        if (instance == null) {
            instance = new ReminderService(context);
        }
        return instance;
    }
    
    /**
     * 私有构造函数
     */
    private ReminderService(Context context) {
        this.context = context.getApplicationContext();
        this.scheduler = new ReminderScheduler(context);
        this.reminders = new CopyOnWriteArrayList<>();
        this.gson = new Gson();
        this.prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        
        // 加载已保存的提醒
        loadReminders();
        
        // 重新调度所有未触发的提醒
        rescheduleAllReminders();
        
        Log.i(TAG, "ReminderService 初始化完成");
    }
    
    /**
     * 设置TTS消息发送器（RTC TTS）
     */
    public void setTTSMessageSender(TTSMessageSender sender) {
        this.ttsMessageSender = sender;
    }

    /**
     * 设置离线TTS服务
     */
    public void setOfflineTTSService(OfflineTTSService service) {
        this.offlineTTSService = service;
        Log.i(TAG, "离线TTS服务已设置");
    }
    
    /**
     * 创建提醒
     * @param message 提醒消息
     * @param triggerTime 触发时间（毫秒时间戳）
     * @param type 提醒类型
     * @return 提醒ID
     */
    public String createReminder(String message, long triggerTime, Reminder.ReminderType type) {
        return createReminder(message, triggerTime, type, 0);
    }
    
    /**
     * 创建提醒（带重复间隔）
     * @param message 提醒消息
     * @param triggerTime 触发时间（毫秒时间戳）
     * @param type 提醒类型
     * @param repeatInterval 重复间隔（毫秒）
     * @return 提醒ID
     */
    public String createReminder(String message, long triggerTime, Reminder.ReminderType type, long repeatInterval) {
        Log.i(TAG, "========== 创建提醒 ==========");
        Log.i(TAG, "消息: " + message);
        Log.i(TAG, "触发时间: " + triggerTime + " (" + new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault()).format(new java.util.Date(triggerTime)) + ")");
        Log.i(TAG, "当前时间: " + System.currentTimeMillis() + " (" + new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault()).format(new java.util.Date()) + ")");
        Log.i(TAG, "延迟时间: " + (triggerTime - System.currentTimeMillis()) / 1000 + " 秒");
        Log.i(TAG, "类型: " + type);
        Log.i(TAG, "重复间隔(毫秒): " + repeatInterval);

        Reminder reminder = new Reminder(message, triggerTime, type, repeatInterval);
        reminders.add(reminder);

        Log.i(TAG, "提醒对象已创建，ID: " + reminder.getId());
        Log.i(TAG, "当前提醒总数: " + reminders.size());

        // 调度提醒
        Log.i(TAG, "开始调度提醒到AlarmManager...");
        scheduler.scheduleReminder(reminder);

        // 保存到持久化存储
        Log.i(TAG, "保存提醒到持久化存储...");
        saveReminders();

        Log.i(TAG, "✅ 提醒创建成功，ID: " + reminder.getId());
        return reminder.getId();
    }
    
    /**
     * 删除提醒
     * @param reminderId 提醒ID
     * @return 是否成功
     */
    public boolean deleteReminder(String reminderId) {
        Log.i(TAG, "========== 删除提醒 ==========");
        Log.i(TAG, "提醒ID: " + reminderId);
        
        Reminder reminder = findReminderById(reminderId);
        if (reminder == null) {
            Log.w(TAG, "未找到提醒: " + reminderId);
            return false;
        }
        
        // 取消调度
        scheduler.cancelReminder(reminder);
        
        // 从列表中移除
        reminders.remove(reminder);
        
        // 保存
        saveReminders();
        
        Log.i(TAG, "✅ 提醒已删除");
        return true;
    }
    
    /**
     * 获取所有提醒
     */
    public List<Reminder> getAllReminders() {
        return new ArrayList<>(reminders);
    }
    
    /**
     * 根据ID查找提醒
     */
    public Reminder findReminderById(String reminderId) {
        for (Reminder reminder : reminders) {
            if (reminder.getId().equals(reminderId)) {
                return reminder;
            }
        }
        return null;
    }
    
    /**
     * 处理提醒触发
     * 由ReminderBroadcastReceiver调用
     */
    public void handleReminderTriggered(String reminderId, String message) {
        long currentTime = System.currentTimeMillis();
        String currentTimeStr = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault()).format(new java.util.Date(currentTime));

        Log.i(TAG, "========== 提醒触发 ==========");
        Log.i(TAG, "触发时间: " + currentTime + " (" + currentTimeStr + ")");
        Log.i(TAG, "提醒ID: " + reminderId);
        Log.i(TAG, "提醒消息: " + message);

        Reminder reminder = findReminderById(reminderId);
        if (reminder == null) {
            Log.e(TAG, "❌ 未找到提醒: " + reminderId);
            Log.e(TAG, "当前提醒列表数量: " + reminders.size());
            for (Reminder r : reminders) {
                Log.e(TAG, "  - 提醒ID: " + r.getId() + ", 消息: " + r.getMessage());
            }
            return;
        }

        Log.i(TAG, "找到提醒对象: " + reminder.toString());
        Log.i(TAG, "原定触发时间: " + reminder.getTriggerTime() + " (" + new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault()).format(new java.util.Date(reminder.getTriggerTime())) + ")");
        Log.i(TAG, "实际延迟: " + (currentTime - reminder.getTriggerTime()) + " 毫秒");

        // 优先使用RTC TTS（如果在聊天室中）
        if (ttsMessageSender != null) {
            Log.i(TAG, "✅ 检测到在RTC聊天室中，使用RTC TTS发送提醒（三次，每次间隔3秒）");
            sendTTSMessageMultipleTimes(message, 3, 3000);
        }
        // 如果不在聊天室，使用离线TTS
        else if (offlineTTSService != null) {
            Log.i(TAG, "✅ 不在RTC聊天室中，使用离线TTS播报提醒（三次，每次间隔3秒）");
            playReminderWithOfflineTTS(message, 3, 3000);
        }
        // 两者都不可用
        else {
            Log.e(TAG, "❌ 离线TTS和RTC TTS都未设置，无法播放提醒！");
        }

        // 标记为已触发
        reminder.setTriggered(true);
        Log.i(TAG, "提醒已标记为已触发");

        // 如果是重复提醒，重新调度下一次
        if (reminder.isRepeating()) {
            Log.i(TAG, "这是重复提醒，计算下一次触发时间...");
            Log.i(TAG, "重复间隔: " + reminder.getRepeatInterval() + " 毫秒");
            long nextTime = reminder.getNextTriggerTime();
            String nextTimeStr = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault()).format(new java.util.Date(nextTime));

            reminder.setTriggerTime(nextTime);
            reminder.setTriggered(false);

            Log.i(TAG, "下一次触发时间: " + nextTime + " (" + nextTimeStr + ")");
            Log.i(TAG, "距离下次触发: " + (nextTime - currentTime) / 1000 + " 秒");
            Log.i(TAG, "重新调度提醒到AlarmManager...");

            scheduler.scheduleReminder(reminder);
        } else {
            // 一次性提醒，从列表中移除
            Log.i(TAG, "这是一次性提醒，从列表中移除");
            reminders.remove(reminder);
            Log.i(TAG, "移除后提醒列表数量: " + reminders.size());
        }

        // 保存
        Log.i(TAG, "保存提醒状态到持久化存储...");
        saveReminders();

        Log.i(TAG, "✅ 提醒处理完成");
        Log.i(TAG, "==========================================");
    }

    /**
     * 使用离线TTS播报提醒多次
     * @param message 消息内容
     * @param times 播报次数
     * @param intervalMillis 间隔时间（毫秒）
     */
    private void playReminderWithOfflineTTS(final String message, final int times, final long intervalMillis) {
        Log.i(TAG, "启动离线TTS播报线程，准备播报 " + times + " 次，间隔 " + intervalMillis + " 毫秒");

        new Thread(() -> {
            long threadStartTime = System.currentTimeMillis();
            Log.i(TAG, "[离线TTS线程] 线程启动时间: " + new java.text.SimpleDateFormat("HH:mm:ss.SSS", java.util.Locale.getDefault()).format(new java.util.Date(threadStartTime)));

            for (int i = 0; i < times; i++) {
                final int currentTime = i + 1;
                long playTime = System.currentTimeMillis();
                String playTimeStr = new java.text.SimpleDateFormat("HH:mm:ss.SSS", java.util.Locale.getDefault()).format(new java.util.Date(playTime));

                Log.i(TAG, "[离线TTS线程] 播报第 " + currentTime + "/" + times + " 次提醒，时间: " + playTimeStr);

                if (offlineTTSService != null) {
                    try {
                        // 使用CountDownLatch等待播放完成
                        final java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(1);

                        offlineTTSService.speak(message, new Runnable() {
                            @Override
                            public void run() {
                                Log.i(TAG, "[离线TTS线程] 第 " + currentTime + " 次播报完成");
                                latch.countDown();  // 通知播放完成
                            }
                        });

                        Log.i(TAG, "[离线TTS线程] 第 " + currentTime + " 次播报已启动，等待播放完成...");

                        // 等待播放完成（最多等待30秒，避免无限等待）
                        boolean completed = latch.await(30, java.util.concurrent.TimeUnit.SECONDS);
                        if (!completed) {
                            Log.w(TAG, "[离线TTS线程] 第 " + currentTime + " 次播报超时（30秒）");
                        }

                    } catch (Exception e) {
                        Log.e(TAG, "[离线TTS线程] 第 " + currentTime + " 次播报失败", e);
                    }
                } else {
                    Log.e(TAG, "[离线TTS线程] 离线TTS服务为null，无法播报第 " + currentTime + " 次");
                }

                // 如果不是最后一次，等待间隔时间
                if (i < times - 1) {
                    try {
                        Log.i(TAG, "[离线TTS线程] 等待 " + intervalMillis + " 毫秒后播报下一次...");
                        Thread.sleep(intervalMillis);
                    } catch (InterruptedException e) {
                        Log.e(TAG, "[离线TTS线程] 等待被中断", e);
                        break;
                    }
                }
            }

            long threadEndTime = System.currentTimeMillis();
            long totalDuration = threadEndTime - threadStartTime;
            Log.i(TAG, "[离线TTS线程] ✅ 离线TTS提醒播报完成，共播报 " + times + " 次，总耗时: " + totalDuration + " 毫秒");
        }).start();
    }

    /**
     * 发送TTS消息多次，每次间隔指定时间（使用RTC TTS）
     * @param message 消息内容
     * @param times 发送次数
     * @param intervalMillis 间隔时间（毫秒）
     */
    private void sendTTSMessageMultipleTimes(final String message, final int times, final long intervalMillis) {
        Log.i(TAG, "启动RTC TTS发送线程，准备发送 " + times + " 次，间隔 " + intervalMillis + " 毫秒");

        new Thread(() -> {
            long threadStartTime = System.currentTimeMillis();
            Log.i(TAG, "[RTC TTS线程] 线程启动时间: " + new java.text.SimpleDateFormat("HH:mm:ss.SSS", java.util.Locale.getDefault()).format(new java.util.Date(threadStartTime)));

            for (int i = 0; i < times; i++) {
                final int currentTime = i + 1;
                long sendTime = System.currentTimeMillis();
                String sendTimeStr = new java.text.SimpleDateFormat("HH:mm:ss.SSS", java.util.Locale.getDefault()).format(new java.util.Date(sendTime));

                Log.i(TAG, "[RTC TTS线程] 发送第 " + currentTime + "/" + times + " 次TTS提醒，时间: " + sendTimeStr);

                if (ttsMessageSender != null) {
                    try {
                        ttsMessageSender.sendTTSMessage(message, 1); // 高优先级
                        Log.i(TAG, "[RTC TTS线程] 第 " + currentTime + " 次发送成功");
                    } catch (Exception e) {
                        Log.e(TAG, "[RTC TTS线程] 第 " + currentTime + " 次发送失败", e);
                    }
                } else {
                    Log.e(TAG, "[RTC TTS线程] TTS发送器为null，无法发送第 " + currentTime + " 次");
                }

                // 如果不是最后一次，等待间隔时间
                if (i < times - 1) {
                    try {
                        Log.i(TAG, "[RTC TTS线程] 等待 " + intervalMillis + " 毫秒后发送下一次...");
                        Thread.sleep(intervalMillis);
                    } catch (InterruptedException e) {
                        Log.e(TAG, "[RTC TTS线程] 等待被中断", e);
                        break;
                    }
                }
            }

            long threadEndTime = System.currentTimeMillis();
            long totalDuration = threadEndTime - threadStartTime;
            Log.i(TAG, "[RTC TTS线程] ✅ RTC TTS提醒发送完成，共发送 " + times + " 次，总耗时: " + totalDuration + " 毫秒");
        }).start();
    }
    
    /**
     * 保存提醒到持久化存储
     */
    private void saveReminders() {
        try {
            String json = gson.toJson(reminders);
            prefs.edit().putString(KEY_REMINDERS, json).apply();
            Log.i(TAG, "提醒已保存，共 " + reminders.size() + " 条");
        } catch (Exception e) {
            Log.e(TAG, "保存提醒失败", e);
        }
    }
    
    /**
     * 从持久化存储加载提醒
     */
    private void loadReminders() {
        try {
            String json = prefs.getString(KEY_REMINDERS, null);
            if (json != null) {
                Type type = new TypeToken<List<Reminder>>(){}.getType();
                List<Reminder> loaded = gson.fromJson(json, type);
                if (loaded != null) {
                    reminders.addAll(loaded);
                    Log.i(TAG, "加载提醒成功，共 " + reminders.size() + " 条");
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "加载提醒失败", e);
        }
    }
    
    /**
     * 重新调度所有提醒
     */
    private void rescheduleAllReminders() {
        Log.i(TAG, "重新调度所有提醒...");
        long now = System.currentTimeMillis();
        
        for (Reminder reminder : new ArrayList<>(reminders)) {
            long nextTime = reminder.getNextTriggerTime();
            if (nextTime > now) {
                scheduler.scheduleReminder(reminder);
            } else if (!reminder.isRepeating()) {
                // 过期的一次性提醒，移除
                reminders.remove(reminder);
            }
        }
        
        saveReminders();
        Log.i(TAG, "重新调度完成");
    }
    
    /**
     * 清空所有提醒
     */
    public void clearAllReminders() {
        Log.i(TAG, "清空所有提醒");
        
        for (Reminder reminder : new ArrayList<>(reminders)) {
            scheduler.cancelReminder(reminder);
        }
        
        reminders.clear();
        saveReminders();
        
        Log.i(TAG, "✅ 所有提醒已清空");
    }
}

