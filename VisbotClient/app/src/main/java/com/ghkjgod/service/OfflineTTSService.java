package com.ghkjgod.service;

import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.util.Log;

import com.iflytek.aikit.core.AeeEvent;
import com.iflytek.aikit.core.AiHandle;
import com.iflytek.aikit.core.AiHelper;
import com.iflytek.aikit.core.AiInput;
import com.iflytek.aikit.core.AiListener;
import com.iflytek.aikit.core.AiRequest;
import com.iflytek.aikit.core.AiResponse;
import com.iflytek.aikit.core.AiText;

import java.util.List;

/**
 * 离线TTS服务
 * 使用讯飞离线语音合成SDK（轻量级Aisound版本）
 */
public class OfflineTTSService {
    private static final String TAG = "OfflineTTSService";
    private static final String ABILITY_ID = "ece9d3c90"; // 轻量级Aisound能力ID
    
    // 音频播放器
    private static final int AUDIOPLAYER_INIT = 0x0000;
    private static final int AUDIOPLAYER_START = 0x0001;
    private static final int AUDIOPLAYER_WRITE = 0x0002;
    private static final int AUDIOPLAYER_END = 0x0003;
    private static final int SAMPLE_RATE = 16000;
    private static final int CHANNEL_CONFIG = AudioFormat.CHANNEL_OUT_MONO;
    private static final int AUDIO_FORMAT = AudioFormat.ENCODING_PCM_16BIT;
    
    private AudioTrack audioTrack;
    private Handler audioPlayHandler;
    private Thread audioPlayThread;
    private boolean isPlaying = false;
    private boolean isSpeaking = false;  // 是否正在播放TTS

    private AiHandle aiHandle;
    
    /**
     * TTS参数
     */
    public static class TTSParams {
        public String vcn = "xiaoyan";  // 发音人
        public int language = 1;        // 语种：1-中文
        public int pitch = 50;          // 语调
        public int volume = 50;         // 音量
        public int speed = 50;          // 语速
    }
    
    private TTSParams params = new TTSParams();
    private boolean isInitialized = false;  // 是否已初始化
    private Runnable completionCallback = null;  // 播放完成回调

    public OfflineTTSService() {
        Log.i(TAG, "离线TTS服务已创建（延迟初始化模式）");
    }

    /**
     * 初始化TTS引擎和音频播放器
     * 在需要播放时才调用
     */
    private synchronized void initialize() {
        if (isInitialized) {
            Log.i(TAG, "TTS引擎已初始化，跳过");
            return;
        }

        Log.i(TAG, "========== 初始化TTS引擎 ==========");

        // 注册监听器
        AiHelper.getInst().registerListener(ABILITY_ID, ttsListener);

        // 启动音频播放线程
        startAudioPlayThread();

        isInitialized = true;
        Log.i(TAG, "✅ TTS引擎初始化完成");
    }

    /**
     * 释放TTS引擎资源
     * 播放完成后调用
     */
    private synchronized void uninitialize() {
        if (!isInitialized) {
            Log.i(TAG, "TTS引擎未初始化，跳过释放");
            return;
        }

        Log.i(TAG, "========== 释放TTS引擎资源 ==========");

        // 停止当前播放
        stopInternal();

        // 释放AudioTrack资源
        if (audioTrack != null) {
            if (isPlaying) {
                audioTrack.stop();
                isPlaying = false;
            }
            audioTrack.release();
            audioTrack = null;
            Log.i(TAG, "AudioTrack资源已释放");
        }

        // 逆初始化引擎
        AiHelper.getInst().engineUnInit(ABILITY_ID);

        // 停止音频播放线程
        if (audioPlayHandler != null) {
            audioPlayHandler.getLooper().quit();
            audioPlayHandler = null;
        }

        // 等待音频播放线程完全结束
        if (audioPlayThread != null) {
            try {
                audioPlayThread.join(1000);  // 最多等待1秒
                audioPlayThread = null;
                Log.i(TAG, "音频播放线程已结束");
            } catch (InterruptedException e) {
                Log.e(TAG, "等待音频播放线程结束被中断", e);
            }
        }

        isInitialized = false;
        Log.i(TAG, "✅ TTS引擎资源已释放");
    }
    
    /**
     * 设置TTS参数
     */
    public void setParams(TTSParams params) {
        this.params = params;
    }
    
    /**
     * 播放文本
     */
    public synchronized void speak(String text) {
        speak(text, null);
    }

