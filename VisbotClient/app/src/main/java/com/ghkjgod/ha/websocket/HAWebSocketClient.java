package com.ghkjgod.ha.websocket;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import com.google.gson.Gson;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.WebSocket;
import okhttp3.WebSocketListener;

/**
 * Home Assistant WebSocket 客户端（增强版）
 *
 * 功能特性：
 * - 自动重连机制（指数退避策略）
 * - 连接状态管理和监听
 * - 完善的错误处理和超时处理
 * - 线程安全的请求管理
 * - 心跳检测
 */
public class HAWebSocketClient extends WebSocketListener {
    private static final String TAG = "HAWebSocketClient";

    // 配置常量
    private static final int CONNECT_TIMEOUT_SECONDS = 10;
    private static final int AUTH_TIMEOUT_SECONDS = 10;
    private static final int REQUEST_TIMEOUT_SECONDS = 30;
    private static final int PING_INTERVAL_SECONDS = 30;
    private static final int MAX_RECONNECT_ATTEMPTS = 5;
    private static final int INITIAL_RECONNECT_DELAY_MS = 1000;  // 1秒
    private static final int MAX_RECONNECT_DELAY_MS = 60000;     // 60秒

    private WebSocket webSocket;
    private final OkHttpClient client;
    private final Gson gson;
    private final AtomicInteger messageId = new AtomicInteger(1);

    // 使用 ConcurrentHashMap 保证线程安全
    private final Map<Integer, PendingRequest> pendingRequests = new ConcurrentHashMap<>();
    private final List<ConnectionStateListener> stateListeners = new ArrayList<>();

    private String serverUrl;
    private String accessToken;
    private volatile ConnectionState connectionState = ConnectionState.DISCONNECTED;
    private CountDownLatch authLatch;

    // 重连相关
    private final AtomicBoolean shouldReconnect = new AtomicBoolean(false);
    private final AtomicInteger reconnectAttempts = new AtomicInteger(0);
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
    private ScheduledFuture<?> reconnectTask;
    private ScheduledFuture<?> pingTask;

    // 主线程 Handler，用于回调
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    /**
     * 待处理的请求（包含超时处理）
     */
    private static class PendingRequest {
        final ResponseCallback callback;
        final long timestamp;
        final ScheduledFuture<?> timeoutTask;

        PendingRequest(ResponseCallback callback, long timestamp, ScheduledFuture<?> timeoutTask) {
            this.callback = callback;
            this.timestamp = timestamp;
            this.timeoutTask = timeoutTask;
        }

        void cancelTimeout() {
            if (timeoutTask != null && !timeoutTask.isDone()) {
                timeoutTask.cancel(false);
            }
        }
    }

    public interface ResponseCallback {
        void onResponse(JsonObject response);
        void onError(String error);
    }

