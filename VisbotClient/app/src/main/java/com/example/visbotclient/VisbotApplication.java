package com.example.visbotclient;

import android.app.Application;
import android.util.Log;

import com.ghkjgod.utils.ResourceManager;
import com.iflytek.aikit.core.AiHelper;
import com.iflytek.aikit.core.BaseLibrary;
import com.iflytek.aikit.core.CoreListener;
import com.iflytek.aikit.core.ErrType;
import com.iflytek.aikit.core.LogLvl;

/**
 * 应用程序类
 * 用于初始化讯飞SDK
 */
public class VisbotApplication extends Application {
    private static final String TAG = "VisbotApplication";

    // 讯飞SDK配置 - 敏感信息已移除，需要在本地配置文件中设置
    public static final String APPID = "YOUR_XUNFEI_APPID";
    public static final String API_KEY = "YOUR_XUNFEI_API_KEY";
    public static final String API_SECRET = "YOUR_XUNFEI_API_SECRET";
    
    // 使用应用私有目录，避免Android 11+的分区存储权限问题
    // 运行时会在onCreate中动态设置为：context.getExternalFilesDir(null) + "/iflytek/"
    public static String WORK_DIR = null;

    private static boolean sdkInitialized = false;

    @Override
    public void onCreate() {
        super.onCreate();
        Log.i(TAG, "========== 应用程序启动 ==========");
        
        // 初始化工作目录为应用私有目录（不需要存储权限）
        // 格式：/storage/emulated/0/Android/data/com.example.visbotclient/files/iflytek/
        WORK_DIR = getExternalFilesDir(null) + "/iflytek/";
        Log.i(TAG, "工作目录: " + WORK_DIR);

        // SDK初始化将在ChatActivity资源准备完成后进行
    }

    /**
     * 初始化讯飞SDK（由ChatActivity在资源准备完成后调用）
     */
    public static void initXunfeiSDK(Application application) {
        if (sdkInitialized) {
            Log.i(TAG, "SDK已经初始化，跳过");
            return;
        }

        Log.i(TAG, "========== 初始化讯飞SDK ==========");

        try {
            // 设置日志级别和日志文件
            AiHelper.getInst().setLogInfo(LogLvl.VERBOSE, 1, WORK_DIR + "aikit/aeeLog.txt");

            // 设置初始化参数
            // 注意：SDK v2.2.13+版本需要明确指定要使用的能力ID
            // 多个能力ID用英文分号隔开
            BaseLibrary.Params params = BaseLibrary.Params.builder()
                    .appId(APPID)
                    .apiKey(API_KEY)
                    .apiSecret(API_SECRET)
                    .workDir(WORK_DIR)
                    .ability("e867a88f2;ece9d3c90")  // 注册离线唤醒能力和轻量级Aisound TTS能力
                    .build();

            // 注册授权状态监听
            AiHelper.getInst().registerListener(new CoreListener() {
                @Override
                public void onAuthStateChange(ErrType type, int code) {
                    Log.i(TAG, "SDK授权状态变化 - type: " + type + ", code: " + code);
                    if (type == ErrType.AUTH) {
                        if (code == 0) {
                            Log.i(TAG, "✅ SDK授权成功");
                        } else {
                            Log.e(TAG, "❌ SDK授权失败，错误码: " + code);
                        }
                    }
                }
            });

            // 在子线程中初始化SDK
            new Thread(new Runnable() {
                @Override
                public void run() {
                    AiHelper.getInst().initEntry(application.getApplicationContext(), params);
                    Log.i(TAG, "SDK初始化请求已发送");
                }
            }).start();

            sdkInitialized = true;
            Log.i(TAG, "✅ SDK初始化流程已启动");

        } catch (Exception e) {
            Log.e(TAG, "❌ 讯飞SDK初始化异常", e);
        }
    }

    @Override
    public void onTerminate() {
        super.onTerminate();
        Log.i(TAG, "========== 应用程序终止 ==========");

        // 反初始化讯飞SDK
        try {
            AiHelper.getInst().unInit();
            Log.i(TAG, "讯飞SDK已反初始化");
        } catch (Exception e) {
            Log.e(TAG, "讯飞SDK反初始化异常", e);
        }
    }
}

