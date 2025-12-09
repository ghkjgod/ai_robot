package com.ghkjgod.ha;

import android.util.Log;

import com.ghkjgod.ha.model.HAArea;
import com.ghkjgod.ha.model.HADevice;
import com.ghkjgod.ha.model.HADeviceWithArea;
import com.ghkjgod.ha.model.HaEntity;
import com.ghkjgod.ha.websocket.ConnectionState;
import com.ghkjgod.ha.websocket.ConnectionStateListener;
import com.ghkjgod.ha.websocket.HAWebSocketClient;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Home Assistant 服务类（增强版）
 *
 * 功能特性：
 * - 设备列表、区域查询、设备控制
 * - 设备注册表支持
 * - 连接状态管理
 * - 自动重连
 */
public class HomeAssistantService {
    private static final String TAG = "HomeAssistantService";

    private static HomeAssistantService instance;
    HAWebSocketClient webSocketClient;  // package-private for DeviceController
    private final Gson gson;

    // 缓存数据
    private Map<String, HAArea> areaCache = new HashMap<>();
    private Map<String, HADevice> deviceCache = new HashMap<>();
    private Map<String, HaEntity> entityCache = new HashMap<>();
    private Map<String, String> entityToAreaMap = new HashMap<>();
    private Map<String, String> entityToDeviceMap = new HashMap<>();

    private HomeAssistantService() {
        this.gson = new Gson();
        this.webSocketClient = new HAWebSocketClient();
    }

    public static synchronized HomeAssistantService getInstance() {
        if (instance == null) {
            instance = new HomeAssistantService();
        }
        return instance;
    }

    /**
     * 添加连接状态监听器
     */
    public void addConnectionStateListener(ConnectionStateListener listener) {
        webSocketClient.addStateListener(listener);
    }

    /**
     * 移除连接状态监听器
     */
    public void removeConnectionStateListener(ConnectionStateListener listener) {
        webSocketClient.removeStateListener(listener);
    }

    /**
     * 获取连接状态
     */
    public ConnectionState getConnectionState() {
        return webSocketClient.getConnectionState();
    }

    /**
     * 是否已连接
     */
    public boolean isConnected() {
        return webSocketClient.isConnected();
    }

    /**
     * 连接到 Home Assistant 服务器
     * @param serverUrl 服务器地址，例如 "ws://192.168.1.100:8123"
     * @param accessToken 访问令牌
     * @return 是否连接成功
     */
    public boolean connect(String serverUrl, String accessToken) {
        return connect(serverUrl, accessToken, true);
    }

    /**
     * 连接到 Home Assistant 服务器
     * @param serverUrl 服务器地址，例如 "ws://192.168.1.100:8123"
     * @param accessToken 访问令牌
     * @param enableAutoReconnect 是否启用自动重连
     * @return 是否连接成功
     */
    public boolean connect(String serverUrl, String accessToken, boolean enableAutoReconnect) {
        boolean connected = webSocketClient.connect(serverUrl, accessToken, enableAutoReconnect);
        if (connected) {
            Log.d(TAG, "Connected to Home Assistant");
            // 连接成功后，加载基础数据
            loadBaseData();
        }
        return connected;
    }

    /**
     * 断开连接
     */
    public void disconnect() {
        webSocketClient.disconnect();
        clearCache();
    }

    /**
     * 清理缓存
     */
    private void clearCache() {
        areaCache.clear();
        deviceCache.clear();
        entityCache.clear();
        entityToAreaMap.clear();
        entityToDeviceMap.clear();
    }

