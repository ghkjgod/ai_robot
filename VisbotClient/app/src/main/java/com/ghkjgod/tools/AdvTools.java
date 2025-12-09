package com.ghkjgod.tools;

import android.content.Context;
import android.media.AudioManager;
import android.util.Log;

import com.ghkjgod.service.ActionService;
import com.ghkjgod.service.CameraService;
import com.ghkjgod.service.EmotionService;
import com.ghkjgod.service.FunctionCall;
import com.ghkjgod.service.OfflineTTSService;
import com.ghkjgod.service.RtcService;
import com.ghkjgod.service.TosService;
import com.ghkjgod.service.VisionService;
import com.ghkjgod.service.reminder.ReminderService;
import com.ghkjgod.service.reminder.Reminder;

import java.util.Calendar;
import java.util.List;

/**
 * 进阶工具类
 * 提供表情、提醒、视觉理解、音量控制、聊天控制等高级工具函数
 */
public class AdvTools {
    private static final String TAG = "AdvTools";

    private TTSMessageSender ttsMessageSender;  // TTS 消息发送器
    private CameraPreviewCallback cameraPreviewCallback;  // 相机预览回调
    private RtcService rtcService;  // RTC服务（用于暂停/恢复音频采集）
    private ActionService actionService;  // 动作服务
    private EmotionService emotionService;  // 表情服务
    private ReminderService reminderService;  // 提醒服务
    private CameraService cameraService;  // 相机服务
    private OfflineTTSService offlineTTSService;  // 离线TTS服务
    private TosService tosService;  // TOS对象存储服务
    private VisionService visionService;  // Vision图片理解服务
    private Context context;  // 上下文
    private int takePictureCallCount = 0;  // 拍照调用计数器（用于调试）

    /**
     * TTS 消息发送器接口
     */
    public interface TTSMessageSender {
        /**
         * 发送 TTS 消息
         * @param content 消息内容
         * @param interruptMode 优先级模式（1-高，2-中，3-低）
         */
        void sendTTSMessage(String content, int interruptMode);
    }

    /**
     * UpdateVoiceChat 消息发送器接口
     */
    public interface UpdateVoiceChatSender {
        /**
         * 通过 UpdateVoiceChat 发送图片URL
         * @param imageUrls 图片URL数组
         * @param groupId 图片组ID
         * @param message 关联的文本问题
         * @param interruptMode 中断模式（1-打断，0-不打断）
         */
        void sendImageUrls(String[] imageUrls, int groupId, String message, int interruptMode);
    }

    /**
     * 相机预览显示接口
     */
    public interface CameraPreviewCallback {
        /**
         * 显示拍照预览
         * @param previewBitmap 预览图片
         * @param durationMs 显示时长（毫秒）
         */
        void showCameraPreview(android.graphics.Bitmap previewBitmap, int durationMs);
    }

    /**
     * 结束聊天回调接口
     */
    public interface EndChatCallback {
        void onEndChat();
    }

    private EndChatCallback endChatCallback;

    /**
     * 设置 TTS 消息发送器
     */
    public void setTTSMessageSender(TTSMessageSender sender) {
        this.ttsMessageSender = sender;

        // 如果 ReminderService 已经初始化，更新它的 TTS 发送器
        if (this.reminderService != null) {
            if (sender != null) {
                // 设置新的发送器
                this.reminderService.setTTSMessageSender(new ReminderService.TTSMessageSender() {
                    @Override
                    public void sendTTSMessage(String content, int interruptMode) {
                        AdvTools.this.ttsMessageSender.sendTTSMessage(content, interruptMode);
                    }
                });
            } else {
                // 清除发送器
                this.reminderService.setTTSMessageSender(null);
            }
        }
    }

    /**
     * 设置相机预览回调
     */
    public void setCameraPreviewCallback(CameraPreviewCallback callback) {
        this.cameraPreviewCallback = callback;
    }

    /**
     * 设置 RTC 服务（用于暂停/恢复音频采集）
     */
    public void setRtcService(RtcService rtcService) {
        this.rtcService = rtcService;
    }

    /**
     * 设置 TOS 对象存储服务
     */
    public void setTosService(TosService tosService) {
        this.tosService = tosService;
    }

    /**
     * 设置 Vision 图片理解服务
     */
    public void setVisionService(VisionService visionService) {
        this.visionService = visionService;
    }

    /**
     * 设置动作服务
     */
    public void setActionService(ActionService actionService) {
        this.actionService = actionService;
    }

    /**
     * 设置表情服务
     */
    public void setEmotionService(EmotionService emotionService) {
        this.emotionService = emotionService;
    }

