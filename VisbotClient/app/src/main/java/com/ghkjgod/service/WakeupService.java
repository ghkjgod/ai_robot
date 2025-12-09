package com.ghkjgod.service;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.util.Log;
import androidx.core.content.ContextCompat;

import com.iflytek.aikit.core.AiAudio;
import com.iflytek.aikit.core.AiHandle;
import com.iflytek.aikit.core.AiHelper;
import com.iflytek.aikit.core.AiListener;
import com.iflytek.aikit.core.AiRequest;
import com.iflytek.aikit.core.AiResponse;
import com.iflytek.aikit.core.AiStatus;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 语音唤醒服务
 * 使用讯飞离线唤醒SDK
 */
public class WakeupService {
    private static final String TAG = "WakeupService";
    private static final String ABILITY_ID = "e867a88f2"; // 离线唤醒能力ID
    
    private Context context;
    private WakeupCallback callback;
    
    // 录音相关
    private AudioRecord audioRecord;
    private static final int SAMPLE_RATE = 16000;
    private static final int CHANNEL_CONFIG = AudioFormat.CHANNEL_IN_MONO;
    private static final int AUDIO_FORMAT = AudioFormat.ENCODING_PCM_16BIT;
    private int bufferSize;  // 动态计算的缓冲区大小
    private AtomicBoolean isRecording = new AtomicBoolean(false);
    private AtomicBoolean isEnd = new AtomicBoolean(true);
    
    // 唤醒词配置
    private String keyword = "豆包豆包"; // 默认唤醒词
    private String resDir;
    
    // 消息处理
    private static final int MSG_START = 0x0001;
    private static final int MSG_WRITE = 0x0002;
    private static final int MSG_END = 0x0003;
    private Handler handler;
    private Thread workThread;
    
    private AiHandle aiHandle;
    
    /**
     * 唤醒回调接口
     */
    public interface WakeupCallback {
        /**
         * 唤醒成功
         */
        void onWakeup(String keyword);
        
        /**
         * 唤醒错误
         */
        void onError(String error);
    }
    
    public WakeupService(Context context) {
        this.context = context;
        // 使用应用私有目录下的SDK工作目录（与VisbotApplication.WORK_DIR一致）
        // 格式：/storage/emulated/0/Android/data/com.example.visbotclient/files/iflytek/ivw
        String workDir = context.getExternalFilesDir(null) + "/iflytek/";
        this.resDir = workDir + "ivw";

        // 创建资源目录
        File dir = new File(resDir);
        if (!dir.exists()) {
            dir.mkdirs();
            Log.i(TAG, "创建唤醒词目录: " + resDir);
        } else {
            Log.i(TAG, "唤醒词目录已存在: " + resDir);
        }

        // 检查资源文件是否存在
        File resourceDir = new File(resDir);
        if (resourceDir.exists() && resourceDir.isDirectory()) {
            File[] files = resourceDir.listFiles();
            Log.i(TAG, "ivw目录下的文件数量: " + (files != null ? files.length : 0));
            if (files != null) {
                for (File f : files) {
                    Log.i(TAG, "  - " + f.getName() + " (" + f.length() + " 字节)");
                }
            }
        } else {
            Log.w(TAG, "⚠️ ivw目录不存在！");
        }

        // 注册监听器
        AiHelper.getInst().registerListener(ABILITY_ID, wakeupListener);

        Log.i(TAG, "语音唤醒服务已创建，资源目录: " + resDir);
    }
    
    /**
     * 设置唤醒词
     */
    public void setKeyword(String keyword) {
        this.keyword = keyword;
    }
    
    /**
     * 设置回调
     */
    public void setCallback(WakeupCallback callback) {
        this.callback = callback;
    }
    
