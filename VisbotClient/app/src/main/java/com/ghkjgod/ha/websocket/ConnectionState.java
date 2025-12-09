package com.ghkjgod.ha.websocket;

/**
 * WebSocket 连接状态
 */
public enum ConnectionState {
    /**
     * 未连接
     */
    DISCONNECTED,
    
    /**
     * 正在连接
     */
    CONNECTING,
    
    /**
     * 正在认证
     */
    AUTHENTICATING,
    
    /**
     * 已连接并认证成功
     */
    CONNECTED,
    
    /**
     * 连接失败
     */
    FAILED,
    
    /**
     * 正在重连
     */
    RECONNECTING
}