    /**
     * 加载基础数据（区域、设备、实体注册表等）
     * 使用 CountDownLatch 等待所有数据加载完成
     */
    private void loadBaseData() {
        final CountDownLatch latch = new CountDownLatch(3); // 等待3个异步任务完成

        // 加载区域数据
        loadAreas(latch);
        // 加载设备注册表
        loadDeviceRegistry(latch);
        // 加载实体注册表（包含实体与区域、设备的关联）
        loadEntityRegistry(latch);

        // 等待所有数据加载完成
        try {
            boolean completed = latch.await(10, TimeUnit.SECONDS);
            if (completed) {
                Log.d(TAG, "All base data loaded successfully");
            } else {
                Log.w(TAG, "Timeout waiting for base data to load");
            }
        } catch (InterruptedException e) {
            Log.e(TAG, "Interrupted while waiting for base data", e);
        }
    }

    private void loadAreas(final CountDownLatch latch) {
        webSocketClient.getAreaRegistry(new HAWebSocketClient.ResponseCallback() {
            @Override
            public void onResponse(JsonObject response) {
                try {
                    JsonArray result = response.getAsJsonArray("result");
                    areaCache.clear();

                    for (JsonElement element : result) {
                        JsonObject areaObj = element.getAsJsonObject();
                        HAArea area = new HAArea();
                        area.setAreaId(areaObj.get("area_id").getAsString());
                        area.setName(areaObj.get("name").getAsString());
                        if (areaObj.has("picture") && !areaObj.get("picture").isJsonNull()) {
                            area.setPicture(areaObj.get("picture").getAsString());
                        }
                        areaCache.put(area.getAreaId(), area);
                    }

                    Log.d(TAG, "Loaded " + areaCache.size() + " areas");
                } catch (Exception e) {
                    Log.e(TAG, "Error loading areas", e);
                } finally {
                    latch.countDown();
                }
            }

            @Override
            public void onError(String error) {
                Log.e(TAG, "Error loading areas: " + error);
                latch.countDown();
            }
        });
    }

    private void loadDeviceRegistry(final CountDownLatch latch) {
        webSocketClient.getDeviceRegistry(new HAWebSocketClient.ResponseCallback() {
            @Override
            public void onResponse(JsonObject response) {
                try {
                    JsonArray result = response.getAsJsonArray("result");
                    deviceCache.clear();

                    for (JsonElement element : result) {
                        JsonObject deviceObj = element.getAsJsonObject();
                        HADevice device = gson.fromJson(deviceObj, HADevice.class);
                        deviceCache.put(device.getId(), device);
                    }

                    Log.d(TAG, "Loaded " + deviceCache.size() + " devices");
                } catch (Exception e) {
                    Log.e(TAG, "Error loading device registry", e);
                } finally {
                    latch.countDown();
                }
            }

            @Override
            public void onError(String error) {
                Log.e(TAG, "Error loading device registry: " + error);
                latch.countDown();
            }
        });
    }

    private void loadEntityRegistry(final CountDownLatch latch) {
        webSocketClient.getEntityRegistry(new HAWebSocketClient.ResponseCallback() {
            @Override
            public void onResponse(JsonObject response) {
                try {
                    JsonArray result = response.getAsJsonArray("result");
                    entityToAreaMap.clear();
                    entityToDeviceMap.clear();

                    for (JsonElement element : result) {
                        JsonObject entityReg = element.getAsJsonObject();
                        String entityId = entityReg.get("entity_id").getAsString();

                        // 区域映射
                        if (entityReg.has("area_id") && !entityReg.get("area_id").isJsonNull()) {
                            String areaId = entityReg.get("area_id").getAsString();
                            entityToAreaMap.put(entityId, areaId);
                        }

                        // 设备映射
                        if (entityReg.has("device_id") && !entityReg.get("device_id").isJsonNull()) {
                            String deviceId = entityReg.get("device_id").getAsString();
                            entityToDeviceMap.put(entityId, deviceId);
                        }
                    }

                    Log.d(TAG, "Loaded entity registry: " + entityToAreaMap.size() +
                            " area mappings, " + entityToDeviceMap.size() + " device mappings");
                } catch (Exception e) {
                    Log.e(TAG, "Error loading entity registry", e);
                } finally {
                    latch.countDown();
                }
            }

            @Override
            public void onError(String error) {
                Log.e(TAG, "Error loading entity registry: " + error);
                latch.countDown();
            }
        });
    }



