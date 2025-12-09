package com.ghkjgod.tools;

import android.os.Build;
import android.util.Log;

import com.ghkjgod.service.FunctionCall;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 工具生成器类
 * 负责注册带有 @FunctionCall 注解的工具函数，并生成工具列表
 */
public class ToolsGenerator {
    private static final String TAG = "ToolsGenerator";

    private Gson gson = new Gson();
    private List<ToolFunction> toolFunctions = new ArrayList<>();
    private ToolCallResultCallback resultCallback;

    /**
     * 工具调用结果回调接口
     */
    public interface ToolCallResultCallback {
        /**
         * 工具调用成功回调
         * @param toolCallId 工具调用ID
         * @param functionName 函数名称
         * @param result 函数执行结果
         */
        void onToolCallSuccess(String toolCallId, String functionName, Object result);

        /**
         * 工具调用失败回调
         * @param toolCallId 工具调用ID
         * @param functionName 函数名称
         * @param error 错误信息
         */
        void onToolCallError(String toolCallId, String functionName, String error);
    }

    /**
     * 工具函数信息类
     */
    public static class ToolFunction {
        public String name;
        public String description;
        public JsonObject parameters;
        public Method method;
        public Object instance;
        public boolean notifyLLM;  // 是否需要通知 LLM
        public String ttsMessage;  // 执行完成后的 TTS 消息

        public ToolFunction(String name, String description, JsonObject parameters, Method method, Object instance, boolean notifyLLM, String ttsMessage) {
            this.name = name;
            this.description = description;
            this.parameters = parameters;
            this.method = method;
            this.instance = instance;
            this.notifyLLM = notifyLLM;
            this.ttsMessage = ttsMessage;
        }
    }

    /**
     * 设置工具调用结果回调
     */
    public void setToolCallResultCallback(ToolCallResultCallback callback) {
        this.resultCallback = callback;
    }

    /**
     * 注册一个包含工具函数的服务实例
     * 自动扫描所有带有 @FunctionCall 注解的方法
     */
    public void registerService(Object serviceInstance) {
        Class<?> clazz = serviceInstance.getClass();
        Method[] methods = clazz.getDeclaredMethods();

        Log.i(TAG, "========== 开始注册工具函数 ==========");
        Log.i(TAG, "服务类: " + clazz.getSimpleName());

        for (Method method : methods) {
            if (method.isAnnotationPresent(FunctionCall.class)) {
                FunctionCall annotation = method.getAnnotation(FunctionCall.class);

                // 自动从方法名生成函数名（驼峰转下划线）
                String name = camelToSnake(method.getName());
                String description = annotation.description();
                boolean notifyLLM = annotation.notifyLLM();
                String ttsMessage = annotation.ttsMessage();

                Log.i(TAG, "---------- 注册函数: " + method.getName() + " ----------");
                Log.i(TAG, "原始方法名: " + method.getName());
                Log.i(TAG, "转换后名称: " + name);
                Log.i(TAG, "函数描述: " + description);
                Log.i(TAG, "通知LLM: " + notifyLLM);
                if (!ttsMessage.isEmpty()) {
                    Log.i(TAG, "TTS消息: " + ttsMessage);
                }

                // 自动从方法参数生成 parameters JSON
                JsonObject parameters = generateParametersFromMethod(method, annotation);

                Log.i(TAG, "生成的参数结构: " + parameters.toString());

                ToolFunction toolFunction = new ToolFunction(name, description, parameters, method, serviceInstance, notifyLLM, ttsMessage);
                toolFunctions.add(toolFunction);

                Log.i(TAG, "✅ 注册成功: " + name);
            }
        }

        Log.i(TAG, "========== 注册完成，共 " + toolFunctions.size() + " 个工具函数 ==========");
    }

