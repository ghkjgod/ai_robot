package com.ghkjgod.ha.example;

import android.content.Context;
import android.util.Log;

import com.ghkjgod.ha.HAFunctionCall;
import com.ghkjgod.ha.model.HAArea;
import com.ghkjgod.ha.model.HADeviceWithArea;
import com.example.visbotclient.SettingActivity;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Home Assistant 使用示例
 * 演示如何使用 HAFunctionCall 接口
 */
public class HAUsageExample {
    private static final String TAG = "HAUsageExample";

    private HAFunctionCall haFunctionCall;
    private Context context;

    public HAUsageExample(Context context) {
        this.context = context;
        haFunctionCall = new HAFunctionCall();
    }
    
    /**
     * 示例1: 连接到 Home Assistant
     *
     * Access Token 获取步骤：
     * 1. 登录 Home Assistant (http://192.168.1.100:8123)
     * 2. 点击左下角用户名 -> 个人资料
     * 3. 滚动到底部 "长期访问令牌" 部分
     * 4. 点击 "创建令牌"，输入名称（如 "Android App"）
     * 5. 复制生成的令牌（只显示一次，务必保存！）
     * 6. 令牌格式类似: eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...
     *
     * 现在可以通过 SettingActivity 配置这些参数！
     * 在 ChatActivity 中连续点击屏幕8次（3秒内）即可进入设置页面
     */
    public void example1_Connect() {
        // 从 SharedPreferences 中读取配置
        String serverUrl = SettingActivity.getServerUrl(context);
        String accessToken = SettingActivity.getAccessToken(context);

        // 如果没有配置，使用默认值
        if (serverUrl.isEmpty()) {
            serverUrl = "ws://192.168.1.100:8123";
            Log.w(TAG, "未配置服务器地址，使用默认值: " + serverUrl);
        }

        if (accessToken.isEmpty()) {
            Log.e(TAG, "未配置访问令牌，请在 SettingActivity 中配置");
            return;
        }

        boolean connected = haFunctionCall.connect(serverUrl, accessToken);

        if (connected) {
            Log.d(TAG, "✓ 成功连接到 Home Assistant");
        } else {
            Log.e(TAG, "✗ 连接失败，请检查：");
            Log.e(TAG, "  1. 服务器地址是否正确");
            Log.e(TAG, "  2. Access Token 是否有效");
            Log.e(TAG, "  3. 网络连接是否正常");
            Log.e(TAG, "  4. 可在 ChatActivity 中连续点击8次进入设置页面");
        }
    }
    
    /**
     * 示例2: 列出所有设备及其位置信息（需求1）
     */
    public void example2_ListAllDevices() {
        Log.d(TAG, "\n========== 列出所有设备 ==========");
        
        // 方式1: 使用对象接口
        List<HADeviceWithArea> devices = haFunctionCall.getAllDevices();
        
        Log.d(TAG, "共找到 " + devices.size() + " 个设备:");
        for (HADeviceWithArea device : devices) {
            Log.d(TAG, String.format("  - %s (%s) | 区域: %s | 状态: %s",
                    device.getFriendlyName(),
                    device.getEntityId(),
                    device.getAreaName(),
                    device.getState()));
        }
        
        // 方式2: 使用 Function Call JSON 接口
        String jsonResult = haFunctionCall.call("list_all_devices", "{}");
        Log.d(TAG, "JSON 结果: " + jsonResult);
    }
    
    /**
     * 示例3: 列出所有区域
     */
    public void example3_ListAllAreas() {
        Log.d(TAG, "\n========== 列出所有区域 ==========");
        
        List<HAArea> areas = haFunctionCall.getAreas();
        
        Log.d(TAG, "共找到 " + areas.size() + " 个区域:");
        for (HAArea area : areas) {
            Log.d(TAG, String.format("  - %s (ID: %s)", area.getName(), area.getAreaId()));
        }
    }
    
    /**
     * 示例4: 列出指定区域的设备
     */
    public void example4_ListDevicesInArea() {
        Log.d(TAG, "\n========== 列出客厅的设备 ==========");
        
        String areaName = "客厅";
        List<HADeviceWithArea> devices = haFunctionCall.getDevicesInArea(areaName);
        
        Log.d(TAG, areaName + " 中有 " + devices.size() + " 个设备:");
        for (HADeviceWithArea device : devices) {
            Log.d(TAG, String.format("  - %s (%s) | 状态: %s",
                    device.getFriendlyName(),
                    device.getEntityId(),
                    device.getState()));
        }
    }
    
    /**
     * 示例5: 控制指定区域的指定设备（需求2）
     */
    public void example5_ControlDeviceInArea() {
        Log.d(TAG, "\n========== 控制客厅的灯光 ==========");
        
        // 打开客厅的灯
        boolean success = haFunctionCall.controlInArea(
                "客厅",                    // 区域名称
                "light.living_room",      // 设备实体ID
                "turn_on",                // 动作
                null                      // 额外参数
        );
        
        if (success) {
            Log.d(TAG, "✓ 成功打开客厅的灯");
        } else {
            Log.e(TAG, "✗ 控制失败");
        }
    }
    
    /**
     * 示例6: 使用 Function Call 接口控制设备（需求3）
     */
    public void example6_FunctionCallControl() {
        Log.d(TAG, "\n========== 使用 Function Call 控制设备 ==========");
        
        // 打开卧室的灯
        String params1 = "{\"entity_id\":\"light.bedroom\"}";
        String result1 = haFunctionCall.call("turn_on_device", params1);
        Log.d(TAG, "打开卧室灯: " + result1);
        
        // 关闭厨房的灯
        String params2 = "{\"entity_id\":\"light.kitchen\"}";
        String result2 = haFunctionCall.call("turn_off_device", params2);
        Log.d(TAG, "关闭厨房灯: " + result2);
        
        // 切换浴室的灯
        String params3 = "{\"entity_id\":\"light.bathroom\"}";
        String result3 = haFunctionCall.call("toggle_device", params3);
        Log.d(TAG, "切换浴室灯: " + result3);
    }
    
    /**
     * 示例7: 设置灯光亮度
     */
    public void example7_SetLightBrightness() {
        Log.d(TAG, "\n========== 设置灯光亮度 ==========");
        
        // 方式1: 使用对象接口
        Map<String, Object> params = new HashMap<>();
        params.put("brightness", 128);  // 亮度范围 0-255
        boolean success = haFunctionCall.control("light.living_room", "turn_on", params);
        Log.d(TAG, "设置客厅灯亮度为 50%: " + (success ? "成功" : "失败"));
        
        // 方式2: 使用 Function Call 接口
        String jsonParams = "{\"entity_id\":\"light.bedroom\",\"brightness\":200}";
        String result = haFunctionCall.call("set_light_brightness", jsonParams);
        Log.d(TAG, "设置卧室灯亮度: " + result);
    }
}

