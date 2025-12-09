package com.ghkjgod.service;

import android.util.Log;

import com.ghkjgod.tools.ToolsGenerator;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.ghkjgod.model.SubtitleMsgData;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 二进制消息处理类
 * 负责解析和处理不同类型的RTC二进制消息
 */
public class MessageHandler {
    private static final String TAG = "MessageHandler";
    
    // Magic Number 类型常量
    private static final String MAGIC_INFO = "info";  // 工具调用通知消息
    private static final String MAGIC_TOOL = "tool";  // 工具调用指令消息
    private static final String MAGIC_SUBV = "subv";  // 字幕消息
    // 未来可以扩展其他类型
    // private static final String MAGIC_CONTROL = "ctrl";
    // private static final String MAGIC_DATA = "data";
    
    // Event Type 常量
    private static final String EVENT_FUNCTION_CALLING = "function_calling";
    // 可以继续添加其他 event_type
    
    private Gson gson;
    private MessageCallback callback;
    private ToolsGenerator toolsGenerator;

    // 用于去重的已处理工具调用ID集合
    private Set<String> processedToolCallIds = new HashSet<>();
    // 最大缓存的工具调用ID数量
    private static final int MAX_PROCESSED_IDS = 1000;
    
    /**
     * 消息处理回调接口
     */
    public interface MessageCallback {
        /**
         * Function Calling 事件回调（来自 info 消息）
         * @param function 函数名称
         * @param toolCallId 工具调用ID
         * @param responseId 响应ID
         * @param infoMessage 完整的info_message对象
         */
        void onFunctionCalling(String function, String toolCallId, String responseId, JsonObject infoMessage);
        
        /**
         * 工具调用指令回调（来自 tool 消息）
         * @param toolMessage 完整的tool_message对象
         */
        void onToolCallInstruction(JsonObject toolMessage);
        
        /**
         * 未知事件类型回调
         * @param eventType 事件类型
         * @param infoMessage 完整的info_message对象
         */
        void onUnknownEvent(String eventType, JsonObject infoMessage);
        
        /**
         * 未知消息类型回调
         * @param magicNumber Magic Number
         * @param message 原始消息
         */
        void onUnknownMessageType(String magicNumber, ByteBuffer message);
        
        /**
         * 消息解析错误回调
         * @param error 错误信息
         * @param exception 异常对象（可能为null）
         */
        void onParseError(String error, Exception exception);

        /**
         * 字幕消息回调
         * @param subtitles 字幕数据列表
         */
        void onSubtitleReceived(List<SubtitleMsgData> subtitles);
    }
    
    public MessageHandler() {
        this.gson = new Gson();
    }

    /**
     * 设置回调
     */
    public void setCallback(MessageCallback callback) {
        this.callback = callback;
    }

    /**
     * 设置 ToolsGenerator
     */
    public void setToolsGenerator(ToolsGenerator toolsGenerator) {
        this.toolsGenerator = toolsGenerator;
    }
    
    /**
     * 处理二进制消息（主入口）
     * @param uid 发送者用户ID
     * @param message 二进制消息
     */
    public void handleBinaryMessage(String uid, ByteBuffer message) {
        try {
            // 设置字节序为大端序（与发送端保持一致）
            message.order(ByteOrder.BIG_ENDIAN);

            // 检查最小长度
            int messageLength = message.remaining();

            if (messageLength < 8) {
                String error = "消息长度不足，最小需要8字节，实际: " + messageLength;
                Log.e(TAG, error);
                notifyParseError(error, null);
                return;
            }

            // 解析 Magic Number (4字节)
            byte[] magicBytes = new byte[4];
            message.get(magicBytes);
            String magicNumber = new String(magicBytes, StandardCharsets.UTF_8);

            // 根据 Magic Number 分发到不同的处理方法
            switch (magicNumber) {
                case MAGIC_INFO:
                    Log.i(TAG, "消息类型: INFO (工具调用通知)");
                    handleInfoMessage(message);
                    break;

                case MAGIC_TOOL:
                    Log.i(TAG, "消息类型: TOOL (工具调用指令)");
                    handleToolMessage(message);
                    break;

                case MAGIC_SUBV:
                    // Log.i(TAG, "消息类型: SUBV (字幕消息)");
                    handleSubtitleMessage(message);
                    break;

                default:
                    Log.w(TAG, "未知消息类型: " + magicNumber);
                    notifyUnknownMessageType(magicNumber, message);
                    break;
            }

        } catch (Exception e) {
            Log.e(TAG, "消息处理异常", e);
            notifyParseError("消息处理异常: " + e.getMessage(), e);
            printHexDump(message);
        }
    }
    
