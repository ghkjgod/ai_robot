package com.example.visbotclient;
import android.Manifest;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.media.AudioManager;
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
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.VideoView;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.graphics.Bitmap;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.ghkjgod.tools.AdvTools;
import com.ss.bytertc.engine.UserInfo;
import com.ss.bytertc.engine.data.RemoteStreamKey;
import com.ss.bytertc.engine.handler.IRTCEngineEventHandler;
import com.ss.bytertc.engine.handler.IRTCRoomEventHandler;
import com.ss.bytertc.engine.type.MediaStreamType;
import com.ss.bytertc.engine.type.RoomState;
import com.ss.bytertc.engine.type.RoomStateChangeReason;

import com.ghkjgod.service.RtcService;
import com.ghkjgod.service.EmotionService;
import com.ghkjgod.service.SubtitleService;
import com.ghkjgod.service.WakeupService;
import com.ghkjgod.service.OfflineTTSService;
import com.ghkjgod.service.TosService;
import com.ghkjgod.service.ActionService;
import com.ghkjgod.service.constant.ApiConstants;
import com.ghkjgod.utils.ResourceManager;
import com.ghkjgod.utils.PowerUtil;

/**
 * 语音聊天Activity - 纯音频通话
 * 作为桌面程序的入口Activity
 */
public class ChatActivity extends AppCompatActivity {
    private static final String TAG = "ChatActivity";
    private static final int REQUEST_PERMISSIONS = 100;

    // 注意：APP_ID 已移至 ApiConstants 类统一管理

    private TextView tvRoomInfo;
    private TextView tvStatus;
    private TextView tvSubtitle;
    private VideoView videoView;
    private ImageView ivCameraPreview;
    private ImageView ivChargingIcon;
    private ImageView ivBatteryIcon;
    private ImageView ivWifiIcon;
    private TextView tvBatteryPercent;


    // 初始化进度UI
    private View splashOverlay;
    private ProgressBar circularProgress;
    private ProgressBar progressBar;
    private TextView tvInitStatus;
    private TextView tvProgress;

    // 充电状态监听
    private BroadcastReceiver chargingReceiver;

    // WiFi 和电量状态监听
    private BroadcastReceiver batteryReceiver;
    private BroadcastReceiver wifiReceiver;
    private Handler statusUpdateHandler;
    private Runnable statusUpdateRunnable;

    // 音量下键长按检测 - 用于打开电源菜单
    private View powerMenuOverlay;
    private static final long VOLUME_KEY_LONG_PRESS_TIME = 3000; // 3秒长按
    private boolean volumeKeyLongPressed = false;
    private Handler volumeKeyHandler;
    private Runnable volumeKeyLongPressRunnable;

    // 音量显示
    private TextView tvVolumeIndicator;
    private AudioManager audioManager;
    private Handler volumeHideHandler;
    private Runnable volumeHideRunnable;

    private RtcService rtcService;
    private EmotionService emotionService;
    private SubtitleService subtitleService;
    private WakeupService wakeupService;
    private OfflineTTSService offlineTTSService;
    private TosService tosService;
    private ActionService actionService;
    private com.ghkjgod.service.CameraService cameraService;  // 相机服务

    // 聊天状态
    private boolean isInChat = false;
    private Handler timeoutHandler;
    private Runnable timeoutRunnable;
    private static final long CHAT_TIMEOUT_MS = 60000; // 60秒超时

    // 连续点击检测
    private static final int CLICK_COUNT_THRESHOLD = 8; // 需要点击的次数
    private static final long CLICK_TIME_WINDOW = 3000; // 时间窗口：3秒
    private int clickCount = 0;
    private long firstClickTime = 0;

    // 初始化状态
    private Handler mainHandler;
    private boolean isInitialized = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // 设置全屏模式
        setupFullScreen();

        setContentView(R.layout.activity_chat);

        // 初始化Handler
        mainHandler = new Handler(Looper.getMainLooper());
        timeoutHandler = new Handler(getMainLooper());
        volumeKeyHandler = new Handler(Looper.getMainLooper());

        // 初始化UI
        initViews();



