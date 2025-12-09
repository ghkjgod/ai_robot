package com.example.visbotclient;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.visbotclient.adapter.DeviceAdapter;
import com.example.visbotclient.model.DeviceItem;
import com.ghkjgod.ha.DeviceController;
import com.ghkjgod.ha.HomeAssistantService;
import com.ghkjgod.ha.model.HAArea;
import com.ghkjgod.ha.model.HADevice;
import com.ghkjgod.ha.model.HADeviceWithArea;
import com.ghkjgod.ha.model.HaEntity;
import com.ghkjgod.ha.websocket.ConnectionState;
import com.ghkjgod.ha.websocket.ConnectionStateListener;
import com.ghkjgod.tools.ToolsListGenerator;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Home Assistant 设备控制Activity（重构版）
 *
 * 功能：
 * - 设备列表展示
 * - 点击设备展开控制面板
 * - 根据设备类型显示不同控制选项
 * - 支持灯光、风扇、空调等设备控制
 */
public class HAActivity extends AppCompatActivity {
    private static final String TAG = "HAActivity";

    // UI组件
    private TextView tvBack;
    private TextView tvConnectionState;
    private RecyclerView rvDevices;
    private LinearLayout llLoading;
    private LinearLayout llEmpty;
    private Button btnConnect;

    // 适配器和数据
    private DeviceAdapter deviceAdapter;
    private List<DeviceItem> deviceItems = new ArrayList<>();

    // 服务和控制器
    private HomeAssistantService haService;
    private DeviceController deviceController;
    private ExecutorService executorService;
    private Handler mainHandler;

    // 连接状态监听器
    private final ConnectionStateListener connectionStateListener = new ConnectionStateListener() {
        @Override
        public void onStateChanged(ConnectionState oldState, ConnectionState newState) {
            runOnUiThread(() -> {
                updateConnectionStateUI(newState);
                if (newState == ConnectionState.CONNECTED) {
                    loadDevices();
                }
            });
        }

        @Override
        public void onError(String error, Throwable exception) {
            runOnUiThread(() -> {
                Toast.makeText(HAActivity.this, "错误: " + error, Toast.LENGTH_SHORT).show();
                Log.e(TAG, "Connection error: " + error, exception);
            });
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // 设置全屏模式
        hideSystemUI();

        setContentView(R.layout.activity_ha);

        // 初始化
        executorService = Executors.newCachedThreadPool();
        mainHandler = new Handler(Looper.getMainLooper());
        haService = HomeAssistantService.getInstance();

        initViews();
        setupAdapter();
        setupListeners();

        // 添加连接状态监听器
        haService.addConnectionStateListener(connectionStateListener);

        // 更新初始状态
        updateConnectionStateUI(haService.getConnectionState());

        // 如果已连接，加载设备列表
        if (haService.isConnected()) {
            loadDevices();
        } else {
            showEmpty(true);
        }

        // 生成并输出完整的 Tools 列表（用于测试）
        generateToolsList();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            hideSystemUI();
        }
    }