    /**
     * 生成 Tools JSON 数组
     * 格式示例：
     * [
     *   {
     *     "type": "function",
     *     "function": {
     *       "name": "get_weather",
     *       "description": "获取指定城市的天气信息",
     *       "parameters": {
     *         "type": "object",
     *         "properties": {
     *           "city": {
     *             "type": "string",
     *             "description": "城市名称"
     *           }
     *         },
     *         "required": ["city"]
     *       }
     *     }
     *   }
     * ]
     */
    public JsonArray generateToolsArray() {
        Log.i(TAG, "========== 生成 Tools JSON 数组 ==========");
        Log.i(TAG, "可用工具函数数量: " + toolFunctions.size());

        JsonArray toolsArray = new JsonArray();

        for (int i = 0; i < toolFunctions.size(); i++) {
            ToolFunction toolFunction = toolFunctions.get(i);

            Log.i(TAG, "---------- 工具 #" + (i + 1) + ": " + toolFunction.name + " ----------");

            JsonObject tool = new JsonObject();
            tool.addProperty("type", "function");

            JsonObject function = new JsonObject();
            function.addProperty("name", toolFunction.name);
            function.addProperty("description", toolFunction.description);
            function.add("parameters", toolFunction.parameters);

            tool.add("function", function);

            Log.i(TAG, "完整结构: " + tool.toString());

            toolsArray.add(tool);
        }

        Log.i(TAG, "========== Tools 数组生成完成 ==========");
        Log.i(TAG, "最终 Tools 数组: " + toolsArray.toString());

        return toolsArray;
    }

    /**
     * 获取所有注册的工具函数
     */
    public List<ToolFunction> getToolFunctions() {
        return toolFunctions;
    }

    /**
     * 根据名称查找工具函数
     */
    public ToolFunction findToolFunction(String name) {
        for (ToolFunction toolFunction : toolFunctions) {
            if (toolFunction.name.equals(name)) {
                return toolFunction;
            }
        }
        return null;
    }

    /**
     * 调用工具函数
     * @param name 函数名称
     * @param args 参数数组
     * @return 函数返回值
     */
    public Object invokeToolFunction(String name, Object... args) {
        ToolFunction toolFunction = findToolFunction(name);
        if (toolFunction == null) {
            Log.e(TAG, "未找到工具函数: " + name);
            return null;
        }

        try {
            toolFunction.method.setAccessible(true);
            return toolFunction.method.invoke(toolFunction.instance, args);
        } catch (Exception e) {
            Log.e(TAG, "调用工具函数失败: " + name, e);
            return null;
        }
    }

    /**
     * 将驼峰命名转换为下划线命名
     * 例如：getWeather -> get_weather
     */
    private String camelToSnake(String camelCase) {
        if (camelCase == null || camelCase.isEmpty()) {
            return camelCase;
        }

        StringBuilder result = new StringBuilder();
        result.append(Character.toLowerCase(camelCase.charAt(0)));

        for (int i = 1; i < camelCase.length(); i++) {
            char ch = camelCase.charAt(i);
            if (Character.isUpperCase(ch)) {
                result.append('_');
                result.append(Character.toLowerCase(ch));
            } else {
                result.append(ch);
            }
        }

        return result.toString();
    }

