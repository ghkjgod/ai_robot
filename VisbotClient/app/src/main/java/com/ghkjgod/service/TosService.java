package com.ghkjgod.service;

import android.content.Context;
import android.util.Base64;
import android.util.Log;

import com.ghkjgod.service.constant.ApiConstants;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

/**
 * TOS对象存储服务
 * 提供文件上传、下载、删除、列表等功能
 */
public class TosService {
    private static final String TAG = "TosService";
    
    // 注意：API配置常量已移至 ApiConstants 类统一管理
    
    // 单例实例
    private static TosService instance;
    
    private Context context;
    private OkHttpClient httpClient;
    private Gson gson;
    private String serverUrl;
    
    /**
     * TOS对象信息类
     */
    public static class TosObject {
        public String key;          // 对象键（文件路径）
        public long size;           // 文件大小（字节）
        public String lastModified; // 最后修改时间
        
        public TosObject(String key, long size, String lastModified) {
            this.key = key;
            this.size = size;
            this.lastModified = lastModified;
        }
        
        @Override
        public String toString() {
            return String.format("TosObject{key='%s', size=%d, lastModified='%s'}", 
                key, size, lastModified);
        }
    }
    
    /**
     * 上传结果类
     */
    public static class UploadResult {
        public boolean success;
        public String message;
        
        public UploadResult(boolean success, String message) {
            this.success = success;
            this.message = message;
        }
    }
    
    /**
     * 下载结果类
     */
    public static class DownloadResult {
        public boolean success;
        public String message;
        public String contentBase64;
        public String contentType;
        public long contentLength;
        
        public DownloadResult(boolean success, String message) {
            this.success = success;
            this.message = message;
        }
    }
    
    /**
     * 私有构造函数
     */
    private TosService(Context context) {
        this.context = context.getApplicationContext();
        this.gson = new Gson();
        this.serverUrl = ApiConstants.BASE_URL;
        
        // 初始化HTTP客户端
        this.httpClient = new OkHttpClient.Builder()
            .connectTimeout(ApiConstants.CONNECT_TIMEOUT, TimeUnit.SECONDS)
            .readTimeout(ApiConstants.READ_TIMEOUT, TimeUnit.SECONDS)
            .writeTimeout(ApiConstants.WRITE_TIMEOUT, TimeUnit.SECONDS)
            .build();
        
        Log.i(TAG, "TosService 初始化完成，服务器地址: " + serverUrl);
    }
    
    /**
     * 获取TosService单例
     */
    public static synchronized TosService getInstance(Context context) {
        if (instance == null) {
            instance = new TosService(context);
        }
        return instance;
    }
    
    /**
     * 设置服务器地址
     */
    public void setServerUrl(String serverUrl) {
        this.serverUrl = serverUrl;
        Log.i(TAG, "服务器地址已更新: " + serverUrl);
    }
    
    /**
     * 上传文件到TOS
     * @param bucket 存储桶名称
     * @param key 对象键（文件路径）
     * @param file 要上传的文件
     * @param contentType MIME类型（可选）
     * @return 上传结果
     */
    public UploadResult uploadFile(String bucket, String key, File file, String contentType) {
        Log.i(TAG, String.format("上传文件: bucket=%s, key=%s, file=%s", bucket, key, file.getPath()));
        
        try {
            // 读取文件并转换为Base64
            FileInputStream fis = new FileInputStream(file);
            byte[] fileBytes = new byte[(int) file.length()];
            fis.read(fileBytes);
            fis.close();
            
            String base64Content = Base64.encodeToString(fileBytes, Base64.NO_WRAP);
            
            return uploadBase64(bucket, key, base64Content, contentType);
            
        } catch (IOException e) {
            Log.e(TAG, "读取文件失败", e);
            return new UploadResult(false, "读取文件失败: " + e.getMessage());
        }
    }
    