    /**
     * 隐藏系统UI（全屏模式）
     */
    private void hideSystemUI() {
        View decorView = getWindow().getDecorView();
        decorView.setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                        | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_FULLSCREEN);
    }

    /**
     * 初始化视图
     */
    private void initViews() {
        tvBack = findViewById(R.id.tv_back);
        tvConnectionState = findViewById(R.id.tv_connection_state);
        rvDevices = findViewById(R.id.rv_devices);
        llLoading = findViewById(R.id.ll_loading);
        llEmpty = findViewById(R.id.ll_empty);
        btnConnect = findViewById(R.id.btn_connect);

        // 设置返回按钮
        tvBack.setOnClickListener(v -> finish());
    }

    /**
     * 设置适配器
     */
    private void setupAdapter() {
        deviceAdapter = new DeviceAdapter(new DeviceAdapter.OnDeviceControlListener() {
            @Override
            public void onTurnOn(String entityId) {
                controlDevice(entityId, "turn_on", null, "开启");
            }

            @Override
            public void onTurnOff(String entityId) {
                controlDevice(entityId, "turn_off", null, "关闭");
            }

            @Override
            public void onToggle(String entityId) {
                controlDevice(entityId, "toggle", null, "切换");
            }

            @Override
            public void onSetBrightness(String entityId, int brightness) {
                Map<String, Object> params = new HashMap<>();
                params.put("brightness", brightness);
                controlDevice(entityId, "turn_on", params, "设置亮度: " + brightness);
            }

            @Override
            public void onSetTemperature(String entityId, float temperature) {
                Map<String, Object> params = new HashMap<>();
                params.put("temperature", temperature);
                controlDevice(entityId, "set_temperature", params, "设置温度: " + temperature + "°C");
            }

            @Override
            public void onSetFanSpeed(String entityId, String speed) {
                Map<String, Object> params = new HashMap<>();
                params.put("percentage", getSpeedPercentage(speed));
                controlDevice(entityId, "set_percentage", params, "设置风速: " + speed);
            }

            @Override
            public void onSetHvacMode(String entityId, String mode) {
                Map<String, Object> params = new HashMap<>();
                params.put("hvac_mode", mode);
                controlDevice(entityId, "set_hvac_mode", params, "设置模式: " + mode);
            }
        });

        rvDevices.setLayoutManager(new LinearLayoutManager(this));
        rvDevices.setAdapter(deviceAdapter);
    }

    /**
     * 设置监听器
     */
    private void setupListeners() {
        btnConnect.setOnClickListener(v -> showConnectDialog());
    }

    /**
     * 显示连接对话框
     */
    private void showConnectDialog() {
        // 加载保存的配置
        String savedServerUrl = SettingActivity.getServerUrl(this);
        String savedToken = SettingActivity.getAccessToken(this);

        View dialogView = getLayoutInflater().inflate(R.layout.dialog_ha_config, null);
        EditText etServerUrl = dialogView.findViewById(R.id.et_server_url);
        EditText etToken = dialogView.findViewById(R.id.et_access_token);

        if (!savedServerUrl.isEmpty()) {
            etServerUrl.setText(savedServerUrl);
        }
        if (!savedToken.isEmpty()) {
            etToken.setText(savedToken);
        }

        new AlertDialog.Builder(this)
                .setTitle("连接到 Home Assistant")
                .setView(dialogView)
                .setPositiveButton("连接", (dialog, which) -> {
                    String serverUrl = etServerUrl.getText().toString().trim();
                    String token = etToken.getText().toString().trim();

                    if (serverUrl.isEmpty() || token.isEmpty()) {
                        Toast.makeText(this, "请填写完整信息", Toast.LENGTH_SHORT).show();
                        return;
                    }

                    connectToHA(serverUrl, token);
                })
                .setNegativeButton("取消", null)
                .show();
    }

    /**
     * 连接到 Home Assistant
     */
    private void connectToHA(String serverUrl, String accessToken) {
        showLoading(true);
        showEmpty(false);

        executorService.execute(() -> {
            try {
                boolean connected = haService.connect(serverUrl, accessToken, true);

                mainHandler.post(() -> {
                    if (connected) {
                        Log.d(TAG, "========== 连接成功后状态 ==========");
                        Log.d(TAG, "haService.isConnected(): " + haService.isConnected());
                        Log.d(TAG, "haService.getConnectionState(): " + haService.getConnectionState());
                        Log.d(TAG, "haService instance: " + haService);
                        Log.d(TAG, "====================================");

                        deviceController = haService.getDeviceController();
                        Toast.makeText(this, "连接成功！", Toast.LENGTH_SHORT).show();
                        loadDevices();
                    } else {
                        showLoading(false);
                        showEmpty(true);
                        Toast.makeText(this, "连接失败", Toast.LENGTH_SHORT).show();
                    }
                });
            } catch (Exception e) {
                Log.e(TAG, "连接失败", e);
                mainHandler.post(() -> {
                    showLoading(false);
                    showEmpty(true);
                    Toast.makeText(this, "连接错误: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
            }
        });
    }




    /**
     * 加载设备列表
     */
    private void loadDevices() {
        showLoading(true);
        showEmpty(false);

        executorService.execute(() -> {
            try {
                List<HADevice> devices = haService.getAllDevices();
                List<HADeviceWithArea> devicesWithArea = haService.getAllDevicesWithArea();

                Log.d(TAG, "========== 获取设备列表 - 原始响应 ==========");
                Log.d(TAG, "设备总数: " + devices.size());

                // 创建设备ID到实体列表的映射
                Map<String, List<HaEntity>> deviceToEntitiesMap = new HashMap<>();
                for (HADeviceWithArea dwa : devicesWithArea) {
                    HaEntity entity = dwa.getEntity();
                    if (entity != null && entity.getDeviceId() != null) {
                        if (!deviceToEntitiesMap.containsKey(entity.getDeviceId())) {
                            deviceToEntitiesMap.put(entity.getDeviceId(), new ArrayList<>());
                        }
                        deviceToEntitiesMap.get(entity.getDeviceId()).add(entity);
                    }
                }

                // 打印原始设备数据
                int index = 1;
                for (HADevice device : devices) {
                    Log.d(TAG, "[" + index + "] 原始数据: " + device.toString());
                    List<HaEntity> entities = deviceToEntitiesMap.get(device.getId());
                    if (entities != null && !entities.isEmpty()) {
                        Log.d(TAG, "    关联实体 (" + entities.size() + " 个):");
                        for (HaEntity entity : entities) {
                            Log.d(TAG, "      - " + entity.getEntityId() +
                                " (类型: " + entity.getDomain() + ", 状态: " + entity.getState() + ")");
                        }
                    }
                    index++;
                }
                Log.d(TAG, "========================================");

                // 创建 DeviceItem 列表
                List<DeviceItem> items = new ArrayList<>();
                for (HADevice device : devices) {
                    List<HaEntity> entities = deviceToEntitiesMap.get(device.getId());
                    if (entities != null && !entities.isEmpty()) {
                        String areaName = null;
                        if (device.getAreaId() != null) {
                            HAArea area = haService.getAreaById(device.getAreaId());
                            if (area != null) {
                                areaName = area.getName();
                            }
                        }
                        items.add(new DeviceItem(device, entities, areaName));
                    }
                }

                // 打印格式化输出
                Log.d(TAG, "========== 获取设备列表 - 格式化输出 ==========");
                Log.d(TAG, "找到 " + items.size() + " 个设备");
                for (DeviceItem item : items) {
                    Log.d(TAG, "  • " + item.getDevice().getDisplayName() +
                        " [" + item.getAreaName() + "] [" + item.getPrimaryType() + "]");
                    Log.d(TAG, "    " + item.getDevice().getManufacturer() + " " + item.getDevice().getModel());
                    Log.d(TAG, "    实体数: " + item.getEntities().size());
                    for (HaEntity entity : item.getEntities()) {
                        Log.d(TAG, "      - " + entity.getEntityId() + ": " + entity.getState());
                    }
                }
                Log.d(TAG, "==========================================");

                mainHandler.post(() -> {
                    deviceItems = items;
                    deviceAdapter.setDevices(deviceItems);
                    showLoading(false);

                    if (items.isEmpty()) {
                        showEmpty(true);
                    } else {
                        showEmpty(false);
                    }

                    Log.d(TAG, "加载了 " + items.size() + " 个设备");
                });

            } catch (Exception e) {
                Log.e(TAG, "加载设备失败", e);
                mainHandler.post(() -> {
                    showLoading(false);
                    showEmpty(true);
                    Toast.makeText(this, "加载设备失败: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
            }
        });
    }

    /**
     * 控制设备
     */
    private void controlDevice(String entityId, String action, Map<String, Object> params, String description) {
        if (deviceController == null) {
            Toast.makeText(this, "设备控制器未初始化", Toast.LENGTH_SHORT).show();
            return;
        }

        executorService.execute(() -> {
            try {
                Log.d(TAG, "========== 设备控制指令 ==========");
                Log.d(TAG, "操作描述: " + description);
                Log.d(TAG, "实体ID: " + entityId);
                Log.d(TAG, "动作: " + action);

                boolean success;
                String domain = entityId.split("\\.")[0];
                Log.d(TAG, "设备域: " + domain);

                if (params == null) {
                    Log.d(TAG, "参数: 无");
                    Log.d(TAG, "指令类型: 简单开关操作");

                    // 简单的开关操作
                    switch (action) {
                        case "turn_on":
                            Log.d(TAG, "调用方法: deviceController.turnOn()");
                            Log.d(TAG, "发送指令: " + domain + ".turn_on");
                            success = deviceController.turnOn(entityId);
                            break;
                        case "turn_off":
                            Log.d(TAG, "调用方法: deviceController.turnOff()");
                            Log.d(TAG, "发送指令: " + domain + ".turn_off");
                            success = deviceController.turnOff(entityId);
                            break;
                        case "toggle":
                            Log.d(TAG, "调用方法: deviceController.toggle()");
                            Log.d(TAG, "发送指令: " + domain + ".toggle");
                            success = deviceController.toggle(entityId);
                            break;
                        default:
                            Log.d(TAG, "调用方法: deviceController.controlDevice()");
                            Log.d(TAG, "发送指令: " + domain + "." + action);
                            success = deviceController.controlDevice(entityId, action, null);
                            break;
                    }
                } else {
                    Log.d(TAG, "参数: " + params.toString());
                    Log.d(TAG, "指令类型: 带参数操作");

                    // 带参数的操作
                    if ("turn_on".equals(action) && "light".equals(domain)) {
                        // 灯光亮度控制
                        int brightness = (int) params.get("brightness");
                        Log.d(TAG, "调用方法: deviceController.setLightBrightness()");
                        Log.d(TAG, "发送指令: light.turn_on");
                        Log.d(TAG, "亮度值: " + brightness);
                        success = deviceController.setLightBrightness(entityId, brightness);
                    } else {
                        // 其他带参数的操作
                        Log.d(TAG, "调用方法: deviceController.controlDevice()");
                        Log.d(TAG, "发送指令: " + domain + "." + action);
                        Log.d(TAG, "指令参数详情:");
                        for (Map.Entry<String, Object> entry : params.entrySet()) {
                            Log.d(TAG, "  - " + entry.getKey() + ": " + entry.getValue());
                        }
                        success = deviceController.controlDevice(entityId, action, params);
                    }
                }

                Log.d(TAG, "执行结果: " + (success ? "成功" : "失败"));
                Log.d(TAG, "====================================");

                final boolean finalSuccess = success;
                mainHandler.post(() -> {
                    if (finalSuccess) {
                        Toast.makeText(this, description + " 成功", Toast.LENGTH_SHORT).show();
                        // 延迟刷新设备列表以获取最新状态
                        mainHandler.postDelayed(this::loadDevices, 500);
                    } else {
                        Toast.makeText(this, description + " 失败", Toast.LENGTH_SHORT).show();
                    }
                });

            } catch (Exception e) {
                Log.e(TAG, "控制设备失败: " + entityId, e);
                Log.e(TAG, "异常详情: " + e.getMessage());
                Log.e(TAG, "====================================");
                mainHandler.post(() -> {
                    Toast.makeText(this, "控制失败: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
            }
        });
    }

    /**
     * 更新连接状态UI
     */
    private void updateConnectionStateUI(ConnectionState state) {
        String stateText;
        switch (state) {
            case CONNECTED:
                stateText = "● 已连接";
                break;
            case CONNECTING:
                stateText = "○ 连接中...";
                break;
            case DISCONNECTED:
                stateText = "○ 未连接";
                break;
            case RECONNECTING:
                stateText = "○ 重连中...";
                break;
            default:
                stateText = "○ 未知";
                break;
        }
        tvConnectionState.setText(stateText);
    }

    /**
     * 显示/隐藏加载状态
     */
    private void showLoading(boolean show) {
        llLoading.setVisibility(show ? View.VISIBLE : View.GONE);
        rvDevices.setVisibility(show ? View.GONE : View.VISIBLE);
    }

    /**
     * 显示/隐藏空状态
     */
    private void showEmpty(boolean show) {
        llEmpty.setVisibility(show ? View.VISIBLE : View.GONE);
        rvDevices.setVisibility(show ? View.GONE : View.VISIBLE);
    }

    /**
     * 将风速转换为百分比
     */
    private int getSpeedPercentage(String speed) {
        switch (speed) {
            case "low":
                return 33;
            case "medium":
                return 66;
            case "high":
                return 100;
            default:
                return 50;
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();

        // 移除连接状态监听器
        if (haService != null) {
            haService.removeConnectionStateListener(connectionStateListener);
        }

        // 关闭线程池
        if (executorService != null && !executorService.isShutdown()) {
            executorService.shutdown();
        }
    }

    /**
     * 生成并输出完整的 Tools 列表（用于测试）
     */
    private void generateToolsList() {
        executorService.execute(() -> {
            try {
                Log.i(TAG, "========== 开始生成 Tools 列表 ==========");

                // 生成工具名称列表
                String nameList = ToolsListGenerator.generateToolsNameList(this);
                Log.i(TAG, nameList);

                // 生成完整的 JSON 格式 Tools 列表
                String jsonList = ToolsListGenerator.generateToolsList(this);
                Log.i(TAG, "\n完整 JSON 格式:\n" + jsonList);

                Log.i(TAG, "========== Tools 列表生成完成 ==========");
            } catch (Exception e) {
                Log.e(TAG, "生成 Tools 列表失败", e);
            }
        });
    }
}
