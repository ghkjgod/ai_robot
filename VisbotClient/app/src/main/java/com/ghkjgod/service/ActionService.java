package com.ghkjgod.service;

import android.content.Context;
import android.util.Log;

import com.visbot.sdk.motor.MotorControllerClient;
import com.visbot.sdk.servo.ServoControllerClient;

/**
 * 动作服务 - 集成舵机和电机控制功能
 * 统一管理机器人的运动控制
 */
public class ActionService {
    private static final String TAG = "ActionService";
    
    // 控制器实例
    private ServoControllerClient servoController;
    private MotorControllerClient motorController;
    private Context context;
    
    // 单例模式
    private static ActionService instance;
    
    /**
     * 私有构造函数
     * @param context Android上下文
     */
    private ActionService(Context context) {
        this.context = context.getApplicationContext();
        initControllers();
    }
    
    /**
     * 获取ActionService单例
     * @param context Android上下文
     * @return ActionService实例
     */
    public static synchronized ActionService getInstance(Context context) {
        if (instance == null) {
            instance = new ActionService(context);
        }
        return instance;
    }
    
    /**
     * 初始化控制器
     */
    private void initControllers() {
        try {
            Log.i(TAG, "Initializing controllers...");
            
            // 初始化舵机控制器
            servoController = new ServoControllerClient(context);
            Log.i(TAG, "ServoController initialized");
            
            // 初始化电机控制器
            motorController = new MotorControllerClient(context);
            Log.i(TAG, "MotorController initialized");
            
            // 检查连接状态
            if (isConnected()) {
                Log.i(TAG, "ActionService initialized successfully");
            } else {
                Log.e(TAG, "ActionService initialization failed - controllers not connected");
            }
            
        } catch (Exception e) {
            Log.e(TAG, "Failed to initialize controllers", e);
        }
    }
    
    // ==================== 舵机控制相关方法 ====================
    
    /**
     * 旋转舵机到指定角度
     * @param servoId 舵机ID (例如: "head")
     * @param angle 目标角度 (-90 到 90 度)
     * @param speed 旋转速度 (0 到 100)
     * @return 是否成功发送命令
     */
    public boolean rotateServo(String servoId, float angle, int speed) {
        if (servoController == null) {
            Log.e(TAG, "ServoController is null");
            return false;
        }
        
        Log.i(TAG, String.format("Rotating servo %s to %.1f degrees at speed %d", servoId, angle, speed));
        return servoController.rotate(servoId, angle, speed);
    }
    
    /**
     * 舵机归中
     * @param servoId 舵机ID
     * @return 是否成功发送命令
     */
    public boolean centerServo(String servoId) {
        return rotateServo(servoId, 0.0f, 50);
    }
    
    /**
     * 获取舵机当前角度
     * @param servoId 舵机ID
     * @return 当前角度
     */
    public float getServoAngle(String servoId) {
        if (servoController == null) {
            Log.e(TAG, "ServoController is null");
            return 0.0f;
        }
        
        return servoController.getAngle(servoId);
    }
    
    /**
     * 停止舵机旋转
     * @param servoId 舵机ID
     * @return 是否成功
     */
    public boolean stopServo(String servoId) {
        if (servoController == null) {
            Log.e(TAG, "ServoController is null");
            return false;
        }
        
        return servoController.stop(servoId);
    }
    
    /**
     * 获取舵机设备列表
     * @return 设备列表JSON字符串
     */
    public String getServoDeviceList() {
        if (servoController == null) {
            Log.e(TAG, "ServoController is null");
            return null;
        }
        
        return servoController.getDeviceListJson();
    }
    
    // ==================== 电机控制相关方法 ====================
    
    /**
     * 前进
     * @param speed 移动速度 (0 到 15，正值表示前进)
     * @param duration 持续时间 (毫秒)，0表示持续移动
     * @return 是否成功发送命令
     */
    public boolean moveForward(float speed, long duration) {
        if (motorController == null) {
            Log.e(TAG, "MotorController is null");
            return false;
        }

        Log.i(TAG, String.format("Moving forward: speed=%.2f, duration=%d ms", speed, duration));
        return motorController.moveForward(speed, duration);
    }
    
    /**
     * 前进 (使用默认参数)
     * @return 是否成功发送命令
     */
    public boolean moveForward() {
        return motorController != null && motorController.moveForward();
    }
    