        // 检查权限并开始初始化
        checkPermissions();
    }

    /**
     * 初始化视图
     */
    private void initViews() {
        tvRoomInfo = findViewById(R.id.tv_room_info);
        tvStatus = findViewById(R.id.tv_status);
        tvSubtitle = findViewById(R.id.tv_subtitle);
        videoView = findViewById(R.id.video_view);
        ivCameraPreview = findViewById(R.id.iv_camera_preview);
        ivChargingIcon = findViewById(R.id.iv_charging_icon);
        ivBatteryIcon = findViewById(R.id.iv_battery_icon);
        ivWifiIcon = findViewById(R.id.iv_wifi_icon);
        tvBatteryPercent = findViewById(R.id.tv_battery_percent);
        powerMenuOverlay = findViewById(R.id.power_menu_overlay);
        tvVolumeIndicator = findViewById(R.id.tv_volume_indicator);

        // 初始化AudioManager
        audioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        volumeHideHandler = new Handler(Looper.getMainLooper());

        // 初始化进度UI
        splashOverlay = findViewById(R.id.splash_overlay);
        circularProgress = findViewById(R.id.circular_progress);
        progressBar = findViewById(R.id.progress_bar);
        tvInitStatus = findViewById(R.id.tv_init_status);
        tvProgress = findViewById(R.id.tv_init_progress);

        // 显示初始化界面
        if (splashOverlay != null) {
            splashOverlay.setVisibility(View.VISIBLE);
        }

        // 初始化状态更新Handler
        statusUpdateHandler = new Handler(Looper.getMainLooper());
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
                updateInitStatus("请授予必要权限...", 0);

                ActivityCompat.requestPermissions(this,
                        new String[]{
                                Manifest.permission.RECORD_AUDIO,
                                Manifest.permission.CAMERA
                        },
                        REQUEST_PERMISSIONS);
            } else {
                // 权限已授予
                startResourceInit();
            }
        } else {
            // Android 6.0以下不需要动态请求权限
            startResourceInit();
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
                startResourceInit();
            } else {
                Log.e(TAG, "❌ 权限被拒绝");
                updateInitStatus("权限被拒绝，无法继续", 0);
                Toast.makeText(this, "需要录音和相机权限才能使用应用", Toast.LENGTH_LONG).show();

                // 3秒后重新请求
                mainHandler.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        checkPermissions();
                    }
                }, 3000);
            }
        }
    }

    /**
     * 开始资源初始化
     */
    private void startResourceInit() {
        updateInitStatus("正在检查资源...", 0);

        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    // 检查并初始化资源，带进度回调
                    boolean success = ResourceManager.checkAndInitResources(
                        ChatActivity.this,
                        VisbotApplication.WORK_DIR,
                        new ResourceManager.ProgressCallback() {
                            @Override
                            public void onProgress(final String message, final int progress, final int total) {
                                mainHandler.post(new Runnable() {
                                    @Override
                                    public void run() {
                                        updateInitProgress(message, progress, total);
                                    }
                                });
                            }

                            @Override
                            public void onComplete(final boolean success) {
                                mainHandler.post(new Runnable() {
                                    @Override
                                    public void run() {
                                        if (success) {
                                            onResourceInitSuccess();
                                        } else {
                                            onResourceInitFailed();
                                        }
                                    }
                                });
                            }
                        }
                    );

                } catch (Exception e) {
                    Log.e(TAG, "资源初始化异常", e);
                    mainHandler.post(new Runnable() {
                        @Override
                        public void run() {
                            onResourceInitFailed();
                        }
                    });
                }
            }
        }).start();
    }

    /**
     * 更新初始化状态文本
     */
    private void updateInitStatus(String status, int progress) {
        if (tvInitStatus != null) {
            tvInitStatus.setText(status);
        }
        if (progress > 0) {
            // 有具体进度时，隐藏转圈进度，显示进度条
            if (circularProgress != null) {
                circularProgress.setVisibility(View.GONE);
            }
            if (progressBar != null) {
                progressBar.setVisibility(View.VISIBLE);
                progressBar.setIndeterminate(false);
                progressBar.setProgress(progress);
            }
        } else {
            // 无具体进度时，显示转圈进度，隐藏进度条
            if (circularProgress != null) {
                circularProgress.setVisibility(View.VISIBLE);
            }
            if (progressBar != null) {
                progressBar.setVisibility(View.GONE);
                progressBar.setIndeterminate(true);
            }
        }
    }

    /**
     * 更新初始化进度
     */
    private void updateInitProgress(String message, int progress, int total) {
        if (tvInitStatus != null) {
            tvInitStatus.setText(message);
        }

        if (total > 0) {
            // 有具体进度时，隐藏转圈进度，显示进度条
            if (circularProgress != null) {
                circularProgress.setVisibility(View.GONE);
            }
            if (progressBar != null) {
                progressBar.setVisibility(View.VISIBLE);
                progressBar.setIndeterminate(false);
                progressBar.setMax(total);
                progressBar.setProgress(progress);
            }

            int percentage = (int) ((progress * 100.0f) / total);
            if (tvProgress != null) {
                tvProgress.setText(percentage + "%");
                tvProgress.setVisibility(View.VISIBLE);
            }
        } else {
            // 无具体进度时，显示转圈进度，隐藏进度条
            if (circularProgress != null) {
                circularProgress.setVisibility(View.VISIBLE);
            }
            if (progressBar != null) {
                progressBar.setVisibility(View.GONE);
                progressBar.setIndeterminate(true);
            }
            if (tvProgress != null) {
                tvProgress.setVisibility(View.GONE);
            }
        }
    }

    /**
     * 资源初始化成功
     */
    private void onResourceInitSuccess() {
        Log.i(TAG, "✅ 资源初始化成功");
        updateInitStatus("正在初始化SDK...", 100);

        // 初始化讯飞SDK
        try {
            VisbotApplication.initXunfeiSDK(getApplication());
            Log.i(TAG, "✅ SDK初始化完成");
        } catch (Exception e) {
            Log.e(TAG, "❌ SDK初始化失败", e);
        }

        updateInitStatus("初始化完成", 100);

        // 延迟500ms后隐藏初始化界面并启动应用
        mainHandler.postDelayed(new Runnable() {
            @Override
            public void run() {
                hideInitOverlay();
                startApplication();
            }
        }, 500);
    }

    /**
     * 资源初始化失败
     */
    private void onResourceInitFailed() {
        Log.e(TAG, "❌ 资源初始化失败");
        updateInitStatus("资源初始化失败，正在重试...", 0);

        // 3秒后重试
        mainHandler.postDelayed(new Runnable() {
            @Override
            public void run() {
                startResourceInit();
            }
        }, 3000);
    }

    /**
     * 隐藏初始化覆盖层
     */
    private void hideInitOverlay() {
        if (splashOverlay != null) {
            splashOverlay.setVisibility(View.GONE);
        }
        isInitialized = true;
    }

    /**
     * 启动应用
     */
    private void startApplication() {
        Log.i(TAG, "========== 启动应用 ==========");

        // 显示提示
        Toast.makeText(this, "应用已启动，长按音量下键3秒打开电源菜单", Toast.LENGTH_LONG).show();
        Log.i(TAG, "提示：长按音量下键3秒可打开电源菜单");

        // 设置连续点击监听
        setupClickListener();

        // 初始化表情服务
        initEmotionService();

        // 初始化字幕服务
        initSubtitleService();

        // 初始化语音唤醒服务
        initWakeupService();

        // 初始化离线TTS服务
        initOfflineTTSService();

        // 初始化TOS服务
        initTosService();

        // 初始化Camera服务
        initCameraService();

        // 初始化动作服务
        initActionService();

        // 注册充电状态监听
        registerChargingReceiver();

        // 注册电池状态监听
        registerBatteryReceiver();

        // 注册WiFi状态监听
        registerWifiReceiver();

        // 启动定时状态更新
        startStatusUpdateTimer();

        // 启动语音唤醒（不自动加入房间）
        startWakeup();
    }

    /**
     * 注册充电状态监听
     */
    private void registerChargingReceiver() {
        chargingReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                int status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
                boolean isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                                   status == BatteryManager.BATTERY_STATUS_FULL;

                updateChargingIcon(isCharging);
            }
        };

        IntentFilter filter = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
        registerReceiver(chargingReceiver, filter);

        // Log.i(TAG, "充电状态监听已注册");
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

        // Log.i(TAG, "电量状态监听已注册");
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

        // Log.i(TAG, "WiFi状态监听已注册");
        
        // 立即更新一次WiFi状态
        updateWifiStatus();
    }

    /**
     * 启动定时状态更新（每10秒更新一次）
     */
    private void startStatusUpdateTimer() {
        statusUpdateRunnable = new Runnable() {
            @Override
            public void run() {
                updateWifiStatus();
                updateBatteryStatusManually();
                
                // 继续定时10秒后执行
                statusUpdateHandler.postDelayed(this, 10000);
            }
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

        // Log.i(TAG, "电量状态更新: " + batteryPct + "%, 充电: " + isCharging);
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
            // Log.i(TAG, "WiFi状态: 已连接, 信号强度: " + level + "/3");
        } else if (isWifiEnabled) {
            // WiFi开启但未连接
            ivWifiIcon.setImageResource(android.R.drawable.presence_offline);
            ivWifiIcon.setVisibility(View.VISIBLE);
            // Log.i(TAG, "WiFi状态: 开启但未连接");
        } else {
            // WiFi关闭
            ivWifiIcon.setVisibility(View.GONE);
            // Log.i(TAG, "WiFi状态: 已关闭");
        }
    }

    /**
     * 更新充电图标显示
     */
    private void updateChargingIcon(boolean isCharging) {
        if (ivChargingIcon != null) {
            ivChargingIcon.setVisibility(isCharging ? View.VISIBLE : View.GONE);
            // Log.i(TAG, "充电状态: " + (isCharging ? "充电中" : "未充电"));
        }
    }



    /**
     * 启动音量下键长按检测
     */
    private void startVolumeKeyLongPressDetection() {
        // 取消之前的检测
        cancelVolumeKeyLongPressDetection();

        // 创建长按检测任务
        volumeKeyLongPressRunnable = new Runnable() {
            @Override
            public void run() {
                if (!volumeKeyLongPressed) {
                    volumeKeyLongPressed = true;
                    Log.i(TAG, "!!! 检测到音量下键长按3秒 !!!");
                    Toast.makeText(ChatActivity.this, "音量下键长按3秒", Toast.LENGTH_SHORT).show();
                    showPowerMenu();
                }
            }
        };

        // 3秒后触发
        volumeKeyHandler.postDelayed(volumeKeyLongPressRunnable, VOLUME_KEY_LONG_PRESS_TIME);
        Log.d(TAG, "已启动音量下键长按检测，" + VOLUME_KEY_LONG_PRESS_TIME + "ms后触发");
    }

    /**
     * 取消音量下键长按检测
     */
    private void cancelVolumeKeyLongPressDetection() {
        if (volumeKeyLongPressRunnable != null) {
            volumeKeyHandler.removeCallbacks(volumeKeyLongPressRunnable);
            volumeKeyLongPressRunnable = null;
            Log.d(TAG, "已取消音量下键长按检测");
        }
    }

    /**
     * 监听按键事件
     */
    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        Log.d(TAG, "onKeyDown keyCode: " + keyCode + " event: " + event);

        // 使用音量下键长按3秒打开电源菜单
        if (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
            if (event.getRepeatCount() == 0) {
                volumeKeyLongPressed = false;
                Log.i(TAG, ">>> 音量下键按下，启动3秒长按检测 <<<");

                // 启动长按检测
                startVolumeKeyLongPressDetection();
            }
            return true; // 拦截音量下键
        }

        return super.onKeyDown(keyCode, event);
    }

    @Override
    public boolean onKeyUp(int keyCode, KeyEvent event) {
        Log.d(TAG, "onKeyUp keyCode: " + keyCode + " event: " + event);

        // 音量下键释放
        if (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
            long pressDuration = event.getEventTime() - event.getDownTime();
            Log.i(TAG, ">>> 音量下键释放，按下时长: " + pressDuration + "ms <<<");

            // 取消长按检测
            cancelVolumeKeyLongPressDetection();

            // 如果已经触发了长按，不做其他处理
            if (volumeKeyLongPressed) {
                volumeKeyLongPressed = false;
                return true;
            }

            // 短按处理: 显示音量指示器
            if (pressDuration < VOLUME_KEY_LONG_PRESS_TIME) {
                Log.i(TAG, "音量下键短按");
                showVolumeIndicator();
            }

            return true; // 拦截音量下键
        }

        if (keyCode == KeyEvent.KEYCODE_VOLUME_UP) {
            // 音量上键，显示音量指示器
            showVolumeIndicator();
            return true;
        }

        return super.onKeyUp(keyCode, event);
    }

    /**
     * 显示音量指示器
     */
    private void showVolumeIndicator() {
        if (audioManager == null || tvVolumeIndicator == null) {
            return;
        }

        // 获取当前音量
        int currentVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC);
        int maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
        int volumePercent = (int) ((currentVolume * 100.0f) / maxVolume);

        // 显示音量
        tvVolumeIndicator.setText("音量: " + volumePercent + "%");
        tvVolumeIndicator.setVisibility(View.VISIBLE);

        Log.i(TAG, "当前音量: " + volumePercent + "%");

        // 取消之前的隐藏任务
        if (volumeHideRunnable != null) {
            volumeHideHandler.removeCallbacks(volumeHideRunnable);
        }

        // 2秒后自动隐藏
        volumeHideRunnable = new Runnable() {
            @Override
            public void run() {
                if (tvVolumeIndicator != null) {
                    tvVolumeIndicator.setVisibility(View.GONE);
                }
            }
        };
        volumeHideHandler.postDelayed(volumeHideRunnable, 2000);
    }

    /**
     * 显示电源菜单
     */
    private void showPowerMenu() {
        if (powerMenuOverlay != null) {
            powerMenuOverlay.setVisibility(View.VISIBLE);
            Log.i(TAG, "显示电源菜单");
            Toast.makeText(this, "电源菜单已打开", Toast.LENGTH_SHORT).show();

            // 设置按钮点击事件
            Button btnReboot = powerMenuOverlay.findViewById(R.id.btn_reboot);
            Button btnShutdown = powerMenuOverlay.findViewById(R.id.btn_shutdown);
            Button btnCancel = powerMenuOverlay.findViewById(R.id.btn_power_cancel);

            if (btnReboot != null) {
                btnReboot.setOnClickListener(v -> {
                    hidePowerMenu();
                    rebootDevice();
                });
            }

            if (btnShutdown != null) {
                btnShutdown.setOnClickListener(v -> {
                    hidePowerMenu();
                    shutdownDevice();
                });
            }

            if (btnCancel != null) {
                btnCancel.setOnClickListener(v -> hidePowerMenu());
            }

            // 点击背景关闭菜单
            powerMenuOverlay.setOnClickListener(v -> {
                if (v.getId() == R.id.power_menu_overlay) {
                    hidePowerMenu();
                }
            });
        }
    }

    /**
     * 隐藏电源菜单
     */
    private void hidePowerMenu() {
        if (powerMenuOverlay != null) {
            powerMenuOverlay.setVisibility(View.GONE);
            Log.i(TAG, "隐藏电源菜单");
        }
    }

    /**
     * 重启设备
     */
    private void rebootDevice() {
        Log.i(TAG, "执行重启命令");
        Toast.makeText(this, "正在重启...", Toast.LENGTH_SHORT).show();

        // 使用 PowerUtil 通过反射调用系统 API
        PowerUtil.reboot(this, "user_request");
    }

    /**
     * 关机
     */
    private void shutdownDevice() {
        Log.i(TAG, "执行关机命令");
        Toast.makeText(this, "正在关机...", Toast.LENGTH_SHORT).show();

        // 使用 PowerUtil 通过反射调用系统 API
        PowerUtil.shutDown(this, "user_request");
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
     * 设置连续点击监听
     * 在3秒内连续点击8次跳转到 SettingActivity
     */
    private void setupClickListener() {
        videoView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                long currentTime = System.currentTimeMillis();

                // 如果是第一次点击，或者距离第一次点击超过3秒，重置计数
                if (clickCount == 0 || (currentTime - firstClickTime) > CLICK_TIME_WINDOW) {
                    clickCount = 1;
                    firstClickTime = currentTime;
                    Log.d(TAG, "开始计数，第 1 次点击");
                } else {
                    // 在时间窗口内，增加点击次数
                    clickCount++;
                    Log.d(TAG, "第 " + clickCount + " 次点击");

                    // 如果达到阈值，跳转到 SettingActivity
                    if (clickCount >= CLICK_COUNT_THRESHOLD) {
                        Log.i(TAG, "连续点击 " + CLICK_COUNT_THRESHOLD + " 次，跳转到 SettingActivity");
                        Toast.makeText(ChatActivity.this, "进入设置页面", Toast.LENGTH_SHORT).show();

                        // 跳转到 SettingActivity
                        Intent intent = new Intent(ChatActivity.this, SettingActivity.class);
                        startActivity(intent);

                        // 重置计数
                        clickCount = 0;
                        firstClickTime = 0;
                    }
                }
            }
        });

        Log.i(TAG, "连续点击监听已设置");
    }


    /**
     * 初始化RTC服务
     */
    private void initRtcService() {
        Log.i(TAG, "========== 初始化RTC服务 ==========");

        rtcService = new RtcService(this, ApiConstants.APP_ID);

        // 将表情服务设置到 RtcService 的 AdvTools 中
        rtcService.setEmotionService(emotionService);

        // 将字幕服务设置到 RtcService 中
        rtcService.setSubtitleService(subtitleService);

        // 将离线TTS服务设置到 RtcService 的 AdvTools 中（用于提醒播报）
        if (offlineTTSService != null) {
            rtcService.getAdvTools().setOfflineTTSService(offlineTTSService);
            Log.i(TAG, "离线TTS服务已设置到AdvTools");
        }

        // 设置结束聊天回调
        rtcService.getAdvTools().setEndChatCallback(new AdvTools.EndChatCallback() {
            @Override
            public void onEndChat() {
                Log.i(TAG, "收到结束聊天请求");
                endChatSession();
            }
        });

        // 设置回调
        rtcService.setCallback(new RtcService.RtcCallback() {
            @Override
            public void onEngineInitialized() {
                Log.i(TAG, "RTC引擎初始化完成");
                updateStatus("引擎已初始化");
                updateRoomInfo();
            }

            @Override
            public void onTokenReceived(String token) {
                Log.i(TAG, "Token获取成功");
                updateStatus("正在加入房间...");
                // 获取Token后加入房间
                rtcService.joinRoom(rtcRoomEventHandler);
                // 加入房间后启动语音对话
                rtcService.startVoiceChat();
            }

            @Override
            public void onJoinRoomSuccess(String roomId, String userId) {
                Log.i(TAG, "加入房间成功");
                updateStatus("已加入房间");
                Toast.makeText(ChatActivity.this, "加入房间成功", Toast.LENGTH_SHORT).show();

            }

            @Override
            public void onJoinRoomFailed(String error) {
                Log.e(TAG, "加入房间失败: " + error);
                updateStatus("加入房间失败");
                Toast.makeText(ChatActivity.this, "加入房间失败: " + error, Toast.LENGTH_LONG).show();
            }

            @Override
            public void onUserJoined(String userId) {
                Log.i(TAG, "用户加入: " + userId);
                updateStatus("用户 " + userId + " 加入");
                Toast.makeText(ChatActivity.this, "用户加入", Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onUserLeft(String userId) {
                Log.i(TAG, "用户离开: " + userId);
                updateStatus("用户 " + userId + " 离开");
            }

            @Override
            public void onRemoteAudioReceived(String userId) {
                Log.i(TAG, "收到远端音频: " + userId);
                updateStatus("收到远端音频");
                Toast.makeText(ChatActivity.this, "收到远端音频", Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onError(String error) {
                Log.e(TAG, "错误: " + error);
                updateStatus("错误: " + error);
                Toast.makeText(ChatActivity.this, error, Toast.LENGTH_LONG).show();
            }

            @Override
            public void onWarning(String warning) {
                Log.w(TAG, "警告: " + warning);
            }

            @Override
            public void onBinaryMessageReceived(String uid) {
                // 收到消息，重置超时计时器
                if (isInChat) {
                    resetChatTimeout();
                }
            }

            @Override
            public void onVoiceChatStarted(String taskId) {
                Log.i(TAG, "语音对话已启动 - TaskId: " + taskId);
                updateStatus("语音对话已启动");
                Toast.makeText(ChatActivity.this, "AI语音助手已就绪", Toast.LENGTH_SHORT).show();

                // 标记进入聊天状态
                isInChat = true;

                // 启动超时计时器
                resetChatTimeout();
            }

            @Override
            public void onVoiceChatStopped() {
                Log.i(TAG, "语音对话已停止");
                updateStatus("语音对话已停止");
            }
        });

        // 设置相机预览回调
        rtcService.getAdvTools().setCameraPreviewCallback(new AdvTools.CameraPreviewCallback() {
            @Override
            public void showCameraPreview(Bitmap previewBitmap, int durationMs) {
                ChatActivity.this.showCameraPreview(previewBitmap, durationMs);
            }
        });

        // 初始化引擎
        rtcService.initEngine(engineEventHandler);
    }

    /**
     * 显示拍照预览
     */
    private void showCameraPreview(final Bitmap previewBitmap, int durationMs) {
        runOnUiThread(() -> {
            if (ivCameraPreview != null && previewBitmap != null) {
                Log.i(TAG, "显示拍照预览，时长: " + durationMs + "ms");

                // 显示预览图片
                ivCameraPreview.setImageBitmap(previewBitmap);
                ivCameraPreview.setVisibility(View.VISIBLE);

                // 延迟隐藏
                new android.os.Handler(getMainLooper()).postDelayed(() -> {
                    ivCameraPreview.setVisibility(View.GONE);
                    ivCameraPreview.setImageBitmap(null);
                    // 释放Bitmap
                    if (previewBitmap != null && !previewBitmap.isRecycled()) {
                        previewBitmap.recycle();
                    }
                    Log.i(TAG, "隐藏拍照预览");
                }, durationMs);
            }
        });
    }

    /**
     * 更新房间信息显示
     */
    private void updateRoomInfo() {
        if (rtcService != null) {
            String info = "房间: " + rtcService.getRoomId() + "\n用户: " + rtcService.getUserId();
            tvRoomInfo.setText(info);
        }
    }

    /**
     * 更新状态显示
     */
    private void updateStatus(String status) {
        runOnUiThread(() -> tvStatus.setText("状态: " + status));
    }

    /**
     * 初始化表情服务
     */
    private void initEmotionService() {
        Log.i(TAG, "初始化表情服务");

        // 获取表情服务实例
        emotionService = EmotionService.getInstance(this);

        // 设置 VideoView
        emotionService.setVideoView(videoView);

        // 设置使用小尺寸视频（可根据需要调整）
        emotionService.setUseSmallSize(false);

        // 默认显示 default 表情
        emotionService.showDefault();

        Log.i(TAG, "表情服务初始化完成");
    }

    /**
     * 初始化字幕服务
     */
    private void initSubtitleService() {
        Log.i(TAG, "初始化字幕服务");

        // 创建字幕服务实例
        subtitleService = new SubtitleService();

        // 设置字幕TextView
        subtitleService.setSubtitleTextView(tvSubtitle);

        Log.i(TAG, "字幕服务初始化完成");
    }

    /**
     * 初始化语音唤醒服务
     */
    private void initWakeupService() {
        Log.i(TAG, "初始化语音唤醒服务");

        wakeupService = new WakeupService(this);
        wakeupService.setKeyword("豆包豆包");

        wakeupService.setCallback(new WakeupService.WakeupCallback() {
            @Override
            public void onWakeup(String keyword) {
                Log.i(TAG, "========== 检测到唤醒词: " + keyword + " ==========");
                runOnUiThread(() -> {
                    updateStatus("已唤醒，正在初始化...");
                    Toast.makeText(ChatActivity.this, "你好！", Toast.LENGTH_SHORT).show();

                    // 执行唤醒动作：屏幕变亮，舵机抬头、左右扭动、回中
                    performWakeupActions();

                    // 停止唤醒服务
                    if (wakeupService != null) {
                        wakeupService.stopWakeup();
                        Log.i(TAG, "唤醒服务已停止");
                    }

                    // 等待唤醒服务完全释放麦克风资源（重要！避免与RTC冲突）
                    new android.os.Handler(getMainLooper()).postDelayed(() -> {
                        Log.i(TAG, "唤醒服务资源已释放，开始初始化RTC");

                        // 唤醒后初始化RTC服务并进入聊天室
                        initRtcService();

                        // 延迟一下再进入聊天室，确保RTC初始化完成
                        new android.os.Handler(getMainLooper()).postDelayed(() -> {
                            enterChatRoom();
                        }, 500);
                    }, 300); // 等待300ms确保AudioRecord完全释放
                });
            }

            @Override
            public void onError(String error) {
                Log.e(TAG, "唤醒错误: " + error);
                runOnUiThread(() -> {
                    updateStatus("唤醒错误: " + error);
                });
            }
        });

        Log.i(TAG, "语音唤醒服务初始化完成");
    }

    /**
     * 初始化离线TTS服务
     */
    private void initOfflineTTSService() {
        Log.i(TAG, "初始化离线TTS服务");

        offlineTTSService = new OfflineTTSService();

        Log.i(TAG, "离线TTS服务初始化完成");
    }

    /**
     * 初始化TOS服务
     */
    private void initTosService() {
        Log.i(TAG, "初始化TOS服务");
        tosService = TosService.getInstance(this);
        Log.i(TAG, "TOS服务初始化完成");
    }

    /**
     * 初始化Camera服务
     */
    private void initCameraService() {
        Log.i(TAG, "初始化Camera服务");
        cameraService = com.ghkjgod.service.CameraService.getInstance(this);
        Log.i(TAG, "Camera服务初始化完成");
    }

    /**
     * 初始化动作服务
     */
    private void initActionService() {
        Log.i(TAG, "初始化动作服务");
        actionService = ActionService.getInstance(this);
        
        // 初始状态：舵机低头，屏幕暗
        setScreenBrightness(0.1f);
        if (actionService != null && actionService.isConnected()) {
            actionService.lookDown();
            Log.i(TAG, "初始状态：舵机低头，屏幕变暗");
        }
        
        Log.i(TAG, "动作服务初始化完成");
    }


    /**
     * 启动语音唤醒
     */
    private void startWakeup() {
        Log.i(TAG, "启动语音唤醒");
        updateStatus("等待唤醒...");

        if (wakeupService != null) {
            wakeupService.startWakeup();
        }
    }

    /**
     * 进入聊天室
     */
    private void enterChatRoom() {
        Log.i(TAG, "========== 进入聊天室 ==========");

        if (rtcService == null) {
            Log.e(TAG, "RTC服务未初始化");
            updateStatus("RTC服务未初始化");
            return;
        }

        updateStatus("正在获取Token...");

        // 获取Token并加入房间
        rtcService.fetchToken();
    }

    /**
     * 执行唤醒动作：屏幕变亮，舵机抬头、左右扭动、回中
     */
    private void performWakeupActions() {
        Log.i(TAG, "========== 执行唤醒动作 ==========");
        
        // 1. 屏幕变亮
        setScreenBrightness(1.0f);
        Log.i(TAG, "屏幕已变亮");
        
        // 2. 舵机动作：抬头、左右扭动、回中
        if (actionService != null && actionService.isConnected()) {
            new Thread(() -> {
                try {
                    // 抬头（负值表示抬头）
                    actionService.rotateServo("head", -30.0f, 90);
                    Log.i(TAG, "舵机抬头");
                    Thread.sleep(300);

                    
                } catch (InterruptedException e) {
                    Log.e(TAG, "舵机动作被中断", e);
                }
            }).start();
        } else {
            Log.w(TAG, "动作服务未连接，跳过舵机动作");
        }
    }

    /**
     * 执行离开聊天动作：舵机低头，屏幕变暗
     */
    private void performLeaveChatActions() {
        Log.i(TAG, "========== 执行离开聊天动作 ==========");
        
        // 1. 舵机低头
        if (actionService != null && actionService.isConnected()) {
            actionService.lookDown();
            Log.i(TAG, "舵机低头");
        } else {
            Log.w(TAG, "动作服务未连接，跳过舵机动作");
        }
        
        // 2. 屏幕变暗
        setScreenBrightness(0.1f);
        Log.i(TAG, "屏幕已变暗");
    }

    /**
     * 设置屏幕亮度
     * @param brightness 亮度值 (0.0 - 1.0)，0.0为最暗，1.0为最亮
     */
    private void setScreenBrightness(float brightness) {
        // 确保在UI线程中执行
        runOnUiThread(() -> {
            WindowManager.LayoutParams layoutParams = getWindow().getAttributes();
            layoutParams.screenBrightness = brightness;
            getWindow().setAttributes(layoutParams);
            Log.i(TAG, "屏幕亮度已设置为: " + (int)(brightness * 100) + "%");
        });
    }

    /**
     * 结束聊天会话
     */
    private void endChatSession() {
        Log.i(TAG, "========== 结束聊天会话 ==========");

        if (!isInChat) {
            Log.w(TAG, "当前不在聊天状态");
            return;
        }

        // 取消超时计时器
        cancelChatTimeout();

        // 标记退出聊天状态
        isInChat = false;

        // 执行离开聊天动作：舵机低头，屏幕变暗
        performLeaveChatActions();

        // 先发送告别消息（使用RTC TTS）
        if (rtcService != null) {
            Log.i(TAG, "发送告别消息...");
            rtcService.sendTTSMessage("再见，期待下次和你聊天！", 1); // 高优先级

            // 等待告别消息播放完成（约3秒）
            new android.os.Handler(getMainLooper()).postDelayed(() -> {
                Log.i(TAG, "告别消息播放完成，开始停止语音对话");

                // 停止语音对话
                if (rtcService != null) {
                    rtcService.stopVoiceChat();
                }

                // 离开房间并销毁RTC服务
                new android.os.Handler(getMainLooper()).postDelayed(() -> {
                    if (rtcService != null) {
                        rtcService.leaveRoom();

                        // 延迟销毁RTC服务
                        new android.os.Handler(getMainLooper()).postDelayed(() -> {
                            if (rtcService != null) {
                                rtcService.destroy();
                                rtcService = null;
                                Log.i(TAG, "RTC服务已销毁");
                            }

                            // RTC销毁后，重新启动唤醒服务
                            new android.os.Handler(getMainLooper()).postDelayed(() -> {
                                Log.i(TAG, "准备重新启动唤醒");
                                updateStatus("等待唤醒...");
                                if (wakeupService != null) {
                                    wakeupService.startWakeup();
                                    Log.i(TAG, "唤醒服务已重新启动");
                                }
                            }, 500); // 等待500ms确保RTC完全释放
                        }, 500);
                    }
                }, 500);
            }, 3000); // 等待3秒让告别消息播放完成
        }
    }

    /**
     * 重置聊天超时计时器
     */
    private void resetChatTimeout() {
        // 取消之前的计时器
        cancelChatTimeout();

        // 创建新的超时任务
        timeoutRunnable = new Runnable() {
            @Override
            public void run() {
                Log.i(TAG, "========== 聊天超时（60秒无数据） ==========");
                runOnUiThread(() -> {
                    Toast.makeText(ChatActivity.this, "长时间无互动，自动结束聊天", Toast.LENGTH_SHORT).show();
                    endChatSession();
                });
            }
        };

        // 启刨60秒超时计时器
        timeoutHandler.postDelayed(timeoutRunnable, CHAT_TIMEOUT_MS);
        // Log.i(TAG, "已启动60秒超时计时器");
    }

    /**
     * 取消聊天超时计时器
     */
    private void cancelChatTimeout() {
        if (timeoutRunnable != null) {
            timeoutHandler.removeCallbacks(timeoutRunnable);
            timeoutRunnable = null;
            // Log.i(TAG, "已取消超时计时器");
        }
    }

    /**
     * RTC引擎事件处理器
     */
    IRTCEngineEventHandler engineEventHandler = new IRTCEngineEventHandler() {
        @Override
        public void onWarning(int warn) {
            Log.w(TAG, "【引擎警告】warn code: " + warn);
        }

        @Override
        public void onError(int err) {
            Log.e(TAG, "【引擎错误】error code: " + err);
            runOnUiThread(() -> {
                updateStatus("引擎错误: " + err);
                Toast.makeText(ChatActivity.this, "引擎错误: " + err, Toast.LENGTH_LONG).show();
            });
        }
    };

    /**
     * RTC房间事件处理器
     */
    IRTCRoomEventHandler rtcRoomEventHandler = new IRTCRoomEventHandler() {

        @Override
        public void onRoomStateChanged(String roomId, String uid, int state, String extraInfo) {
            Log.i(TAG, "========== 房间状态改变 ==========");
            Log.i(TAG, "房间ID: " + roomId);
            Log.i(TAG, "用户ID: " + uid);
            Log.i(TAG, "状态码: " + state);
            Log.i(TAG, "额外信息: " + extraInfo);

            String stateMsg = "";
            switch (state) {
                case 0:
                    stateMsg = "加入房间成功";
                    Log.i(TAG, "✅ 成功加入房间！");
                    break;
                case 1:
                    stateMsg = "加入房间失败";
                    Log.e(TAG, "❌ 加入房间失败！");
                    break;
                case 2:
                    stateMsg = "加入房间超时";
                    Log.e(TAG, "⏱️ 加入房间超时！");
                    break;
                case 3:
                    stateMsg = "已断开连接";
                    Log.w(TAG, "🔌 已断开连接！");
                    break;
                default:
                    stateMsg = "未知状态: " + state;
                    Log.w(TAG, "❓ 未知状态: " + state);
            }

            final String finalMsg = stateMsg;
            runOnUiThread(() -> {
                updateStatus(finalMsg);
                Toast.makeText(ChatActivity.this, finalMsg, Toast.LENGTH_SHORT).show();
            });
        }

        @Override
        public void onRoomStateChangedWithReason(String roomId, String uid, RoomState state, RoomStateChangeReason reason) {
            Log.i(TAG, "========== 房间状态改变（详细版） ==========");
            Log.i(TAG, "房间ID: " + roomId);
            Log.i(TAG, "用户ID: " + uid);
            Log.i(TAG, "状态: " + state + " (值:" + state.value() + ")");
            Log.i(TAG, "原因: " + reason + " (值:" + reason.value() + ")");

            String stateMsg = "状态: " + state.toString();
            String reasonMsg = "原因: " + reason.toString();

            Log.i(TAG, stateMsg);
            Log.i(TAG, reasonMsg);

            final String finalMsg = stateMsg + " / " + reasonMsg;
            runOnUiThread(() -> {
                updateStatus(finalMsg);
            });
        }

        @Override
        public void onUserJoined(UserInfo userInfo) {
            Log.i(TAG, "========== 🎉 远端用户加入房间 ==========");
            Log.i(TAG, "用户ID: " + userInfo.getUid());
            Log.i(TAG, "用户额外信息: " + userInfo.getExtraInfo());

            runOnUiThread(() -> {
                String msg = "用户 " + userInfo.getUid() + " 加入房间";
                updateStatus(msg);
                Toast.makeText(ChatActivity.this, msg, Toast.LENGTH_SHORT).show();
            });
        }

        @Override
        public void onUserLeave(String uid, int reason) {
            Log.i(TAG, "========== 👋 远端用户离开房间 ==========");
            Log.i(TAG, "用户ID: " + uid);
            Log.i(TAG, "离开原因: " + reason);

            String reasonMsg = "";
            switch (reason) {
                case 0:
                    reasonMsg = "主动离开";
                    break;
                case 1:
                    reasonMsg = "超时离开";
                    break;
                case 2:
                    reasonMsg = "被踢出";
                    break;
                default:
                    reasonMsg = "未知原因: " + reason;
            }
            Log.i(TAG, "离开原因详情: " + reasonMsg);

            final String finalMsg = reasonMsg;
            runOnUiThread(() -> {
                String msg = "用户 " + uid + " 离开 (" + finalMsg + ")";
                updateStatus(msg);
                Toast.makeText(ChatActivity.this, msg, Toast.LENGTH_SHORT).show();
            });
        }

        public void onUserPublishStream(String uid, MediaStreamType type) {
            Log.i(TAG, "========== 📡 远端用户发布流 ==========");
            Log.i(TAG, "用户ID: " + uid);
            Log.i(TAG, "流类型: " + type);

            // 纯音频模式，只处理音频流
            if (type == MediaStreamType.RTC_MEDIA_STREAM_TYPE_AUDIO ||
                type == MediaStreamType.RTC_MEDIA_STREAM_TYPE_BOTH) {
                Log.i(TAG, "检测到音频流");
                runOnUiThread(() -> {
                    updateStatus("收到远端音频流");
                });
            }
        }

        public void onUserUnpublishStream(String uid, MediaStreamType type, int reason) {
            Log.i(TAG, "========== 📴 远端用户取消发布流 ==========");
            Log.i(TAG, "用户ID: " + uid);
            Log.i(TAG, "流类型: " + type);
            Log.i(TAG, "原因: " + reason);
        }

        public void onFirstRemoteAudioFrame(RemoteStreamKey streamKey) {
            Log.i(TAG, "========== 🔊 远端音频首帧解码 ==========");
            Log.i(TAG, "用户ID: " + streamKey.getUserId());

            runOnUiThread(() -> {
                updateStatus("收到远端音频");
                Toast.makeText(ChatActivity.this, "收到远端音频", Toast.LENGTH_SHORT).show();
            });
        }

        public void onLeaveRoom(int reason) {
            Log.i(TAG, "========== 本地用户离开房间 ==========");
            Log.i(TAG, "离开原因: " + reason);
            
            runOnUiThread(() -> {
                updateStatus("已离开房间");
            });
        }

        public void onRoomWarning(int warn) {
            Log.w(TAG, "【房间警告】warn code: " + warn);
        }

        public void onRoomError(int err) {
            Log.e(TAG, "【房间错误】error code: " + err);
            runOnUiThread(() -> {
                updateStatus("房间错误: " + err);
                Toast.makeText(ChatActivity.this, "房间错误: " + err, Toast.LENGTH_LONG).show();
            });
        }
    };

    @Override
    protected void onDestroy() {
        super.onDestroy();
        Log.i(TAG, "========== Activity 销毁 ==========");

        // 取消超时计时器
        cancelChatTimeout();

        // 取消音量键长按检测
        cancelVolumeKeyLongPressDetection();

        // 停止定时状态更新
        stopStatusUpdateTimer();

        // 注销充电状态监听
        if (chargingReceiver != null) {
            try {
                unregisterReceiver(chargingReceiver);
                // Log.i(TAG, "充电状态监听已注销");
            } catch (Exception e) {
                Log.e(TAG, "注销充电监听失败", e);
            }
        }

        // 注销电池状态监听
        if (batteryReceiver != null) {
            try {
                unregisterReceiver(batteryReceiver);
                // Log.i(TAG, "电池状态监听已注销");
            } catch (Exception e) {
                Log.e(TAG, "注销电池监听失败", e);
            }
        }

        // 注销WiFi状态监听
        if (wifiReceiver != null) {
            try {
                unregisterReceiver(wifiReceiver);
                // Log.i(TAG, "WiFi状态监听已注销");
            } catch (Exception e) {
                Log.e(TAG, "注销WiFi监听失败", e);
            }
        }

        // 停止语音唤醒
        if (wakeupService != null) {
            wakeupService.destroy();
            Log.i(TAG, "语音唤醒服务已销毁");
        }

        // 停止离线TTS
        if (offlineTTSService != null) {
            offlineTTSService.destroy();
            Log.i(TAG, "离线TTS服务已销毁");
        }

        // 释放动作服务
        if (actionService != null) {
            actionService.release();
            Log.i(TAG, "动作服务已释放");
        }

        // 停止表情播放
        if (emotionService != null) {
            emotionService.stop();
            Log.i(TAG, "表情播放已停止");
        }

        // 销毁字幕服务
        if (subtitleService != null) {
            subtitleService.destroy();
            Log.i(TAG, "字幕服务已销毁");
        }

        // 停止语音对话，然后销毁RTC服务
        if (rtcService != null) {
            // 先停止语音对话
            rtcService.stopVoiceChat();

            // 延迟500ms销毁，确保 stopVoiceChat 请求发送完成
            new android.os.Handler(getMainLooper()).postDelayed(() -> {
                if (rtcService != null) {
                    rtcService.destroy();
                }
            }, 500);
        }

        Log.i(TAG, "Activity资源已全部释放");
    }

    @Override
    protected void onPause() {
        super.onPause();
        // 暂停表情播放
        if (emotionService != null) {
            emotionService.pause();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        // 恢复表情播放
        if (emotionService != null) {
            emotionService.resume();
        }
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            // 重新设置全屏模式（防止被系统UI打断）
            setupFullScreen();
        }
    }


}
