package com.ghkjgod.tools;

import android.content.Context;
import android.util.Log;

import com.ghkjgod.ha.HomeAssistantService;
import com.ghkjgod.service.ActionService;
import com.ghkjgod.service.TosService;
import com.ghkjgod.service.VisionService;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;

/**
 * 工具列表生成器
 * 用于生成完整的 Tools 列表供 LLM 调用
 */
public class ToolsListGenerator {
    private static final String TAG = "ToolsListGenerator";
    
    /**
     * 生成完整的 Tools 列表
     * @param context Android 上下文
     * @return JSON 格式的 Tools 数组字符串
     */
    public static String generateToolsList(Context context) {
        Log.i(TAG, "========== 开始生成 Tools 列表 ==========");

        // 创建 ToolsGenerator 实例
        ToolsGenerator toolsGenerator = new ToolsGenerator();

        // 创建 AdvTools 实例（包含提醒、相机等工具）
        AdvTools advTools = new AdvTools();
        toolsGenerator.registerService(advTools);

        // 初始化并注册基础工具服务（舵机和电机控制）
        BasicToolsService basicToolsService = BasicToolsService.getInstance();
        basicToolsService.initialize(context);
        toolsGenerator.registerService(basicToolsService);

        // 初始化并注册 TOS 服务（文件上传下载等）
        TosService tosService = TosService.getInstance(context);
        advTools.setTosService(tosService);
        toolsGenerator.registerService(tosService);

        // 初始化并注册 Vision 服务（图片理解）
        VisionService visionService = VisionService.getInstance(context);
        advTools.setVisionService(visionService);
        toolsGenerator.registerService(visionService);

        // 初始化并注册 Home Assistant 工具服务
        HomeAssistantTools homeAssistantTools = HomeAssistantTools.getInstance();
        homeAssistantTools.initialize(context);
        toolsGenerator.registerService(homeAssistantTools);

        // 生成 Tools 数组
        JsonArray toolsArray = toolsGenerator.generateToolsArray();

        // 格式化输出
        Gson gson = new GsonBuilder().setPrettyPrinting().create();
        String jsonString = gson.toJson(toolsArray);

        Log.i(TAG, "========== Tools 列表生成完成 ==========");
        Log.i(TAG, "总工具数量: " + toolsArray.size());
        Log.i(TAG, "\n完整 Tools 列表:\n" + jsonString);

        return jsonString;
    }
    
    /**
     * 生成工具名称列表（简化版）
     * @param context Android 上下文
     * @return 工具名称列表字符串
     */
    public static String generateToolsNameList(Context context) {
        Log.i(TAG, "========== 开始生成工具名称列表 ==========");

        // 创建 ToolsGenerator 实例
        ToolsGenerator toolsGenerator = new ToolsGenerator();

        // 创建 AdvTools 实例
        AdvTools advTools = new AdvTools();
        toolsGenerator.registerService(advTools);

        BasicToolsService basicToolsService = BasicToolsService.getInstance();
        basicToolsService.initialize(context);
        toolsGenerator.registerService(basicToolsService);

        TosService tosService = TosService.getInstance(context);
        advTools.setTosService(tosService);
        toolsGenerator.registerService(tosService);

        VisionService visionService = VisionService.getInstance(context);
        advTools.setVisionService(visionService);
        toolsGenerator.registerService(visionService);

        HomeAssistantTools homeAssistantTools = HomeAssistantTools.getInstance();
        homeAssistantTools.initialize(context);
        toolsGenerator.registerService(homeAssistantTools);

        // 生成 Tools 数组
        JsonArray toolsArray = toolsGenerator.generateToolsArray();
        
        // 提取工具名称
        StringBuilder nameList = new StringBuilder();
        nameList.append("========== 可用工具列表 (共 ").append(toolsArray.size()).append(" 个) ==========\n\n");
        
        for (int i = 0; i < toolsArray.size(); i++) {
            String toolName = toolsArray.get(i).getAsJsonObject()
                .getAsJsonObject("function")
                .get("name").getAsString();
            String description = toolsArray.get(i).getAsJsonObject()
                .getAsJsonObject("function")
                .get("description").getAsString();
            
            nameList.append(String.format("%d. %s\n   描述: %s\n\n", i + 1, toolName, description));
        }
        
        String result = nameList.toString();
        Log.i(TAG, result);
        
        return result;
    }
}

