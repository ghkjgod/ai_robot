package com.example.visbotclient;

import android.Manifest;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.ghkjgod.service.RtcService;
import com.ghkjgod.service.SubtitleService;
import com.ghkjgod.service.constant.ApiConstants;
import com.ss.bytertc.engine.RTCEngine;
import com.ss.bytertc.engine.UserInfo;
import com.ss.bytertc.engine.VideoCanvas;
import com.ss.bytertc.engine.data.RemoteStreamKey;
import com.ss.bytertc.engine.data.StreamIndex;
import com.ss.bytertc.engine.handler.IRTCEngineEventHandler;
import com.ss.bytertc.engine.handler.IRTCRoomEventHandler;
import com.ss.bytertc.engine.type.MediaStreamType;
import com.ss.bytertc.engine.type.RoomState;
import com.ss.bytertc.engine.type.RoomStateChangeReason;

/**
 * 直播学习Activity - 音视频通话
 * 专注于学习场景，监控学生学习状态
 */
public class LiveActivity extends AppCompatActivity {
    private static final String TAG = "LiveActivity";
    private static final int REQUEST_PERMISSIONS = 100;

    private TextView tvStatus;
    private TextView tvSubtitle;
    private TextView tvBack;
    private FrameLayout remoteVideoContainer;
    private ImageView ivChargingIcon;
    private ImageView ivBatteryIcon;
    private ImageView ivWifiIcon;
    private TextView tvBatteryPercent;

    private RtcService rtcService;
    private SubtitleService subtitleService;

    // 电池和WiFi状态监听
    private BroadcastReceiver batteryReceiver;
    private BroadcastReceiver wifiReceiver;
    private Handler statusUpdateHandler;
    private Runnable statusUpdateRunnable;

    private Handler mainHandler;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // 设置全屏模式
        setupFullScreen();

        setContentView(R.layout.activity_live);

        // 初始化Handler
        mainHandler = new Handler(Looper.getMainLooper());
        statusUpdateHandler = new Handler(Looper.getMainLooper());

        // 初始化UI
        initViews();