    /**
     * 播放文本（带完成回调）
     * @param text 要播放的文本
     * @param onComplete 播放完成后的回调
     */
    public synchronized void speak(String text, Runnable onComplete) {
        Log.i(TAG, "========== 播放文本 ==========");
        Log.i(TAG, "内容: " + text);

        if (text == null || text.isEmpty()) {
            Log.e(TAG, "文本为空");
            if (onComplete != null) {
                onComplete.run();
            }
            return;
        }

        // 初始化引擎（如果还未初始化）
        initialize();

        // 等待初始化完成
        try {
            Thread.sleep(100);
        } catch (InterruptedException e) {
            Log.e(TAG, "等待初始化被中断", e);
        }

        // 如果正在播放，先停止
        if (isSpeaking || aiHandle != null) {
            Log.i(TAG, "检测到正在播放或会话未结束，先停止当前TTS");
            stopInternal();

            // 等待更长时间确保会话完全结束（重要！避免18601错误）
            try {
                Thread.sleep(300);
            } catch (InterruptedException e) {
                Log.e(TAG, "等待停止被中断", e);
            }
        }

        // 初始化或重启音频播放器
        if (audioTrack == null) {
            audioPlayHandler.sendEmptyMessage(AUDIOPLAYER_INIT);
            // 等待初始化完成
            try {
                Thread.sleep(50);
            } catch (InterruptedException e) {
                Log.e(TAG, "等待初始化被中断", e);
            }
        } else {
            audioPlayHandler.sendEmptyMessage(AUDIOPLAYER_START);
        }

        // 构建参数（Aisound版本不需要language参数）
        AiInput.Builder paramBuilder = AiInput.builder();
        paramBuilder.param("vcn", params.vcn);  // 必填参数：发音人
        paramBuilder.param("textEncoding", "UTF-8");  // 非必填：文本编码
        paramBuilder.param("pitch", params.pitch);  // 非必填：语调
        paramBuilder.param("volume", params.volume);  // 非必填：音量
        paramBuilder.param("speed", params.speed);  // 非必填：语速

        // 启动TTS
        Log.i(TAG, "准备启动TTS会话，能力ID: " + ABILITY_ID);
        Log.i(TAG, "TTS参数: vcn=" + params.vcn + ", pitch=" + params.pitch +
                   ", volume=" + params.volume + ", speed=" + params.speed);

        aiHandle = AiHelper.getInst().start(ABILITY_ID, paramBuilder.build(), null);
        if (aiHandle.getCode() != 0) {
            Log.e(TAG, "启动TTS失败，错误码: " + aiHandle.getCode());
            Log.e(TAG, "可能原因: 1.能力未授权 2.上一个会话未完全结束 3.能力ID错误 4.参数错误");
            aiHandle = null;  // 重要！失败时必须设置为null
            isSpeaking = false;
            if (onComplete != null) {
                onComplete.run();
            }
            return;
        }

        Log.i(TAG, "TTS启动成功");
        isSpeaking = true;

        // 写入文本
        AiRequest.Builder dataBuilder = AiRequest.builder();
        AiText input = AiText.get("text").data(text).valid();
        dataBuilder.payload(input);

        int ret = AiHelper.getInst().write(dataBuilder.build(), aiHandle);
        if (ret != 0) {
            Log.e(TAG, "写入文本失败: " + ret);
            isSpeaking = false;
            if (onComplete != null) {
                onComplete.run();
            }
            return;
        }

        // 保存完成回调，在TTS监听器的onEvent中会调用
        this.completionCallback = onComplete;
    }
    
    /**
     * 停止播放（内部使用，不加锁）
     */
    private void stopInternal() {
        if (aiHandle != null) {
            // 检查handle是否有效（getCode() == 0 表示成功启动）
            if (aiHandle.getCode() == 0) {
                Log.i(TAG, "结束TTS会话");
                try {
                    AiHelper.getInst().end(aiHandle);
                } catch (Exception e) {
                    Log.e(TAG, "结束TTS会话时出错", e);
                }
            } else {
                Log.w(TAG, "TTS会话handle无效，跳过end调用");
            }
            aiHandle = null;
        }

        if (audioPlayHandler != null) {
            audioPlayHandler.removeCallbacksAndMessages(null);
            audioPlayHandler.sendEmptyMessage(AUDIOPLAYER_END);
        }

        isSpeaking = false;
    }

    /**
     * 停止播放（公开方法）
     */
    public synchronized void stop() {
        Log.i(TAG, "停止播放");
        stopInternal();
    }
    
    /**
     * 销毁服务
     */
    public void destroy() {
        Log.i(TAG, "========== 销毁离线TTS服务 ==========");
        uninitialize();
        Log.i(TAG, "离线TTS服务已销毁");
    }
    
    /**
     * 启动音频播放线程
     */
    private void startAudioPlayThread() {
        audioPlayThread = new Thread(new Runnable() {
            @Override
            public void run() {
                Looper.prepare();
                audioPlayHandler = new Handler(Looper.myLooper()) {
                    @Override
                    public void handleMessage(Message msg) {
                        handleAudioMessage(msg);
                    }
                };
                Looper.loop();
            }
        });
        audioPlayThread.start();
    }
    