    /**
     * 上传Base64编码的内容到TOS
     * @param bucket 存储桶名称
     * @param key 对象键（文件路径）
     * @param base64Content Base64编码的内容（不含前缀）
     * @param contentType MIME类型（可选）
     * @return 上传结果
     */
    public UploadResult uploadBase64(String bucket, String key, String base64Content, String contentType) {
        Log.i(TAG, String.format("上传Base64内容: bucket=%s, key=%s, contentType=%s", 
            bucket, key, contentType));
        
        try {
            // 构造请求JSON
            JsonObject requestJson = new JsonObject();
            requestJson.addProperty("bucket", bucket);
            requestJson.addProperty("key", key);
            requestJson.addProperty("content", "base64," + base64Content); // 添加base64,前缀
            if (contentType != null && !contentType.isEmpty()) {
                requestJson.addProperty("contentType", contentType);
            }
            
            // 发送HTTP请求
            String responseBody = sendPostRequest(ApiConstants.TOS_UPLOAD_ENDPOINT, requestJson.toString());
            
            // 解析响应
            JsonObject response = gson.fromJson(responseBody, JsonObject.class);
            JsonObject result = response.getAsJsonObject("Result");
            
            boolean success = result.get("success").getAsBoolean();
            String message = success ? "上传成功" : "上传失败";
            
            Log.i(TAG, message);
            return new UploadResult(success, message);
            
        } catch (Exception e) {
            Log.e(TAG, "上传失败", e);
            return new UploadResult(false, "上传失败: " + e.getMessage());
        }
    }
    
    /**
     * 从TOS下载文件
     * @param bucket 存储桶名称
     * @param key 对象键（文件路径）
     * @param targetFile 目标文件
     * @return 下载结果
     */
    public DownloadResult downloadFile(String bucket, String key, File targetFile) {
        Log.i(TAG, String.format("下载文件: bucket=%s, key=%s, target=%s", 
            bucket, key, targetFile.getPath()));
        
        try {
            // 先下载Base64内容
            DownloadResult result = downloadBase64(bucket, key);
            
            if (!result.success) {
                return result;
            }
            
            // 将Base64内容写入文件
            byte[] fileBytes = Base64.decode(result.contentBase64, Base64.NO_WRAP);
            FileOutputStream fos = new FileOutputStream(targetFile);
            fos.write(fileBytes);
            fos.close();
            
            result.message = "下载成功，已保存到: " + targetFile.getPath();
            Log.i(TAG, result.message);
            return result;
            
        } catch (IOException e) {
            Log.e(TAG, "写入文件失败", e);
            return new DownloadResult(false, "写入文件失败: " + e.getMessage());
        }
    }
    
    /**
     * 从TOS下载Base64编码的内容
     * @param bucket 存储桶名称
     * @param key 对象键（文件路径）
     * @return 下载结果（包含Base64编码的内容）
     */
    public DownloadResult downloadBase64(String bucket, String key) {
        Log.i(TAG, String.format("下载Base64内容: bucket=%s, key=%s", bucket, key));
        
        try {
            // 构造请求JSON
            JsonObject requestJson = new JsonObject();
            requestJson.addProperty("bucket", bucket);
            requestJson.addProperty("key", key);
            
            // 发送HTTP请求
            String responseBody = sendPostRequest(ApiConstants.TOS_DOWNLOAD_ENDPOINT, requestJson.toString());
            
            // 解析响应
            JsonObject response = gson.fromJson(responseBody, JsonObject.class);
            JsonObject resultObj = response.getAsJsonObject("Result");
            
            DownloadResult result = new DownloadResult(true, "下载成功");
            result.contentBase64 = resultObj.get("contentBase64").getAsString();
            result.contentType = resultObj.get("contentType").getAsString();
            result.contentLength = resultObj.get("contentLength").getAsLong();
            
            Log.i(TAG, String.format("下载成功: contentType=%s, size=%d bytes", 
                result.contentType, result.contentLength));
            
            return result;
            
        } catch (Exception e) {
            Log.e(TAG, "下载失败", e);
            return new DownloadResult(false, "下载失败: " + e.getMessage());
        }
    }
    
    /**
     * 删除TOS中的文件
     * @param bucket 存储桶名称
     * @param key 对象键（文件路径）
     * @return 是否成功
     */
    public boolean deleteFile(String bucket, String key) {
        Log.i(TAG, String.format("删除文件: bucket=%s, key=%s", bucket, key));
        
        try {
            // 构造请求JSON
            JsonObject requestJson = new JsonObject();
            requestJson.addProperty("bucket", bucket);
            requestJson.addProperty("key", key);
            
            // 发送HTTP请求
            String responseBody = sendPostRequest(ApiConstants.TOS_DELETE_ENDPOINT, requestJson.toString());
            
            // 解析响应
            JsonObject response = gson.fromJson(responseBody, JsonObject.class);
            JsonObject result = response.getAsJsonObject("Result");
            
            boolean success = result.get("success").getAsBoolean();
            Log.i(TAG, success ? "删除成功" : "删除失败");
            
            return success;
            
        } catch (Exception e) {
            Log.e(TAG, "删除失败", e);
            return false;
        }
    }
    