    /**
     * 从方法参数自动生成 parameters JSON
     */
    private JsonObject generateParametersFromMethod(Method method, FunctionCall annotation) {
        Log.i(TAG, "  [参数解析] 开始解析方法参数");

        JsonObject parameters = new JsonObject();
        parameters.addProperty("type", "object");

        JsonObject properties = new JsonObject();
        JsonArray required = new JsonArray();

        String[] paramDescriptions = annotation.paramDescriptions();
        String[] requiredParams = annotation.requiredParams();
        boolean allParamsAsString = annotation.allParamsAsString();

        Log.i(TAG, "  [参数解析] paramDescriptions 数组长度: " + paramDescriptions.length);
        for (int i = 0; i < paramDescriptions.length; i++) {
            Log.i(TAG, "  [参数解析]   - 描述[" + i + "]: " + paramDescriptions[i]);
        }

        Log.i(TAG, "  [参数解析] requiredParams 数组长度: " + requiredParams.length);
        for (int i = 0; i < requiredParams.length; i++) {
            Log.i(TAG, "  [参数解析]   - 必需参数[" + i + "]: " + requiredParams[i]);
        }

        Log.i(TAG, "  [参数解析] allParamsAsString: " + allParamsAsString + " (兼容LLM返回字符串)");

        List<String> requiredList = requiredParams.length > 0
            ? Arrays.asList(requiredParams)
            : new ArrayList<>();

        // 检查 API 级别，getParameters() 需要 API 26+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Log.i(TAG, "  [参数解析] 使用 API 26+ 的方式（可获取参数名）");
            Parameter[] params = method.getParameters();

            for (int i = 0; i < params.length; i++) {
                Parameter param = params[i];
                String paramName = param.getName();
                Class<?> paramType = param.getType();
                String jsonType = allParamsAsString ? "string" : getJsonType(paramType);
                String originalType = getJsonType(paramType);

                Log.i(TAG, "  [参数解析]   参数 #" + i + ":");
                Log.i(TAG, "  [参数解析]     - 名称: " + paramName);
                Log.i(TAG, "  [参数解析]     - Java类型: " + paramType.getSimpleName());
                Log.i(TAG, "  [参数解析]     - 原始 JSON类型: " + originalType);
                Log.i(TAG, "  [参数解析]     - 声明 JSON类型: " + jsonType + (allParamsAsString && !originalType.equals("string") ? " (已转换为string)" : ""));

                // 生成参数属性
                JsonObject property = new JsonObject();
                property.addProperty("type", jsonType);

                // 添加描述（如果有）
                String description;
                if (i < paramDescriptions.length && !paramDescriptions[i].isEmpty()) {
                    description = paramDescriptions[i];
                    // 如果原始类型是数值，但声明为 string，在描述中添加类型提示
                    if (allParamsAsString && originalType.equals("integer")) {
                        description = description + " (整数)";
                    } else if (allParamsAsString && originalType.equals("number")) {
                        description = description + " (数字)";
                    } else if (allParamsAsString && originalType.equals("boolean")) {
                        description = description + " (true/false)";
                    }
                    Log.i(TAG, "  [参数解析]     - 使用自定义描述: " + description);
                } else {
                    description = paramName;
                    Log.i(TAG, "  [参数解析]     - 使用参数名作为描述: " + description);
                }
                property.addProperty("description", description);

                properties.add(paramName, property);

                // 判断是否为必需参数
                boolean isRequired = requiredList.isEmpty() || requiredList.contains(paramName);
                if (isRequired) {
                    required.add(paramName);
                    Log.i(TAG, "  [参数解析]     - 标记为必需参数");
                }
            }
        } else {
            Log.i(TAG, "  [参数解析] 使用 API < 26 的方式（使用通用参数名）");
            // API < 26，使用简化的方式，只从参数类型生成
            Class<?>[] paramTypes = method.getParameterTypes();

            for (int i = 0; i < paramTypes.length; i++) {
                // 生成通用参数名称：param0, param1, ...
                String paramName = "param" + i;
                Class<?> paramType = paramTypes[i];
                String jsonType = allParamsAsString ? "string" : getJsonType(paramType);
                String originalType = getJsonType(paramType);

                Log.i(TAG, "  [参数解析]   参数 #" + i + ":");
                Log.i(TAG, "  [参数解析]     - 名称: " + paramName + " (通用)");
                Log.i(TAG, "  [参数解析]     - Java类型: " + paramType.getSimpleName());
                Log.i(TAG, "  [参数解析]     - 原始 JSON类型: " + originalType);
                Log.i(TAG, "  [参数解析]     - 声明 JSON类型: " + jsonType + (allParamsAsString && !originalType.equals("string") ? " (已转换为string)" : ""));

                // 生成参数属性
                JsonObject property = new JsonObject();
                property.addProperty("type", jsonType);

                // 添加描述（如果有）
                String description;
                if (i < paramDescriptions.length && !paramDescriptions[i].isEmpty()) {
                    description = paramDescriptions[i];
                    // 如果原始类型是数值，但声明为 string，在描述中添加类型提示
                    if (allParamsAsString && originalType.equals("integer")) {
                        description = description + " (整数)";
                    } else if (allParamsAsString && originalType.equals("number")) {
                        description = description + " (数字)";
                    } else if (allParamsAsString && originalType.equals("boolean")) {
                        description = description + " (true/false)";
                    }
                    Log.i(TAG, "  [参数解析]     - 使用自定义描述: " + description);
                } else {
                    description = "Parameter " + i;
                    Log.i(TAG, "  [参数解析]     - 使用默认描述: " + description);
                }
                property.addProperty("description", description);

                properties.add(paramName, property);

                // 判断是否为必需参数
                boolean isRequired = requiredList.isEmpty() || requiredList.contains(paramName);
                if (isRequired) {
                    required.add(paramName);
                    Log.i(TAG, "  [参数解析]     - 标记为必需参数");
                }
            }
        }