    /**
     * 处理 info 类型消息（工具调用通知消息）
     */
    private void handleInfoMessage(ByteBuffer message) {
        try {
            String messageJson = parseMessageContent(message);
            if (messageJson == null) {
                return;
            }

            JsonObject infoMessage = gson.fromJson(messageJson, JsonObject.class);
            String eventType = infoMessage.has("event_type") ?
                infoMessage.get("event_type").getAsString() : "unknown";

            handleInfoEvent(eventType, infoMessage);

        } catch (Exception e) {
            Log.e(TAG, "解析Info消息失败", e);
            notifyParseError("解析Info消息失败: " + e.getMessage(), e);
        }
    }
    
    /**
     * 处理 subv 类型消息（字幕消息）
     */
    private void handleSubtitleMessage(ByteBuffer message) {
        try {
            String messageJson = parseMessageContent(message);
            if (messageJson == null) {
                return;
            }

            JsonObject subtitleMessage = gson.fromJson(messageJson, JsonObject.class);
            String type = subtitleMessage.has("type") ?
                subtitleMessage.get("type").getAsString() : "unknown";

            if (!"subtitle".equals(type)) {
                Log.w(TAG, "未知字幕类型: " + type);
                return;
            }

            if (!subtitleMessage.has("data")) {
                Log.w(TAG, "字幕消息缺少data字段");
                return;
            }

            JsonArray dataArray = subtitleMessage.getAsJsonArray("data");
            List<SubtitleMsgData> subtitles = new ArrayList<>();

            for (int i = 0; i < dataArray.size(); i++) {
                JsonObject item = dataArray.get(i).getAsJsonObject();

                SubtitleMsgData subData = new SubtitleMsgData();
                subData.text = item.has("text") ? item.get("text").getAsString() : "";
                subData.language = item.has("language") ? item.get("language").getAsString() : "";
                subData.userId = item.has("userId") ? item.get("userId").getAsString() : "";
                subData.sequence = item.has("sequence") ? item.get("sequence").getAsInt() : 0;
                subData.definite = item.has("definite") ? item.get("definite").getAsBoolean() : false;
                subData.paragraph = item.has("paragraph") ? item.get("paragraph").getAsBoolean() : false;
                subData.roundId = item.has("roundId") ? item.get("roundId").getAsInt() : 0;
                subData.voiceprintName = item.has("voiceprintName") ? item.get("voiceprintName").getAsString() : "";
                subData.voiceprintId = item.has("voiceprintId") ? item.get("voiceprintId").getAsString() : "";

                subtitles.add(subData);
            }

            if (callback != null && !subtitles.isEmpty()) {
                callback.onSubtitleReceived(subtitles);
            }

        } catch (Exception e) {
            Log.e(TAG, "解析字幕消息失败", e);
            notifyParseError("解析字幕消息失败: " + e.getMessage(), e);
        }
    }

    /**
     * 处理 tool 类型消息（工具调用指令消息）
     */
    private void handleToolMessage(ByteBuffer message) {
        try {
            String messageJson = parseMessageContent(message);
            if (messageJson == null) {
                return;
            }

            Log.i(TAG, "========== 收到Tool消息 ==========");
            Log.i(TAG, "消息内容: " + messageJson);

            JsonObject toolMessage = gson.fromJson(messageJson, JsonObject.class);

            if (toolMessage.has("tool_calls")) {
                com.google.gson.JsonArray toolCalls = toolMessage.getAsJsonArray("tool_calls");
                Log.i(TAG, "Tool调用数量: " + toolCalls.size());

                for (int i = 0; i < toolCalls.size(); i++) {
                    JsonObject toolCall = toolCalls.get(i).getAsJsonObject();
                    String id = toolCall.has("id") ? toolCall.get("id").getAsString() : "";

                    Log.i(TAG, "---------- Tool调用 #" + (i + 1) + " ----------");
                    Log.i(TAG, "Tool Call ID: " + id);

                    // 检查是否已经处理过这个工具调用
                    if (processedToolCallIds.contains(id)) {
                        Log.w(TAG, "⚠️ 工具调用ID已处理过，跳过: " + id);
                        continue;
                    }

                    if (toolCall.has("function")) {
                        JsonObject function = toolCall.getAsJsonObject("function");
                        String functionName = function.has("name") ? function.get("name").getAsString() : "";
                        String arguments = function.has("arguments") ? function.get("arguments").getAsString() : "{}";

                        Log.i(TAG, "函数名称: " + functionName);
                        Log.i(TAG, "函数参数: " + arguments);

                        if (toolsGenerator != null && !functionName.isEmpty()) {
                            // 标记为已处理
                            processedToolCallIds.add(id);
                            Log.i(TAG, "✅ 标记工具调用ID为已处理: " + id);

                            // 如果缓存的ID数量超过限制，清理一半
                            if (processedToolCallIds.size() > MAX_PROCESSED_IDS) {
                                Log.i(TAG, "清理已处理的工具调用ID缓存...");
                                Set<String> newSet = new HashSet<>();
                                int count = 0;
                                int keepCount = MAX_PROCESSED_IDS / 2;
                                for (String cachedId : processedToolCallIds) {
                                    if (count++ >= keepCount) {
                                        newSet.add(cachedId);
                                    }
                                }
                                processedToolCallIds = newSet;
                                Log.i(TAG, "缓存清理完成，保留最近 " + processedToolCallIds.size() + " 个ID");
                            }

                            Log.i(TAG, "开始执行工具函数...");
                            toolsGenerator.invokeToolFunctionWithJson(id, functionName, arguments);
                        } else {
                            if (toolsGenerator == null) {
                                Log.w(TAG, "ToolsGenerator未设置");
                            }
                            if (functionName.isEmpty()) {
                                Log.w(TAG, "函数名为空");
                            }
                        }
                    } else {
                        Log.w(TAG, "tool_call缺少function字段");
                    }
                }
            } else {
                Log.w(TAG, "tool_message缺少tool_calls字段");
            }

            if (callback != null) {
                callback.onToolCallInstruction(toolMessage);
            }

            Log.i(TAG, "========== Tool消息处理完成 ==========");

        } catch (Exception e) {
            Log.e(TAG, "解析Tool消息失败", e);
            notifyParseError("解析Tool消息失败: " + e.getMessage(), e);
        }
    }
    