    /**
     * 设置上下文（用于初始化ReminderService和CameraService）
     */
    public void setContext(Context context) {
        this.context = context;
        // 初始化提醒服务
        if (this.reminderService == null && context != null) {
            this.reminderService = ReminderService.getInstance(context);
            // 设置TTS发送器
            if (this.ttsMessageSender != null) {
                this.reminderService.setTTSMessageSender(new ReminderService.TTSMessageSender() {
                    @Override
                    public void sendTTSMessage(String content, int interruptMode) {
                        AdvTools.this.ttsMessageSender.sendTTSMessage(content, interruptMode);
                    }
                });
            }
            // 设置离线TTS服务
            if (this.offlineTTSService != null) {
                this.reminderService.setOfflineTTSService(this.offlineTTSService);
            }
        }
        // 初始化相机服务
        if (this.cameraService == null && context != null) {
            this.cameraService = CameraService.getInstance(context);
        }
    }

    /**
     * 设置提醒服务
     */
    public void setReminderService(ReminderService reminderService) {
        this.reminderService = reminderService;
    }

    /**
     * 设置离线TTS服务（用于提醒播报）
     */
    public void setOfflineTTSService(OfflineTTSService offlineTTSService) {
        this.offlineTTSService = offlineTTSService;
        Log.i(TAG, "离线TTS服务已设置到AdvTools");

        // 如果 ReminderService 已经初始化，也设置它的离线TTS服务
        if (this.reminderService != null && offlineTTSService != null) {
            this.reminderService.setOfflineTTSService(offlineTTSService);
            Log.i(TAG, "离线TTS服务已设置到ReminderService");
        }
    }

    /**
     * 设置结束聊天回调
     */
    public void setEndChatCallback(EndChatCallback callback) {
        this.endChatCallback = callback;
    }

    // ==================== 语音记事本工具 ====================

    /**
     * 获取当前时间
     * 让LLM知道当前的精确时间，以便计算延迟
     */
    @FunctionCall(
        description = "获取当前日期时间（年月日时分秒星期）",
        notifyLLM = true
    )
    public String getCurrentTime() {
        Log.i(TAG, "获取当前时间");

        Calendar now = Calendar.getInstance();
        long timestamp = now.getTimeInMillis();

        int year = now.get(Calendar.YEAR);
        int month = now.get(Calendar.MONTH) + 1;  // Calendar.MONTH 从0开始
        int day = now.get(Calendar.DAY_OF_MONTH);
        int hour = now.get(Calendar.HOUR_OF_DAY);
        int minute = now.get(Calendar.MINUTE);
        int second = now.get(Calendar.SECOND);
        int dayOfWeek = now.get(Calendar.DAY_OF_WEEK);

        String[] weekDays = {"星期日", "星期一", "星期二", "星期三", "星期四", "星期五", "星期六"};
        String weekDayName = weekDays[dayOfWeek - 1];

        String result = String.format(
            "当前时间信息：\n" +
            "时间戳：%d\n" +
            "日期时间：%04d-%02d-%02d %02d:%02d:%02d\n" +
            "年：%d\n" +
            "月：%d\n" +
            "日：%d\n" +
            "时：%d\n" +
            "分：%d\n" +
            "秒：%d\n" +
            "星期：%s",
            timestamp, year, month, day, hour, minute, second,
            year, month, day, hour, minute, second, weekDayName
        );

        Log.i(TAG, result);
        return result;
    }


