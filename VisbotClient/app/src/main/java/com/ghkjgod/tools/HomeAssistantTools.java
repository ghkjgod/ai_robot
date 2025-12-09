package com.ghkjgod.tools;

import android.content.Context;
import android.util.Log;

import com.example.visbotclient.SettingActivity;
import com.ghkjgod.ha.DeviceController;
import com.ghkjgod.ha.HomeAssistantService;
import com.ghkjgod.ha.model.HAArea;
import com.ghkjgod.ha.model.HADeviceWithArea;
import com.ghkjgod.ha.model.HaEntity;
import com.ghkjgod.service.FunctionCall;
import com.google.gson.Gson;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Home Assistant 工具服务
 * 提供 Home Assistant 设备控制和查询功能
 * 参考 homeassistant-mcp 的工具封装逻辑
 */
public class HomeAssistantTools {
    private static final String TAG = "HomeAssistantTools";

    private HomeAssistantService haService;
    private DeviceController deviceController;
    private static HomeAssistantTools instance;
    private final Gson gson;
    private Context context;

    /**
     * 私有构造函数
     */
    private HomeAssistantTools() {
        this.gson = new Gson();
        this.haService = HomeAssistantService.getInstance();
    }

    /**
     * 获取单例实例
     */
    public static synchronized HomeAssistantTools getInstance() {
        if (instance == null) {
            instance = new HomeAssistantTools();
        }
        return instance;
    }

    /**
     * 设置 Home Assistant 服务
     */
    public void setHomeAssistantService(HomeAssistantService service) {
        this.haService = service;
        this.deviceController = service.getDeviceController();
        Log.i(TAG, "HomeAssistantService 已设置");
    }

    /**
     * 初始化（确保服务已连接）
     * @param context 上下文,用于读取配置
     */
    public void initialize(Context context) {
        this.context = context;

        if (haService == null) {
            haService = HomeAssistantService.getInstance();
        }
        if (deviceController == null && haService != null) {
            deviceController = haService.getDeviceController();
        }

        Log.i(TAG, "HomeAssistantTools 已初始化");

        // 如果未连接,尝试自动连接
        if (!haService.isConnected()) {
            autoConnect();
        } else {
            Log.i(TAG, "Home Assistant 已连接");
        }
    }

    /**
     * 自动连接到 Home Assistant
     */
    private void autoConnect() {
        if (context == null) {
            Log.w(TAG, "Context 为空,无法自动连接");
            return;
        }

        String serverUrl = SettingActivity.getServerUrl(context);
        String accessToken = SettingActivity.getAccessToken(context);

        if (serverUrl.isEmpty() || accessToken.isEmpty()) {
            Log.w(TAG, "未配置 Home Assistant 服务器地址或访问令牌,跳过自动连接");
            Log.w(TAG, "请在设置中配置 Home Assistant 连接信息");
            return;
        }

        Log.i(TAG, "尝试自动连接到 Home Assistant: " + serverUrl);

        // 在后台线程中连接
        new Thread(() -> {
            try {
                boolean connected = haService.connect(serverUrl, accessToken, true);
                if (connected) {
                    Log.i(TAG, "✅ Home Assistant 自动连接成功");
                    deviceController = haService.getDeviceController();
                } else {
                    Log.w(TAG, "❌ Home Assistant 自动连接失败");
                }
            } catch (Exception e) {
                Log.e(TAG, "Home Assistant 自动连接出错", e);
            }
        }).start();
    }

    // ==================== 设备查询工具 ====================

    /**
     * 列出所有设备
     */
    @FunctionCall(
        description = "【必须首先调用】列出所有HA设备。操作设备前第一步必须调用此工具获取设备列表",
        notifyLLM = true
    )
    public String listDevices() {
        Log.i(TAG, "列出所有设备");
        Log.d(TAG, "haService == null: " + (haService == null));
        if (haService != null) {
            Log.d(TAG, "haService.isConnected(): " + haService.isConnected());
            Log.d(TAG, "haService.getConnectionState(): " + haService.getConnectionState());
            Log.d(TAG, "haService instance: " + haService);
        }

        if (haService == null || !haService.isConnected()) {
            return "错误：Home Assistant 未连接";
        }

        List<HADeviceWithArea> devices = haService.getAllDevicesWithArea();

        if (devices.isEmpty()) {
            return "当前没有任何设备";
        }

        StringBuilder result = new StringBuilder();
        result.append("设备列表（共 ").append(devices.size()).append(" 个）：\n\n");

        // 按域分组
        Map<String, Integer> domainCount = new HashMap<>();
        for (HADeviceWithArea device : devices) {
            HaEntity entity = device.getEntity();
            String domain = entity.getDomain();
            Integer count = domainCount.get(domain);
            domainCount.put(domain, (count == null ? 0 : count) + 1);
        }

        result.append("设备类型统计：\n");
        for (Map.Entry<String, Integer> entry : domainCount.entrySet()) {
            result.append("- ").append(entry.getKey()).append(": ").append(entry.getValue()).append(" 个\n");
        }

        result.append("\n详细列表：\n");
        for (int i = 0; i < Math.min(devices.size(), 50); i++) {
            HADeviceWithArea device = devices.get(i);
            HaEntity entity = device.getEntity();
            result.append(i + 1).append(". ")
                  .append(entity.getFriendlyName())
                  .append(" (").append(entity.getEntityId()).append(")")
                  .append(" - 状态: ").append(entity.getState())
                  .append(" - 区域: ").append(device.getAreaName())
                  .append("\n");
        }

        if (devices.size() > 50) {
            result.append("\n... 还有 ").append(devices.size() - 50).append(" 个设备未显示");
        }

        return result.toString();
    }

