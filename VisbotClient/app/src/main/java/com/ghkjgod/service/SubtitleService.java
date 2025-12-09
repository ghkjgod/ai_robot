package com.ghkjgod.service;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.widget.TextView;

import com.ghkjgod.model.SubtitleMsgData;

import java.util.List;

/**
 * 字幕服务
 * 负责管理字幕的显示和隐藏
 */
public class SubtitleService {
    private static final String TAG = "SubtitleService";
    
    // 字幕显示时长（毫秒）
    private static final long SUBTITLE_DISPLAY_DURATION = 3000;  // 3秒
    
    private TextView subtitleTextView;
    private Handler mainHandler;
    private Runnable hideSubtitleRunnable;
    
    // 当前显示的字幕序号
    private int currentSequence = -1;
    
    /**
     * 构造函数
     */
    public SubtitleService() {
        this.mainHandler = new Handler(Looper.getMainLooper());
        Log.i(TAG, "字幕服务已创建");
    }
    
    /**
     * 设置字幕TextView
     */
    public void setSubtitleTextView(TextView textView) {
        this.subtitleTextView = textView;
        Log.i(TAG, "字幕TextView已设置");
    }
    
    /**
     * 显示字幕
     * @param subtitles 字幕数据列表
     */
    public void showSubtitles(List<SubtitleMsgData> subtitles) {
        if (subtitles == null || subtitles.isEmpty()) {
            Log.w(TAG, "字幕数据为空");
            return;
        }

        // 保存TextView引用，避免在lambda中访问可能被置空的成员变量
        final TextView textView = subtitleTextView;
        if (textView == null) {
            Log.w(TAG, "字幕TextView未设置");
            return;
        }

        // 取第一条字幕数据
        SubtitleMsgData subtitle = subtitles.get(0);

        // Log.i(TAG, "显示字幕: " + subtitle.text);
        // Log.i(TAG, "序号: " + subtitle.sequence + ", 完整分句: " + subtitle.definite + ", 完整句子: " + subtitle.paragraph);

        // 更新当前序号
        currentSequence = subtitle.sequence;

        // 在主线程更新UI
        mainHandler.post(() -> {
            // 再次检查，确保在执行时TextView仍然有效
            if (textView != null) {
                textView.setText(subtitle.text);
            }

            // 取消之前的隐藏任务
            if (hideSubtitleRunnable != null) {
                mainHandler.removeCallbacks(hideSubtitleRunnable);
            }

            // 如果是完整的句子，设置自动隐藏
            if (subtitle.definite || subtitle.paragraph) {
                hideSubtitleRunnable = () -> {
                    // 使用局部变量引用，避免空指针
                    if (textView != null) {
                        textView.setText("");
                        Log.i(TAG, "字幕已自动隐藏");
                    }
                };
                mainHandler.postDelayed(hideSubtitleRunnable, SUBTITLE_DISPLAY_DURATION);
            }
            // 如果不是完整句子，保持显示,等待下一条字幕更新
        });
    }
    
    /**
     * 清除字幕
     */
    public void clearSubtitle() {
        // 取消隐藏任务
        if (hideSubtitleRunnable != null) {
            mainHandler.removeCallbacks(hideSubtitleRunnable);
            hideSubtitleRunnable = null;
        }

        // 保存TextView引用，避免在lambda中访问可能被置空的成员变量
        final TextView textView = subtitleTextView;
        if (textView == null) {
            return;
        }

        mainHandler.post(() -> {
            // 再次检查，确保在执行时TextView仍然有效
            if (textView != null) {
                textView.setText("");
            }
        });

        currentSequence = -1;
        Log.i(TAG, "字幕已清除");
    }
    
    /**
     * 销毁服务
     */
    public void destroy() {
        // 取消所有待处理的任务
        if (hideSubtitleRunnable != null) {
            mainHandler.removeCallbacks(hideSubtitleRunnable);
            hideSubtitleRunnable = null;
        }

        // 移除所有待处理的消息和回调
        mainHandler.removeCallbacksAndMessages(null);

        // 清空TextView引用
        subtitleTextView = null;
        currentSequence = -1;

        Log.i(TAG, "字幕服务已销毁");
    }
}