    /**
     * 创建提醒（按具体日期时间）
     * 传入具体的年月日时分秒来创建提醒
     */
    /**
     * 创建提醒（按具体日期时间）
     * 传入时间字符串来创建提醒，支持重复提醒
     */
    @FunctionCall(
        description = "创建定时语音提醒。支持ONCE/DAILY/WEEKLY/MONTHLY重复。使用前建议先调用getCurrentTime获取当前时间",
        paramDescriptions = {
            "提醒内容",
            "时间格式：ONCE='yyyy-MM-dd HH:mm'，DAILY='HH:mm'，WEEKLY='周几 HH:mm'，MONTHLY='dd HH:mm'",
            "重复类型：ONCE/DAILY/WEEKLY/MONTHLY，默认ONCE"
        },
        requiredParams = {"message", "datetime"},
        notifyLLM = true
    )
    public String createReminderByDateTime(String message, String datetime, String repeatType) {
        Log.i(TAG, "========== 创建提醒（按日期时间） ==========");
        Log.i(TAG, "提醒全容: " + message);
        Log.i(TAG, "时间字符串: " + datetime);
        Log.i(TAG, "重复类型: " + repeatType);

        if (reminderService == null) {
            Log.e(TAG, "❌ ReminderService 未初始化");
            return "错误：提醒服务未初始化";
        }

        // 处理默认值
        if (repeatType == null || repeatType.trim().isEmpty()) {
            repeatType = "ONCE";
        }
        repeatType = repeatType.toUpperCase().trim();

        // 验证重复类型
        if (!repeatType.equals("ONCE") && !repeatType.equals("DAILY") && 
            !repeatType.equals("WEEKLY") && !repeatType.equals("MONTHLY")) {
            Log.e(TAG, "❌ 无效的重复类型: " + repeatType);
            return "错误：无效的重复类型'" + repeatType + "'，请使用ONCE、DAILY、WEEKLY或MONTHLY";
        }

        // 解析时间字符串
        long targetTime;
        Calendar now = Calendar.getInstance();
        
        try {
            if ("ONCE".equals(repeatType)) {
                // 一次性提醒：需要完整日期 "yyyy-MM-dd HH:mm" 或 "yyyy-MM-dd HH:mm:ss"
                java.text.SimpleDateFormat sdf;
                if (datetime.length() == 19) {
                    sdf = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault());
                } else if (datetime.length() == 16) {
                    sdf = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.getDefault());
                } else {
                    return "错误：一次性提醒需要完整日期时间，格式为'yyyy-MM-dd HH:mm'，例如'2025-11-21 08:30'";
                }
                sdf.setLenient(false);
                targetTime = sdf.parse(datetime).getTime();
                
            } else if ("DAILY".equals(repeatType)) {
                // 每天重复：只需要时间 "HH:mm" 或 "HH:mm:ss"
                String[] parts = datetime.split(":");
                if (parts.length < 2) {
                    return "错误：每天重复需要时间格式'HH:mm'，例如'08:30'";
                }
                int hour = Integer.parseInt(parts[0]);
                int minute = Integer.parseInt(parts[1]);
                int second = parts.length > 2 ? Integer.parseInt(parts[2]) : 0;
                
                if (hour < 0 || hour > 23 || minute < 0 || minute > 59 || second < 0 || second > 59) {
                    return "错误：时间范围无效，小时为0-23，分钟和秒为0-59";
                }
                
                now.set(Calendar.HOUR_OF_DAY, hour);
                now.set(Calendar.MINUTE, minute);
                now.set(Calendar.SECOND, second);
                now.set(Calendar.MILLISECOND, 0);
                targetTime = now.getTimeInMillis();
                
                // 如果设置的时间已经过了，就设置到明天
                if (targetTime <= System.currentTimeMillis()) {
                    now.add(Calendar.DAY_OF_MONTH, 1);
                    targetTime = now.getTimeInMillis();
                }
                
            } else if ("WEEKLY".equals(repeatType)) {
                // 每周重复：需要星期几和时间 "周几 HH:mm"
                String[] parts = datetime.split("\\s+");
                if (parts.length < 2) {
                    return "错误：每周重复需要'周几 HH:mm'格式，例如'周一 08:30'";
                }
                
                // 解析星期几
                int dayOfWeek;
                String weekDay = parts[0];
                if (weekDay.equals("周一") || weekDay.equals("星期一")) dayOfWeek = Calendar.MONDAY;
                else if (weekDay.equals("周二") || weekDay.equals("星期二")) dayOfWeek = Calendar.TUESDAY;
                else if (weekDay.equals("周三") || weekDay.equals("星期三")) dayOfWeek = Calendar.WEDNESDAY;
                else if (weekDay.equals("周四") || weekDay.equals("星期四")) dayOfWeek = Calendar.THURSDAY;
                else if (weekDay.equals("周五") || weekDay.equals("星期五")) dayOfWeek = Calendar.FRIDAY;
                else if (weekDay.equals("周六") || weekDay.equals("星期六")) dayOfWeek = Calendar.SATURDAY;
                else if (weekDay.equals("周日") || weekDay.equals("周天") || weekDay.equals("星期日") || weekDay.equals("星期天")) dayOfWeek = Calendar.SUNDAY;
                else {
                    return "错误：无效的星期格式'" + weekDay + "'，请使用'周一'至'周日'或'星期一'至'星期日'";
                }
                
                // 解析时间
                String[] timeParts = parts[1].split(":");
                if (timeParts.length < 2) {
                    return "错误：时间格式错误，需要'HH:mm'格式";
                }
                int hour = Integer.parseInt(timeParts[0]);
                int minute = Integer.parseInt(timeParts[1]);
                int second = timeParts.length > 2 ? Integer.parseInt(timeParts[2]) : 0;
                
                if (hour < 0 || hour > 23 || minute < 0 || minute > 59 || second < 0 || second > 59) {
                    return "错误：时间范围无效，小时为0-23，分钟和秒为0-59";
                }
                
                now.set(Calendar.DAY_OF_WEEK, dayOfWeek);
                now.set(Calendar.HOUR_OF_DAY, hour);
                now.set(Calendar.MINUTE, minute);
                now.set(Calendar.SECOND, second);
                now.set(Calendar.MILLISECOND, 0);
                targetTime = now.getTimeInMillis();
                
                // 如果设置的时间已经过了，就设置到下周
                if (targetTime <= System.currentTimeMillis()) {
                    now.add(Calendar.WEEK_OF_YEAR, 1);
                    targetTime = now.getTimeInMillis();
                }
                
            } else {  // MONTHLY
                // 每月重复：需要日期和时间 "dd HH:mm"
                String[] parts = datetime.split("\\s+");
                if (parts.length < 2) {
                    return "错误：每月重复需要'dd HH:mm'格式，例如'15 08:30'表示每月15号";
                }
                
                int day = Integer.parseInt(parts[0]);
                if (day < 1 || day > 31) {
                    return "错误：日期必须在1-31之间";
                }
                
                // 解析时间
                String[] timeParts = parts[1].split(":");
                if (timeParts.length < 2) {
                    return "错误：时间格式错误，需要'HH:mm'格式";
                }
                int hour = Integer.parseInt(timeParts[0]);
                int minute = Integer.parseInt(timeParts[1]);
                int second = timeParts.length > 2 ? Integer.parseInt(timeParts[2]) : 0;
                
                if (hour < 0 || hour > 23 || minute < 0 || minute > 59 || second < 0 || second > 59) {
                    return "错误：时间范围无效，小时为0-23，分钟和秒为0-59";
                }
                
                now.set(Calendar.DAY_OF_MONTH, day);
                now.set(Calendar.HOUR_OF_DAY, hour);
                now.set(Calendar.MINUTE, minute);
                now.set(Calendar.SECOND, second);
                now.set(Calendar.MILLISECOND, 0);
                targetTime = now.getTimeInMillis();
                
                // 如果设置的时间已经过了，就设置到下月
                if (targetTime <= System.currentTimeMillis()) {
                    now.add(Calendar.MONTH, 1);
                    targetTime = now.getTimeInMillis();
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "❌ 时间解析失败: " + datetime, e);
            return "错误：时间格式无效'" + datetime + "'，" + e.getMessage();
        }