    /**
     * 判断实体是否为真实可控制设备
     * 过滤掉系统实体、虚拟实体、辅助实体等
     */
    private boolean isControllableDevice(HaEntity entity) {
        String domain = entity.getDomain();
        String entityId = entity.getEntityId();

        // 排除的域（这些通常不是真实设备）
        // conversation: 对话助手
        // event: 事件
        // sun: 太阳位置
        // zone: 区域/地理围栏
        // person: 人员
        // weather: 天气（通常是服务，不是设备）
        // tts: 文字转语音服务
        // update: 更新实体
        // sensor: 传感器（大部分是虚拟的或派生的）
        // button: 按钮（很多是虚拟的配置按钮）
        if (domain.equals("conversation") ||
            domain.equals("event") ||
            domain.equals("sun") ||
            domain.equals("zone") ||
            domain.equals("person") ||
            domain.equals("weather") ||
            domain.equals("tts") ||
            domain.equals("update")) {
            return false;
        }

        // 排除 backup 相关的实体
        if (entityId.startsWith("sensor.backup_") ||
            entityId.startsWith("event.backup_")) {
            return false;
        }

        // 排除 sun 相关的传感器
        if (entityId.startsWith("sensor.sun_")) {
            return false;
        }

        // 对于 sensor 域，只保留有真实设备ID的传感器
        if (domain.equals("sensor")) {
            String deviceId = entity.getDeviceId();
            // 如果没有关联设备ID，很可能是虚拟传感器
            if (deviceId == null || deviceId.isEmpty()) {
                return false;
            }
        }

        // 对于 button 域，只保留有真实设备ID的按钮
        if (domain.equals("button")) {
            String deviceId = entity.getDeviceId();
            // 如果没有关联设备ID，很可能是虚拟按钮
            if (deviceId == null || deviceId.isEmpty()) {
                return false;
            }
        }

        // 保留的可控制设备域
        // light: 灯光
        // switch: 开关
        // climate: 空调/温控
        // fan: 风扇
        // cover: 窗帘/遮阳
        // lock: 门锁
        // media_player: 媒体播放器
        // vacuum: 扫地机器人
        // camera: 摄像头
        // alarm_control_panel: 报警控制面板
        // number: 数字输入（通常是设备参数）
        // select: 选择器（通常是设备模式）

        return true;
    }