    /**
     * 启动唤醒
     */
    public void startWakeup() {
        Log.i(TAG, "========== 启动语音唤醒 ==========");
        
        if (!isEnd.get()) {
            Log.w(TAG, "唤醒已在运行中");
            return;
        }
        
        // 启动工作线程
        if (workThread == null || !workThread.isAlive()) {
            workThread = new Thread(new Runnable() {
                @Override
                public void run() {
                    Looper.prepare();
                    handler = new Handler(Looper.myLooper()) {
                        @Override
                        public void handleMessage(Message msg) {
                            handleWorkMessage(msg);
                        }
                    };
                    Looper.loop();
                }
            });
            workThread.start();
            
            // 等待Handler初始化
            try {
                Thread.sleep(100);
            } catch (InterruptedException e) {
                e.printStackTrace();
            }
        }
        
        // 发送启动消息
        if (handler != null) {
            handler.sendEmptyMessage(MSG_START);
        }
    }
    
    /**
     * 停止唤醒
     */
    public void stopWakeup() {
        Log.i(TAG, "========== 停止语音唤醒 ==========");
        
        if (handler != null) {
            Message msg = new Message();
            msg.what = MSG_WRITE;
            msg.obj = AiStatus.END;
            handler.sendMessage(msg);
        }
    }
    
    /**
     * 销毁服务
     */
    public void destroy() {
        Log.i(TAG, "========== 销毁语音唤醒服务 ==========");
        
        stopWakeup();
        
        // 停止录音
        if (audioRecord != null) {
            try {
                audioRecord.stop();
                audioRecord.release();
            } catch (Exception e) {
                Log.e(TAG, "停止录音失败", e);
            }
            audioRecord = null;
        }
        
        // 退出工作线程
        if (handler != null) {
            handler.getLooper().quit();
            handler = null;
        }
        
        Log.i(TAG, "语音唤醒服务已销毁");
    }
    
    /**
     * 处理工作线程消息
     */
    private void handleWorkMessage(Message msg) {
        switch (msg.what) {
            case MSG_START:
                handleStart();
                break;
                
            case MSG_WRITE:
                handleWrite((AiStatus) msg.obj);
                break;
                
            case MSG_END:
                handleEnd();
                break;
        }
    }
    
    /**
     * 处理启动
     */
    private void handleStart() {
        Log.i(TAG, "========== 开始唤醒会话 ==========");

        // 写入唤醒词文件
        if (!writeKeywordFile()) {
            notifyError("唤醒词文件写入失败");
            return;
        }
        Log.i(TAG, "✅ 唤醒词文件写入成功");

        // 加载唤醒词
        AiRequest.Builder customBuilder = AiRequest.builder();
        String keywordPath = resDir + "/keyword.txt";
        customBuilder.customText("key_word", keywordPath, 0);
        Log.i(TAG, "正在加载唤醒词文件: " + keywordPath);

        int ret = AiHelper.getInst().loadData(ABILITY_ID, customBuilder.build());
        if (ret != 0) {
            notifyError("❌ 加载唤醒词失败，错误码: " + ret);
            return;
        }
        Log.i(TAG, "✅ 加载唤醒词成功，返回码: " + ret);

        // 指定数据集
        int[] indexs = {0};
        ret = AiHelper.getInst().specifyDataSet(ABILITY_ID, "key_word", indexs);
        if (ret != 0) {
            notifyError("❌ 指定数据集失败，错误码: " + ret);
            return;
        }
        Log.i(TAG, "✅ 指定数据集成功，返回码: " + ret);

        // 启动唤醒
        AiRequest.Builder paramBuilder = AiRequest.builder();
        paramBuilder.param("wdec_param_nCmThreshold", "0 0:800");
        paramBuilder.param("gramLoad", true);

        Log.i(TAG, "正在启动唤醒能力...");
        isEnd.set(false);
        aiHandle = AiHelper.getInst().start(ABILITY_ID, paramBuilder.build(), null);
        if (aiHandle.getCode() != 0) {
            notifyError("❌ 启动唤醒失败，错误码: " + aiHandle.getCode());
            isEnd.set(true);
            return;
        }

        Log.i(TAG, "✅ 唤醒会话启动成功");

        // 创建录音器
        createAudioRecord();

        // 检查录音器是否创建成功
        if (audioRecord == null) {
            notifyError("❌ 录音器创建失败，无法启动唤醒");
            isEnd.set(true);
            return;
        }

        // 开始录音
        try {
            isRecording.set(true);
            audioRecord.startRecording();

            // 检查录音状态
            if (audioRecord.getRecordingState() != AudioRecord.RECORDSTATE_RECORDING) {
                Log.e(TAG, "❌ 录音启动失败，状态: " + audioRecord.getRecordingState());
                notifyError("录音启动失败");
                isRecording.set(false);
                isEnd.set(true);
                return;
            }

            Log.i(TAG, "✅ 录音已启动，状态: RECORDSTATE_RECORDING");
        } catch (SecurityException e) {
            Log.e(TAG, "❌ 没有录音权限", e);
            notifyError("没有录音权限，请在设置中授予录音权限");
            isRecording.set(false);
            isEnd.set(true);
            return;
        } catch (Exception e) {
            Log.e(TAG, "❌ 启动录音异常", e);
            notifyError("启动录音失败: " + e.getMessage());
            isRecording.set(false);
            isEnd.set(true);
            return;
        }

        // 发送写入消息
        Message writeMsg = new Message();
        writeMsg.what = MSG_WRITE;
        writeMsg.obj = AiStatus.BEGIN;
        handler.sendMessage(writeMsg);
        Log.i(TAG, "开始写入音频数据...");
    }
    
