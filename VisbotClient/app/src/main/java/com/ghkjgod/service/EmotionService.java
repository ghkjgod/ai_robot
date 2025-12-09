package com.ghkjgod.service;

import android.content.Context;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.widget.VideoView;

import com.example.visbotclient.R;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * 表情管理服务
 * 负责管理和播放机器人的表情视频
 */
public class EmotionService {
    private static final String TAG = "EmotionService";
    
    private static EmotionService instance;
    private Context context;
    private VideoView videoView;
    private Handler mainHandler;
    private Random random;
    
    // 当前表情状态
    private EmotionType currentEmotion = EmotionType.DEFAULT;
    private boolean useSmallSize = false;

    // 当前播放列表
    private List<Integer> currentPlaylist;
    private int currentVideoIndex = 0;

    // 是否播放声音（默认静音，只有tool调用时才播放声音）
    private boolean playWithSound = false;

    // 是否是第一个视频（只有第一个视频才可能播放声音）
    private boolean isFirstVideo = true;
    
    /**
     * 表情类型枚举
     */
    public enum EmotionType {
        DEFAULT("default"),      // 默认状态
        HAPPY("happy"),          // 开心状态
        CURIOSITY("curiosity");  // 好奇状态
        
        private final String name;
        
        EmotionType(String name) {
            this.name = name;
        }
        
        public String getName() {
            return name;
        }
    }
    
    /**
     * 获取单例实例
     */
    public static synchronized EmotionService getInstance(Context context) {
        if (instance == null) {
            instance = new EmotionService(context.getApplicationContext());
        }
        return instance;
    }
    
    /**
     * 私有构造函数
     */
    private EmotionService(Context context) {
        this.context = context;
        this.mainHandler = new Handler(Looper.getMainLooper());
        this.random = new Random();
        // Log.i(TAG, "EmotionService 初始化完成");
    }

    /**
     * 设置 VideoView
     */
    public void setVideoView(VideoView videoView) {
        this.videoView = videoView;
        // Log.i(TAG, "VideoView 已设置");

        // 设置视频播放完成监听器
        if (videoView != null) {
            videoView.setOnCompletionListener(mp -> {
                // Log.i(TAG, "视频播放完成，播放下一个");
                playNextVideo();
            });

            videoView.setOnErrorListener((mp, what, extra) -> {
                Log.e(TAG, "视频播放错误: what=" + what + ", extra=" + extra);
                // 出错时尝试播放下一个
                playNextVideo();
                return true;
            });
        }
    }

    /**
     * 设置是否使用小尺寸视频
     */
    public void setUseSmallSize(boolean useSmallSize) {
        this.useSmallSize = useSmallSize;
        // Log.i(TAG, "设置视频尺寸: " + (useSmallSize ? "小尺寸" : "正常尺寸"));
    }
    
    /**
     * 切换表情（静音播放）
     */
    public boolean changeEmotion(EmotionType emotion) {
        return changeEmotion(emotion, false);
    }

    /**
     * 切换表情（可选择是否播放声音）
     * @param emotion 表情类型
     * @param withSound 是否播放声音（仅第一个视频）
     */
    public boolean changeEmotion(EmotionType emotion, boolean withSound) {
        // Log.i(TAG, "========== 切换表情 ==========");
        // Log.i(TAG, "目标表情: " + emotion.getName());
        // Log.i(TAG, "播放声音: " + withSound);

        if (videoView == null) {
            Log.e(TAG, "VideoView 未设置，无法播放表情");
            return false;
        }

        this.currentEmotion = emotion;
        this.playWithSound = withSound;
        this.isFirstVideo = true;  // 标记为第一个视频

        // 生成随机播放列表
        currentPlaylist = generatePlaylist(emotion);
        currentVideoIndex = 0;

        // 开始播放第一个视频
        playCurrentVideo();

        return true;
    }
    
    /**
     * 切换到默认表情（静音）
     */
    public boolean showDefault() {
        return changeEmotion(EmotionType.DEFAULT, false);
    }

    /**
     * 切换到默认表情（带声音，供tool调用）
     */
    public boolean showDefaultWithSound() {
        return changeEmotion(EmotionType.DEFAULT, true);
    }

    /**
     * 切换到开心表情（静音）
     */
    public boolean showHappy() {
        return changeEmotion(EmotionType.HAPPY, false);
    }

    /**
     * 切换到开心表情（带声音，供tool调用）
     */
    public boolean showHappyWithSound() {
        return changeEmotion(EmotionType.HAPPY, true);
    }

    /**
     * 切换到好奇表情（静音）
     */
    public boolean showCuriosity() {
        return changeEmotion(EmotionType.CURIOSITY, false);
    }

    /**
     * 切换到好奇表情（带声音，供tool调用）
     */
    public boolean showCuriosityWithSound() {
        return changeEmotion(EmotionType.CURIOSITY, true);
    }
    