    /**
     * 需求1: 列出所有的设备及其位置信息
     * @return 设备及区域信息列表
     */
    public List<HADeviceWithArea> getAllDevicesWithArea() {
        final List<HADeviceWithArea> result = new ArrayList<>();
        final CountDownLatch latch = new CountDownLatch(1);

        webSocketClient.getStates(new HAWebSocketClient.ResponseCallback() {
            @Override
            public void onResponse(JsonObject response) {
                try {
                    JsonArray states = response.getAsJsonArray("result");
                    int totalEntities = 0;
                    int filteredEntities = 0;

                    for (JsonElement element : states) {
                        JsonObject stateObj = element.getAsJsonObject();
                        totalEntities++;

                        // 解析实体
                        HaEntity entity = gson.fromJson(stateObj, HaEntity.class);
                        entityCache.put(entity.getEntityId(), entity);

                        // 获取实体对应的设备ID
                        String deviceId = entityToDeviceMap.get(entity.getEntityId());
                        if (deviceId != null) {
                            entity.setDeviceId(deviceId);
                        }

                        // 获取实体对应的区域
                        String areaId = entityToAreaMap.get(entity.getEntityId());
                        HAArea area = null;
                        if (areaId != null) {
                            area = areaCache.get(areaId);
                            entity.setAreaId(areaId);
                            if (area != null) {
                                entity.setAreaName(area.getName());
                            }
                        }

                        // 过滤：只添加真实可控制设备
                        if (isControllableDevice(entity)) {
                            HADeviceWithArea deviceWithArea = new HADeviceWithArea(entity, area);
                            result.add(deviceWithArea);
                        } else {
                            filteredEntities++;
                        }
                    }

                    Log.d(TAG, "Loaded " + result.size() + " controllable devices (filtered out " +
                          filteredEntities + " non-device entities from " + totalEntities + " total)");
                } catch (Exception e) {
                    Log.e(TAG, "Error loading devices", e);
                } finally {
                    latch.countDown();
                }
            }

            @Override
            public void onError(String error) {
                Log.e(TAG, "Error loading devices: " + error);
                latch.countDown();
            }
        });

        try {
            latch.await(10, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Log.e(TAG, "Timeout waiting for devices", e);
        }

        return result;
    }

    /**
     * 根据区域名称获取该区域的所有设备
     * @param areaName 区域名称
     * @return 该区域的设备列表
     */
    public List<HADeviceWithArea> getDevicesByAreaName(String areaName) {
        List<HADeviceWithArea> allDevices = getAllDevicesWithArea();
        List<HADeviceWithArea> result = new ArrayList<>();

        for (HADeviceWithArea device : allDevices) {
            if (device.getAreaName() != null && device.getAreaName().equals(areaName)) {
                result.add(device);
            }
        }

        return result;
    }

    /**
     * 根据区域ID获取该区域的所有设备
     * @param areaId 区域ID
     * @return 该区域的设备列表
     */
    public List<HADeviceWithArea> getDevicesByAreaId(String areaId) {
        List<HADeviceWithArea> allDevices = getAllDevicesWithArea();
        List<HADeviceWithArea> result = new ArrayList<>();

        for (HADeviceWithArea device : allDevices) {
            if (device.getAreaId() != null && device.getAreaId().equals(areaId)) {
                result.add(device);
            }
        }

        return result;
    }

    /**
     * 获取所有区域
     * @return 区域列表
     */
    public List<HAArea> getAllAreas() {
        return new ArrayList<>(areaCache.values());
    }

    /**
     * 获取所有设备
     * @return 设备列表
     */
    public List<HADevice> getAllDevices() {
        return new ArrayList<>(deviceCache.values());
    }

    /**
     * 根据区域ID获取设备注册表中的设备列表
     * @param areaId 区域ID
     * @return 该区域的设备列表（来自设备注册表）
     */
    public List<HADevice> getDevicesFromRegistryByAreaId(String areaId) {
        List<HADevice> result = new ArrayList<>();
        for (HADevice device : deviceCache.values()) {
            if (areaId != null && areaId.equals(device.getAreaId())) {
                result.add(device);
            }
        }
        return result;
    }

    /**
     * 根据设备ID获取设备
     * @param deviceId 设备ID
     * @return 设备对象，如果不存在返回null
     */
    public HADevice getDeviceById(String deviceId) {
        return deviceCache.get(deviceId);
    }

    /**
     * 根据区域ID获取区域
     * @param areaId 区域ID
     * @return 区域对象，如果不存在返回null
     */
    public HAArea getAreaById(String areaId) {
        return areaCache.get(areaId);
    }

    /**
     * 获取设备控制器
     * @return DeviceController 实例
     */
    public DeviceController getDeviceController() {
        return new DeviceController(this, webSocketClient);
    }

    /**
     * 获取缓存统计信息（用于调试）
     */
    public String getCacheStats() {
        return String.format("Areas: %d, Devices: %d, Entities: %d, " +
                "Entity-Area mappings: %d, Entity-Device mappings: %d",
                areaCache.size(), deviceCache.size(), entityCache.size(),
                entityToAreaMap.size(), entityToDeviceMap.size());
    }
}