    /**
     * 列出所有区域
     */
    @FunctionCall(
        description = "列出所有HA区域",
        notifyLLM = true
    )
    public String listAreas() {
        Log.i(TAG, "列出所有区域");

        if (haService == null || !haService.isConnected()) {
            return "错误：Home Assistant 未连接";
        }

        List<HAArea> areas = haService.getAllAreas();

        if (areas.isEmpty()) {
            return "当前没有任何区域";
        }

        StringBuilder result = new StringBuilder();
        result.append("区域列表（共 ").append(areas.size()).append(" 个）：\n\n");

        for (int i = 0; i < areas.size(); i++) {
            HAArea area = areas.get(i);
            result.append(i + 1).append(". ")
                  .append(area.getName())
                  .append(" (ID: ").append(area.getAreaId()).append(")")
                  .append("\n");
        }

        return result.toString();
    }

    /**
     * 列出指定区域的设备
     */
    @FunctionCall(
        description = "列出指定区域的所有设备",
        paramDescriptions = {"区域名称"},
        requiredParams = {"areaName"},
        notifyLLM = true
    )
    public String listDevicesInArea(String areaName) {
        Log.i(TAG, "列出区域设备: " + areaName);

        if (haService == null || !haService.isConnected()) {
            return "错误：Home Assistant 未连接";
        }

        List<HADeviceWithArea> devices = haService.getDevicesByAreaName(areaName);

        if (devices.isEmpty()) {
            return "区域 '" + areaName + "' 中没有设备，或该区域不存在";
        }

        StringBuilder result = new StringBuilder();
        result.append("区域 '").append(areaName).append("' 的设备（共 ").append(devices.size()).append(" 个）：\n\n");

        for (int i = 0; i < devices.size(); i++) {
            HADeviceWithArea device = devices.get(i);
            HaEntity entity = device.getEntity();
            result.append(i + 1).append(". ")
                  .append(entity.getFriendlyName())
                  .append(" (").append(entity.getEntityId()).append(")")
                  .append(" - 状态: ").append(entity.getState())
                  .append("\n");
        }

        return result.toString();
    }

    /**
     * 获取设备状态
     */
    @FunctionCall(
        description = "【操作设备前必须调用】获取设备当前状态、属性和该类型设备支持的服务。控制设备前必须先调用此工具",
        paramDescriptions = {"设备实体ID，格式'domain.name'"},
        requiredParams = {"entityId"},
        notifyLLM = true
    )
    public String getDeviceState(String entityId) {
        Log.i(TAG, "获取设备状态和可用服务: " + entityId);

        if (haService == null || !haService.isConnected()) {
            return "错误：Home Assistant 未连接";
        }

        List<HADeviceWithArea> allDevices = haService.getAllDevicesWithArea();

        for (HADeviceWithArea device : allDevices) {
            HaEntity entity = device.getEntity();
            if (entity.getEntityId().equals(entityId)) {
                StringBuilder result = new StringBuilder();
                result.append("设备信息：\n");
                result.append("名称：").append(entity.getFriendlyName()).append("\n");
                result.append("实体ID：").append(entity.getEntityId()).append("\n");
                result.append("状态：").append(entity.getState()).append("\n");
                result.append("域：").append(entity.getDomain()).append("\n");

                if (device.getAreaName() != null) {
                    result.append("区域：").append(device.getAreaName()).append("\n");
                }

                // 添加属性信息
                Map<String, Object> attributes = entity.getAttributes();
                if (attributes != null && !attributes.isEmpty()) {
                    result.append("\n属性：\n");
                    for (Map.Entry<String, Object> entry : attributes.entrySet()) {
                        result.append("- ").append(entry.getKey()).append(": ")
                              .append(entry.getValue()).append("\n");
                    }
                }

                // 添加该设备类型支持的服务
                result.append("\n").append(getAvailableServicesInfo(entity.getDomain()));

                return result.toString();
            }
        }

        return "未找到设备：" + entityId;
    }