    /**
     * 生成随机播放列表
     * 从3个视频中随机选择并组合
     */
    private List<Integer> generatePlaylist(EmotionType emotion) {
        List<Integer> playlist = new ArrayList<>();

        // 获取该表情的3个视频资源ID
        int[] videoIds = getVideoResources(emotion);

        // 随机打乱顺序
        List<Integer> indices = new ArrayList<>();
        indices.add(0);
        indices.add(1);
        indices.add(2);

        // Fisher-Yates 洗牌算法
        for (int i = indices.size() - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            int temp = indices.get(i);
            indices.set(i, indices.get(j));
            indices.set(j, temp);
        }

        // 按随机顺序添加到播放列表
        for (int index : indices) {
            playlist.add(videoIds[index]);
        }

        // Log.i(TAG, "生成播放列表，共 " + playlist.size() + " 个视频");
        return playlist;
    }
    
    /**
     * 获取指定表情的视频资源ID数组
     */
    private int[] getVideoResources(EmotionType emotion) {
        String suffix = useSmallSize ? "_s" : "";
        
        switch (emotion) {
            case HAPPY:
                return new int[]{
                    getResId("happy" + suffix + "_1"),
                    getResId("happy" + suffix + "_2"),
                    getResId("happy" + suffix + "_3")
                };
            case CURIOSITY:
                return new int[]{
                    getResId("curiosity" + suffix + "_1"),
                    getResId("curiosity" + suffix + "_2"),
                    getResId("curiosity" + suffix + "_3")
                };
            case DEFAULT:
            default:
                return new int[]{
                    getResId("default" + suffix + "_1"),
                    getResId("default" + suffix + "_2"),
                    getResId("default" + suffix + "_3")
                };
        }
    }
    
    /**
     * 根据资源名称获取资源ID
     */
    private int getResId(String name) {
        return context.getResources().getIdentifier(name, "raw", context.getPackageName());
    }
    
    /**
     * 播放当前视频
     */
    private void playCurrentVideo() {
        if (currentPlaylist == null || currentPlaylist.isEmpty()) {
            Log.e(TAG, "播放列表为空");
            return;
        }

        if (currentVideoIndex >= currentPlaylist.size()) {
            // 播放完所有视频，重新生成播放列表
            // Log.i(TAG, "播放列表播放完毕，重新生成");
            currentPlaylist = generatePlaylist(currentEmotion);
            currentVideoIndex = 0;
        }

        int videoResId = currentPlaylist.get(currentVideoIndex);

        // 只有第一个视频才可能播放声音，后续的随机播放都静音
        final boolean shouldPlaySound = isFirstVideo && playWithSound;

        // 播放第一个视频后，后续都静音
        if (isFirstVideo) {
            isFirstVideo = false;
        }

        mainHandler.post(() -> {
            try {
                String videoPath = "android.resource://" + context.getPackageName() + "/" + videoResId;
                Uri videoUri = Uri.parse(videoPath);

                // Log.i(TAG, "播放视频: " + videoPath + " (声音: " + shouldPlaySound + ")");

                videoView.setVideoURI(videoUri);
                videoView.setOnPreparedListener(mp -> {
                    mp.setLooping(false); // 不循环，播放完后播放下一个

                    // 根据shouldPlaySound标志设置音量
                    if (shouldPlaySound) {
                        mp.setVolume(1.0f, 1.0f); // 正常音量
                        // Log.i(TAG, "视频播放（带声音）");
                    } else {
                        mp.setVolume(0.0f, 0.0f); // 静音
                        // Log.i(TAG, "视频播放（静音）");
                    }

                    videoView.start();
                });

            } catch (Exception e) {
                Log.e(TAG, "播放视频失败", e);
                // 出错时尝试播放下一个
                playNextVideo();
            }
        });
    }
    
    /**
     * 播放下一个视频
     */
    private void playNextVideo() {
        currentVideoIndex++;
        playCurrentVideo();
    }
    
    /**
     * 停止播放
     */
    public void stop() {
        if (videoView != null) {
            mainHandler.post(() -> {
                videoView.stopPlayback();
                // Log.i(TAG, "视频播放已停止");
            });
        }
    }

    /**
     * 暂停播放
     */
    public void pause() {
        if (videoView != null && videoView.isPlaying()) {
            mainHandler.post(() -> {
                videoView.pause();
                // Log.i(TAG, "视频播放已暂停");
            });
        }
    }

    /**
     * 恢复播放
     */
    public void resume() {
        if (videoView != null && !videoView.isPlaying()) {
            mainHandler.post(() -> {
                videoView.start();
                // Log.i(TAG, "视频播放已恢复");
            });
        }
    }
    
    /**
     * 获取当前表情类型
     */
    public EmotionType getCurrentEmotion() {
        return currentEmotion;
    }
}