    /**
     * 后退
     * @param speed 移动速度 (0 到 15，正值表示后退)
     * @param duration 持续时间 (毫秒)，0表示持续移动
     * @return 是否成功发送命令
     */
    public boolean moveBackward(float speed, long duration) {
        if (motorController == null) {
            Log.e(TAG, "MotorController is null");
            return false;
        }

        Log.i(TAG, String.format("Moving backward: speed=%.2f, duration=%d ms", speed, duration));
        return motorController.moveBackward(speed, duration);
    }
    
    /**
     * 后退 (使用默认参数)
     * @return 是否成功发送命令
     */
    public boolean moveBackward() {
        return motorController != null && motorController.moveBackward();
    }
    
    /**
     * 左转
     * @param speed 转向速度 (度/秒)
     * @param angle 转向角度 (度)
     * @return 是否成功发送命令
     */
    public boolean turnLeft(float speed, float angle) {
        if (motorController == null) {
            Log.e(TAG, "MotorController is null");
            return false;
        }
        
        Log.i(TAG, String.format("Turning left: speed=%.2f deg/s, angle=%.2f deg", speed, angle));
        return motorController.turnLeft(speed, angle);
    }
    
    /**
     * 左转 (使用默认参数，转90度)
     * @return 是否成功发送命令
     */
    public boolean turnLeft() {
        return motorController != null && motorController.turnLeft();
    }
    
    /**
     * 右转
     * @param speed 转向速度 (度/秒)
     * @param angle 转向角度 (度)
     * @return 是否成功发送命令
     */
    public boolean turnRight(float speed, float angle) {
        if (motorController == null) {
            Log.e(TAG, "MotorController is null");
            return false;
        }
        
        Log.i(TAG, String.format("Turning right: speed=%.2f deg/s, angle=%.2f deg", speed, angle));
        return motorController.turnRight(speed, angle);
    }
    
    /**
     * 右转 (使用默认参数，转90度)
     * @return 是否成功发送命令
     */
    public boolean turnRight() {
        return motorController != null && motorController.turnRight();
    }
    
    /**
     * 停止所有运动
     * @return 是否成功发送命令
     */
    public boolean stopMotor() {
        if (motorController == null) {
            Log.e(TAG, "MotorController is null");
            return false;
        }
        
        Log.i(TAG, "Stopping motor");
        return motorController.stop();
    }
    
    /**
     * 自定义运动
     * @param movingSpeed 移动速度 (-15 到 15，正值前进，负值后退)
     * @param movingAngle 移动角度 (度)
     * @param turningSpeed 转向速度 (度/秒)
     * @param turningAngle 转向角度 (度)
     * @param duration 持续时间 (毫秒)
     * @return 是否成功发送命令
     */
    public boolean customMove(float movingSpeed, float movingAngle,
                             float turningSpeed, float turningAngle,
                             long duration) {
        if (motorController == null) {
            Log.e(TAG, "MotorController is null");
            return false;
        }

        return motorController.customMove(movingSpeed, movingAngle, turningSpeed, turningAngle, duration);
    }
    
    // ==================== 组合动作 ====================
    
    /**
     * 点头动作 (舵机上下摆动)
     * @return 是否成功
     */
    public boolean nodHead() {
        Log.i(TAG, "Executing nod head action");
        try {
            // 向下低头（正值表示低头）- 速度加快到150
            rotateServo("head", 20.0f, 150);
            Thread.sleep(300);

            // 向上抬头（负值表示抬头）- 速度加快到150
            rotateServo("head", -20.0f, 150);
            Thread.sleep(300);

            // 归中
            centerServo("head");

            return true;
        } catch (Exception e) {
            Log.e(TAG, "Failed to execute nod head action", e);
            return false;
        }
    }

    /**
     * 向上看 (舵机向上抬头)
     * @return 是否成功
     */
    public boolean lookUp() {
        Log.i(TAG, "Executing look up action");
        try {
            // 向上抬头到-45度（负值表示抬头）- 速度加快到150
            rotateServo("head", -45.0f, 150);
            Thread.sleep(500);

            return true;
        } catch (Exception e) {
            Log.e(TAG, "Failed to execute look up action", e);
            return false;
        }
    }