    /**
     * 处理写入音频数据
     */
    private void handleWrite(AiStatus status) {
        if (isEnd.get()) {
            return;
        }

        try {
            byte[] data = new byte[bufferSize];
            int read = audioRecord.read(data, 0, bufferSize);

            if (read > 0) {
                // 写入音频数据
                AiRequest.Builder dataBuilder = AiRequest.builder();
                AiAudio aiAudio = AiAudio.get("wav").data(data).status(status).valid();
                dataBuilder.payload(aiAudio);

                int ret = AiHelper.getInst().write(dataBuilder.build(), aiHandle);
                if (ret != 0) {
                    Log.e(TAG, "❌ 写入音频失败，错误码: " + ret);
                }
            } else {
                // 记录详细的错误信息
                String errorMsg = "";
                switch (read) {
                    case AudioRecord.ERROR_INVALID_OPERATION:
                        errorMsg = "ERROR_INVALID_OPERATION(-3): AudioRecord未正确初始化";
                        break;
                    case AudioRecord.ERROR_BAD_VALUE:
                        errorMsg = "ERROR_BAD_VALUE(-2): 参数无效";
                        break;
                    case AudioRecord.ERROR_DEAD_OBJECT:
                        errorMsg = "ERROR_DEAD_OBJECT(-6): 对象已死亡";
                        break;
                    case AudioRecord.ERROR:
                        errorMsg = "ERROR(-1): 一般错误";
                        break;
                    default:
                        errorMsg = "未知错误";
                        break;
                }
                Log.e(TAG, "❌ 录音读取失败，错误码: " + read + ", " + errorMsg);
            }
        } catch (SecurityException e) {
            Log.e(TAG, "❌ 录音权限被撤销", e);
            notifyError("录音权限被撤销");
            // 停止录音
            handler.sendEmptyMessage(MSG_END);
            return;
        }

        // 继续写入
        if (AiStatus.END == status) {
            Log.i(TAG, "音频写入结束，发送END消息");
            handler.sendEmptyMessage(MSG_END);
        } else if (isRecording.get()) {
            Message writeMsg = new Message();
            writeMsg.what = MSG_WRITE;
            writeMsg.obj = AiStatus.CONTINUE;
            handler.sendMessage(writeMsg);
        }
    }