    /**
     * 处理音频消息
     */
    private void handleAudioMessage(Message msg) {
        switch (msg.what) {
            case AUDIOPLAYER_INIT:
                Log.i(TAG, "初始化音频播放器");
                int minBufferSize = AudioTrack.getMinBufferSize(
                    SAMPLE_RATE, CHANNEL_CONFIG, AUDIO_FORMAT
                );
                audioTrack = new AudioTrack(
                    AudioManager.STREAM_MUSIC,
                    SAMPLE_RATE,
                    CHANNEL_CONFIG,
                    AUDIO_FORMAT,
                    minBufferSize,
                    AudioTrack.MODE_STREAM
                );
                audioPlayHandler.sendEmptyMessage(AUDIOPLAYER_START);
                break;
                
            case AUDIOPLAYER_START:
                Log.i(TAG, "启动音频播放");
                if (audioTrack != null) {
                    isPlaying = true;
                    audioTrack.play();
                }
                break;
                
            case AUDIOPLAYER_WRITE:
                Bundle bundle = (Bundle) msg.obj;
                byte[] audioData = bundle.getByteArray("audio");
                if (audioTrack != null && audioData != null && audioData.length > 0) {
                    audioTrack.write(audioData, 0, audioData.length);
                }
                break;
                
            case AUDIOPLAYER_END:
                Log.i(TAG, "停止音频播放");
                if (audioTrack != null) {
                    if (isPlaying) {
                        audioTrack.stop();
                        isPlaying = false;
                    }
                    // 释放AudioTrack资源（重要！避免与RTC冲突）
                    audioTrack.release();
                    audioTrack = null;
                    Log.i(TAG, "AudioTrack资源已释放");
                }
                break;
        }
    }
    
    /**
     * TTS监听器
     */
    private AiListener ttsListener = new AiListener() {
        @Override
        public void onResult(int handleID, List<AiResponse> list, Object usrContext) {
            if (list != null && list.size() > 0) {
                for (AiResponse response : list) {
                    byte[] bytes = response.getValue();
                    if (bytes == null) {
                        continue;
                    }
                    
                    String key = response.getKey();
                    if ("audio".equals(key)) {
                        // 播放音频
                        Bundle bundle = new Bundle();
                        bundle.putByteArray("audio", bytes);
                        Message msg = audioPlayHandler.obtainMessage();
                        msg.what = AUDIOPLAYER_WRITE;
                        msg.obj = bundle;
                        audioPlayHandler.sendMessage(msg);
                    }
                }
            }
        }
        
        @Override
        public void onEvent(int handleID, int event, List<AiResponse> eventData, Object usrContext) {
            if (event == AeeEvent.AEE_EVENT_END.getValue()) {
                Log.i(TAG, "TTS合成结束，正在结束会话");
                if (aiHandle != null) {
                    AiHelper.getInst().end(aiHandle);
                    aiHandle = null;  // 重要！必须设置为null，否则下次调用会失败
                    Log.i(TAG, "TTS会话已完全结束");
                }
                isSpeaking = false;  // 标记合成结束

                // 等待音频播放完成后再释放资源
                new Thread(() -> {
                    // 等待AudioTrack播放完所有音频数据
                    Log.i(TAG, "等待音频播放完成...");
                    try {
                        // 循环检查AudioTrack是否还在播放
                        int waitCount = 0;
                        while (audioTrack != null && isPlaying && waitCount < 100) {
                            // 检查AudioTrack的播放状态
                            if (audioTrack.getPlayState() == AudioTrack.PLAYSTATE_PLAYING) {
                                Thread.sleep(100);  // 每100ms检查一次
                                waitCount++;
                            } else {
                                break;
                            }
                        }

                        // 额外等待一小段时间确保最后的音频数据播放完成
                        Thread.sleep(300);
                        Log.i(TAG, "音频播放完成，等待时间: " + (waitCount * 100 + 300) + "ms");
                    } catch (InterruptedException e) {
                        Log.e(TAG, "等待音频播放完成被中断", e);
                    }

                    // 停止并释放AudioTrack
                    if (audioPlayHandler != null) {
                        audioPlayHandler.sendEmptyMessage(AUDIOPLAYER_END);
                    }

                    // 等待AudioTrack完全释放
                    try {
                        Thread.sleep(200);
                    } catch (InterruptedException e) {
                        Log.e(TAG, "等待AudioTrack释放被中断", e);
                    }

                    // 释放TTS引擎资源
                    uninitialize();

                    // 调用完成回调
                    if (completionCallback != null) {
                        completionCallback.run();
                        completionCallback = null;
                    }
                }).start();
            }
        }

        @Override
        public void onError(int handleID, int err, String msg, Object usrContext) {
            Log.e(TAG, "TTS错误: " + msg + ", 错误码: " + err);
            if (aiHandle != null) {
                AiHelper.getInst().end(aiHandle);
                aiHandle = null;  // 重要！必须设置为null
                Log.i(TAG, "TTS会话已因错误而结束");
            }
            isSpeaking = false;  // 标记播放结束
            audioPlayHandler.sendEmptyMessage(AUDIOPLAYER_END);

            // 错误时也释放资源
            new Thread(() -> {
                uninitialize();

                // 调用完成回调
                if (completionCallback != null) {
                    completionCallback.run();
                    completionCallback = null;
                }
            }).start();
        }
    };
}

