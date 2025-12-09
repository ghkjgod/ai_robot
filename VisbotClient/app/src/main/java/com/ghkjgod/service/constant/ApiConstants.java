package com.ghkjgod.service.constant;

/**
 * API常量定义类
 * 统一管理所有服务的API配置和常量
 */
public class ApiConstants {
    
    // ==================== 服务器地址 ====================
    
    /**
     * API基础URL
     */
    public static final String BASE_URL = "http://113.98.255.82:3001";
    
    // ==================== RTC服务相关 ====================
    
    /**
     * RTC Token生成接口
     */
    public static final String ACTION_GENERATE_TOKEN = "generateToken";
    
    /**
     * 开始语音对话接口
     */
    public static final String ACTION_START_VOICE_CHAT = "StartVoiceChat";
    
    /**
     * 停止语音对话接口
     */
    public static final String ACTION_STOP_VOICE_CHAT = "StopVoiceChat";
    
    /**
     * 更新语音对话接口
     */
    public static final String ACTION_UPDATE_VOICE_CHAT = "UpdateVoiceChat";
    
    /**
     * API版本号
     */
    public static final String API_VERSION = "2024-12-01";
    
    /**
     * 房间ID前缀
     */
    public static final String ROOM_PREFIX = "chat_room_";
    
    /**
     * 用户ID前缀
     */
    public static final String USER_PREFIX = "chat_user_";
    
    /**
     * 任务ID前缀
     */
    public static final String TASK_PREFIX = "task_";
    
    /**
     * 智能体用户ID（固定值）
     */
    public static final String CHATBOT_USER_ID = "ChatBot01";
    
    /**
     * 应用ID（固定值）
     */
    public static final String APP_ID = "YOUR_VOLCENGINE_APP_ID";
    
    // ==================== TOS服务相关 ====================
    
    /**
     * TOS上传文件接口
     */
    public static final String TOS_UPLOAD_ENDPOINT = "/uploadToTOS";
    
    /**
     * TOS下载文件接口
     */
    public static final String TOS_DOWNLOAD_ENDPOINT = "/downloadFromTOS";
    
    /**
     * TOS删除文件接口
     */
    public static final String TOS_DELETE_ENDPOINT = "/deleteFromTOS";
    
    /**
     * TOS列出对象接口
     */
    public static final String TOS_LIST_ENDPOINT = "/listTOSObjects";
    
    /**
     * TOS获取预签名URL接口
     */
    public static final String TOS_PRESIGNED_URL_ENDPOINT = "/getTOSPresignedUrl";
    
    /**
     * TOS测试默认桶名称
     */
    public static final String TOS_DEFAULT_TEST_BUCKET = "test-tosmy";
    
    // ==================== Vision服务相关 ====================
    
    /**
     * 图片理解接口
     */
    public static final String VISION_UNDERSTANDING_ENDPOINT = "/visionUnderstanding";
    
    /**
     * Vision API 默认模型
     */
    public static final String VISION_DEFAULT_MODEL = "doubao-seed-1-6-251015";
    
    /**
     * Vision API 默认图片精细度（low/high）
     */
    public static final String VISION_DEFAULT_DETAIL = "low";
    
    /**
     * Vision API 默认最大Token数
     */
    public static final int VISION_DEFAULT_MAX_TOKENS = 300;
    
    /**
     * Vision API 图片最大尺寸（10MB）
     */
    public static final long VISION_MAX_IMAGE_SIZE = 10 * 1024 * 1024;
    
    /**
     * Vision API 单个请求体最大尺寸（64MB）
     */
    public static final long VISION_MAX_REQUEST_SIZE = 64 * 1024 * 1024;
    
    // ==================== 网络配置 ====================
    
    /**
     * HTTP连接超时时间（秒）
     */
    public static final int CONNECT_TIMEOUT = 30;
    
    /**
     * HTTP读取超时时间（秒）
     */
    public static final int READ_TIMEOUT = 60;
    
    /**
     * HTTP写入超时时间（秒）
     */
    public static final int WRITE_TIMEOUT = 60;
    
    // ==================== 私有构造函数 ====================
    
    /**
     * 私有构造函数，防止实例化
     */
    private ApiConstants() {
        throw new AssertionError("Cannot instantiate ApiConstants");
    }
}
