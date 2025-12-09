package com.ghkjgod.ha.websocket;

/**
 * 连接状态监听器
 */
public interface ConnectionStateListener {
    /**
     * 连接状态变化回调
     * @param oldState 旧状态
     * @param newState 新状态
     */
    void onStateChanged(ConnectionState oldState, ConnectionState newState);
    
    /**
     * 连接错误回调
     * @param error 错误信息
     * @param exception 异常对象（可能为null）
     */
    void onError(String error, Throwable exception);
}

