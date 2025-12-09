package com.ghkjgod.service;

import static com.ss.bytertc.engine.type.AnsMode.ANS_MODE_MEDIUM;

import android.content.Context;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import com.ghkjgod.service.constant.ApiConstants;
import com.ghkjgod.tools.AdvTools;
import com.ghkjgod.tools.BasicToolsService;
import com.ghkjgod.tools.HomeAssistantTools;
import com.ghkjgod.tools.ToolsGenerator;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.ss.bytertc.engine.RTCEngine;
import com.ss.bytertc.engine.RTCRoom;
import com.ss.bytertc.engine.RTCRoomConfig;
import com.ss.bytertc.engine.UserInfo;
import com.ss.bytertc.engine.data.EngineConfig;
import com.ss.bytertc.engine.handler.IRTCEngineEventHandler;
import com.ss.bytertc.engine.handler.IRTCRoomEventHandler;
import com.ss.bytertc.engine.type.ChannelProfile;
import com.ss.bytertc.engine.type.MessageConfig;
import com.ss.bytertc.engine.type.RoomState;
import com.ss.bytertc.engine.type.RoomStateChangeReason;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

/**
 * RTC服务类 - 封装火山引擎RTC的所有操作
 * 包括Token获取、房间管理、引擎初始化等
 */
public class RtcService {
    private static final String TAG = "RtcService";
    
    // 注意：API配置常量已移至 ApiConstants 类统一管理
    
    private Context context;
    private String appId;
    private String roomId;
    private String userId;
    private String token;
    private String taskId;  // StartVoiceChat 返回的 TaskId，用于 UpdateVoiceChat
    
    private RTCEngine rtcEngine;
    private RTCRoom rtcRoom;
    
    private OkHttpClient httpClient;
    private Gson gson;
    private Handler mainHandler;
    
    private RtcCallback callback;
    private MessageHandler messageHandler;
    private ToolsGenerator toolsGenerator;
    private AdvTools advTools;
    private SubtitleService subtitleService;
    
    /**
     * RTC回调接口
     */
    public interface RtcCallback {
        void onEngineInitialized();
        void onTokenReceived(String token);
        void onJoinRoomSuccess(String roomId, String userId);
        void onJoinRoomFailed(String error);
        void onUserJoined(String userId);
        void onUserLeft(String userId);
        void onRemoteAudioReceived(String userId);
        void onVoiceChatStarted(String taskId);
        void onVoiceChatStopped();
        void onError(String error);
        void onWarning(String warning);
        void onBinaryMessageReceived(String uid); // 新增：收到二进制消息
    }
    
    /**
     * 构造函数
     */
    public RtcService(Context context, String appId) {
        this.context = context.getApplicationContext();
        this.appId = appId;
        this.gson = new Gson();
        this.mainHandler = new Handler(Looper.getMainLooper());
        
        // 配置OkHttp客户端
        this.httpClient = new OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(10, TimeUnit.SECONDS)
                .writeTimeout(10, TimeUnit.SECONDS)
                .build();
        
        // 初始化工具生成器
        this.toolsGenerator = new ToolsGenerator();

        // 初始化进阶工具服务
        this.advTools = new AdvTools();

        // 初始化动作服务
        ActionService actionService = ActionService.getInstance(context);
        this.advTools.setActionService(actionService);

        // 设置上下文（用于初始化ReminderService）
        this.advTools.setContext(context);

        // 设置 RTC 服务引用（用于暂停/恢复音频采集）
        this.advTools.setRtcService(this);

        // 设置 TTS 消息发送器
        this.advTools.setTTSMessageSender(new AdvTools.TTSMessageSender() {
            @Override
            public void sendTTSMessage(String content, int interruptMode) {
                RtcService.this.sendTTSMessage(content, interruptMode);
            }
        });



        // 初始化并设置 Vision 服务
        VisionService visionService = VisionService.getInstance(context);
        this.advTools.setVisionService(visionService);

        // 初始化并设置 TOS 服务
        TosService tosService = TosService.getInstance(context);
        this.advTools.setTosService(tosService);

        // 注册工具服务（自动扫描 @FunctionCall 注解）
        this.toolsGenerator.registerService(advTools);

        // 初始化并注册基础工具服务（舵机和电机控制）
        BasicToolsService basicToolsService = BasicToolsService.getInstance();
        basicToolsService.initialize(context);  // 初始化ActionService
        this.toolsGenerator.registerService(basicToolsService);

        // 注册 TOS 服务（文件上传下载等）
        this.toolsGenerator.registerService(tosService);

        // 注册Vision服务（图片理解）
        this.toolsGenerator.registerService(visionService);

        // 初始化并注册 Home Assistant 工具服务
        HomeAssistantTools homeAssistantTools = HomeAssistantTools.getInstance();
        homeAssistantTools.initialize(context);  // 初始化HomeAssistantService并尝试自动连接
        this.toolsGenerator.registerService(homeAssistantTools);

        // 设置工具调用结果回调
        setupToolsServiceCallback();

        // 初始化消息处理器
        this.messageHandler = new MessageHandler();
        // 设置 ToolsGenerator 到 MessageHandler
        this.messageHandler.setToolsGenerator(toolsGenerator);
        setupMessageHandler();

        // 生成房间ID和用户ID
        generateIds();
    }
    
    /**
     * 设置回调
     */
    public void setCallback(RtcCallback callback) {
        this.callback = callback;
    }

    /**
     * 设置表情服务
     */
    public void setEmotionService(EmotionService emotionService) {
        if (advTools != null) {
            advTools.setEmotionService(emotionService);
            Log.i(TAG, "EmotionService 已设置到 AdvTools");
        }

        // 同时设置到 BasicToolsService
        BasicToolsService basicToolsService = BasicToolsService.getInstance();
        if (basicToolsService != null) {
            basicToolsService.setEmotionService(emotionService);
            Log.i(TAG, "EmotionService 已设置到 BasicToolsService");
        }
    }

    /**
     * 设置字幕服务
     */
    public void setSubtitleService(SubtitleService subtitleService) {
        this.subtitleService = subtitleService;
        Log.i(TAG, "SubtitleService 已设置");
    }

    /**
     * 获取AdvTools（进阶工具服务）
     */
    public AdvTools getAdvTools() {
        return advTools;
    }

    /**
     * 获取ToolsGenerator（工具生成器）
     */
    public ToolsGenerator getToolsGenerator() {
        return toolsGenerator;
    }

    /**
     * 获取RTC引擎
     */
    public RTCEngine getRTCEngine() {
        return rtcEngine;
    }