    /**
     * 获取设备类型支持的服务（内部辅助方法）
     */
    private String getAvailableServicesInfo(String domain) {
        StringBuilder result = new StringBuilder();
        result.append("该类型设备 '").append(domain).append("' 支持的常用服务：\n\n");

        switch (domain.toLowerCase()) {
            case "light":
                result.append("1. turn_on - 打开灯光\n");
                result.append("   可选参数: brightness (0-255), rgb_color ([R,G,B]), color_temp, transition\n\n");
                result.append("2. turn_off - 关闭灯光\n");
                result.append("   可选参数: transition\n\n");
                result.append("3. toggle - 切换灯光状态\n\n");
                break;

            case "switch":
                result.append("1. turn_on - 打开开关\n\n");
                result.append("2. turn_off - 关闭开关\n\n");
                result.append("3. toggle - 切换开关状态\n\n");
                break;

            case "climate":
                result.append("1. turn_on - 打开空调/暖气\n\n");
                result.append("2. turn_off - 关闭空调/暖气\n\n");
                result.append("3. set_temperature - 设置温度\n");
                result.append("   必需参数: temperature (温度值)\n\n");
                result.append("4. set_hvac_mode - 设置模式\n");
                result.append("   必需参数: hvac_mode (heat/cool/auto/off/dry/fan_only)\n\n");
                result.append("5. set_fan_mode - 设置风扇模式\n");
                result.append("   必需参数: fan_mode (auto/low/medium/high)\n\n");
                break;

            case "cover":
                result.append("1. open_cover - 打开窗帘/车库门\n\n");
                result.append("2. close_cover - 关闭窗帘/车库门\n\n");
                result.append("3. stop_cover - 停止移动\n\n");
                result.append("4. set_cover_position - 设置位置\n");
                result.append("   必需参数: position (0-100)\n\n");
                break;

            case "fan":
                result.append("1. turn_on - 打开风扇\n\n");
                result.append("2. turn_off - 关闭风扇\n\n");
                result.append("3. toggle - 切换风扇状态\n\n");
                result.append("4. set_percentage - 设置风速\n");
                result.append("   必需参数: percentage (0-100)\n\n");
                break;

            case "media_player":
                result.append("1. turn_on - 打开媒体播放器\n\n");
                result.append("2. turn_off - 关闭媒体播放器\n\n");
                result.append("3. media_play - 播放\n\n");
                result.append("4. media_pause - 暂停\n\n");
                result.append("5. media_stop - 停止\n\n");
                result.append("6. volume_set - 设置音量\n");
                result.append("   必需参数: volume_level (0.0-1.0)\n\n");
                result.append("7. media_next_track - 下一曲\n\n");
                result.append("8. media_previous_track - 上一曲\n\n");
                break;

            case "scene":
                result.append("1. turn_on - 激活场景\n\n");
                break;

            case "script":
                result.append("1. turn_on - 执行脚本\n\n");
                break;

            default:
                result.append("通用服务（大多数设备支持）：\n");
                result.append("1. turn_on - 打开设备\n\n");
                result.append("2. turn_off - 关闭设备\n\n");
                result.append("3. toggle - 切换设备状态\n\n");
                result.append("\n提示：使用 get_device_state 查看设备的 attributes 可以了解更多支持的功能\n");
                break;
        }

        return result.toString();
    }

    // ==================== 设备控制工具 ====================

    /**
     * 打开设备
     */
    @FunctionCall(
        description = "打开设备（灯光、开关、空调等）。操作前建议先调用getDeviceState查看当前状态",
        paramDescriptions = {"设备实体ID，格式'domain.name'"},
        requiredParams = {"entityId"},
        notifyLLM = true
    )
    public String turnOn(String entityId) {
        Log.i(TAG, "打开设备: " + entityId);

        if (haService == null || !haService.isConnected()) {
            return "错误：Home Assistant 未连接";
        }

        if (deviceController == null) {
            deviceController = haService.getDeviceController();
        }

        boolean success = deviceController.turnOn(entityId);

        if (success) {
            return "成功打开设备：" + entityId;
        } else {
            return "打开设备失败：" + entityId;
        }
    }

