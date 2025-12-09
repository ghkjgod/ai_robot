package com.ghkjgod.tools;

import android.content.Context;
import android.util.Log;

import com.ghkjgod.service.ActionService;
import com.ghkjgod.service.EmotionService;
import com.ghkjgod.service.FunctionCall;

/**
 * 基础工具服务
 * 提供舵机和电机的基础控制功能
 */
public class BasicToolsService {
    private static final String TAG = "BasicToolsService";

    private ActionService actionService;
    private EmotionService emotionService;
    private static BasicToolsService instance;
    
    /**
     * 私有构造函数
     */
    private BasicToolsService() {
    }
    
    /**
     * 获取单例实例
     */
    public static synchronized BasicToolsService getInstance() {
        if (instance == null) {
            instance = new BasicToolsService();
        }
        return instance;
    }
    
    /**
     * 设置动作服务
     */
    public void setActionService(ActionService actionService) {
        this.actionService = actionService;
        Log.i(TAG, "ActionService 已设置");
    }

    /**
     * 设置表情服务
     */
    public void setEmotionService(EmotionService emotionService) {
        this.emotionService = emotionService;
        Log.i(TAG, "EmotionService 已设置");
    }

    /**
     * 初始化（由外部调用，传入Context）
     */
    public void initialize(Context context) {
        if (actionService == null) {
            actionService = ActionService.getInstance(context);
            Log.i(TAG, "ActionService 已初始化");
        }
        if (emotionService == null) {
            emotionService = EmotionService.getInstance(context);
            Log.i(TAG, "EmotionService 已初始化");
        }
    }
    
    // ==================== 舵机动作工具 ====================

    /**
     * 点头动作
     */
    @FunctionCall(
        description = "点头动作。场景：同意、肯定、打招呼、确认",
        notifyLLM = true
    )
    public boolean nodHead() {
        Log.i(TAG, "执行点头动作");
        if (actionService != null) {
            return actionService.nodHead();
        }
        Log.e(TAG, "ActionService 未设置");
        return false;
    }

    /**
     * 向上看
     */
    @FunctionCall(
        description = "抬头向上看。场景：天空、天花板、上方物体",
        notifyLLM = true
    )
    public boolean lookUp() {
        Log.i(TAG, "执行向上看动作");
        if (actionService != null) {
            return actionService.lookUp();
        }
        Log.e(TAG, "ActionService 未设置");
        return false;
    }

    /**
     * 俯视
     */
    @FunctionCall(
        description = "低头向下看。场景：地面、下方物体",
        notifyLLM = true
    )
    public boolean lookDown() {
        Log.i(TAG, "执行俯视动作");
        if (actionService != null) {
            return actionService.lookDown();
        }
        Log.e(TAG, "ActionService 未设置");
        return false;
    }

    // ==================== 移动控制工具 ====================

    /**
     * 前进
     */
    @FunctionCall(
        description = "向前移动。场景：过来、往前走、靠近点",
        notifyLLM = true
    )
    public boolean moveForward() {
        Log.i(TAG, "执行前进动作");
        if (actionService != null) {
            // 速度10（默认速度，范围-15到15），持续时间3500ms（3.5秒）
            return actionService.moveForward(10.0f, 3500);
        }
        Log.e(TAG, "ActionService 未设置");
        return false;
    }

    /**
     * 后退
     */
    @FunctionCall(
        description = "向后移动。场景：退后、离远点、往后退",
        notifyLLM = true
    )
    public boolean moveBackward() {
        Log.i(TAG, "执行后退动作");
        if (actionService != null) {
            // 速度10（默认速度，范围-15到15），持续时间3500ms（2.5秒）
            return actionService.moveBackward(10.0f, 2500);
        }
        Log.e(TAG, "ActionService 未设置");
        return false;
    }

    /**
     * 左转
     */
    @FunctionCall(
        description = "向左转。场景：往左转、左边转、转到左边",
        notifyLLM = true
    )
    public boolean turnLeft() {
        Log.i(TAG, "执行左转动作");
        if (actionService != null) {
            // 速度90度/秒（最快），转180度（更明显的转向）
            return actionService.turnLeft(90.0f, 180.0f);
        }
        Log.e(TAG, "ActionService 未设置");
        return false;
    }

    /**
     * 右转
     */
    @FunctionCall(
        description = "向右转。场景：往右转、右边转、转到右边",
        notifyLLM = true
    )
    public boolean turnRight() {
        Log.i(TAG, "执行右转动作");
        if (actionService != null) {
            // 速度90度/秒（最快），转180度（更明显的转向）
            return actionService.turnRight(90.0f, 180.0f);
        }
        Log.e(TAG, "ActionService 未设置");
        return false;
    }

    // ==================== 表情与动作组合工具 ====================

    /**
     * 开心表情与动作组合
     * 显示开心表情并执行前后小跳动作
     */
    @FunctionCall(
        description = "表达愉悦开心情绪，配合活泼小跳动作。场景：好消息、表扬、愉快对话、兴奋情绪",
        notifyLLM = true
    )
    public boolean showHappyEmotionWithAction() {
        Log.i(TAG, "执行开心表情与动作组合");
        boolean emotionSuccess = false;
        boolean actionSuccess = false;

        // 显示开心表情（带声音）
        if (emotionService != null) {
            emotionSuccess = emotionService.showHappyWithSound();
        } else {
            Log.e(TAG, "EmotionService 未设置");
        }

        // 执行前后小跳动作
        if (actionService != null) {
            actionSuccess = actionService.cuteHop();
        } else {
            Log.e(TAG, "ActionService 未设置");
        }

        return emotionSuccess && actionSuccess;
    }

    /**
     * 好奇表情与动作组合
     * 显示好奇表情并执行转圈点头动作
     */
    @FunctionCall(
        description = "表达好奇探索情绪，配合转圈点头动作。场景：新鲜事物、疑问、探索、惊喜效果",
        notifyLLM = true
    )
    public boolean showCuriosityEmotionWithAction() {
        Log.i(TAG, "执行好奇表情与动作组合");
        boolean emotionSuccess = false;
        boolean actionSuccess = false;

        // 显示好奇表情（带声音）
        if (emotionService != null) {
            emotionSuccess = emotionService.showCuriosityWithSound();
        } else {
            Log.e(TAG, "EmotionService 未设置");
        }

        // 执行转圈点头动作
        if (actionService != null) {
            actionSuccess = actionService.cuteSpin();
        } else {
            Log.e(TAG, "ActionService 未设置");
        }

        return emotionSuccess && actionSuccess;
    }

    /**
     * 默认表情与动作组合
     * 显示默认表情并执行点头动作
     */
    @FunctionCall(
        description = "恢复平静自然状态，配合点头动作。场景：对话结束、情绪平复、确认、打招呼",
        notifyLLM = true
    )
    public boolean showDefaultEmotionWithAction() {
        Log.i(TAG, "执行默认表情与动作组合");
        boolean emotionSuccess = false;
        boolean actionSuccess = false;

        // 显示默认表情（带声音）
        if (emotionService != null) {
            emotionSuccess = emotionService.showDefaultWithSound();
        } else {
            Log.e(TAG, "EmotionService 未设置");
        }

        // 执行点头动作
        if (actionService != null) {
            actionSuccess = actionService.nodHead();
        } else {
            Log.e(TAG, "ActionService 未设置");
        }

        return emotionSuccess && actionSuccess;
    }
}