    /**
     * 获取RTC房间
     */
    public RTCRoom getRTCRoom() {
        return rtcRoom;
    }

    /**
     * 获取房间ID
     */
    public String getRoomId() {
        return roomId;
    }

    /**
     * 获取用户ID
     */
    public String getUserId() {
        return userId;
    }
    
    /**
     * 设置工具服务的回调
     */
    private void setupToolsServiceCallback() {
        toolsGenerator.setToolCallResultCallback(new ToolsGenerator.ToolCallResultCallback() {
            @Override
            public void onToolCallSuccess(String toolCallId, String functionName, Object result) {
                Log.i(TAG, "========== 工具调用成功 ==========");
                Log.i(TAG, "Tool Call ID: " + toolCallId);
                Log.i(TAG, "函数名称: " + functionName);
                Log.i(TAG, "返回结果: " + result);

                // 将结果发送回服务端，经 LLM 处理后播放
                String resultContent = result != null ? result.toString() : "执行成功";
                sendFunctionResponse(toolCallId, resultContent);
            }

            @Override
            public void onToolCallError(String toolCallId, String functionName, String error) {
                Log.e(TAG, "========== 工具调用失败 ==========");
                Log.e(TAG, "Tool Call ID: " + toolCallId);
                Log.e(TAG, "函数名称: " + functionName);
                Log.e(TAG, "错误信息: " + error);

                // 将错误信息发送回服务端
                String errorContent = "执行失败: " + error;
                sendFunctionResponse(toolCallId, errorContent);
            }
        });
    }

    /**
     * 设置消息处理器的回调
     */
    private void setupMessageHandler() {
        messageHandler.setCallback(new MessageHandler.MessageCallback() {
            @Override
            public void onFunctionCalling(String function, String toolCallId, String responseId, JsonObject infoMessage) {
                Log.i(TAG, "========== Function Calling 事件（通知） ==========");
                Log.i(TAG, "函数名称: " + function);
                Log.i(TAG, "Tool Call ID: " + toolCallId);
                Log.i(TAG, "Response ID: " + responseId);
                
                // TODO: 根据 function 名称执行相应的动作
                // 例如：控制舵机、电机等硬件
                handleFunctionCall(function, infoMessage);
            }
            
            @Override
            public void onToolCallInstruction(JsonObject toolMessage) {
                Log.i(TAG, "========== Tool Call Instruction （指令） ==========");
                
                // 提取 tool_calls
                if (toolMessage.has("tool_calls")) {
                    com.google.gson.JsonArray toolCalls = toolMessage.getAsJsonArray("tool_calls");
                    
                    for (int i = 0; i < toolCalls.size(); i++) {
                        JsonObject toolCall = toolCalls.get(i).getAsJsonObject();
                        String id = toolCall.has("id") ? toolCall.get("id").getAsString() : "";
                        String type = toolCall.has("type") ? toolCall.get("type").getAsString() : "";
                        
                        Log.i(TAG, "工具调用 ID: " + id);
                        Log.i(TAG, "类型: " + type);
                        
                        // TODO: 根据工具调用指令执行相应操作
                    }
                }
            }
            
            @Override
            public void onUnknownEvent(String eventType, JsonObject infoMessage) {
                Log.w(TAG, "========== 未知事件类型: " + eventType + " ==========");
            }
            
            @Override
            public void onUnknownMessageType(String magicNumber, ByteBuffer message) {
                Log.w(TAG, "========== 未知消息类型: " + magicNumber + " ==========");
            }
            
            @Override
            public void onParseError(String error, Exception exception) {
                Log.e(TAG, "========== 消息解析错误 ==========");
                Log.e(TAG, error, exception);
            }

            @Override
            public void onSubtitleReceived(java.util.List<com.ghkjgod.model.SubtitleMsgData> subtitles) {
                // Log.i(TAG, "========== 收到字幕消息 ==========");
                // Log.i(TAG, "字幕数量: " + subtitles.size());

                // 将字幕传递给字幕服务显示
                if (subtitleService != null) {
                    subtitleService.showSubtitles(subtitles);
                } else {
                    Log.w(TAG, "字幕服务未设置，无法显示字幕");
                }
            }
        });
    }
    
    /**
     * 处理 Function Calling 事件（通知）
     * 注意：这只是一个通知事件，真正的函数调用由 MessageHandler 中的 tool_message 处理
     * 这里可以用于记录日志或触发一些副作用，但不应该执行实际的函数调用
     */
    private void handleFunctionCall(String function, JsonObject infoMessage) {
        Log.i(TAG, "收到函数调用通知: " + function);

        // 这里只是通知，实际的函数调用已经在 MessageHandler 的 tool_message 中处理了
        // 可以在这里添加一些额外的逻辑，比如记录日志、更新UI等

        // TODO: 如果需要，可以根据不同的函数名称执行一些副作用
        // 但不要在这里执行实际的函数调用，那是 ToolsGenerator 的职责
    }
    
    /**
     * 生成房间ID、用户ID和任务ID
     */
    private void generateIds() {
        String randomSuffix = UUID.randomUUID().toString().substring(0, 8);
        this.roomId = ApiConstants.ROOM_PREFIX + randomSuffix;
        this.userId = ApiConstants.USER_PREFIX + randomSuffix;
        this.taskId = ApiConstants.TASK_PREFIX + UUID.randomUUID().toString();
        
        Log.i(TAG, "生成房间ID: " + roomId);
        Log.i(TAG, "生成用户ID: " + userId);
        Log.i(TAG, "生成任务ID: " + taskId);
    }
    
    /**
     * 初始化RTC引擎
     */
    public void initEngine(IRTCEngineEventHandler engineEventHandler) {
        Log.i(TAG, "========== 初始化RTC引擎 ==========");
        Log.i(TAG, "APP_ID: " + appId);
        
        EngineConfig engineConfig = new EngineConfig();
        engineConfig.context = context;
        engineConfig.appID = appId;

        
        // 设置 SDK 内部广播接收器的注册方式(Android 13+ 兼容)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // Android 13+ 需要使用反射或等待 SDK 更新
            // 暂时通过系统属性禁用 SDK 的某些广播功能
            Log.i(TAG, "检测到 Android 13+，使用兼容模式");
        }
        
        rtcEngine = RTCEngine.createRTCEngine(engineConfig, engineEventHandler);
        rtcEngine.setAnsMode(ANS_MODE_MEDIUM);
        
        Log.i(TAG, "RTC引擎创建成功");
        