        long currentTime = System.currentTimeMillis();
        String targetTimeStr = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault()).format(new java.util.Date(targetTime));
        String currentTimeStr = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault()).format(new java.util.Date(currentTime));

        Log.i(TAG, "当前时间: " + currentTime + " (" + currentTimeStr + ")");
        Log.i(TAG, "目标时间: " + targetTime + " (" + targetTimeStr + ")");

        // 验证一次性提醒的时间不能是过去
        if ("ONCE".equals(repeatType) && targetTime <= currentTime) {
            Log.e(TAG, "❌ 目标时间不能是过去的时间（一次性提醒）");
            return "错误：提醒时间不能设置在过去（" + targetTimeStr + "已经过去了）";
        }

        // 确定重复类型和间隔
        Reminder.ReminderType type;
        long repeatIntervalMillis;
        if ("DAILY".equals(repeatType)) {
            type = Reminder.ReminderType.DAILY;
            repeatIntervalMillis = 86400000L;  // 1天
            Log.i(TAG, "提醒类型: 每天重复");
        } else if ("WEEKLY".equals(repeatType)) {
            type = Reminder.ReminderType.WEEKLY;
            repeatIntervalMillis = 604800000L;  // 1周
            Log.i(TAG, "提醒类型: 每周重复");
        } else if ("MONTHLY".equals(repeatType)) {
            type = Reminder.ReminderType.MONTHLY;
            repeatIntervalMillis = 2592000000L;  // 30天（近似值）
            Log.i(TAG, "提醒类型: 每月重复");
        } else {
            type = Reminder.ReminderType.ONCE;
            repeatIntervalMillis = 0;
            Log.i(TAG, "提醒类型: 一次性");
        }

        // 创建提醒
        Log.i(TAG, "调用ReminderService.createReminder...");
        String reminderId = reminderService.createReminder(message, targetTime, type, repeatIntervalMillis);
        Log.i(TAG, "ReminderService返回提醒ID: " + reminderId);

        // 格式化时间信息
        long timeDiff = targetTime - currentTime;
        String timeInfo = timeDiff > 0 ? formatTimeDiff(timeDiff) : "立即";
        String typeInfo = type == Reminder.ReminderType.ONCE ? "一次性" :
                         type == Reminder.ReminderType.DAILY ? "每天重复" : 
                         type == Reminder.ReminderType.WEEKLY ? "每周重复" : "每月重复";

        String result = "已成功创建提醒！\n" +
                "提醒内容：" + message + "\n" +
                "提醒时间：" + targetTimeStr + " (" + timeInfo + ")\n" +
                "提醒类型：" + typeInfo + "\n" +
                "提醒ID：" + reminderId;

        Log.i(TAG, "✅ 提醒创建完成");
        Log.i(TAG, result);
        return result;
    }

    /**
     * 创建提醒
     * 接收精确的延迟秒数和重复类型，由LLM负责计算
     */
    @FunctionCall(
        description = "创建定时语音提醒（精确延迟秒数）。使用前必须先调用getCurrentTime获取当前时间来计算延迟",
        paramDescriptions = {
            "提醒内容",
            "延迟秒数",
            "重复类型：ONCE/DAILY/WEEKLY",
            "重复间隔秒数：ONCE=0，DAILY=86400，WEEKLY=604800"
        },
        requiredParams = {"message", "delaySeconds", "repeatType", "repeatIntervalSeconds"},
        notifyLLM = true
    )
    public String createReminder(String message, long delaySeconds, String repeatType, long repeatIntervalSeconds) {
        long currentTime = System.currentTimeMillis();
        String currentTimeStr = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault()).format(new java.util.Date(currentTime));

        Log.i(TAG, "========== 创建提醒（AdvTools） ==========");
        Log.i(TAG, "当前时间: " + currentTime + " (" + currentTimeStr + ")");
        Log.i(TAG, "提醒内容: " + message);
        Log.i(TAG, "延迟秒数: " + delaySeconds);
        Log.i(TAG, "重复类型: " + repeatType);
        Log.i(TAG, "重复间隔秒数: " + repeatIntervalSeconds);

        if (reminderService == null) {
            Log.e(TAG, "❌ ReminderService 未初始化");
            return "错误：提醒服务未初始化";
        }

        // 验证参数
        if (delaySeconds <= 0) {
            Log.e(TAG, "❌ 延迟秒数必须大于0，实际值: " + delaySeconds);
            return "错误：延迟秒数必须大于0";
        }

        // 解析重复类型
        Reminder.ReminderType type;
        try {
            type = Reminder.ReminderType.valueOf(repeatType.toUpperCase());
            Log.i(TAG, "重复类型解析成功: " + type);
        } catch (IllegalArgumentException e) {
            Log.e(TAG, "❌ 无效的重复类型: " + repeatType, e);
            return "错误：无效的重复类型'" + repeatType + "'，请使用ONCE、DAILY、WEEKLY或MONTHLY";
        }

        // 计算触发时间
        long triggerTime = currentTime + (delaySeconds * 1000);
        String triggerTimeStr = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault()).format(new java.util.Date(triggerTime));

        Log.i(TAG, "计算触发时间: " + triggerTime + " (" + triggerTimeStr + ")");

        // 将重复间隔从秒转换为毫秒
        long repeatIntervalMillis = repeatIntervalSeconds * 1000;
        Log.i(TAG, "重复间隔(毫秒): " + repeatIntervalMillis);

        // 创建提醒
        Log.i(TAG, "调用ReminderService.createReminder...");
        String reminderId = reminderService.createReminder(message, triggerTime, type, repeatIntervalMillis);
        Log.i(TAG, "ReminderService返回提醒ID: " + reminderId);

        // 格式化时间信息
        String timeInfo = formatTimeDiff(delaySeconds * 1000);
        String typeInfo = type == Reminder.ReminderType.ONCE ? "一次性" :
                         type == Reminder.ReminderType.DAILY ? "每天重复" : 
                         type == Reminder.ReminderType.WEEKLY ? "每周重复" : 
                         type == Reminder.ReminderType.MONTHLY ? "每月重复" : "自定义重复";

        String result = "已成功创建提醒！\n" +
                "提醒内容：" + message + "\n" +
                "提醒时间：" + timeInfo + "\n" +
                "提醒类型：" + typeInfo + "\n" +
                "提醒ID：" + reminderId;

        Log.i(TAG, "✅ 提醒创建完成");
        Log.i(TAG, result);
        return result;
    }

    /**
     * 查询所有提醒
     */
    @FunctionCall(
        description = "查询所有提醒列表",
        notifyLLM = true
    )
    public String listReminders() {
        Log.i(TAG, "查询所有提醒");

        if (reminderService == null) {
            Log.e(TAG, "ReminderService 未初始化");
            return "错误：提醒服务未初始化";
        }

        List<Reminder> reminders = reminderService.getAllReminders();

        if (reminders.isEmpty()) {
            return "当前没有任何提醒";
        }

        StringBuilder sb = new StringBuilder();
        sb.append("当前共有 ").append(reminders.size()).append(" 个提醒：\n\n");

        for (int i = 0; i < reminders.size(); i++) {
            Reminder reminder = reminders.get(i);
            long timeDiff = reminder.getNextTriggerTime() - System.currentTimeMillis();
            String timeInfo = formatTimeDiff(timeDiff);

            sb.append(i + 1).append(". ").append(reminder.getMessage()).append("\n");
            sb.append("   时间：").append(timeInfo).append("\n");
            sb.append("   类型：").append(
                reminder.getType() == Reminder.ReminderType.ONCE ? "一次性" :
                reminder.getType() == Reminder.ReminderType.DAILY ? "每天重复" : 
                reminder.getType() == Reminder.ReminderType.WEEKLY ? "每周重复" :
                reminder.getType() == Reminder.ReminderType.MONTHLY ? "每月重复" : "自定义重复"
            ).append("\n\n");
        }

        return sb.toString();
    }

    /**
     * 删除提醒
     */
    @FunctionCall(
        description = "删除指定提醒",
        paramDescriptions = {"提醒ID"},
        requiredParams = {"reminderId"},
        notifyLLM = true
    )
    public String deleteReminder(String reminderId) {
        Log.i(TAG, "删除提醒: " + reminderId);

        if (reminderService == null) {
            Log.e(TAG, "ReminderService 未初始化");
            return "错误：提醒服务未初始化";
        }

        boolean success = reminderService.deleteReminder(reminderId);

        if (success) {
            return "提醒已成功删除";
        } else {
            return "删除失败：未找到该提醒";
        }
    }

    /**
     * 清空所有提醒
     */
    @FunctionCall(
        description = "清空所有提醒",
        notifyLLM = true
    )
    public String clearAllReminders() {
        Log.i(TAG, "清空所有提醒");

        if (reminderService == null) {
            Log.e(TAG, "ReminderService 未初始化");
            return "错误：提醒服务未初始化";
        }

        reminderService.clearAllReminders();
        return "所有提醒已清空";
    }

    /**
     * 格式化时间差
     */
    private String formatTimeDiff(long milliseconds) {
        if (milliseconds < 0) {
            return "已过期";
        }

        long seconds = milliseconds / 1000;
        long minutes = seconds / 60;
        long hours = minutes / 60;
        long days = hours / 24;

        if (days > 0) {
            return days + "天" + (hours % 24) + "小时后";
        } else if (hours > 0) {
            return hours + "小时" + (minutes % 60) + "分钟后";
        } else if (minutes > 0) {
            return minutes + "分钟后";
        } else {
            return seconds + "秒后";
        }
    }

    // ==================== 视觉理解工具 ====================

    /**
     * 拍照并发送图片给Vision AI分析
     * @param question 关于图片的问题
     */
    @FunctionCall(
        description = "拍照并用Vision AI识别。自动拍照上传分析（约3秒），等待结果后回答用户",
        paramDescriptions = {"关于图片的问题"},
        requiredParams = {"question"},
        notifyLLM = true,
        ttsMessage = ""
    )
    public String takePictureAndAsk(String question) {
        takePictureCallCount++;
        Log.i(TAG, "========== 执行拍照并提问 ==========");
        Log.i(TAG, "🔢 调用次数: " + takePictureCallCount);
        Log.i(TAG, "问题: " + question);
        Log.i(TAG, "当前线程: " + Thread.currentThread().getName());

        // 打印调用堆栈，帮助调试重复调用问题
        if (takePictureCallCount > 1) {
            Log.w(TAG, "⚠️⚠️⚠️ 检测到重复调用！打印堆栈跟踪：");
            StackTraceElement[] stackTrace = Thread.currentThread().getStackTrace();
            for (int i = 0; i < Math.min(10, stackTrace.length); i++) {
                Log.w(TAG, "  [" + i + "] " + stackTrace[i].toString());
            }
        }

        if (cameraService == null) {
            Log.e(TAG, "CameraService 未初始化");
            return "错误：相机服务未初始化";
        }

        if (tosService == null) {
            Log.e(TAG, "TosService 未设置");
            return "错误：TOS服务未设置";
        }

        if (visionService == null) {
            Log.e(TAG, "VisionService 未设置");
            return "错误：Vision服务未设置";
        }

        // 同步暂停音频采集，避免拍照期间用户说话导致重复调用
        if (rtcService != null) {
            Log.i(TAG, "同步暂停音频采集（拍照期间）");
            rtcService.pauseAudioCaptureSync();
            Log.i(TAG, "音频采集已暂停，开始拍照");
        }

        // 使用同步方式等待最终结果
        final String[] result = new String[1];
        final Object lock = new Object();

        cameraService.takePictureWithPreview(new CameraService.CaptureCallbackWithPreview() {
            @Override
            public void onCaptureSuccess(String base64Image, android.graphics.Bitmap previewBitmap) {
                Log.i(TAG, "拍照成功，Base64长度: " + base64Image.length());

                // 显示预览（2.5秒）
                if (cameraPreviewCallback != null && previewBitmap != null) {
                    Log.i(TAG, "显示拍照预览");
                    cameraPreviewCallback.showCameraPreview(previewBitmap, 2500);
                }

                // 在后台线程中执行上传和Vision分析（利用预览的2.5秒时间）
                new Thread(() -> {
                    try {
                        // 移除 data URL 前缀（如果存在）
                        String pureBase64 = base64Image;
                        if (base64Image.startsWith("data:image/")) {
                            int commaIndex = base64Image.indexOf(',');
                            if (commaIndex != -1) {
                                pureBase64 = base64Image.substring(commaIndex + 1);
                                Log.i(TAG, "已移除data URL前缀");
                            }
                        }

                        // 生成唯一的文件名
                        String timestamp = String.valueOf(System.currentTimeMillis());
                        String key = "camera_images/image_" + timestamp + ".jpg";

                        Log.i(TAG, "开始上传图片到TOS: " + key);

                        // 上传到TOS
                        TosService.UploadResult uploadResult = tosService.uploadBase64(
                            com.ghkjgod.service.constant.ApiConstants.TOS_DEFAULT_TEST_BUCKET,
                            key,
                            pureBase64,
                            "image/jpeg"
                        );

                        if (!uploadResult.success) {
                            Log.e(TAG, "上传TOS失败: " + uploadResult.message);
                            synchronized (lock) {
                                result[0] = "上传图片失败: " + uploadResult.message;
                                lock.notify();
                            }
                            return;
                        }

                        Log.i(TAG, "图片上传成功，获取预签名URL");

                        // 获取预签名URL（有效期1小时）
                        String imageUrl = tosService.getPresignedUrl(
                            com.ghkjgod.service.constant.ApiConstants.TOS_DEFAULT_TEST_BUCKET,
                            key,
                            3600
                        );

                        if (imageUrl == null) {
                            Log.e(TAG, "获取预签名URL失败");
                            synchronized (lock) {
                                result[0] = "获取图片URL失败";
                                lock.notify();
                            }
                            return;
                        }

                        Log.i(TAG, "预签名URL获取成功，调用VisionService: " + imageUrl);

                        // 调用VisionService进行图片理解
                        java.util.List<String> imageUrls = new java.util.ArrayList<>();
                        imageUrls.add(imageUrl);

                        VisionService.VisionResult visionResult = visionService.askQuestion(question, imageUrls);

                        if (visionResult.success) {
                            Log.i(TAG, "✅ Vision分析成功");
                            Log.i(TAG, "AI回答: " + visionResult.answer);

                            synchronized (lock) {
                                // 返回Vision AI的分析结果
                                result[0] = "图片分析结果：" + visionResult.answer;
                                lock.notify();
                            }
                        } else {
                            Log.e(TAG, "Vision分析失败: " + visionResult.errorMessage);
                            synchronized (lock) {
                                result[0] = "图片分析失败: " + visionResult.errorMessage;
                                lock.notify();
                            }
                        }

                    } catch (Exception e) {
                        Log.e(TAG, "处理图片失败", e);
                        synchronized (lock) {
                            result[0] = "处理图片失败: " + e.getMessage();
                            lock.notify();
                        }
                    }
                }).start();
            }

            @Override
            public void onCaptureError(String error) {
                Log.e(TAG, "拍照失败: " + error);
                synchronized (lock) {
                    result[0] = "拍照失败: " + error;
                    lock.notify();
                }
            }
        });

        // 等待拍照和Vision分析完成（最多等待15秒）
        synchronized (lock) {
            try {
                lock.wait(30000);
            } catch (InterruptedException e) {
                Log.e(TAG, "等待分析结果被中断", e);
            }
        }

        // 同步恢复音频采集
        if (rtcService != null) {
            Log.i(TAG, "同步恢复音频采集（拍照完成）");
            rtcService.resumeAudioCaptureSync();
            Log.i(TAG, "音频采集已恢复");
        }

        return result[0] != null ? result[0] : "处理超时";
    }

    // ==================== 音量控制工具 ====================

    /**
     * 调整音量
     * @param action 调整动作："increase"(增大)、"decrease"(减小)、"max"(最大)、"min"(最小)
     */
    @FunctionCall(
        description = "调整系统音量。场景：大声点、小声点、太吵、音量调节等",
        paramDescriptions = {"动作：increase/decrease/max/min"},
        requiredParams = {"action"},
        notifyLLM = true,
        ttsMessage = "好的，已调整音量"
    )
    public boolean adjustVolume(String action) {
        Log.i(TAG, "========== 调整音量 ==========");
        Log.i(TAG, "调整动作: " + action);

        if (context == null) {
            Log.e(TAG, "Context 未设置");
            return false;
        }

        AudioManager audioManager = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        if (audioManager == null) {
            Log.e(TAG, "AudioManager 获取失败");
            return false;
        }

        int streamType = AudioManager.STREAM_MUSIC;  // 媒体音量
        int currentVolume = audioManager.getStreamVolume(streamType);
        int maxVolume = audioManager.getStreamMaxVolume(streamType);
        int newVolume = currentVolume;

        Log.i(TAG, "当前音量: " + currentVolume + "/" + maxVolume);

        switch (action.toLowerCase()) {
            case "increase":
                // 增加音量（增加2级，约20%）
                newVolume = Math.min(currentVolume + 2, maxVolume);
                Log.i(TAG, "增大音量: " + currentVolume + " -> " + newVolume);
                break;

            case "decrease":
                // 减小音量（减少2级，约20%）
                newVolume = Math.max(currentVolume - 2, 0);
                Log.i(TAG, "减小音量: " + currentVolume + " -> " + newVolume);
                break;

            case "max":
                // 最大音量
                newVolume = maxVolume;
                Log.i(TAG, "设置最大音量: " + newVolume);
                break;

            case "min":
                // 最小音量（静音）
                newVolume = 0;
                Log.i(TAG, "设置最小音量（静音）: " + newVolume);
                break;

            default:
                Log.e(TAG, "无效的调整动作: " + action);
                return false;
        }

        // 设置音量（不显示系统音量UI）
        audioManager.setStreamVolume(streamType, newVolume, 0);
        Log.i(TAG, "✅ 音量调整完成: " + currentVolume + " -> " + newVolume);

        return true;
    }

    /**
     * 获取当前音量
     */
    @FunctionCall(
        description = "获取当前系统音量（当前值和最大值）",
        notifyLLM = true
    )
    public String getVolume() {
        Log.i(TAG, "========== 查询当前音量 ==========");

        if (context == null) {
            Log.e(TAG, "Context 未设置");
            return "错误：上下文未初始化";
        }

        AudioManager audioManager = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        if (audioManager == null) {
            Log.e(TAG, "AudioManager 获取失败");
            return "错误：音频管理器获取失败";
        }

        int streamType = AudioManager.STREAM_MUSIC;
        int currentVolume = audioManager.getStreamVolume(streamType);
        int maxVolume = audioManager.getStreamMaxVolume(streamType);
        int percentage = (int) ((currentVolume * 100.0) / maxVolume);

        String result = String.format(
            "当前音量信息：\n" +
            "当前音量：%d/%d\n" +
            "百分比：%d%%\n" +
            "状态：%s",
            currentVolume, maxVolume, percentage,
            currentVolume == 0 ? "静音" : currentVolume == maxVolume ? "最大音量" : "正常"
        );

        Log.i(TAG, result);
        return result;
    }

    // ==================== 聊天控制工具 ====================

    /**
     * 结束聊天
     * 当用户表达结束聊天的意图时（如"再见"、"下次聊"、"拜拜"等），LLM会调用此工具
     */
    @FunctionCall(
        description = "结束对话。场景：再见、拜拜、下次聊、我走了等告别语",
        notifyLLM = true,
        ttsMessage = "好的，再见！"
    )
    public boolean endChat() {
        Log.i(TAG, "========== 用户请求结束聊天 ==========");

        // 通知回调
        if (endChatCallback != null) {
            endChatCallback.onEndChat();
            return true;
        } else {
            Log.e(TAG, "EndChatCallback 未设置");
            return false;
        }
    }
}