    /**
     * 列出TOS中的对象
     * @param bucket 存储桶名称
     * @param prefix 对象键前缀（可选）
     * @param maxKeys 最大返回数量
     * @return 对象列表
     */
    public List<TosObject> listObjects(String bucket, String prefix, int maxKeys) {
        Log.i(TAG, String.format("列出对象: bucket=%s, prefix=%s, maxKeys=%d", 
            bucket, prefix, maxKeys));
        
        try {
            // 构造请求JSON
            JsonObject requestJson = new JsonObject();
            requestJson.addProperty("bucket", bucket);
            if (prefix != null && !prefix.isEmpty()) {
                requestJson.addProperty("prefix", prefix);
            }
            requestJson.addProperty("maxKeys", maxKeys);
            
            // 发送HTTP请求
            String responseBody = sendPostRequest(ApiConstants.TOS_LIST_ENDPOINT, requestJson.toString());
            
            // 解析响应
            JsonObject response = gson.fromJson(responseBody, JsonObject.class);
            JsonObject result = response.getAsJsonObject("Result");
            JsonArray objectsArray = result.getAsJsonArray("objects");
            
            List<TosObject> objects = new ArrayList<>();
            for (int i = 0; i < objectsArray.size(); i++) {
                JsonObject obj = objectsArray.get(i).getAsJsonObject();
                String key = obj.get("Key").getAsString();
                long size = obj.get("Size").getAsLong();
                String lastModified = obj.get("LastModified").getAsString();
                
                objects.add(new TosObject(key, size, lastModified));
            }
            
            Log.i(TAG, String.format("列出成功，共 %d 个对象", objects.size()));
            return objects;
            
        } catch (Exception e) {
            Log.e(TAG, "列出对象失败", e);
            return new ArrayList<>();
        }
    }
    
    /**
     * 获取预签名URL
     * @param bucket 存储桶名称
     * @param key 对象键（文件路径）
     * @param expires 过期时间（秒）
     * @return 预签名URL，失败返回null
     */
    public String getPresignedUrl(String bucket, String key, int expires) {
        Log.i(TAG, String.format("获取预签名URL: bucket=%s, key=%s, expires=%d", 
            bucket, key, expires));
        
        try {
            // 构造请求JSON
            JsonObject requestJson = new JsonObject();
            requestJson.addProperty("bucket", bucket);
            requestJson.addProperty("key", key);
            requestJson.addProperty("expires", expires);
            
            // 发送HTTP请求
            String responseBody = sendPostRequest(ApiConstants.TOS_PRESIGNED_URL_ENDPOINT, requestJson.toString());
            
            // 解析响应
            JsonObject response = gson.fromJson(responseBody, JsonObject.class);
            
            // 检查是否有错误
            if (response.has("ResponseMetadata")) {
                JsonObject metadata = response.getAsJsonObject("ResponseMetadata");
                if (metadata.has("Error")) {
                    JsonObject error = metadata.getAsJsonObject("Error");
                    String errorMsg = error.get("Message").getAsString();
                    Log.e(TAG, "后端返回错误: " + errorMsg);
                    return null;
                }
            }
            
            // 获取Result字段
            if (!response.has("Result")) {
                Log.e(TAG, "响应中缺少Result字段");
                return null;
            }
            
            JsonObject result = response.getAsJsonObject("Result");
            
            if (!result.has("url")) {
                Log.e(TAG, "Result中缺少url字段");
                return null;
            }
            
            String url = result.get("url").getAsString();
            Log.i(TAG, "获取预签名URL成功");
            
            return url;
            
        } catch (Exception e) {
            Log.e(TAG, "获取预签名URL失败", e);
            return null;
        }
    }
    
