package com.ghkjgod.ha;

import android.util.Log;

import com.ghkjgod.ha.model.HADeviceWithArea;
import com.ghkjgod.ha.model.HaEntity;
import com.ghkjgod.ha.websocket.HAWebSocketClient;
import com.google.gson.JsonObject;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * 设备控制器
 * 提供设备控制功能
 */
public class DeviceController {
    private static final String TAG = "DeviceController";
    
    private final HomeAssistantService haService;
    private final HAWebSocketClient webSocketClient;
    
    public DeviceController(HomeAssistantService haService, HAWebSocketClient webSocketClient) {
        this.haService = haService;
        this.webSocketClient = webSocketClient;
    }
    
    /**
     * 需求2: 控制指定区域的指定设备
     * @param areaName 区域名称
     * @param entityId 实体ID（如 "light.living_room"）
     * @param action 动作（如 "turn_on", "turn_off", "toggle"）
     * @param params 额外参数（如亮度、颜色等）
     * @return 是否成功
     */
    public boolean controlDeviceInArea(String areaName, String entityId, String action, Map<String, Object> params) {
        // 验证设备是否在指定区域
        List<HADeviceWithArea> devicesInArea = haService.getDevicesByAreaName(areaName);
        boolean deviceFound = false;
        
        for (HADeviceWithArea device : devicesInArea) {
            if (device.getEntityId().equals(entityId)) {
                deviceFound = true;
                break;
            }
        }
        
        if (!deviceFound) {
            Log.e(TAG, "Device " + entityId + " not found in area " + areaName);
            return false;
        }
        
        // 执行控制
        return controlDevice(entityId, action, params);
    }
    
    /**
     * 控制设备（不验证区域）
     * @param entityId 实体ID
     * @param action 动作
     * @param params 参数
     * @return 是否成功
     */
    public boolean controlDevice(String entityId, String action, Map<String, Object> params) {
        // 从 entityId 中提取 domain
        String domain = extractDomain(entityId);
        if (domain == null) {
            Log.e(TAG, "Invalid entity ID: " + entityId);
            return false;
        }
        
        // 准备服务数据
        Map<String, Object> serviceData = new HashMap<>();
        serviceData.put("entity_id", entityId);
        if (params != null) {
            serviceData.putAll(params);
        }
        
        final boolean[] success = {false};
        final CountDownLatch latch = new CountDownLatch(1);
        
        webSocketClient.callService(domain, action, serviceData, new HAWebSocketClient.ResponseCallback() {
            @Override
            public void onResponse(JsonObject response) {
                success[0] = true;
                Log.d(TAG, "Device control successful: " + entityId + " -> " + action);
                latch.countDown();
            }
            
            @Override
            public void onError(String error) {
                Log.e(TAG, "Device control failed: " + error);
                latch.countDown();
            }
        });
        
        try {
            latch.await(5, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Log.e(TAG, "Timeout waiting for control response", e);
        }
        
        return success[0];
    }
    
    /**
     * 打开设备
     */
    public boolean turnOn(String entityId) {
        return controlDevice(entityId, "turn_on", null);
    }
    
    /**
     * 关闭设备
     */
    public boolean turnOff(String entityId) {
        return controlDevice(entityId, "turn_off", null);
    }
    
    /**
     * 切换设备状态
     */
    public boolean toggle(String entityId) {
        return controlDevice(entityId, "toggle", null);
    }
    
    /**
     * 控制灯光亮度
     * @param entityId 灯光实体ID
     * @param brightness 亮度 (0-255)
     */
    public boolean setLightBrightness(String entityId, int brightness) {
        Map<String, Object> params = new HashMap<>();
        params.put("brightness", brightness);
        return controlDevice(entityId, "turn_on", params);
    }
    
    /**
     * 从实体ID中提取域
     */
    private String extractDomain(String entityId) {
        if (entityId != null && entityId.contains(".")) {
            return entityId.split("\\.")[0];
        }
        return null;
    }
}

