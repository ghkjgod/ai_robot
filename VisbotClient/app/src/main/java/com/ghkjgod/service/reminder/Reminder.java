package com.ghkjgod.service.reminder;

import java.io.Serializable;
import java.util.UUID;

/**
 * 提醒数据模型
 */
public class Reminder implements Serializable {
    private static final long serialVersionUID = 1L;

    // 提醒ID
    private String id;
    
    // 提醒消息内容
    private String message;
    
    // 触发时间（毫秒时间戳）
    private long triggerTime;
    
    // 提醒类型
    private ReminderType type;
    
    // 重复间隔（仅用于重复提醒，单位：毫秒）
    private long repeatInterval;
    
    // 是否已触发
    private boolean triggered;
    
    // 创建时间
    private long createTime;
    
    /**
     * 提醒类型枚举
     */
    public enum ReminderType {
        ONCE,       // 一次性提醒
        DAILY,      // 每天重复
        WEEKLY,     // 每周重复
        MONTHLY,    // 每月重复
        CUSTOM      // 自定义间隔重复
    }
    
    /**
     * 构造函数
     */
    public Reminder(String message, long triggerTime, ReminderType type) {
        this.id = UUID.randomUUID().toString();
        this.message = message;
        this.triggerTime = triggerTime;
        this.type = type;
        this.triggered = false;
        this.createTime = System.currentTimeMillis();
        this.repeatInterval = 0;
    }
    
    /**
     * 构造函数（带重复间隔）
     */
    public Reminder(String message, long triggerTime, ReminderType type, long repeatInterval) {
        this(message, triggerTime, type);
        this.repeatInterval = repeatInterval;
    }
    
    // Getters and Setters
    
    public String getId() {
        return id;
    }
    
    public void setId(String id) {
        this.id = id;
    }
    
    public String getMessage() {
        return message;
    }
    
    public void setMessage(String message) {
        this.message = message;
    }
    
    public long getTriggerTime() {
        return triggerTime;
    }
    
    public void setTriggerTime(long triggerTime) {
        this.triggerTime = triggerTime;
    }
    
    public ReminderType getType() {
        return type;
    }
    
    public void setType(ReminderType type) {
        this.type = type;
    }
    
    public long getRepeatInterval() {
        return repeatInterval;
    }
    
    public void setRepeatInterval(long repeatInterval) {
        this.repeatInterval = repeatInterval;
    }
    
    public boolean isTriggered() {
        return triggered;
    }
    
    public void setTriggered(boolean triggered) {
        this.triggered = triggered;
    }
    
    public long getCreateTime() {
        return createTime;
    }
    
    public void setCreateTime(long createTime) {
        this.createTime = createTime;
    }
    
    /**
     * 是否是重复提醒
     */
    public boolean isRepeating() {
        return type != ReminderType.ONCE;
    }
    
    /**
     * 计算下一次触发时间
     * 使用repeatInterval字段来计算，更加灵活
     */
    public long getNextTriggerTime() {
        if (!isRepeating() || repeatInterval <= 0) {
            return triggerTime;
        }

        long now = System.currentTimeMillis();
        long next = triggerTime;

        // 使用repeatInterval计算下一次触发时间
        while (next <= now) {
            next += repeatInterval;
        }

        return next;
    }
    
    @Override
    public String toString() {
        return "Reminder{" +
                "id='" + id + '\'' +
                ", message='" + message + '\'' +
                ", triggerTime=" + triggerTime +
                ", type=" + type +
                ", repeatInterval=" + repeatInterval +
                ", triggered=" + triggered +
                '}';
    }
}