    /**
     * 处理结束
     */
    private void handleEnd() {
        if (!isEnd.get()) {
            int ret = AiHelper.getInst().end(aiHandle);
            if (ret == 0) {
                isEnd.set(true);
                aiHandle = null;
                Log.i(TAG, "唤醒会话已结束");
            } else {
                Log.e(TAG, "结束唤醒会话失败: " + ret);
            }
        }

        // 停止录音
        if (audioRecord != null && isRecording.get()) {
            try {
                if (audioRecord.getRecordingState() == AudioRecord.RECORDSTATE_RECORDING) {
                    audioRecord.stop();
                    Log.i(TAG, "录音已停止");
                }
                isRecording.set(false);
            } catch (Exception e) {
                Log.e(TAG, "停止录音异常", e);
                isRecording.set(false);
            }
        }
    }

    /**
     * 创建录音器
     */
    private void createAudioRecord() {
        if (isRecording.get()) {
            Log.w(TAG, "录音正在进行中，跳过创建");
            return;
        }

        // 检查录音权限
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            Log.e(TAG, "❌ 没有录音权限");
            notifyError("没有录音权限，请在设置中授予录音权限");
            return;
        }

        if (audioRecord != null) {
            Log.i(TAG, "AudioRecord已存在，先释放");
            try {
                if (audioRecord.getState() == AudioRecord.STATE_INITIALIZED) {
                    audioRecord.stop();
                }
                audioRecord.release();
            } catch (Exception e) {
                Log.e(TAG, "释放旧的AudioRecord失败", e);
            }
            audioRecord = null;
        }