        parameters.add("properties", properties);
        if (required.size() > 0) {
            parameters.add("required", required);
        }

        Log.i(TAG, "  [参数解析] 完成，必需参数数量: " + required.size());

        return parameters;
    }


    /**
     * 将 Java 类型转换为 JSON Schema 类型
     */
    private String getJsonType(Class<?> javaType) {
        if (javaType == String.class) {
            return "string";
        } else if (javaType == int.class || javaType == Integer.class ||
                   javaType == long.class || javaType == Long.class ||
                   javaType == short.class || javaType == Short.class ||
                   javaType == byte.class || javaType == Byte.class) {
            return "integer";
        } else if (javaType == double.class || javaType == Double.class ||
                   javaType == float.class || javaType == Float.class) {
            return "number";
        } else if (javaType == boolean.class || javaType == Boolean.class) {
            return "boolean";
        } else if (javaType.isArray() || List.class.isAssignableFrom(javaType)) {
            return "array";
        } else {
            return "object";
        }
    }

    /**
     * 根据函数名和 JSON 参数调用工具函数
     * @param toolCallId 工具调用ID
     * @param functionName 函数名称
     * @param argumentsJson 参数 JSON 字符串
     */
    public void invokeToolFunctionWithJson(String toolCallId, String functionName, String argumentsJson) {
        Log.i(TAG, "========== 调用工具函数 ==========");
        Log.i(TAG, "Tool Call ID: " + toolCallId);
        Log.i(TAG, "函数名称: " + functionName);
        Log.i(TAG, "参数 JSON: " + argumentsJson);

        ToolFunction toolFunction = findToolFunction(functionName);
        if (toolFunction == null) {
            String error = "未找到工具函数: " + functionName;
            Log.e(TAG, error);
            notifyToolCallError(toolCallId, functionName, error);
            return;
        }

        try {
            // 解析参数 JSON
            JsonObject argsObject = gson.fromJson(argumentsJson, JsonObject.class);

            // 获取方法参数
            Method method = toolFunction.method;
            Class<?>[] paramTypes = method.getParameterTypes();
            Object[] args = new Object[paramTypes.length];

            // 根据 API 级别获取参数名
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Parameter[] parameters = method.getParameters();
                for (int i = 0; i < parameters.length; i++) {
                    String paramName = parameters[i].getName();
                    Class<?> paramType = paramTypes[i];

                    if (argsObject.has(paramName)) {
                        args[i] = parseJsonValue(argsObject.get(paramName), paramType);
                        Log.i(TAG, "  参数[" + i + "] " + paramName + " = " + args[i] + " (" + paramType.getSimpleName() + ")");
                    } else {
                        Log.w(TAG, "  参数[" + i + "] " + paramName + " 未提供，使用默认值");
                        args[i] = getDefaultValue(paramType);
                    }
                }
            } else {
                // API < 26，使用 param0, param1, ... 作为参数名
                for (int i = 0; i < paramTypes.length; i++) {
                    String paramName = "param" + i;
                    Class<?> paramType = paramTypes[i];

                    if (argsObject.has(paramName)) {
                        args[i] = parseJsonValue(argsObject.get(paramName), paramType);
                        Log.i(TAG, "  参数[" + i + "] " + paramName + " = " + args[i] + " (" + paramType.getSimpleName() + ")");
                    } else {
                        Log.w(TAG, "  参数[" + i + "] " + paramName + " 未提供，使用默认值");
                        args[i] = getDefaultValue(paramType);
                    }
                }
            }

            // 调用方法
            method.setAccessible(true);
            Object result = method.invoke(toolFunction.instance, args);

            Log.i(TAG, "✅ 函数调用成功，返回值: " + result);

            // 根据 notifyLLM 配置决定如何处理结果
            if (toolFunction.notifyLLM) {
                // 需要通知 LLM，发送结果给 LLM 处理
                Log.i(TAG, "通知 LLM 处理结果");
                notifyToolCallSuccess(toolCallId, functionName, result);
            } else {
                // 不需要通知 LLM
                Log.i(TAG, "不通知 LLM，直接处理");
                // 注意：ttsMessage 的发送由 AdvTools 等工具类自己处理
            }

        } catch (Exception e) {
            String error = "调用工具函数失败: " + e.getMessage();
            Log.e(TAG, error, e);

            // 错误情况下，如果需要通知 LLM 则通知
            if (toolFunction != null && toolFunction.notifyLLM) {
                notifyToolCallError(toolCallId, functionName, error);
            }
        }
    }

    /**
     * 将 JsonElement 转换为指定的 Java 类型
     */
    private Object parseJsonValue(com.google.gson.JsonElement element, Class<?> targetType) {
        if (element.isJsonNull()) {
            return null;
        }

        // 如果是字符串类型
        if (targetType == String.class) {
            return element.getAsString();
        }

        // 如果是整数类型
        if (targetType == int.class || targetType == Integer.class) {
            // 兼容字符串形式的数字
            if (element.isJsonPrimitive() && element.getAsJsonPrimitive().isString()) {
                return Integer.parseInt(element.getAsString());
            }
            return element.getAsInt();
        }

        if (targetType == long.class || targetType == Long.class) {
            if (element.isJsonPrimitive() && element.getAsJsonPrimitive().isString()) {
                return Long.parseLong(element.getAsString());
            }
            return element.getAsLong();
        }

        // 如果是浮点类型
        if (targetType == double.class || targetType == Double.class) {
            if (element.isJsonPrimitive() && element.getAsJsonPrimitive().isString()) {
                return Double.parseDouble(element.getAsString());
            }
            return element.getAsDouble();
        }

        if (targetType == float.class || targetType == Float.class) {
            if (element.isJsonPrimitive() && element.getAsJsonPrimitive().isString()) {
                return Float.parseFloat(element.getAsString());
            }
            return element.getAsFloat();
        }

        // 如果是布尔类型
        if (targetType == boolean.class || targetType == Boolean.class) {
            if (element.isJsonPrimitive() && element.getAsJsonPrimitive().isString()) {
                return Boolean.parseBoolean(element.getAsString());
            }
            return element.getAsBoolean();
        }

        // 其他类型，尝试用 Gson 转换
        return gson.fromJson(element, targetType);
    }

    /**
     * 获取类型的默认值
     */
    private Object getDefaultValue(Class<?> type) {
        if (type == int.class || type == Integer.class) {
            return 0;
        } else if (type == long.class || type == Long.class) {
            return 0L;
        } else if (type == double.class || type == Double.class) {
            return 0.0;
        } else if (type == float.class || type == Float.class) {
            return 0.0f;
        } else if (type == boolean.class || type == Boolean.class) {
            return false;
        } else if (type == String.class) {
            return "";
        }
        return null;
    }

    /**
     * 通知工具调用成功
     */
    private void notifyToolCallSuccess(String toolCallId, String functionName, Object result) {
        if (resultCallback != null) {
            resultCallback.onToolCallSuccess(toolCallId, functionName, result);
        }
    }

    /**
     * 通知工具调用失败
     */
    private void notifyToolCallError(String toolCallId, String functionName, String error) {
        if (resultCallback != null) {
            resultCallback.onToolCallError(toolCallId, functionName, error);
        }
    }
}