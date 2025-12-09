package com.ghkjgod.ha;

import com.ghkjgod.ha.model.HAArea;
import com.ghkjgod.ha.model.HADeviceWithArea;
import com.google.gson.Gson;
import com.google.gson.JsonObject;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Home Assistant Function Call 接口
 * 需求3: 方便后续封装成 function call 进行调用
 *
 * 提供统一的 JSON 格式接口，便于 AI 或其他系统调用
 */
public class HAFunctionCall {
    private static final String TAG = "HAFunctionCall";

    private final HomeAssistantService haService;
    private final DeviceController deviceController;
    private final Gson gson;

    public HAFunctionCall() {
        this.haService = HomeAssistantService.getInstance();
        this.deviceController = new DeviceController(haService, haService.webSocketClient);
        this.gson = new Gson();
    }

    /**
     * 统一的 Function Call 入口
     * @param functionName 函数名称
     * @param parameters JSON 格式的参数
     * @return JSON 格式的结果
     */
    public String call(String functionName, String parameters) {
        try {
            JsonObject params = gson.fromJson(parameters, JsonObject.class);

            switch (functionName) {
                case "list_all_devices":
                    return listAllDevices();

                case "list_devices_in_area":
                    String areaName = params.get("area_name").getAsString();
                    return listDevicesInArea(areaName);

                case "list_areas":
                    return listAreas();

                case "control_device":
                    return controlDevice(params);

                case "turn_on_device":
                    String entityIdOn = params.get("entity_id").getAsString();
                    return turnOnDevice(entityIdOn);

                case "turn_off_device":
                    String entityIdOff = params.get("entity_id").getAsString();
                    return turnOffDevice(entityIdOff);

                case "toggle_device":
                    String entityIdToggle = params.get("entity_id").getAsString();
                    return toggleDevice(entityIdToggle);

                case "set_light_brightness":
                    String lightId = params.get("entity_id").getAsString();
                    int brightness = params.get("brightness").getAsInt();
                    return setLightBrightness(lightId, brightness);

                default:
                    return createErrorResponse("Unknown function: " + functionName);
            }
        } catch (Exception e) {
            return createErrorResponse("Error: " + e.getMessage());
        }
    }

    /**
     * 列出所有设备及其位置信息
     */
    private String listAllDevices() {
        List<HADeviceWithArea> devices = haService.getAllDevicesWithArea();

        JsonObject result = new JsonObject();
        result.addProperty("success", true);
        result.addProperty("count", devices.size());
        result.add("devices", gson.toJsonTree(devices));

        return gson.toJson(result);
    }

    /**
     * 列出指定区域的设备
     */
    private String listDevicesInArea(String areaName) {
        List<HADeviceWithArea> devices = haService.getDevicesByAreaName(areaName);

        JsonObject result = new JsonObject();
        result.addProperty("success", true);
        result.addProperty("area_name", areaName);
        result.addProperty("count", devices.size());
        result.add("devices", gson.toJsonTree(devices));

        return gson.toJson(result);
    }

    /**
     * 列出所有区域
     */
    private String listAreas() {
        List<HAArea> areas = haService.getAllAreas();

        JsonObject result = new JsonObject();
        result.addProperty("success", true);
        result.addProperty("count", areas.size());
        result.add("areas", gson.toJsonTree(areas));

        return gson.toJson(result);
    }

    /**
     * 控制设备（通用）
     */
    private String controlDevice(JsonObject params) {
        String entityId = params.get("entity_id").getAsString();
        String action = params.get("action").getAsString();

        Map<String, Object> extraParams = null;
        if (params.has("params")) {
            extraParams = gson.fromJson(params.get("params"), Map.class);
        }

        // 如果指定了区域，验证设备是否在该区域
        if (params.has("area_name")) {
            String areaName = params.get("area_name").getAsString();
            boolean success = deviceController.controlDeviceInArea(areaName, entityId, action, extraParams);
            return createSuccessResponse(success, "Device " + entityId + " " + action + " in area " + areaName);
        } else {
            boolean success = deviceController.controlDevice(entityId, action, extraParams);
            return createSuccessResponse(success, "Device " + entityId + " " + action);
        }
    }


    /**
     * 打开设备
     */
    private String turnOnDevice(String entityId) {
        boolean success = deviceController.turnOn(entityId);
        return createSuccessResponse(success, "Turn on " + entityId);
    }

    /**
     * 关闭设备
     */
    private String turnOffDevice(String entityId) {
        boolean success = deviceController.turnOff(entityId);
        return createSuccessResponse(success, "Turn off " + entityId);
    }

    /**
     * 切换设备状态
     */
    private String toggleDevice(String entityId) {
        boolean success = deviceController.toggle(entityId);
        return createSuccessResponse(success, "Toggle " + entityId);
    }

    /**
     * 设置灯光亮度
     */
    private String setLightBrightness(String entityId, int brightness) {
        boolean success = deviceController.setLightBrightness(entityId, brightness);
        return createSuccessResponse(success, "Set brightness of " + entityId + " to " + brightness);
    }

    /**
     * 创建成功响应
     */
    private String createSuccessResponse(boolean success, String message) {
        JsonObject result = new JsonObject();
        result.addProperty("success", success);
        result.addProperty("message", message);
        return gson.toJson(result);
    }

    /**
     * 创建错误响应
     */
    private String createErrorResponse(String error) {
        JsonObject result = new JsonObject();
        result.addProperty("success", false);
        result.addProperty("error", error);
        return gson.toJson(result);
    }

    // ========== 便捷方法（直接返回对象而非 JSON 字符串）==========

    /**
     * 连接到 Home Assistant
     */
    public boolean connect(String serverUrl, String accessToken) {
        return haService.connect(serverUrl, accessToken);
    }

    /**
     * 获取所有设备（返回对象）
     */
    public List<HADeviceWithArea> getAllDevices() {
        return haService.getAllDevicesWithArea();
    }

    /**
     * 获取指定区域的设备（返回对象）
     */
    public List<HADeviceWithArea> getDevicesInArea(String areaName) {
        return haService.getDevicesByAreaName(areaName);
    }

    /**
     * 获取所有区域（返回对象）
     */
    public List<HAArea> getAreas() {
        return haService.getAllAreas();
    }

    /**
     * 控制设备（返回布尔值）
     */
    public boolean control(String entityId, String action, Map<String, Object> params) {
        return deviceController.controlDevice(entityId, action, params);
    }

    /**
     * 控制指定区域的设备（返回布尔值）
     */
    public boolean controlInArea(String areaName, String entityId, String action, Map<String, Object> params) {
        return deviceController.controlDeviceInArea(areaName, entityId, action, params);
    }
}