        // 计算最小缓冲区大小
        int minBufferSize = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            CHANNEL_CONFIG,
            AUDIO_FORMAT
        );

        if (minBufferSize == AudioRecord.ERROR || minBufferSize == AudioRecord.ERROR_BAD_VALUE) {
            Log.e(TAG, "❌ 无法获取最小缓冲区大小，错误码: " + minBufferSize);
            notifyError("无法获取录音缓冲区大小");
            return;
        }

        // 使用最小缓冲区大小的2倍，确保足够的缓冲
        bufferSize = Math.max(minBufferSize * 2, 1280);
        Log.i(TAG, "最小缓冲区大小: " + minBufferSize + " 字节");
        Log.i(TAG, "实际使用缓冲区大小: " + bufferSize + " 字节");

        try {
            Log.i(TAG, "创建录音器");
            Log.i(TAG, "  采样率: " + SAMPLE_RATE + " Hz");
            Log.i(TAG, "  声道: MONO");
            Log.i(TAG, "  编码: PCM_16BIT");
            Log.i(TAG, "  缓冲区: " + bufferSize + " 字节");

            audioRecord = new AudioRecord(
                MediaRecorder.AudioSource.MIC,
                SAMPLE_RATE,
                CHANNEL_CONFIG,
                AUDIO_FORMAT,
                bufferSize
            );

            // 检查AudioRecord状态
            if (audioRecord.getState() != AudioRecord.STATE_INITIALIZED) {
                Log.e(TAG, "❌ AudioRecord初始化失败，状态: " + audioRecord.getState());
                notifyError("录音器初始化失败，请检查录音权限");
                audioRecord.release();
                audioRecord = null;
                return;
            }

            Log.i(TAG, "✅ AudioRecord创建成功，状态: STATE_INITIALIZED");
        } catch (SecurityException e) {
            Log.e(TAG, "❌ 没有录音权限，无法创建AudioRecord", e);
            notifyError("没有录音权限，请在设置中授予录音权限");
            if (audioRecord != null) {
                audioRecord.release();
                audioRecord = null;
            }
        } catch (Exception e) {
            Log.e(TAG, "❌ 创建AudioRecord异常", e);
            notifyError("创建录音器失败: " + e.getMessage());
            if (audioRecord != null) {
                audioRecord.release();
                audioRecord = null;
            }
        }
    }

    /**
     * 写入唤醒词文件
     */
    private boolean writeKeywordFile() {
        try {
            File keywordFile = new File(resDir + "/keyword.txt");
            Log.i(TAG, "唤醒词文件路径: " + keywordFile.getAbsolutePath());

            if (keywordFile.exists()) {
                keywordFile.delete();
                Log.i(TAG, "删除旧的唤醒词文件");
            }

            File binFile = new File(resDir + "/keyword.bin");
            if (binFile.exists()) {
                binFile.delete();
                Log.i(TAG, "删除旧的bin文件");
            }

            String str = keyword.replace("，", ",");
            String[] keywords = str.split(",");
            Log.i(TAG, "唤醒词数量: " + keywords.length);

            if (!keywordFile.exists()) {
                keywordFile.createNewFile();
            }

            OutputStreamWriter writer = new OutputStreamWriter(
                new FileOutputStream(keywordFile), "UTF-8"
            );
            BufferedWriter bufferedWriter = new BufferedWriter(writer);

            for (int i = 0; i < keywords.length; i++) {
                String kw = keywords[i];
                Log.i(TAG, "写入唤醒词 " + i + ": " + kw);
                bufferedWriter.write(kw);
                bufferedWriter.write(";");
                bufferedWriter.newLine();
            }

            bufferedWriter.close();
            Log.i(TAG, "✅ 唤醒词文件写入成功: " + keyword);
            Log.i(TAG, "文件大小: " + keywordFile.length() + " 字节");
            return true;
        } catch (Exception e) {
            Log.e(TAG, "❌ 写入唤醒词文件失败", e);
            return false;
        }
    }

    /**
     * 唤醒监听器
     */
    private AiListener wakeupListener = new AiListener() {
        @Override
        public void onResult(int handleID, List<AiResponse> outputData, Object usrContext) {
            Log.i(TAG, "========== onResult回调 ==========");
            Log.i(TAG, "handleID: " + handleID);

            if (outputData != null && outputData.size() > 0) {
                Log.i(TAG, "收到 " + outputData.size() + " 个结果");

                for (int i = 0; i < outputData.size(); i++) {
                    AiResponse response = outputData.get(i);
                    String key = response.getKey();
                    byte[] bytes = response.getValue();

                    if (bytes == null) {
                        Log.w(TAG, "结果 " + i + " 的value为null");
                        continue;
                    }

                    String result = new String(bytes);

                    Log.i(TAG, "结果 " + i + " - key: " + key);
                    Log.i(TAG, "结果 " + i + " - value: " + result);
                    Log.i(TAG, "结果 " + i + " - status: " + response.getStatus());

                    if (key.equals("func_wake_up") || key.equals("func_pre_wakeup")) {
                        Log.i(TAG, "🎉🎉🎉 检测到唤醒词！🎉🎉🎉");
                        Log.i(TAG, "唤醒类型: " + key);
                        Log.i(TAG, "唤醒结果: " + result);

                        // 停止当前唤醒会话
                        stopWakeup();

                        // 通知回调
                        if (callback != null) {
                            callback.onWakeup(keyword);
                        } else {
                            Log.w(TAG, "⚠️ callback为null，无法通知唤醒");
                        }
                    }
                }
            } else {
                Log.w(TAG, "outputData为空或size为0");
            }
        }

        @Override
        public void onEvent(int handleID, int event, List<AiResponse> eventData, Object usrContext) {
            String eventName = "";
            switch (event) {
                case 0: eventName = "未知错误"; break;
                case 1: eventName = "开始"; break;
                case 2: eventName = "结束"; break;
                case 3: eventName = "超时"; break;
                case 4: eventName = "进行中"; break;
                default: eventName = "未知(" + event + ")"; break;
            }
            Log.i(TAG, "========== onEvent回调 ==========");
            Log.i(TAG, "handleID: " + handleID + ", event: " + event + " (" + eventName + ")");
        }

        @Override
        public void onError(int handleID, int errorCode, String errorMsg, Object usrContext) {
            Log.e(TAG, "========== onError回调 ==========");
            Log.e(TAG, "handleID: " + handleID);
            Log.e(TAG, "errorCode: " + errorCode);
            Log.e(TAG, "errorMsg: " + errorMsg);
            notifyError("唤醒错误: " + errorMsg + " (错误码: " + errorCode + ")");
        }
    };

    /**
     * 通知错误
     */
    private void notifyError(String error) {
        Log.e(TAG, error);
        if (callback != null) {
            callback.onError(error);
        }
    }
}

