package com.ghkjgod.utils;

import android.content.Context;
import android.os.Build;
import android.os.PowerManager;
import android.util.Log;

import java.lang.reflect.Method;

/**
 * 电源管理工具类
 * 提供重启、关机等电源管理功能
 */
public class PowerUtil {
    private static final String TAG = "PowerUtil";

    /**
     * 重启设备
     * @param context 上下文
     * @param reason 重启原因（可选，可以为 null）
     */
    public static void reboot(Context context, String reason) {
        Log.d(TAG, "invoke -> reboot, reason: " + reason);
        
        PowerManager powerManager = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
        
        if (powerManager == null) {
            Log.e(TAG, "PowerManager is null");
            return;
        }
        
        try {
            // 通过反射调用隐藏 API
            Method rebootMethod = powerManager.getClass().getMethod("reboot", String.class);
            rebootMethod.invoke(powerManager, reason);
            Log.i(TAG, "Reboot command executed successfully");
        } catch (Exception e) {
            Log.e(TAG, "reboot error", e);
            
            // 如果反射失败，尝试使用 Shell 命令（需要 Root 权限）
            try {
                Log.w(TAG, "Trying to reboot using shell command");
                Runtime.getRuntime().exec(new String[]{"su", "-c", "reboot"});
            } catch (Exception shellException) {
                Log.e(TAG, "Shell reboot also failed", shellException);
            }
        }
    }

    /**
     * 关机
     * @param context 上下文
     * @param reason 关机原因（可选，可以为 null）
     */
    public static void shutDown(Context context, String reason) {
        Log.d(TAG, "invoke -> shutDown, reason: " + reason);
        
        PowerManager powerManager = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
        
        if (powerManager == null) {
            Log.e(TAG, "PowerManager is null");
            return;
        }
        
        try {
            // 通过反射调用隐藏 API
            // shutdown(boolean confirm, String reason, boolean wait)
            Method shutdownMethod = powerManager.getClass().getMethod(
                "shutdown", 
                Boolean.TYPE, 
                String.class, 
                Boolean.TYPE
            );
            
            // 参数说明：
            // confirm: false - 不显示确认对话框
            // reason: 关机原因
            // wait: false - 不等待关机完成
            shutdownMethod.invoke(powerManager, false, reason, false);
            Log.i(TAG, "Shutdown command executed successfully");
        } catch (Exception e) {
            Log.e(TAG, "shut down error", e);
            
            // 如果反射失败，尝试使用 Shell 命令（需要 Root 权限）
            try {
                Log.w(TAG, "Trying to shutdown using shell command");
                Runtime.getRuntime().exec(new String[]{"su", "-c", "reboot -p"});
            } catch (Exception shellException) {
                Log.e(TAG, "Shell shutdown also failed", shellException);
            }
        }
    }

    /**
     * 检查屏幕是否开启
     * @param context 上下文
     * @return true 表示屏幕开启，false 表示屏幕关闭
     */
    public static boolean isScreenOn(Context context) {
        PowerManager powerManager = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
        
        if (powerManager == null) {
            Log.e(TAG, "PowerManager is null");
            return false;
        }
        
        // Android 5.0+ 使用 isInteractive()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT_WATCH) {
            return powerManager.isInteractive();
        } else {
            // Android 5.0 以下使用 isScreenOn()
            @SuppressWarnings("deprecation")
            boolean screenOn = powerManager.isScreenOn();
            return screenOn;
        }
    }

    /**
     * 唤醒屏幕
     * @param context 上下文
     */
    public static void wakeUp(Context context) {
        Log.d(TAG, "invoke -> wakeUp");
        
        PowerManager powerManager = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
        
        if (powerManager == null) {
            Log.e(TAG, "PowerManager is null");
            return;
        }
        
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT_WATCH) {
                // Android 5.0+ 使用反射调用 wakeUp
                Method wakeUpMethod = powerManager.getClass().getMethod(
                    "wakeUp", 
                    Long.TYPE
                );
                wakeUpMethod.invoke(powerManager, android.os.SystemClock.uptimeMillis());
            } else {
                // Android 5.0 以下使用反射调用旧版 API
                Method wakeUpMethod = powerManager.getClass().getMethod("wakeUp", Long.TYPE);
                wakeUpMethod.invoke(powerManager, android.os.SystemClock.uptimeMillis());
            }
            Log.i(TAG, "Screen wakeup successful");
        } catch (Exception e) {
            Log.e(TAG, "wake up error", e);
        }
    }

    /**
     * 检查是否有 Root 权限
     * @return true 表示有 Root 权限
     */
    public static boolean isRooted() {
        try {
            Process process = Runtime.getRuntime().exec("su");
            process.destroy();
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}