    /**
     * 俯视 (舵机向下低头)
     * @return 是否成功
     */
    public boolean lookDown() {
        Log.i(TAG, "Executing look down action");
        try {
            // 向下低头到45度（正值表示低头）- 速度加快到150
            rotateServo("head", 45.0f, 150);
            Thread.sleep(500);

            return true;
        } catch (Exception e) {
            Log.e(TAG, "Failed to execute look down action", e);
            return false;
        }
    }

    /**
     * 原地转圈 (360度旋转)
     * @param clockwise 是否顺时针
     * @return 是否成功
     */
    public boolean spinInPlace(boolean clockwise) {
        Log.i(TAG, "Executing spin in place action, clockwise: " + clockwise);

        if (clockwise) {
            // 速度加快到90度/秒
            return turnRight(90.0f, 360.0f);
        } else {
            return turnLeft(90.0f, 360.0f);
        }
    }

    /**
     * 卖萌动作1：左右摇摆
     * @return 是否成功
     */
    public boolean cuteSwing() {
        Log.i(TAG, "Executing cute swing action");
        try {
            // 左转一点 - 速度加快到60度/秒
            turnLeft(60.0f, 30.0f);
            Thread.sleep(600);

            // 右转一点
            turnRight(60.0f, 30.0f);
            Thread.sleep(600);

            // 再左转一点
            turnLeft(60.0f, 30.0f);
            Thread.sleep(600);

            // 回正
            turnRight(60.0f, 30.0f);
            Thread.sleep(600);

            return true;
        } catch (Exception e) {
            Log.e(TAG, "Failed to execute cute swing action", e);
            return false;
        }
    }

    /**
     * 卖萌动作2：前后小跳
     * @return 是否成功
     */
    public boolean cuteHop() {
        Log.i(TAG, "Executing cute hop action");
        try {
            // 前进一小步（使用速度6，范围-15到15）
            moveForward(6.0f, 800);
            Thread.sleep(900);

            // 后退一小步
            moveBackward(6.0f, 800);
            Thread.sleep(900);

            // 再前进一小步
            moveForward(6.0f, 800);
            Thread.sleep(900);

            // 后退回原位
            moveBackward(6.0f, 800);
            Thread.sleep(900);

            return true;
        } catch (Exception e) {
            Log.e(TAG, "Failed to execute cute hop action", e);
            return false;
        }
    }

    /**
     * 卖萌动作3：转圈点头组合
     * @return 是否成功
     */
    public boolean cuteSpin() {
        Log.i(TAG, "Executing cute spin action");
        try {
            // 转一小圈（加长时间，使动作更自然）
            turnRight(60.0f, 180.0f);
            Thread.sleep(3500);  // 等待转圈完成

            // 点头（先低头再抬头）- 速度加快到150
            rotateServo("head", 20.0f, 150);  // 正值=低头
            Thread.sleep(300);
            rotateServo("head", -20.0f, 150);  // 负值=抬头
            Thread.sleep(300);
            centerServo("head");

            // 转回来
            turnLeft(60.0f, 180.0f);
            Thread.sleep(3500);  // 等待转圈完成

            return true;
        } catch (Exception e) {
            Log.e(TAG, "Failed to execute cute spin action", e);
            return false;
        }
    }
    
    // ==================== 工具方法 ====================
    
    /**
     * 检查服务是否已连接
     * @return 是否已连接
     */
    public boolean isConnected() {
        boolean servoConnected = servoController != null && servoController.isConnected();
        boolean motorConnected = motorController != null && motorController.isConnected();
        
        Log.d(TAG, "Connection status - Servo: " + servoConnected + ", Motor: " + motorConnected);
        return servoConnected && motorConnected;
    }
    
    /**
     * 释放资源
     */
    public void release() {
        Log.i(TAG, "Releasing ActionService resources");
        
        if (servoController != null) {
            servoController.disconnect();
            servoController = null;
        }
        
        // motorController 使用 Robot.globalContext()，不需要手动断开
        motorController = null;
        
        instance = null;
    }
    
    /**
     * 获取舵机控制器 (供高级用户使用)
     * @return ServoControllerClient实例
     */
    public ServoControllerClient getServoController() {
        return servoController;
    }
    
    /**
     * 获取电机控制器 (供高级用户使用)
     * @return MotorControllerClient实例
     */
    public MotorControllerClient getMotorController() {
        return motorController;
    }
}