    /**
     * 解析消息内容（复用逻辑）
     * 读取 length 字段和对应的 JSON 字符串
     * @param message ByteBuffer（position 已经在 magic number 之后）
     * @return JSON 字符串，解析失败返回 null
     */
    private String parseMessageContent(ByteBuffer message) {
        try {
            int contentLength = message.getInt();
            int remainingBytes = message.remaining();

            if (contentLength > remainingBytes) {
                String error = "消息长度不匹配，声明: " + contentLength + ", 剩余: " + remainingBytes;
                Log.e(TAG, error);
                notifyParseError(error, null);
                return null;
            }

            if (contentLength <= 0) {
                String error = "消息长度无效: " + contentLength;
                Log.e(TAG, error);
                notifyParseError(error, null);
                return null;
            }

            byte[] contentBytes = new byte[contentLength];
            message.get(contentBytes);
            return new String(contentBytes, StandardCharsets.UTF_8);

        } catch (Exception e) {
            Log.e(TAG, "解析消息内容失败", e);
            notifyParseError("解析消息内容失败: " + e.getMessage(), e);
            return null;
        }
    }
    
    /**
     * 处理 info_message 的不同 event_type
     */
    private void handleInfoEvent(String eventType, JsonObject infoMessage) {
        switch (eventType) {
            case EVENT_FUNCTION_CALLING:
                handleFunctionCalling(infoMessage);
                break;

            default:
                Log.w(TAG, "未知Event类型: " + eventType);
                notifyUnknownEvent(eventType, infoMessage);
                break;
        }
    }

    /**
     * 处理 function_calling 事件
     */
    private void handleFunctionCalling(JsonObject infoMessage) {
        try {
            String function = infoMessage.has("function") ?
                infoMessage.get("function").getAsString() : "unknown";
            String toolCallId = infoMessage.has("tool_call_id") ?
                infoMessage.get("tool_call_id").getAsString() : "";
            String responseId = infoMessage.has("response_id") ?
                infoMessage.get("response_id").getAsString() : "";

            if (callback != null) {
                callback.onFunctionCalling(function, toolCallId, responseId, infoMessage);
            }

        } catch (Exception e) {
            Log.e(TAG, "处理FunctionCalling失败", e);
            notifyParseError("处理FunctionCalling失败: " + e.getMessage(), e);
        }
    }
    
    /**
     * 通知 Function Calling 回调
     */
    private void notifyUnknownEvent(String eventType, JsonObject infoMessage) {
        if (callback != null) {
            callback.onUnknownEvent(eventType, infoMessage);
        }
    }
    
    /**
     * 通知未知消息类型回调
     */
    private void notifyUnknownMessageType(String magicNumber, ByteBuffer message) {
        if (callback != null) {
            callback.onUnknownMessageType(magicNumber, message);
        }
    }
    
    /**
     * 通知解析错误回调
     */
    private void notifyParseError(String error, Exception exception) {
        if (callback != null) {
            callback.onParseError(error, exception);
        }
    }
    
    /**
     * 打印十六进制转储（调试用）
     */
    private void printHexDump(ByteBuffer message) {
        try {
            message.rewind();
            StringBuilder hexDump = new StringBuilder();
            int dumpLength = Math.min(message.remaining(), 128);
            
            for (int i = 0; i < dumpLength; i++) {
                hexDump.append(String.format("%02X ", message.get()));
                if ((i + 1) % 16 == 0) {
                    hexDump.append("\n");
                }
            }
            
            Log.e(TAG, "消息十六进制转储（前" + dumpLength + "字节）:\n" + hexDump.toString());
        } catch (Exception e) {
            Log.e(TAG, "打印十六进制转储失败", e);
        }
    }
}