    /**
     * 发送POST请求
     * @param endpoint API端点
     * @param jsonBody JSON请求体
     * @return 响应内容
     * @throws IOException 网络异常
     */
    private String sendPostRequest(String endpoint, String jsonBody) throws IOException {
        String url = serverUrl + endpoint;
        
        Log.d(TAG, "发送POST请求: " + url);
        Log.d(TAG, "请求体: " + jsonBody);
        
        RequestBody body = RequestBody.create(
            MediaType.parse("application/json; charset=utf-8"),
            jsonBody
        );
        
        Request request = new Request.Builder()
            .url(url)
            .post(body)
            .build();
        
        try (Response response = httpClient.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                throw new IOException("HTTP请求失败: " + response.code());
            }
            
            String responseBody = response.body().string();
            Log.d(TAG, "响应: " + responseBody);
            
            return responseBody;
        }
    }
    
    // ==================== FunctionCall 工具函数 ====================
    
    /**
     * 上传文件工具函数
     * 供ToolsService注册使用
     */
    @FunctionCall(
        description = "上传文件到TOS对象存储。需要指定存储桶名称、文件路径（对象键）、本地文件路径和文件类型",
        paramDescriptions = {
            "存储桶名称",
            "对象键（TOS中的文件路径，如：images/photo.jpg）",
            "本地文件路径",
            "文件MIME类型（如：image/jpeg, text/plain等）"
        },
        requiredParams = {"bucket", "key", "localPath", "contentType"},
        notifyLLM = true
    )
    public String uploadFileTool(String bucket, String key, String localPath, String contentType) {
        Log.i(TAG, "[工具函数] 上传文件");
        
        File file = new File(localPath);
        if (!file.exists()) {
            String error = "文件不存在: " + localPath;
            Log.e(TAG, error);
            return error;
        }
        
        UploadResult result = uploadFile(bucket, key, file, contentType);
        return result.success ? "上传成功" : result.message;
    }
    
    /**
     * 下载文件工具函数
     */
    @FunctionCall(
        description = "从TOS对象存储下载文件。需要指定存储桶名称、文件路径（对象键）和本地保存路径",
        paramDescriptions = {
            "存储桶名称",
            "对象键（TOS中的文件路径，如：images/photo.jpg）",
            "本地保存路径"
        },
        requiredParams = {"bucket", "key", "localPath"},
        notifyLLM = true
    )
    public String downloadFileTool(String bucket, String key, String localPath) {
        Log.i(TAG, "[工具函数] 下载文件");
        
        File file = new File(localPath);
        DownloadResult result = downloadFile(bucket, key, file);
        
        return result.success ? result.message : result.message;
    }
    
    /**
     * 删除文件工具函数
     */
    @FunctionCall(
        description = "从TOS对象存储删除文件。需要指定存储桶名称和文件路径（对象键）",
        paramDescriptions = {
            "存储桶名称",
            "对象键（TOS中的文件路径，如：images/photo.jpg）"
        },
        requiredParams = {"bucket", "key"},
        notifyLLM = true
    )
    public String deleteFileTool(String bucket, String key) {
        Log.i(TAG, "[工具函数] 删除文件");
        
        boolean success = deleteFile(bucket, key);
        return success ? "删除成功" : "删除失败";
    }
    
    /**
     * 列出文件工具函数
     */
    @FunctionCall(
        description = "列出TOS对象存储中的文件。可以指定存储桶名称、前缀（筛选特定目录）和最大数量",
        paramDescriptions = {
            "存储桶名称",
            "对象键前缀（用于筛选，如：images/）",
            "最大返回数量"
        },
        requiredParams = {"bucket"},
        allParamsAsString = true,
        notifyLLM = true
    )
    public String listObjectsTool(String bucket, String prefix, String maxKeys) {
        Log.i(TAG, "[工具函数] 列出对象");
        
        int max = 100; // 默认值
        try {
            if (maxKeys != null && !maxKeys.isEmpty()) {
                max = Integer.parseInt(maxKeys);
            }
        } catch (NumberFormatException e) {
            Log.w(TAG, "maxKeys解析失败，使用默认值100");
        }
        
        List<TosObject> objects = listObjects(bucket, prefix, max);
        
        StringBuilder result = new StringBuilder();
        result.append(String.format("共找到 %d 个文件：\n", objects.size()));
        
        for (TosObject obj : objects) {
            result.append(String.format("- %s (大小: %d bytes, 修改时间: %s)\n",
                obj.key, obj.size, obj.lastModified));
        }
        
        return result.toString();
    }
    
    /**
     * 获取预签名URL工具函数
     */
    @FunctionCall(
        description = "获取TOS文件的临时访问URL。需要指定存储桶名称、文件路径和有效期（秒）",
        paramDescriptions = {
            "存储桶名称",
            "对象键（TOS中的文件路径，如：images/photo.jpg）",
            "URL有效期（秒，默认3600秒即1小时）"
        },
        requiredParams = {"bucket", "key"},
        allParamsAsString = true,
        notifyLLM = true
    )
    public String getPresignedUrlTool(String bucket, String key, String expires) {
        Log.i(TAG, "[工具函数] 获取预签名URL");
        
        int exp = 3600; // 默认1小时
        try {
            if (expires != null && !expires.isEmpty()) {
                exp = Integer.parseInt(expires);
            }
        } catch (NumberFormatException e) {
            Log.w(TAG, "expires解析失败，使用默认值3600秒");
        }
        
        String url = getPresignedUrl(bucket, key, exp);
        return url != null ? "预签名URL: " + url : "获取预签名URL失败";
    }
}