    /**
     * 关闭设备
     */
    @FunctionCall(
        description = "关闭设备（灯光、开关、空调等）。操作前建议先调用getDeviceState查看当前状态",
        paramDescriptions = {"设备实体ID，格式'domain.name'"},
        requiredParams = {"entityId"},
        notifyLLM = true
    )
    public String turnOff(String entityId) {
        Log.i(TAG, "关闭设备: " + entityId);

        if (haService == null || !haService.isConnected()) {
            return "错误：Home Assistant 未连接";
        }

        if (deviceController == null) {
            deviceController = haService.getDeviceController();
        }

        boolean success = deviceController.turnOff(entityId);

        if (success) {
            return "成功关闭设备：" + entityId;
        } else {
            return "关闭设备失败：" + entityId;
        }
    }


    /**
     * 设置灯光亮度
     */
    @FunctionCall(
        description = "设置灯光亮度。操作前建议先调用getDeviceState查看设备状态和支持的属性",
        paramDescriptions = {
            "灯光实体ID，格式'light.name'",
            "亮度值0-255"
        },
        requiredParams = {"entityId", "brightness"},
        notifyLLM = true
    )
    public String setLightBrightness(String entityId, String brightness) {
        Log.i(TAG, "设置灯光亮度: " + entityId + " -> " + brightness);

        if (haService == null || !haService.isConnected()) {
            return "错误：Home Assistant 未连接";
        }

        if (deviceController == null) {
            deviceController = haService.getDeviceController();
        }

        try {
            int brightnessValue = Integer.parseInt(brightness);

            if (brightnessValue < 0 || brightnessValue > 255) {
                return "错误：亮度值必须在 0-255 之间";
            }

            boolean success = deviceController.setLightBrightness(entityId, brightnessValue);

            if (success) {
                return "成功设置灯光亮度：" + entityId + " -> " + brightnessValue;
            } else {
                return "设置灯光亮度失败：" + entityId;
            }
        } catch (NumberFormatException e) {
            return "错误：亮度值必须是数字";
        }
    }

    /**
     * 通用设备控制
     */
    @FunctionCall(
        description = "【重要】通用设备控制。使用前必须完成：1.调用listDevices获取设备列表 2.调用getDeviceState查看设备状态和可用服务 3.然后调用此工具执行控制",
        paramDescriptions = {
            "设备实体ID，格式'domain.name'",
            "动作名称，如turn_on/turn_off/set_temperature等，从getDeviceState返回的可用服务中选择",
            "额外参数JSON字符串，如'{\"brightness\":255}'，参数格式参考getDeviceState返回的服务说明"
        },
        requiredParams = {"entityId", "action"},
        notifyLLM = true
    )
    public String controlDevice(String entityId, String action, String params) {
        Log.i(TAG, "控制设备: " + entityId + " -> " + action);

        if (haService == null || !haService.isConnected()) {
            return "错误：Home Assistant 未连接";
        }

        if (deviceController == null) {
            deviceController = haService.getDeviceController();
        }

        Map<String, Object> paramMap = null;
        if (params != null && !params.isEmpty()) {
            try {
                paramMap = gson.fromJson(params, Map.class);
            } catch (Exception e) {
                return "错误：参数格式不正确，应为JSON格式";
            }
        }

        boolean success = deviceController.controlDevice(entityId, action, paramMap);

        if (success) {
            return "成功执行控制：" + entityId + " -> " + action;
        } else {
            return "执行控制失败：" + entityId + " -> " + action;
        }
    }

    /**
     * 控制指定区域的设备
     */
    @FunctionCall(
        description = "控制指定区域内的设备。使用前建议：1.调用listDevicesInArea查看区域设备 2.调用getDeviceState了解设备信息和可用服务",
        paramDescriptions = {
            "区域名称",
            "设备实体ID",
            "动作名称，从getDeviceState返回的可用服务中选择",
            "额外参数JSON字符串，参数格式参考getDeviceState返回的服务说明"
        },
        requiredParams = {"areaName", "entityId", "action"},
        notifyLLM = true
    )
    public String controlDeviceInArea(String areaName, String entityId, String action, String params) {
        Log.i(TAG, "控制区域设备: " + areaName + " -> " + entityId + " -> " + action);

        if (haService == null || !haService.isConnected()) {
            return "错误：Home Assistant 未连接";
        }

        if (deviceController == null) {
            deviceController = haService.getDeviceController();
        }

        Map<String, Object> paramMap = null;
        if (params != null && !params.isEmpty()) {
            try {
                paramMap = gson.fromJson(params, Map.class);
            } catch (Exception e) {
                return "错误：参数格式不正确，应为JSON格式";
            }
        }

        boolean success = deviceController.controlDeviceInArea(areaName, entityId, action, paramMap);

        if (success) {
            return "成功在区域 '" + areaName + "' 中执行控制：" + entityId + " -> " + action;
        } else {
            return "在区域 '" + areaName + "' 中执行控制失败：" + entityId + " -> " + action + "（设备可能不在该区域）";
        }
    }

}