    public HAWebSocketClient() {
        this.client = new OkHttpClient.Builder()
                .connectTimeout(CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .writeTimeout(30, TimeUnit.SECONDS)
                .pingInterval(PING_INTERVAL_SECONDS, TimeUnit.SECONDS)
                .build();
        this.gson = new Gson();
    }

    /**
     * 添加连接状态监听器
     */
    public void addStateListener(ConnectionStateListener listener) {
        synchronized (stateListeners) {
            if (!stateListeners.contains(listener)) {
                stateListeners.add(listener);
            }
        }
    }

    /**
     * 移除连接状态监听器
     */
    public void removeStateListener(ConnectionStateListener listener) {
        synchronized (stateListeners) {
            stateListeners.remove(listener);
        }
    }

    /**
     * 通知状态变化
     */
    private void notifyStateChanged(ConnectionState oldState, ConnectionState newState) {
        List<ConnectionStateListener> listeners;
        synchronized (stateListeners) {
            listeners = new ArrayList<>(stateListeners);
        }

        mainHandler.post(() -> {
            for (ConnectionStateListener listener : listeners) {
                try {
                    listener.onStateChanged(oldState, newState);
                } catch (Exception e) {
                    Log.e(TAG, "Error in state listener", e);
                }
            }
        });
    }

    /**
     * 通知错误
     */
    private void notifyError(String error, Throwable exception) {
        List<ConnectionStateListener> listeners;
        synchronized (stateListeners) {
            listeners = new ArrayList<>(stateListeners);
        }

        mainHandler.post(() -> {
            for (ConnectionStateListener listener : listeners) {
                try {
                    listener.onError(error, exception);
                } catch (Exception e) {
                    Log.e(TAG, "Error in error listener", e);
                }
            }
        });
    }

    /**
     * 设置连接状态
     */
    private void setConnectionState(ConnectionState newState) {
        ConnectionState oldState = connectionState;
        if (oldState != newState) {
            connectionState = newState;
            Log.d(TAG, "State changed: " + oldState + " -> " + newState);
            notifyStateChanged(oldState, newState);
        }
    }

    /**
     * 获取当前连接状态
     */
    public ConnectionState getConnectionState() {
        return connectionState;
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
        if (serverUrl == null || serverUrl.trim().isEmpty()) {
            Log.e(TAG, "Server URL is null or empty");
            notifyError("服务器地址不能为空", null);
            return false;
        }

        if (accessToken == null || accessToken.trim().isEmpty()) {
            Log.e(TAG, "Access token is null or empty");
            notifyError("访问令牌不能为空", null);
            return false;
        }

        // 如果已经连接，先断开
        if (connectionState == ConnectionState.CONNECTED ||
            connectionState == ConnectionState.CONNECTING ||
            connectionState == ConnectionState.AUTHENTICATING) {
            Log.w(TAG, "Already connected or connecting, disconnecting first");
            disconnect();
        }

        this.serverUrl = serverUrl.endsWith("/api/websocket") ?
                serverUrl : serverUrl + "/api/websocket";
        this.accessToken = accessToken;
        this.shouldReconnect.set(enableAutoReconnect);
        this.reconnectAttempts.set(0);

        return connectInternal();
    }

    /**
     * 内部连接方法
     */
    private boolean connectInternal() {
        try {
            setConnectionState(ConnectionState.CONNECTING);
            this.authLatch = new CountDownLatch(1);

            Request request = new Request.Builder()
                    .url(this.serverUrl)
                    .build();

            webSocket = client.newWebSocket(request, this);

            // 等待认证完成
            boolean success = authLatch.await(AUTH_TIMEOUT_SECONDS, TimeUnit.SECONDS);

            if (success && connectionState == ConnectionState.CONNECTED) {
                reconnectAttempts.set(0);  // 重置重连计数
                startPingTask();  // 启动心跳
                return true;
            } else {
                Log.e(TAG, "Connection failed or timeout");
                setConnectionState(ConnectionState.FAILED);
                scheduleReconnect();
                return false;
            }
        } catch (InterruptedException e) {
            Log.e(TAG, "Connection interrupted", e);
            setConnectionState(ConnectionState.FAILED);
            notifyError("连接被中断", e);
            scheduleReconnect();
            return false;
        } catch (Exception e) {
            Log.e(TAG, "Connection error", e);
            setConnectionState(ConnectionState.FAILED);
            notifyError("连接错误: " + e.getMessage(), e);
            scheduleReconnect();
            return false;
        }
    }

    /**
     * 安排重连任务（指数退避策略）
     */
    private void scheduleReconnect() {
        if (!shouldReconnect.get()) {
            Log.d(TAG, "Auto-reconnect disabled, not scheduling reconnect");
            return;
        }

        int attempts = reconnectAttempts.incrementAndGet();
        if (attempts > MAX_RECONNECT_ATTEMPTS) {
            Log.e(TAG, "Max reconnect attempts reached, giving up");
            setConnectionState(ConnectionState.FAILED);
            notifyError("达到最大重连次数，连接失败", null);
            return;
        }

        // 指数退避：delay = min(initial * 2^(attempts-1), max)
        int delay = Math.min(
            INITIAL_RECONNECT_DELAY_MS * (1 << (attempts - 1)),
            MAX_RECONNECT_DELAY_MS
        );

        Log.d(TAG, "Scheduling reconnect attempt " + attempts + " in " + delay + "ms");
        setConnectionState(ConnectionState.RECONNECTING);

        // 取消之前的重连任务
        if (reconnectTask != null && !reconnectTask.isDone()) {
            reconnectTask.cancel(false);
        }

        reconnectTask = scheduler.schedule(() -> {
            Log.d(TAG, "Reconnecting (attempt " + attempts + ")...");
            connectInternal();
        }, delay, TimeUnit.MILLISECONDS);
    }

    /**
     * 启动心跳任务
     */
    private void startPingTask() {
        stopPingTask();

        pingTask = scheduler.scheduleAtFixedRate(() -> {
            if (connectionState == ConnectionState.CONNECTED && webSocket != null) {
                try {
                    // 发送 ping 消息
                    JsonObject ping = new JsonObject();
                    ping.addProperty("type", "ping");
                    ping.addProperty("id", messageId.getAndIncrement());

                    boolean sent = webSocket.send(ping.toString());
                    if (!sent) {
                        Log.w(TAG, "Failed to send ping, connection may be dead");
                    }
                } catch (Exception e) {
                    Log.e(TAG, "Error sending ping", e);
                }
            }
        }, PING_INTERVAL_SECONDS, PING_INTERVAL_SECONDS, TimeUnit.SECONDS);
    }

    /**
     * 停止心跳任务
     */
    private void stopPingTask() {
        if (pingTask != null && !pingTask.isDone()) {
            pingTask.cancel(false);
            pingTask = null;
        }
    }

    @Override
    public void onOpen(WebSocket webSocket, Response response) {
        Log.d(TAG, "WebSocket opened");
        setConnectionState(ConnectionState.AUTHENTICATING);
    }

    @Override
    public void onMessage(WebSocket webSocket, String text) {
        Log.d(TAG, "Received: " + text);

        try {
            JsonObject message = gson.fromJson(text, JsonObject.class);

            if (message == null) {
                Log.w(TAG, "Received null message");
                return;
            }

            String type = message.has("type") ? message.get("type").getAsString() : "";

            switch (type) {
                case "auth_required":
                    // 发送认证信息
                    authenticate();
                    break;

                case "auth_ok":
                    Log.d(TAG, "Authentication successful");
                    setConnectionState(ConnectionState.CONNECTED);
                    if (authLatch != null) {
                        authLatch.countDown();
                    }
                    break;

                case "auth_invalid":
                    Log.e(TAG, "Authentication failed");
                    setConnectionState(ConnectionState.FAILED);
                    String authError = message.has("message") ?
                            message.get("message").getAsString() : "认证失败";
                    notifyError(authError, null);
                    if (authLatch != null) {
                        authLatch.countDown();
                    }
                    // 认证失败不重连
                    shouldReconnect.set(false);
                    break;

                case "result":
                    handleResult(message);
                    break;

                case "event":
                    handleEvent(message);
                    break;

                case "pong":
                    // 心跳响应
                    Log.v(TAG, "Received pong");
                    break;

                default:
                    Log.d(TAG, "Unknown message type: " + type);
                    break;
            }
        } catch (Exception e) {
            Log.e(TAG, "Error parsing message", e);
            notifyError("消息解析错误: " + e.getMessage(), e);
        }
    }

    private void authenticate() {
        try {
            JsonObject authMessage = new JsonObject();
            authMessage.addProperty("type", "auth");
            authMessage.addProperty("access_token", accessToken);

            boolean sent = sendMessage(authMessage.toString());
            if (!sent) {
                Log.e(TAG, "Failed to send auth message");
                setConnectionState(ConnectionState.FAILED);
                notifyError("发送认证消息失败", null);
                if (authLatch != null) {
                    authLatch.countDown();
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Error during authentication", e);
            setConnectionState(ConnectionState.FAILED);
            notifyError("认证过程出错: " + e.getMessage(), e);
            if (authLatch != null) {
                authLatch.countDown();
            }
        }
    }

    private void handleResult(JsonObject message) {
        if (!message.has("id")) {
            Log.w(TAG, "Result message without id");
            return;
        }

        try {
            int id = message.get("id").getAsInt();
            PendingRequest pendingRequest = pendingRequests.remove(id);

            if (pendingRequest != null) {
                // 取消超时任务
                pendingRequest.cancelTimeout();

                ResponseCallback callback = pendingRequest.callback;
                if (message.has("success") && message.get("success").getAsBoolean()) {
                    mainHandler.post(() -> {
                        try {
                            callback.onResponse(message);
                        } catch (Exception e) {
                            Log.e(TAG, "Error in response callback", e);
                        }
                    });
                } else {
                    String error = "Unknown error";
                    if (message.has("error")) {
                        JsonObject errorObj = message.getAsJsonObject("error");
                        if (errorObj.has("message")) {
                            error = errorObj.get("message").getAsString();
                        }
                    }

                    final String finalError = error;
                    mainHandler.post(() -> {
                        try {
                            callback.onError(finalError);
                        } catch (Exception e) {
                            Log.e(TAG, "Error in error callback", e);
                        }
                    });
                }
            } else {
                Log.w(TAG, "No pending request for id: " + id);
            }
        } catch (Exception e) {
            Log.e(TAG, "Error handling result", e);
        }
    }

    private void handleEvent(JsonObject message) {
        // 处理事件消息（如状态变化）
        // 未来可以添加事件订阅机制
        Log.d(TAG, "Event received: " + message);
    }

    private boolean sendMessage(String message) {
        if (webSocket == null) {
            Log.e(TAG, "WebSocket is null, cannot send message");
            return false;
        }

        try {
            boolean sent = webSocket.send(message);
            if (sent) {
                Log.d(TAG, "Sent: " + message);
            } else {
                Log.e(TAG, "Failed to send message (queue full or closed)");
            }
            return sent;
        } catch (Exception e) {
            Log.e(TAG, "Error sending message", e);
            return false;
        }
    }

    /**
     * 发送请求并等待响应
     * @param type 请求类型
     * @param data 请求数据
     * @param callback 响应回调
     */
    public void sendRequest(String type, Map<String, Object> data, ResponseCallback callback) {
        if (callback == null) {
            Log.e(TAG, "Callback is null");
            return;
        }

        if (connectionState != ConnectionState.CONNECTED) {
            mainHandler.post(() -> callback.onError("未连接到服务器"));
            return;
        }

        if (type == null || type.trim().isEmpty()) {
            mainHandler.post(() -> callback.onError("请求类型不能为空"));
            return;
        }

        try {
            int id = messageId.getAndIncrement();

            JsonObject request = new JsonObject();
            request.addProperty("id", id);
            request.addProperty("type", type);

            if (data != null) {
                for (Map.Entry<String, Object> entry : data.entrySet()) {
                    request.add(entry.getKey(), gson.toJsonTree(entry.getValue()));
                }
            }

            // 创建超时任务
            ScheduledFuture<?> timeoutTask = scheduler.schedule(() -> {
                PendingRequest removed = pendingRequests.remove(id);
                if (removed != null) {
                    Log.w(TAG, "Request timeout for id: " + id + ", type: " + type);
                    mainHandler.post(() -> {
                        try {
                            callback.onError("请求超时");
                        } catch (Exception e) {
                            Log.e(TAG, "Error in timeout callback", e);
                        }
                    });
                }
            }, REQUEST_TIMEOUT_SECONDS, TimeUnit.SECONDS);

            // 保存待处理请求
            PendingRequest pendingRequest = new PendingRequest(
                callback,
                System.currentTimeMillis(),
                timeoutTask
            );
            pendingRequests.put(id, pendingRequest);

            // 发送消息
            boolean sent = sendMessage(request.toString());
            if (!sent) {
                // 发送失败，清理并回调错误
                pendingRequests.remove(id);
                pendingRequest.cancelTimeout();
                mainHandler.post(() -> callback.onError("发送消息失败"));
            }
        } catch (Exception e) {
            Log.e(TAG, "Error sending request", e);
            mainHandler.post(() -> callback.onError("发送请求出错: " + e.getMessage()));
        }
    }

    /**
     * 调用服务（控制设备）
     */
    public void callService(String domain, String service, Map<String, Object> serviceData, ResponseCallback callback) {
        if (domain == null || domain.trim().isEmpty()) {
            if (callback != null) {
                mainHandler.post(() -> callback.onError("域名不能为空"));
            }
            return;
        }

        if (service == null || service.trim().isEmpty()) {
            if (callback != null) {
                mainHandler.post(() -> callback.onError("服务名不能为空"));
            }
            return;
        }

        Map<String, Object> data = new HashMap<>();
        data.put("domain", domain);
        data.put("service", service);
        if (serviceData != null && !serviceData.isEmpty()) {
            data.put("service_data", serviceData);
        }
        sendRequest("call_service", data, callback);
    }

    /**
     * 获取所有状态
     */
    public void getStates(ResponseCallback callback) {
        sendRequest("get_states", null, callback);
    }

    /**
     * 获取区域注册表
     */
    public void getAreaRegistry(ResponseCallback callback) {
        sendRequest("config/area_registry/list", null, callback);
    }

    /**
     * 获取实体注册表
     */
    public void getEntityRegistry(ResponseCallback callback) {
        sendRequest("config/entity_registry/list", null, callback);
    }

    /**
     * 获取设备注册表
     */
    public void getDeviceRegistry(ResponseCallback callback) {
        sendRequest("config/device_registry/list", null, callback);
    }

    @Override
    public void onFailure(WebSocket webSocket, Throwable t, Response response) {
        Log.e(TAG, "WebSocket failure", t);

        String errorMsg = "连接失败";
        if (t != null) {
            errorMsg += ": " + t.getMessage();
        }

        setConnectionState(ConnectionState.FAILED);
        notifyError(errorMsg, t);

        if (authLatch != null) {
            authLatch.countDown();
        }

        // 清理所有待处理的请求
        clearPendingRequests("连接失败");

        // 尝试重连
        scheduleReconnect();
    }

    @Override
    public void onClosing(WebSocket webSocket, int code, String reason) {
        Log.d(TAG, "WebSocket closing: code=" + code + ", reason=" + reason);
        webSocket.close(1000, null);
    }

    @Override
    public void onClosed(WebSocket webSocket, int code, String reason) {
        Log.d(TAG, "WebSocket closed: code=" + code + ", reason=" + reason);

        ConnectionState oldState = connectionState;
        if (oldState == ConnectionState.CONNECTED ||
            oldState == ConnectionState.CONNECTING ||
            oldState == ConnectionState.AUTHENTICATING) {
            setConnectionState(ConnectionState.DISCONNECTED);
        }

        stopPingTask();

        // 清理所有待处理的请求
        clearPendingRequests("连接已关闭");

        // 如果不是正常关闭，尝试重连
        if (code != 1000) {  // 1000 = 正常关闭
            scheduleReconnect();
        }
    }

    /**
     * 清理所有待处理的请求
     */
    private void clearPendingRequests(String errorMessage) {
        if (pendingRequests.isEmpty()) {
            return;
        }

        Log.d(TAG, "Clearing " + pendingRequests.size() + " pending requests");

        // 复制一份，避免并发修改
        Map<Integer, PendingRequest> requests = new HashMap<>(pendingRequests);
        pendingRequests.clear();

        // 通知所有回调
        for (Map.Entry<Integer, PendingRequest> entry : requests.entrySet()) {
            PendingRequest request = entry.getValue();
            request.cancelTimeout();

            mainHandler.post(() -> {
                try {
                    request.callback.onError(errorMessage);
                } catch (Exception e) {
                    Log.e(TAG, "Error in pending request callback", e);
                }
            });
        }
    }

    /**
     * 断开连接
     */
    public void disconnect() {
        Log.d(TAG, "Disconnecting...");

        // 禁用自动重连
        shouldReconnect.set(false);

        // 取消重连任务
        if (reconnectTask != null && !reconnectTask.isDone()) {
            reconnectTask.cancel(false);
            reconnectTask = null;
        }

        // 停止心跳
        stopPingTask();

        // 关闭 WebSocket
        if (webSocket != null) {
            try {
                webSocket.close(1000, "Client disconnect");
            } catch (Exception e) {
                Log.e(TAG, "Error closing websocket", e);
            }
            webSocket = null;
        }

        // 清理待处理的请求
        clearPendingRequests("连接已断开");

        setConnectionState(ConnectionState.DISCONNECTED);
    }

    /**
     * 关闭客户端并释放资源
     */
    public void shutdown() {
        Log.d(TAG, "Shutting down...");

        disconnect();

        // 关闭调度器
        try {
            scheduler.shutdown();
            if (!scheduler.awaitTermination(5, TimeUnit.SECONDS)) {
                scheduler.shutdownNow();
            }
        } catch (InterruptedException e) {
            scheduler.shutdownNow();
            Thread.currentThread().interrupt();
        }

        // 清理监听器
        synchronized (stateListeners) {
            stateListeners.clear();
        }
    }

    public boolean isConnected() {
        return connectionState == ConnectionState.CONNECTED;
    }

    /**
     * 获取待处理请求数量（用于调试）
     */
    public int getPendingRequestCount() {
        return pendingRequests.size();
    }

    /**
     * 获取重连尝试次数（用于调试）
     */
    public int getReconnectAttempts() {
        return reconnectAttempts.get();
    }
}