        // 只开启音频采集
        rtcEngine.startAudioCapture();
        Log.i(TAG, "音频采集已开启");
        
        if (callback != null) {
            mainHandler.post(() -> callback.onEngineInitialized());
        }
    }
    
    /**
     * 获取Token（异步）
     */
    public void fetchToken() {
        Log.i(TAG, "开始获取Token...");
        
        // 构建请求URL - 使用路径而非查询参数
        String url = ApiConstants.BASE_URL + "/" + ApiConstants.ACTION_GENERATE_TOKEN;
        
        // 构建请求体
        JsonObject requestJson = new JsonObject();
        requestJson.addProperty("roomID", roomId);
        requestJson.addProperty("userID", userId);
        String requestBodyString = gson.toJson(requestJson);
        
        RequestBody requestBody = RequestBody.create(
                requestBodyString,
                MediaType.parse("application/json; charset=utf-8")
        );
        
        // 构建请求
        Request request = new Request.Builder()
                .url(url)
                .post(requestBody)
                .build();
        
        // ========== 打印请求详细信息 ==========
        Log.i(TAG, "========== Token请求详细信息 ==========");
        Log.i(TAG, "请求方法: POST");
        Log.i(TAG, "请求URL: " + url);
        Log.i(TAG, "请求头: Content-Type = application/json; charset=utf-8");
        Log.i(TAG, "请求体: " + requestBodyString);
        Log.i(TAG, "==========================================");
        
        // 异步执行
        httpClient.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                Log.e(TAG, "Token请求失败", e);
                if (callback != null) {
                    mainHandler.post(() -> callback.onError("Token请求失败: " + e.getMessage()));
                }
            }
            
            @Override
            public void onResponse(Call call, Response response) throws IOException {
                // 打印响应信息
                Log.i(TAG, "========== Token响应信息 ==========");
                Log.i(TAG, "响应码: " + response.code());
                Log.i(TAG, "响应消息: " + response.message());
                Log.i(TAG, "响应URL: " + response.request().url());
                
                if (!response.isSuccessful()) {
                    String errorBody = "";
                    try {
                        errorBody = response.body() != null ? response.body().string() : "无响应体";
                    } catch (Exception e) {
                        errorBody = "读取响应体失败";
                    }
                    Log.e(TAG, "Token请求失败，响应码: " + response.code());
                    Log.e(TAG, "错误响应体: " + errorBody);
                    if (callback != null) {
                        mainHandler.post(() -> callback.onError("Token请求失败，响应码: " + response.code()));
                    }
                    return;
                }
                
                // 解析响应
                String responseBody = response.body().string();
                Log.i(TAG, "Token响应: " + responseBody);
                
                try {
                    JsonObject jsonResponse = gson.fromJson(responseBody, JsonObject.class);
                    
                    // 检查是否有Result字段（实际API返回格式）
                    if (jsonResponse.has("Result")) {
                        JsonObject result = jsonResponse.getAsJsonObject("Result");
                        if (result.has("token")) {
                            token = result.get("token").getAsString();
                            
                            Log.i(TAG, "Token获取成功: " + token.substring(0, Math.min(20, token.length())) + "...");
                            
                            if (callback != null) {
                                mainHandler.post(() -> callback.onTokenReceived(token));
                            }
                        } else {
                            Log.e(TAG, "响应中没有token字段");
                            if (callback != null) {
                                mainHandler.post(() -> callback.onError("响应中没有token字段"));
                            }
                        }
                    }
                    // 兼容旧格式：{"code":0, "data":{"token":"..."}}
                    else if (jsonResponse.has("code")) {
                        int code = jsonResponse.get("code").getAsInt();
                        
                        if (code == 0) {
                            JsonObject data = jsonResponse.getAsJsonObject("data");
                            token = data.get("token").getAsString();
                            
                            Log.i(TAG, "Token获取成功: " + token.substring(0, Math.min(20, token.length())) + "...");
                            
                            if (callback != null) {
                                mainHandler.post(() -> callback.onTokenReceived(token));
                            }
                        } else {
                            String message = jsonResponse.get("message").getAsString();
                            Log.e(TAG, "Token获取失败: " + message);
                            if (callback != null) {
                                mainHandler.post(() -> callback.onError("Token获取失败: " + message));
                            }
                        }
                    } else {
                        Log.e(TAG, "未知的响应格式");
                        if (callback != null) {
                            mainHandler.post(() -> callback.onError("未知的响应格式"));
                        }
                    }
                } catch (Exception e) {
                    Log.e(TAG, "Token响应解析失败", e);
                    if (callback != null) {
                        mainHandler.post(() -> callback.onError("Token响应解析失败: " + e.getMessage()));
                    }
                }
            }
        });
    }
    
    /**
     * 加入房间
     */
    public void joinRoom(IRTCRoomEventHandler roomEventHandler) {
        if (token == null || token.isEmpty()) {
            Log.e(TAG, "Token为空，无法加入房间");
            if (callback != null) {
                callback.onError("Token为空，请先获取Token");
            }
            return;
        }
        
        Log.i(TAG, "========== 准备加入房间 ==========");
        Log.i(TAG, "房间ID: " + roomId);
        Log.i(TAG, "用户ID: " + userId);
        
        rtcRoom = rtcEngine.createRTCRoom(roomId);
        
        // 包装房间事件处理器，监听房间状态变化
        rtcRoom.setRTCRoomEventHandler(new IRTCRoomEventHandler() {
            @Override
            public void onRoomStateChanged(String roomId, String uid, int state, String extraInfo) {
                Log.i(TAG, "========== 房间状态变化 [RtcService] ==========");
                Log.i(TAG, "房间ID: " + roomId + ", 用户ID: " + uid + ", 状态: " + state);
                
                // 状态 0 表示成功加入房间
                if (state == 0) {
                    Log.i(TAG, "✅ 成功加入房间！准备调用 StartVoiceChat");
                    if (callback != null) {
                        mainHandler.post(() -> {
                            callback.onJoinRoomSuccess(roomId, uid);
                        });
                    }
                } else if (state == 1 || state == 2) {
                    // 状态 1: 失败, 2: 超时
                    Log.e(TAG, "❌ 加入房间失败！状态: " + state);
                    if (callback != null) {
                        String error = state == 1 ? "加入房间失败" : "加入房间超时";
                        mainHandler.post(() -> callback.onJoinRoomFailed(error));
                    }
                }
                
                // 调用原始回调
                if (roomEventHandler != null) {
                    roomEventHandler.onRoomStateChanged(roomId, uid, state, extraInfo);
                }
            }
            
            @Override
            public void onRoomStateChangedWithReason(String roomId, String uid, RoomState state, RoomStateChangeReason reason) {
                // 调用原始回调
                if (roomEventHandler != null) {
                    roomEventHandler.onRoomStateChangedWithReason(roomId, uid, state, reason);
                }
            }
            
            @Override
            public void onUserJoined(UserInfo userInfo) {
                Log.i(TAG, "远端用户加入: " + userInfo.getUid());
                if (callback != null) {
                    mainHandler.post(() -> callback.onUserJoined(userInfo.getUid()));
                }
                if (roomEventHandler != null) {
                    roomEventHandler.onUserJoined(userInfo);
                }
            }
            
            @Override
            public void onUserLeave(String uid, int reason) {
                Log.i(TAG, "远端用户离开: " + uid);
                if (callback != null) {
                    mainHandler.post(() -> callback.onUserLeft(uid));
                }
                if (roomEventHandler != null) {
                    roomEventHandler.onUserLeave(uid, reason);
                }
            }
            
            /**
             * 接收到房间内二进制消息回调
             * @param uid 发送消息的用户ID
             * @param message 二进制消息内容
             */
            @Override
            public void onRoomBinaryMessageReceived(String uid, ByteBuffer message) {
                // 使用 MessageHandler 处理消息
                messageHandler.handleBinaryMessage(uid, message);

                // 通知回调（用于重置超时计时器）
                if (callback != null) {
                    mainHandler.post(() -> callback.onBinaryMessageReceived(uid));
                }

                // 调用原始回调（如果有）
                if (roomEventHandler != null) {
                    // 需要重置 ByteBuffer 的 position，因为已经被 MessageHandler 读取过了
                    message.rewind();
                    roomEventHandler.onRoomBinaryMessageReceived(uid, message);
                }
            }

            /**
             * 用户消息发送结果回调
             * @param msgid 消息ID
             * @param error 错误码，0表示成功
             */
            @Override
            public void onUserMessageSendResult(long msgid, int error) {
                Log.i(TAG, "========== 用户消息发送结果 ==========");
                Log.i(TAG, "消息ID: " + msgid);
                Log.i(TAG, "错误码: " + error);

                if (error == 0) {
                    Log.i(TAG, "✅ 消息发送成功");
                } else {
                    Log.e(TAG, "❌ 消息发送失败，错误码: " + error);
                }

                // 调用原始回调（如果有）
                if (roomEventHandler != null) {
                    roomEventHandler.onUserMessageSendResult(msgid, error);
                }
            }

            // 其他回调方法交给 roomEventHandler 处理
        });
        
        Log.i(TAG, "RTCRoom 创建成功");
        
        UserInfo userInfo = new UserInfo(userId, "");
        RTCRoomConfig roomConfig = new RTCRoomConfig(
                ChannelProfile.CHANNEL_PROFILE_CHAT_ROOM,
                null,
                true,   // 自动发布音频
                false,  // 不发布视频
                true,   // 自动订阅音频
                false   // 不订阅视频
        );
        
        Log.i(TAG, "房间配置: 纯音频模式");
        rtcRoom.joinRoom(token, userInfo, true, roomConfig);
        Log.i(TAG, "joinRoom() 方法已调用，等待回调...");
    }
    
    /**
     * 离开房间
     */
    public void leaveRoom() {
        Log.i(TAG, "========== 离开房间 ==========");
        if (rtcRoom != null) {
            rtcRoom.leaveRoom();
            Log.i(TAG, "leaveRoom() 方法已调用");
            rtcRoom.destroy();
            Log.i(TAG, "RTCRoom 已销毁");
            rtcRoom = null;
        }
    }
    
    /**
     * 暂停音频采集（用于语音唤醒）
     * 线程安全：可以在任何线程调用，会自动切换到主线程执行
     */
    public void pauseAudioCapture() {
        mainHandler.post(() -> {
            if (rtcEngine != null) {
                Log.i(TAG, "暂停RTC音频采集（语音唤醒需要）");
                rtcEngine.stopAudioCapture();
            }
        });
    }

    /**
     * 恢复音频采集（语音唤醒结束后）
     * 线程安全：可以在任何线程调用，会自动切换到主线程执行
     */
    public void resumeAudioCapture() {
        mainHandler.post(() -> {
            if (rtcEngine != null) {
                Log.i(TAG, "恢复RTC音频采集");
                rtcEngine.startAudioCapture();
            }
        });
    }

    /**
     * 同步暂停音频采集（阻塞直到完成）
     * 用于需要确保音频采集已停止的场景（如拍照）
     */
    public void pauseAudioCaptureSync() {
        if (Thread.currentThread() == mainHandler.getLooper().getThread()) {
            // 已经在主线程，直接执行
            if (rtcEngine != null) {
                Log.i(TAG, "同步暂停RTC音频采集");
                rtcEngine.stopAudioCapture();
            }
        } else {
            // 不在主线程，使用同步方式切换到主线程执行
            final Object lock = new Object();
            final boolean[] done = new boolean[]{false};

            mainHandler.post(() -> {
                try {
                    if (rtcEngine != null) {
                        Log.i(TAG, "同步暂停RTC音频采集");
                        rtcEngine.stopAudioCapture();
                    }
                } finally {
                    synchronized (lock) {
                        done[0] = true;
                        lock.notify();
                    }
                }
            });

            // 等待执行完成
            synchronized (lock) {
                while (!done[0]) {
                    try {
                        lock.wait(1000); // 最多等待1秒
                    } catch (InterruptedException e) {
                        Log.w(TAG, "等待暂停音频采集被中断", e);
                        break;
                    }
                }
            }
        }
    }

    /**
     * 同步恢复音频采集（阻塞直到完成）
     * 用于需要确保音频采集已恢复的场景
     */
    public void resumeAudioCaptureSync() {
        if (Thread.currentThread() == mainHandler.getLooper().getThread()) {
            // 已经在主线程，直接执行
            if (rtcEngine != null) {
                Log.i(TAG, "同步恢复RTC音频采集");
                rtcEngine.startAudioCapture();
            }
        } else {
            // 不在主线程，使用同步方式切换到主线程执行
            final Object lock = new Object();
            final boolean[] done = new boolean[]{false};

            mainHandler.post(() -> {
                try {
                    if (rtcEngine != null) {
                        Log.i(TAG, "同步恢复RTC音频采集");
                        rtcEngine.startAudioCapture();
                    }
                } finally {
                    synchronized (lock) {
                        done[0] = true;
                        lock.notify();
                    }
                }
            });

            // 等待执行完成
            synchronized (lock) {
                while (!done[0]) {
                    try {
                        lock.wait(1000); // 最多等待1秒
                    } catch (InterruptedException e) {
                        Log.w(TAG, "等待恢复音频采集被中断", e);
                        break;
                    }
                }
            }
        }
    }

    /**
     * 销毁引擎
     */
    public void destroy() {
        Log.i(TAG, "========== 销毁RTC服务 ==========");

        // 清除TTS发送器，让ReminderService切换到离线TTS
        if (advTools != null) {
            Log.i(TAG, "清除AdvTools的TTS发送器");
            advTools.setTTSMessageSender(null);
        }

        // 离开房间
        leaveRoom();

        // 停止音频采集
        if (rtcEngine != null) {
            Log.i(TAG, "停止音频采集");
            rtcEngine.stopAudioCapture();
        }

        // 销毁引擎
        Log.i(TAG, "销毁RTC引擎");
        RTCEngine.destroyRTCEngine();

        // 关闭HTTP客户端
        httpClient.dispatcher().executorService().shutdown();

        Log.i(TAG, "RTC资源已全部释放");
    }
    
    /**
     * 启动语音对话 (StartVoiceChat)
     */
    public void startVoiceChat() {
        startVoiceChat(null, null);
    }

    /**
     * 启动语音对话 (StartVoiceChat) - 带可选参数
     * @param welcomeMessage 欢迎消息（可选）
     * @param systemMessages 系统消息数组（可选）
     */
    public void startVoiceChat(String welcomeMessage, String[] systemMessages) {
        Log.i(TAG, "========== 启动语音对话 ==========");
        Log.i(TAG, "房间ID: " + roomId);
        Log.i(TAG, "用户ID: " + userId);
        Log.i(TAG, "任务ID: " + taskId);
        
        // 构建请求URL - 使用 /proxy 路径，Action 和 Version 作为查询参数
        String url = ApiConstants.BASE_URL + "/proxy?Action=" + ApiConstants.ACTION_START_VOICE_CHAT + "&Version=" + ApiConstants.API_VERSION;
        
        Log.i(TAG, "请求URL: " + url);
        
        // 构建请求体
        JsonObject requestJson = new JsonObject();
        requestJson.addProperty("RoomId", roomId);
        requestJson.addProperty("UserId", userId);
        requestJson.addProperty("TaskId", taskId);

        // 添加可选的 WelcomeMessage
        if (welcomeMessage != null && !welcomeMessage.isEmpty()) {
            requestJson.addProperty("WelcomeMessage", welcomeMessage);
            Log.i(TAG, "添加 WelcomeMessage: " + welcomeMessage);
        }

        // 添加可选的 SystemMessages
        if (systemMessages != null && systemMessages.length > 0) {
            com.google.gson.JsonArray systemMessagesArray = new com.google.gson.JsonArray();
            for (String msg : systemMessages) {
                systemMessagesArray.add(msg);
            }
            requestJson.add("SystemMessages", systemMessagesArray);
            Log.i(TAG, "添加 SystemMessages: " + systemMessages.length + " 条");
        }

        // 添加 Tools 信息
        if (toolsGenerator != null) {
            com.google.gson.JsonArray toolsArray = toolsGenerator.generateToolsArray();
            if (toolsArray.size() > 0) {
                requestJson.add("Tools", toolsArray);
                Log.i(TAG, "添加 Tools 信息: " + toolsArray.size() + " 个工具函数");
            }
        }
        
        String requestBodyString = gson.toJson(requestJson);
        
        RequestBody requestBody = RequestBody.create(
                requestBodyString,
                MediaType.parse("application/json; charset=utf-8")
        );
        
        // 构建请求
        Request request = new Request.Builder()
                .url(url)
                .post(requestBody)
                .build();
        
        // 异步执行
        httpClient.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                Log.e(TAG, "StartVoiceChat请求失败", e);
                if (callback != null) {
                    mainHandler.post(() -> callback.onError("StartVoiceChat请求失败: " + e.getMessage()));
                }
            }
            
            @Override
            public void onResponse(Call call, Response response) throws IOException {
                if (!response.isSuccessful()) {
                    Log.e(TAG, "StartVoiceChat请求失败，响应码: " + response.code());
                    if (callback != null) {
                        mainHandler.post(() -> callback.onError("StartVoiceChat请求失败，响应码: " + response.code()));
                    }
                    return;
                }
                
                // 解析响应
                String responseBody = response.body().string();
                Log.i(TAG, "StartVoiceChat响应: " + responseBody);
                
                try {
                    JsonObject jsonResponse = gson.fromJson(responseBody, JsonObject.class);

                    // 检查 Result 字段是否为字符串 "ok"
                    if (jsonResponse.has("Result")) {
                        JsonElement resultElement = jsonResponse.get("Result");

                        // 如果 Result 是字符串 "ok"，表示成功
                        if (resultElement.isJsonPrimitive() && resultElement.getAsString().equals("ok")) {
                            Log.i(TAG, "✅ StartVoiceChat成功！机器人已加入房间");
                            Log.i(TAG, "使用客户端生成的TaskId: " + taskId);

                            if (callback != null) {
                                mainHandler.post(() -> callback.onVoiceChatStarted(taskId));
                            }
                        }
                        // 如果 Result 是对象（兼容旧格式）
                        else if (resultElement.isJsonObject()) {
                            JsonObject result = resultElement.getAsJsonObject();
                            Log.i(TAG, "✅ StartVoiceChat成功！机器人已加入房间");
                            Log.i(TAG, "使用客户端生成的TaskId: " + taskId);

                            if (callback != null) {
                                mainHandler.post(() -> callback.onVoiceChatStarted(taskId));
                            }
                        }
                    } else {
                        Log.e(TAG, "StartVoiceChat响应格式错误：缺少Result字段");
                        if (callback != null) {
                            mainHandler.post(() -> callback.onError("StartVoiceChat响应格式错误"));
                        }
                    }
                } catch (Exception e) {
                    Log.e(TAG, "StartVoiceChat响应解析失败", e);
                    if (callback != null) {
                        mainHandler.post(() -> callback.onError("StartVoiceChat响应解析失败: " + e.getMessage()));
                    }
                }
            }
        });
    }
    
    /**
     * 停止语音对话 (StopVoiceChat)
     */
    public void stopVoiceChat() {
        Log.i(TAG, "========== 停止语音对话 ==========");
        Log.i(TAG, "房间ID: " + roomId);
        Log.i(TAG, "用户ID: " + userId);
        
        // 构建请求URL - 使用 /proxy 路径，Action 和 Version 作为查询参数
        String url = ApiConstants.BASE_URL + "/proxy?Action=" + ApiConstants.ACTION_STOP_VOICE_CHAT + "&Version=" + ApiConstants.API_VERSION;
        
        // 构建请求体
        JsonObject requestJson = new JsonObject();
        requestJson.addProperty("RoomId", roomId);
        requestJson.addProperty("UserId", userId);
        String requestBodyString = gson.toJson(requestJson);
        
        RequestBody requestBody = RequestBody.create(
                requestBodyString,
                MediaType.parse("application/json; charset=utf-8")
        );
        
        // 构建请求
        Request request = new Request.Builder()
                .url(url)
                .post(requestBody)
                .build();
        
        // 异步执行
        httpClient.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                Log.e(TAG, "StopVoiceChat请求失败", e);
                if (callback != null) {
                    mainHandler.post(() -> callback.onError("StopVoiceChat请求失败: " + e.getMessage()));
                }
            }
            
            @Override
            public void onResponse(Call call, Response response) throws IOException {
                if (!response.isSuccessful()) {
                    Log.e(TAG, "StopVoiceChat请求失败，响应码: " + response.code());
                    if (callback != null) {
                        mainHandler.post(() -> callback.onError("StopVoiceChat请求失败，响应码: " + response.code()));
                    }
                    return;
                }
                
                // 解析响应
                String responseBody = response.body().string();
                Log.i(TAG, "StopVoiceChat响应: " + responseBody);
                
                try {
                    JsonObject jsonResponse = gson.fromJson(responseBody, JsonObject.class);
                    
                    // 检查 Result 字段是否为字符串 "ok"
                    if (jsonResponse.has("Result")) {
                        JsonElement resultElement = jsonResponse.get("Result");
                        
                        // 如果 Result 是字符串 "ok"，表示成功
                        if (resultElement.isJsonPrimitive() && resultElement.getAsString().equals("ok")) {
                            Log.i(TAG, "✅ StopVoiceChat成功！机器人已离开房间");
                            
                            if (callback != null) {
                                mainHandler.post(() -> callback.onVoiceChatStopped());
                            }
                        }
                        // 如果 Result 是对象（包含 Status 等）
                        else if (resultElement.isJsonObject()) {
                            JsonObject result = resultElement.getAsJsonObject();
                            
                            if (result.has("Status")) {
                                String status = result.get("Status").getAsString();
                                
                                Log.i(TAG, "StopVoiceChat成功 - Status: " + status);
                                
                                if (callback != null) {
                                    mainHandler.post(() -> callback.onVoiceChatStopped());
                                }
                            }
                        }
                    } else {
                        Log.e(TAG, "StopVoiceChat响应格式错误：缺少Result字段");
                        if (callback != null) {
                            mainHandler.post(() -> callback.onError("StopVoiceChat响应格式错误"));
                        }
                    }
                } catch (Exception e) {
                    Log.e(TAG, "StopVoiceChat响应解析失败", e);
                    if (callback != null) {
                        mainHandler.post(() -> callback.onError("StopVoiceChat响应解析失败: " + e.getMessage()));
                    }
                }
            }
        });
    }
    
    /**
     * 更新语音对话 (UpdateVoiceChat)
     * 
     * @param command 更新命令类型（如 "ExternalTextToLLM"、"UpdateImageConfig"）
     * @param message 发送给 LLM 的文本消息（当 Command 为 ExternalTextToLLM 时需要）
     * @param interruptMode 中断模式：0-不打断，1-打断
     * @param imageConfig 图片配置（可选）
     */
    public void updateVoiceChat(String command, String message, Integer interruptMode, JsonObject imageConfig) {
        Log.i(TAG, "========== 更新语音对话 ==========");
        Log.i(TAG, "APP_ID: " + appId);
        Log.i(TAG, "房间ID: " + roomId);
        Log.i(TAG, "任务ID: " + taskId);
        Log.i(TAG, "命令: " + command);
        Log.i(TAG, "消息: " + message);
        Log.i(TAG, "中断模式: " + interruptMode);
        
        // 构建请求URL - 使用 /proxy 路径，Action 和 Version 作为查询参数
        String url = ApiConstants.BASE_URL + "/proxy?Action=" + ApiConstants.ACTION_UPDATE_VOICE_CHAT + "&Version=" + ApiConstants.API_VERSION;
        
        Log.i(TAG, "请求URL: " + url);
        
        // 构建请求体
        JsonObject requestJson = new JsonObject();
        requestJson.addProperty("AppId", appId);
        requestJson.addProperty("RoomId", roomId);
        requestJson.addProperty("TaskId", taskId);
        requestJson.addProperty("Command", command);
        
        if (message != null && !message.isEmpty()) {
            requestJson.addProperty("Message", message);
        }
        
        if (interruptMode != null) {
            requestJson.addProperty("InterruptMode", interruptMode);
        }
        
        if (imageConfig != null) {
            requestJson.add("ImageConfig", imageConfig);
        }
        
        String requestBodyString = gson.toJson(requestJson);
        
        RequestBody requestBody = RequestBody.create(
                requestBodyString,
                MediaType.parse("application/json; charset=utf-8")
        );
        
        // 构建请求
        Request request = new Request.Builder()
                .url(url)
                .post(requestBody)
                .build();
        
        // 异步执行
        httpClient.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                Log.e(TAG, "UpdateVoiceChat请求失败", e);
                if (callback != null) {
                    mainHandler.post(() -> callback.onError("UpdateVoiceChat请求失败: " + e.getMessage()));
                }
            }
            
            @Override
            public void onResponse(Call call, Response response) throws IOException {
                if (!response.isSuccessful()) {
                    String errorBody = "";
                    try {
                        errorBody = response.body() != null ? response.body().string() : "无响应体";
                    } catch (Exception e) {
                        errorBody = "读取响应体失败";
                    }
                    Log.e(TAG, "UpdateVoiceChat请求失败，响应码: " + response.code());
                    Log.e(TAG, "错误响应体: " + errorBody);
                    if (callback != null) {
                        mainHandler.post(() -> callback.onError("UpdateVoiceChat请求失败，响应码: " + response.code()));
                    }
                    return;
                }
                
                // 解析响应
                String responseBody = response.body().string();
                Log.i(TAG, "UpdateVoiceChat响应: " + responseBody);
                
                try {
                    JsonObject jsonResponse = gson.fromJson(responseBody, JsonObject.class);
                    
                    // 检查 Result 字段
                    if (jsonResponse.has("Result")) {
                        JsonElement resultElement = jsonResponse.get("Result");
                        
                        // 如果 Result 是字符串 "ok"，表示成功
                        if (resultElement.isJsonPrimitive() && resultElement.getAsString().equals("ok")) {
                            Log.i(TAG, "✅ UpdateVoiceChat成功！");
                        }
                        // 如果 Result 是对象（包含 Status 等）
                        else if (resultElement.isJsonObject()) {
                            JsonObject result = resultElement.getAsJsonObject();
                            
                            if (result.has("Status")) {
                                String status = result.get("Status").getAsString();
                                Log.i(TAG, "✅ UpdateVoiceChat成功 - Status: " + status);
                            } else {
                                Log.i(TAG, "✅ UpdateVoiceChat成功！");
                            }
                        }
                    } else {
                        Log.e(TAG, "UpdateVoiceChat响应格式错误：缺少Result字段");
                        if (callback != null) {
                            mainHandler.post(() -> callback.onError("UpdateVoiceChat响应格式错误"));
                        }
                    }
                } catch (Exception e) {
                    Log.e(TAG, "UpdateVoiceChat响应解析失败", e);
                    if (callback != null) {
                        mainHandler.post(() -> callback.onError("UpdateVoiceChat响应解析失败: " + e.getMessage()));
                    }
                }
            }
        });
    }

    
    // Getters
    public String getToken() {
        return token;
    }

    public String getTaskId() {
        return taskId;
    }

    public RTCEngine getRtcEngine() {
        return rtcEngine;
    }

    public RTCRoom getRtcRoom() {
        return rtcRoom;
    }

    // ==================== 工具调用结果发送方法 ====================

    /**
     * 构建二进制消息
     * @param magicNumber Magic Number（如 "ctrl", "func"）
     * @param content JSON 字符串内容
     * @return 二进制消息字节数组
     */
    private byte[] buildBinaryMessage(String magicNumber, String content) {
        byte[] prefixBytes = magicNumber.getBytes(StandardCharsets.UTF_8);
        byte[] contentBytes = content.getBytes(StandardCharsets.UTF_8);
        int contentLength = contentBytes.length;

        ByteBuffer buffer = ByteBuffer.allocate(prefixBytes.length + 4 + contentLength);
        buffer.order(ByteOrder.BIG_ENDIAN);
        buffer.put(prefixBytes);
        buffer.putInt(contentLength);
        buffer.put(contentBytes);

        return buffer.array();
    }

    /**
     * 发送用户二进制消息
     * @param userId 目标用户ID
     * @param buffer 消息内容
     * @return 消息ID，用于在回调中追踪发送结果
     */
    private long sendUserBinaryMessage(String userId, byte[] buffer) {
        if (rtcRoom != null) {
            long msgId = rtcRoom.sendUserBinaryMessage(userId, buffer, MessageConfig.RELIABLE_ORDERED);
            Log.i(TAG, "========== 发送二进制消息 ==========");
            Log.i(TAG, "目标用户: " + userId);
            Log.i(TAG, "消息大小: " + buffer.length + " bytes");
            Log.i(TAG, "消息ID: " + msgId);
            return msgId;
        } else {
            Log.e(TAG, "❌ 无法发送消息：rtcRoom 为 null");
            return -1;
        }
    }

    /**
     * 发送文本转语音（TTS）指令，让智能体播报自定义文本
     *
     * @param content 自定义文本内容，长度不超过 200 个字符
     * @param interruptMode 文本内容播报的优先级：
     *                      1 - 高优先级：智能体会终止当前交互，直接播放传入的文本内容
     *                      2 - 中优先级：智能体会在当前交互结束后，播放传入的文本内容
     *                      3 - 低优先级：如果此时智能体正在交互，智能体会直接丢弃传入的文本内容。如果未在交互，智能体会播放传入的文本内容
     */
    public void sendTTSMessage(String content, int interruptMode) {
        Log.i(TAG, "========== 发送 TTS 消息 ==========");
        Log.i(TAG, "内容: " + content);
        Log.i(TAG, "优先级: " + interruptMode);

        if (content == null || content.isEmpty()) {
            Log.e(TAG, "TTS 内容为空，取消发送");
            return;
        }

        if (content.length() > 200) {
            Log.w(TAG, "TTS 内容超过 200 字符，将被截断");
            content = content.substring(0, 200);
        }

        JSONObject json = new JSONObject();
        try {
            json.put("Command", "ExternalTextToSpeech");
            json.put("Message", content);
            json.put("InterruptMode", interruptMode);
        } catch (JSONException e) {
            Log.e(TAG, "构建 TTS JSON 失败", e);
            return;
        }

        String jsonString = json.toString();
        Log.i(TAG, "TTS JSON: " + jsonString);

        byte[] binaryMessage = buildBinaryMessage("ctrl", jsonString);
        sendUserBinaryMessage(ApiConstants.CHATBOT_USER_ID, binaryMessage);

        Log.i(TAG, "✅ TTS 消息已发送");
    }

    /**
     * 发送工具调用结果，经 LLM 处理后播放
     *
     * 将 Function Call 获取的结果传回 RTC 服务端，并经 LLM 处理后，
     * 再通过 TTS 模块进行播放。适用于需要对返回结果进行数据总结、语言润色等场景。
     *
     * @param toolCallId 工具调用ID（来自 tool_message 的 id 字段）
     * @param content 工具调用的结果信息
     */
    public void sendFunctionResponse(String toolCallId, String content) {
        Log.i(TAG, "========== 发送函数响应 ==========");
        Log.i(TAG, "Tool Call ID: " + toolCallId);
        Log.i(TAG, "内容: " + content);

        if (toolCallId == null || toolCallId.isEmpty()) {
            Log.e(TAG, "Tool Call ID 为空，取消发送");
            return;
        }

        if (content == null) {
            content = "";
        }

        JSONObject json = new JSONObject();
        try {
            json.put("ToolCallID", toolCallId);
            json.put("Content", content);
        } catch (JSONException e) {
            Log.e(TAG, "构建函数响应 JSON 失败", e);
            return;
        }

        String jsonString = json.toString();
        Log.i(TAG, "函数响应 JSON: " + jsonString);

        byte[] binaryMessage = buildBinaryMessage("func", jsonString);
        sendUserBinaryMessage(ApiConstants.CHATBOT_USER_ID, binaryMessage);

        Log.i(TAG, "✅ 函数响应已发送");
    }

    /**
     * 发送图片消息（完整图片）
     *
     * @param base64Image Base64编码的图片数据（可能包含 data:image/jpeg;base64, 前缀）
     * @param message 关联的文本问题
     * @param groupId 图片轮次ID
     * @param interruptMode 优先级模式（1-高，2-中，3-低）
     */
    public void sendImageMessage(String base64Image, String message, int groupId, int interruptMode) {
        Log.i(TAG, "========== 发送图片消息 ==========");
        Log.i(TAG, "GroupID: " + groupId);
        Log.i(TAG, "Message: " + message);
        Log.i(TAG, "InterruptMode: " + interruptMode);
        Log.i(TAG, "Base64长度（原始）: " + base64Image.length());

        // 移除 data URL 前缀（如果存在）
        String pureBase64 = base64Image;
        if (base64Image.startsWith("data:image/")) {
            int commaIndex = base64Image.indexOf(',');
            if (commaIndex != -1) {
                String prefix = base64Image.substring(0, commaIndex + 1);
                pureBase64 = base64Image.substring(commaIndex + 1);
                Log.i(TAG, "已移除前缀: " + prefix);
                Log.i(TAG, "Base64长度（纯净）: " + pureBase64.length());
            }
        }

        // 检查图片大小，如果超过60KB需要分片
        int maxChunkSize = 60 * 1024; // 60KB

        if (pureBase64.length() <= maxChunkSize) {
            // 完整图片，一次发送
            sendCompleteImage(pureBase64, message, groupId, interruptMode);
        } else {
            // 需要分片发送
            sendImageInFragments(pureBase64, message, groupId, interruptMode);
        }
    }

    /**
     * 发送完整图片（不分片）
     */
    private void sendCompleteImage(String base64Image, String message, int groupId, int interruptMode) {
        Log.i(TAG, "========== 发送完整图片（不分片）==========");

        JSONObject json = new JSONObject();
        try {
            json.put("Command", "ExternalTextToLLM");
            json.put("Message", message);
            json.put("InterruptMode", interruptMode);

            // ImageConfig
            JSONObject imageConfig = new JSONObject();
            imageConfig.put("Action", "insert");
            imageConfig.put("GroupID", groupId);
            imageConfig.put("ImageType", "base64");

            // Images数组
            org.json.JSONArray images = new org.json.JSONArray();
            images.put(base64Image);
            imageConfig.put("Images", images);

            imageConfig.put("ImageID", 1);
            imageConfig.put("Total", 1);

            json.put("ImageConfig", imageConfig);

        } catch (JSONException e) {
            Log.e(TAG, "❌ 构建图片消息 JSON 失败", e);
            return;
        }

        String jsonString = json.toString();
        Log.i(TAG, "图片消息 JSON 长度: " + jsonString.length());
        Log.i(TAG, "图片数据前缀: " + base64Image.substring(0, Math.min(50, base64Image.length())));

        byte[] binaryMessage = buildBinaryMessage("ctrl", jsonString);
        long msgId = sendUserBinaryMessage(ApiConstants.CHATBOT_USER_ID, binaryMessage);

        Log.i(TAG, "✅ 完整图片消息已发送，消息ID: " + msgId);
    }

    /**
     * 分片发送图片
     */
    private void sendImageInFragments(String base64Image, String message, int groupId, int interruptMode) {
        Log.i(TAG, "========== 分片发送图片 ==========");

        int maxChunkSize = 60 * 1024; // 60KB
        int totalLength = base64Image.length();
        int totalFragments = (int) Math.ceil((double) totalLength / maxChunkSize);

        Log.i(TAG, "总长度: " + totalLength);
        Log.i(TAG, "分片数量: " + totalFragments);

        for (int i = 0; i < totalFragments; i++) {
            int start = i * maxChunkSize;
            int end = Math.min(start + maxChunkSize, totalLength);
            String fragment = base64Image.substring(start, end);

            boolean isLastFragment = (i == totalFragments - 1);
            String fragmentMessage = isLastFragment ? message : "";

            Log.i(TAG, "发送分片 " + (i + 1) + "/" + totalFragments + ", 长度: " + fragment.length());

            sendImageFragment(fragment, fragmentMessage, groupId, interruptMode,
                            totalFragments, 1, i + 1, !isLastFragment);

            // 延迟一下，避免发送过快
            try {
                Thread.sleep(50);
            } catch (InterruptedException e) {
                e.printStackTrace();
            }
        }

        Log.i(TAG, "✅ 所有分片已发送");
    }

    /**
     * 发送图片分片
     *
     * @param fragment 分片数据
     * @param message 关联的文本问题（仅最后一片传入）
     * @param groupId 图片轮次ID
     * @param interruptMode 优先级模式
     * @param total 总分片数
     * @param imageId 图片ID
     * @param fragmentId 分片ID
     * @param isPartial 是否为分片
     */
    private void sendImageFragment(String fragment, String message, int groupId, int interruptMode,
                                   int total, int imageId, int fragmentId, boolean isPartial) {
        Log.i(TAG, "---------- 发送图片分片 ----------");
        Log.i(TAG, "分片ID: " + fragmentId + "/" + total);
        Log.i(TAG, "GroupID: " + groupId);
        Log.i(TAG, "ImageID: " + imageId);
        Log.i(TAG, "IsPartial: " + isPartial);
        Log.i(TAG, "分片长度: " + fragment.length());

        JSONObject json = new JSONObject();
        try {
            json.put("Command", "ExternalTextToLLM");
            json.put("Message", message);
            json.put("InterruptMode", interruptMode);

            // ImageConfig
            JSONObject imageConfig = new JSONObject();
            imageConfig.put("Action", "insert");
            imageConfig.put("GroupID", groupId);
            imageConfig.put("ImageType", "base64");

            // Images数组
            org.json.JSONArray images = new org.json.JSONArray();
            images.put(fragment);
            imageConfig.put("Images", images);

            imageConfig.put("ImageID", imageId);
            imageConfig.put("Total", total);
            imageConfig.put("IsPartial", isPartial);
            imageConfig.put("FragmentID", fragmentId);

            json.put("ImageConfig", imageConfig);

        } catch (JSONException e) {
            Log.e(TAG, "❌ 构建图片分片 JSON 失败", e);
            return;
        }

        String jsonString = json.toString();
        byte[] binaryMessage = buildBinaryMessage("ctrl", jsonString);
        long msgId = sendUserBinaryMessage(ApiConstants.CHATBOT_USER_ID, binaryMessage);

        Log.i(TAG, "分片消息ID: " + msgId);
    }
}