        // 检查权限并开始初始化
        checkPermissions();
    }

    /**
     * 初始化视图
     */
    private void initViews() {
        tvStatus = findViewById(R.id.tv_status);
        tvSubtitle = findViewById(R.id.tv_subtitle);
        tvBack = findViewById(R.id.tv_back);
        remoteVideoContainer = findViewById(R.id.remote_video_container);
        ivChargingIcon = findViewById(R.id.iv_charging_icon);
        ivBatteryIcon = findViewById(R.id.iv_battery_icon);
        ivWifiIcon = findViewById(R.id.iv_wifi_icon);
        tvBatteryPercent = findViewById(R.id.tv_battery_percent);

        // 设置返回按钮
        tvBack.setOnClickListener(v -> finish());

        // 显示初始状态
        updateStatus("正在初始化...");
    }

    /**
     * 设置全屏模式
     */
    private void setupFullScreen() {
        // 隐藏状态栏和导航栏
        getWindow().getDecorView().setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_FULLSCREEN |
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION |
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY |
            View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN |
            View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION |
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE
        );

        // 保持屏幕常亮
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        // 隐藏 ActionBar
        if (getSupportActionBar() != null) {
            getSupportActionBar().hide();
        }

        Log.i(TAG, "全屏模式已设置");
    }

    /**
     * 检查权限
     */
    private void checkPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            // Android 6.0及以上需要动态请求录音和相机权限
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                    != PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                    != PackageManager.PERMISSION_GRANTED) {

                Log.i(TAG, "请求录音和相机权限");
                updateStatus("请授予必要权限...");

                ActivityCompat.requestPermissions(this,
                        new String[]{
                                Manifest.permission.RECORD_AUDIO,
                                Manifest.permission.CAMERA
                        },
                        REQUEST_PERMISSIONS);
            } else {
                // 权限已授予
                startApplication();
            }
        } else {
            // Android 6.0以下不需要动态请求权限
            startApplication();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);

        if (requestCode == REQUEST_PERMISSIONS) {
            boolean allGranted = true;
            for (int result : grantResults) {
                if (result != PackageManager.PERMISSION_GRANTED) {
                    allGranted = false;
                    break;
                }
            }

            if (allGranted) {
                Log.i(TAG, "✅ 权限已授予");
                startApplication();
            } else {
                Log.e(TAG, "❌ 权限被拒绝");
                updateStatus("权限被拒绝，无法继续");
                Toast.makeText(this, "需要录音和相机权限才能使用应用", Toast.LENGTH_LONG).show();

                // 3秒后重新请求
                mainHandler.postDelayed(() -> checkPermissions(), 3000);
            }
        }
    }

    /**
     * 启动应用
     */
    private void startApplication() {
        Log.i(TAG, "========== 启动学习直播应用 ==========");

        // 注册电池状态监听
        registerBatteryReceiver();

        // 注册WiFi状态监听
        registerWifiReceiver();

        // 启动定时状态更新
        startStatusUpdateTimer();

        // 初始化字幕服务
        initSubtitleService();

        // 初始化RTC服务
        initRtcService();

        // 直接开始加入房间
        startLiveSession();
    }

    /**
     * 初始化字幕服务
     */
    private void initSubtitleService() {
        Log.i(TAG, "初始化字幕服务");
        subtitleService = new SubtitleService();
        subtitleService.setSubtitleTextView(tvSubtitle);
    }

    /**
     * 初始化RTC服务
     */
    private void initRtcService() {
        Log.i(TAG, "========== 初始化RTC服务 ==========");

        rtcService = new RtcService(this, ApiConstants.APP_ID);

        // 将字幕服务设置到 RtcService 中
        rtcService.setSubtitleService(subtitleService);

        // 设置回调
        rtcService.setCallback(new RtcService.RtcCallback() {
            @Override
            public void onEngineInitialized() {
                Log.i(TAG, "RTC引擎初始化完成");
                updateStatus("引擎已初始化");
            }

            @Override
            public void onTokenReceived(String token) {
                Log.i(TAG, "Token获取成功");
                updateStatus("正在加入房间...");
            }

            @Override
            public void onJoinRoomSuccess(String roomId, String userId) {
                Log.i(TAG, "✅ 加入房间成功");
                updateStatus("已加入房间");
                Toast.makeText(LiveActivity.this, "已加入学习房间", Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onJoinRoomFailed(String error) {
                Log.e(TAG, "❌ 加入房间失败: " + error);
                updateStatus("加入房间失败");
                Toast.makeText(LiveActivity.this, "加入房间失败: " + error, Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onUserJoined(String userId) {
                Log.i(TAG, "用户加入: " + userId);
                
                // 如果是机器人用户，订阅其视频流
                if (userId.startsWith("bot_")) {
                    Log.i(TAG, "检测到机器人用户，准备订阅视频流");
                    mainHandler.postDelayed(() -> {
                        subscribeRemoteVideo(userId);
                        updateStatus("正在订阅视频...");
                    }, 1000);
                }
            }

            @Override
            public void onUserLeft(String userId) {
                Log.i(TAG, "用户离开: " + userId);
            }

            @Override
            public void onRemoteAudioReceived(String userId) {
                Log.i(TAG, "收到远端音频: " + userId);
                updateStatus("正在通话中...");
            }

            @Override
            public void onVoiceChatStarted(String taskId) {
                Log.i(TAG, "✅ 语音聊天已启动，TaskId: " + taskId);
                updateStatus("学习助手已准备好");
                Toast.makeText(LiveActivity.this, "学习助手已准备好", Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onVoiceChatStopped() {
                Log.i(TAG, "语音聊天已停止");
                updateStatus("会话已结束");
            }

            @Override
            public void onError(String error) {
                Log.e(TAG, "RTC错误: " + error);
                updateStatus("错误: " + error);
                Toast.makeText(LiveActivity.this, "错误: " + error, Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onWarning(String warning) {
                Log.w(TAG, "RTC警告: " + warning);
            }

            @Override
            public void onBinaryMessageReceived(String uid) {
                Log.d(TAG, "收到二进制消息");
            }
        });

        // 设置RTC引擎回调（可选）
        // rtcService.setEngineEventHandler(...);

        // 设置RTC房间回调（可选）
        // rtcService.setRoomEventHandler(...);

        Log.i(TAG, "RTC服务初始化完成");
    }

    /**
     * 开始直播会话
     */
    private void startLiveSession() {
        Log.i(TAG, "========== 开始学习会话 ==========");
        updateStatus("正在初始化引擎...");

        // 初始化RTC引擎
        rtcService.initEngine(null);

        // 延迟500ms后获取Token
        mainHandler.postDelayed(() -> {
            Log.i(TAG, "开始获取Token");
            rtcService.fetchToken();
        }, 500);

        // 延迟2秒后启动语音聊天（带自定义参数）
        mainHandler.postDelayed(() -> {
            Log.i(TAG, "启动学习助手聊天");
            String welcomeMessage = "你好，我是学习小帮手";
            String[] systemMessages = new String[]{
                "你是一个专业学习帮手，能够纠正学生的坐姿，监控学生的学习，帮助他们集中注意力"
            };
            rtcService.startVoiceChat(welcomeMessage, systemMessages);
            updateStatus("学习助手启动中...");
        }, 2000);
    }

    /**
     * 订阅远端视频流
     */
    private void subscribeRemoteVideo(String userId) {
        Log.i(TAG, "========== 订阅远端视频流 ==========");
        Log.i(TAG, "用户ID: " + userId);

        RTCEngine rtcEngine = rtcService.getRtcEngine();
        if (rtcEngine == null) {
            Log.e(TAG, "RTC引擎未初始化");
            return;
        }

        if (remoteVideoContainer == null) {
            Log.e(TAG, "视频容器未初始化");
            return;
        }

        try {
            // 设置远端视频渲染视图
            VideoCanvas videoCanvas = new VideoCanvas();
            videoCanvas.renderView = remoteVideoContainer;
            videoCanvas.renderMode = VideoCanvas.RENDER_MODE_HIDDEN; // 裁剪模式，填满容器

            // 使用 userId 设置远端视频画布
            rtcEngine.setRemoteVideoCanvas(userId, videoCanvas);
            Log.i(TAG, "✅ 远端视频渲染视图已设置");

        } catch (Exception e) {
            Log.e(TAG, "❌ 设置远端视频渲染失败", e);
        }
    }

    /**
     * 更新状态显示
     */
    private void updateStatus(String status) {
        if (tvStatus != null) {
            tvStatus.setText(status);
            Log.d(TAG, "状态: " + status);
        }
    }

    /**
     * 注册电量状态监听
     */
    private void registerBatteryReceiver() {
        batteryReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                int level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
                int scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
                int status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1);

                if (level != -1 && scale != -1) {
                    int batteryPct = (int) ((level / (float) scale) * 100);
                    boolean isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                                       status == BatteryManager.BATTERY_STATUS_FULL;

                    updateBatteryStatus(batteryPct, isCharging);
                }
            }
        };

        IntentFilter filter = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
        registerReceiver(batteryReceiver, filter);
    }

    /**
     * 注册WiFi状态监听
     */
    private void registerWifiReceiver() {
        wifiReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                updateWifiStatus();
            }
        };

        IntentFilter filter = new IntentFilter();
        filter.addAction(WifiManager.WIFI_STATE_CHANGED_ACTION);
        filter.addAction(WifiManager.NETWORK_STATE_CHANGED_ACTION);
        filter.addAction(ConnectivityManager.CONNECTIVITY_ACTION);
        registerReceiver(wifiReceiver, filter);

        // 立即更新一次WiFi状态
        updateWifiStatus();
    }

    /**
     * 启动定时状态更新（每10秒更新一次）
     */
    private void startStatusUpdateTimer() {
        statusUpdateRunnable = () -> {
            updateWifiStatus();
            updateBatteryStatusManually();
            
            // 继续定时10秒后执行
            statusUpdateHandler.postDelayed(statusUpdateRunnable, 10000);
        };
        
        // 立即执行一次
        statusUpdateHandler.post(statusUpdateRunnable);
        
        Log.i(TAG, "定时状态更新已启动（10秒间隔）");
    }

    /**
     * 停止定时状态更新
     */
    private void stopStatusUpdateTimer() {
        if (statusUpdateRunnable != null && statusUpdateHandler != null) {
            statusUpdateHandler.removeCallbacks(statusUpdateRunnable);
            Log.i(TAG, "定时状态更新已停止");
        }
    }

    /**
     * 更新电量状态
     */
    private void updateBatteryStatus(int batteryPct, boolean isCharging) {
        if (tvBatteryPercent != null) {
            tvBatteryPercent.setText(batteryPct + "%");
        }
        
        if (ivBatteryIcon != null) {
            // 根据电量百分比设置不同的图标
            if (batteryPct >= 90) {
                ivBatteryIcon.setImageResource(android.R.drawable.ic_menu_info_details);
            } else if (batteryPct >= 60) {
                ivBatteryIcon.setImageResource(android.R.drawable.ic_menu_info_details);
            } else if (batteryPct >= 30) {
                ivBatteryIcon.setImageResource(android.R.drawable.ic_menu_info_details);
            } else {
                // 低电量警告
                ivBatteryIcon.setImageResource(android.R.drawable.ic_dialog_alert);
            }
        }
        
        // 更新充电图标
        updateChargingIcon(isCharging);
    }

    /**
     * 手动更新电量状态
     */
    private void updateBatteryStatusManually() {
        IntentFilter ifilter = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
        Intent batteryStatus = registerReceiver(null, ifilter);
        
        if (batteryStatus != null) {
            int level = batteryStatus.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = batteryStatus.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
            int status = batteryStatus.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
            
            if (level != -1 && scale != -1) {
                int batteryPct = (int) ((level / (float) scale) * 100);
                boolean isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                                   status == BatteryManager.BATTERY_STATUS_FULL;
                
                updateBatteryStatus(batteryPct, isCharging);
            }
        }
    }

    /**
     * 更新WiFi状态
     */
    private void updateWifiStatus() {
        if (ivWifiIcon == null) {
            return;
        }
        
        WifiManager wifiManager = (WifiManager) getApplicationContext().getSystemService(Context.WIFI_SERVICE);
        ConnectivityManager connManager = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        
        if (wifiManager == null || connManager == null) {
            return;
        }
        
        boolean isWifiEnabled = wifiManager.isWifiEnabled();
        NetworkInfo networkInfo = connManager.getNetworkInfo(ConnectivityManager.TYPE_WIFI);
        boolean isWifiConnected = networkInfo != null && networkInfo.isConnected();
        
        if (isWifiConnected) {
            // WiFi已连接，根据信号强度显示不同图标
            WifiInfo wifiInfo = wifiManager.getConnectionInfo();
            int rssi = wifiInfo.getRssi();
            int level = WifiManager.calculateSignalLevel(rssi, 4); // 0-3级
            
            // 使用系统图标表示WiFi强度
            if (level >= 3) {
                ivWifiIcon.setImageResource(android.R.drawable.presence_online);
            } else if (level >= 2) {
                ivWifiIcon.setImageResource(android.R.drawable.presence_online);
            } else if (level >= 1) {
                ivWifiIcon.setImageResource(android.R.drawable.presence_away);
            } else {
                ivWifiIcon.setImageResource(android.R.drawable.presence_busy);
            }
            
            ivWifiIcon.setVisibility(View.VISIBLE);
        } else if (isWifiEnabled) {
            // WiFi开启但未连接
            ivWifiIcon.setImageResource(android.R.drawable.presence_offline);
            ivWifiIcon.setVisibility(View.VISIBLE);
        } else {
            // WiFi关闭
            ivWifiIcon.setVisibility(View.GONE);
        }
    }

    /**
     * 更新充电图标显示
     */
    private void updateChargingIcon(boolean isCharging) {
        if (ivChargingIcon != null) {
            ivChargingIcon.setVisibility(isCharging ? View.VISIBLE : View.GONE);
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();

        Log.i(TAG, "========== 销毁LiveActivity ==========");

        // 停止状态更新定时器
        stopStatusUpdateTimer();

        // 注销广播接收器
        if (batteryReceiver != null) {
            unregisterReceiver(batteryReceiver);
        }
        if (wifiReceiver != null) {
            unregisterReceiver(wifiReceiver);
        }

        // 销毁RTC服务
        if (rtcService != null) {
            rtcService.stopVoiceChat();
            rtcService.leaveRoom();
            rtcService.destroy();
        }

        // 销毁字幕服务
        if (subtitleService != null) {
            subtitleService.clearSubtitle();
            subtitleService.destroy();
        }

        Log.i(TAG, "LiveActivity已销毁");
    }
}
