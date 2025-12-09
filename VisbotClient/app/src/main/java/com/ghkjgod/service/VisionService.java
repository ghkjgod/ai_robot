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
 * Vision图片理解服务
 * 提供图片上传和LLM问答功能
 */
public class VisionService {
    private static final String TAG = "VisionService";
    
    // 单例实例
    private static VisionService instance;
    
    private Context context;
    private OkHttpClient httpClient;
    private Gson gson;
    private String serverUrl;
    
    /**
     * 图片理解请求参数
     */
    public static class VisionRequest {
        public String question;           // 问题
        public List<String> imageUrls;    // 图片URL列表
        public String model;              // 模型ID（可选）
        public String detail;             // 精细度：low/high（可选）
        public Integer maxTokens;         // 最大返回token数（可选）
        
        public VisionRequest(String question, List<String> imageUrls) {
            this.question = question;
            this.imageUrls = imageUrls;
            this.model = null;
            this.detail = ApiConstants.VISION_DEFAULT_DETAIL;
            this.maxTokens = ApiConstants.VISION_DEFAULT_MAX_TOKENS;
        }
        
        /**
         * 验证请求参数
         */
        public String validate() {
            if (question == null || question.trim().isEmpty()) {
                return "问题不能为空";
            }
            
            if (imageUrls == null || imageUrls.isEmpty()) {
                return "图片URL列表不能为空";
            }
            
            for (String url : imageUrls) {
                if (url == null || url.trim().isEmpty()) {
                    return "图片URL不能为空";
                }
            }
            
            if (detail != null && !detail.equals("low") && !detail.equals("high")) {
                return "detail参数必须是low或high";
            }
            
            if (maxTokens != null && maxTokens <= 0) {
                return "maxTokens必须大于0";
            }
            
            return null; // 验证通过
        }
    }
    
    /**
     * 图片理解响应结果
     */
    public static class VisionResult {
        public boolean success;
        public String answer;             // LLM的回答
        public String errorMessage;       // 错误信息
        public UsageInfo usage;           // Token使用情况
        public String model;              // 使用的模型
        
        public VisionResult(boolean success, String answer) {
            this.success = success;
            this.answer = answer;
        }
        
        public VisionResult(boolean success, String errorMessage, boolean isError) {
            this.success = success;
            this.errorMessage = errorMessage;
        }
        
        @Override
        public String toString() {
            if (success) {
                return String.format("VisionResult{success=true, answer='%s', model='%s', usage=%s}", 
                    answer, model, usage);
            } else {
                return String.format("VisionResult{success=false, error='%s'}", errorMessage);
            }
        }
    }
    
    /**
     * Token使用情况
     */
    public static class UsageInfo {
        public int promptTokens;
        public int completionTokens;
        public int totalTokens;
        
        @Override
        public String toString() {
            return String.format("Usage{prompt=%d, completion=%d, total=%d}", 
                promptTokens, completionTokens, totalTokens);
        }
    }
    
    /**
     * 私有构造函数
     */
    private VisionService(Context context) {
        this.context = context.getApplicationContext();
        this.gson = new Gson();
        this.serverUrl = ApiConstants.BASE_URL;
        
        // 初始化HTTP客户端
        this.httpClient = new OkHttpClient.Builder()
            .connectTimeout(ApiConstants.CONNECT_TIMEOUT, TimeUnit.SECONDS)
            .readTimeout(ApiConstants.READ_TIMEOUT, TimeUnit.SECONDS)
            .writeTimeout(ApiConstants.WRITE_TIMEOUT, TimeUnit.SECONDS)
            .build();
        
        Log.i(TAG, "VisionService 初始化完成，服务器地址: " + serverUrl);
    }
    
    /**
     * 获取VisionService单例
     */
    public static synchronized VisionService getInstance(Context context) {
        if (instance == null) {
            instance = new VisionService(context);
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
     * 上传图片并提问获取LLM回答
     * @param question 问题
     * @param imageUrls 图片URL列表
     * @return 理解结果
     */
    public VisionResult askQuestion(String question, List<String> imageUrls) {
        VisionRequest request = new VisionRequest(question, imageUrls);
        return askQuestion(request);
    }
    
    /**
     * 上传图片并提问获取LLM回答（带详细参数）
     * @param request 请求参数
     * @return 理解结果
     */
    public VisionResult askQuestion(VisionRequest request) {
        Log.i(TAG, String.format("图片理解请求: question='%s', imageCount=%d, detail=%s, maxTokens=%d", 
            request.question, request.imageUrls.size(), request.detail, request.maxTokens));
        
        // 参数验证
        String validationError = request.validate();
        if (validationError != null) {
            Log.e(TAG, "参数验证失败: " + validationError);
            return new VisionResult(false, validationError, true);
        }
        
        try {
            // 构造请求JSON
            JsonObject requestJson = new JsonObject();
            requestJson.addProperty("question", request.question);
            
            // 添加图片URL数组
            JsonArray imageUrlsArray = new JsonArray();
            for (String url : request.imageUrls) {
                imageUrlsArray.add(url);
            }
            requestJson.add("imageUrls", imageUrlsArray);
            
            // 添加可选参数
            if (request.model != null && !request.model.isEmpty()) {
                requestJson.addProperty("model", request.model);
            }
            if (request.detail != null && !request.detail.isEmpty()) {
                requestJson.addProperty("detail", request.detail);
            }
            if (request.maxTokens != null) {
                requestJson.addProperty("maxTokens", request.maxTokens);
            }
            
            // 发送HTTP请求
            String responseBody = sendPostRequest(ApiConstants.VISION_UNDERSTANDING_ENDPOINT, requestJson.toString());
            
            // 解析响应
            return parseVisionResponse(responseBody);
            
        } catch (IOException e) {
            Log.e(TAG, "网络请求失败", e);
            return new VisionResult(false, "网络请求失败: " + e.getMessage(), true);
        } catch (Exception e) {
            Log.e(TAG, "图片理解失败", e);
            return new VisionResult(false, "图片理解失败: " + e.getMessage(), true);
        }
    }
    
    /**
     * 上传本地图片文件并提问
     * 会先将图片转换为Base64格式再调用API
     * @param question 问题
     * @param imageFiles 本地图片文件列表
     * @return 理解结果
     */
    public VisionResult askQuestionWithFiles(String question, List<File> imageFiles) {
        Log.i(TAG, String.format("使用本地图片文件: question='%s', fileCount=%d", 
            question, imageFiles.size()));
        
        // 参数验证
        if (question == null || question.trim().isEmpty()) {
            return new VisionResult(false, "问题不能为空", true);
        }
        
        if (imageFiles == null || imageFiles.isEmpty()) {
            return new VisionResult(false, "图片文件列表不能为空", true);
        }
        
        try {
            // 将图片文件转换为Base64 URL
            List<String> imageUrls = new ArrayList<>();
            long totalSize = 0;
            
            for (File file : imageFiles) {
                // 检查文件是否存在
                if (!file.exists()) {
                    return new VisionResult(false, "图片文件不存在: " + file.getPath(), true);
                }
                
                // 检查文件大小
                long fileSize = file.length();
                if (fileSize > ApiConstants.VISION_MAX_IMAGE_SIZE) {
                    return new VisionResult(false, 
                        String.format("图片文件过大: %s (%.2f MB > 10 MB)", 
                            file.getName(), fileSize / (1024.0 * 1024.0)), true);
                }
                
                totalSize += fileSize;
                
                // 读取文件并转换为Base64
                String base64Url = convertFileToBase64Url(file);
                imageUrls.add(base64Url);
            }
            
            // 检查总请求体大小
            if (totalSize > ApiConstants.VISION_MAX_REQUEST_SIZE) {
                return new VisionResult(false, 
                    String.format("请求体过大: %.2f MB > 64 MB", 
                        totalSize / (1024.0 * 1024.0)), true);
            }
            
            // 调用API
            return askQuestion(question, imageUrls);
            
        } catch (IOException e) {
            Log.e(TAG, "读取图片文件失败", e);
            return new VisionResult(false, "读取图片文件失败: " + e.getMessage(), true);
        }
    }
    
    /**
     * 将图片文件转换为Base64 Data URL格式
     * @param file 图片文件
     * @return Base64 Data URL
     * @throws IOException 读取失败
     */
    private String convertFileToBase64Url(File file) throws IOException {
        // 读取文件
        FileInputStream fis = new FileInputStream(file);
        byte[] fileBytes = new byte[(int) file.length()];
        int bytesRead = fis.read(fileBytes);
        fis.close();
        
        if (bytesRead != file.length()) {
            throw new IOException("文件读取不完整");
        }
        
        // 转换为Base64
        String base64Content = Base64.encodeToString(fileBytes, Base64.NO_WRAP);
        
        // 判断文件类型
        String fileName = file.getName().toLowerCase();
        String mimeType = "image/jpeg"; // 默认
        
        if (fileName.endsWith(".png")) {
            mimeType = "image/png";
        } else if (fileName.endsWith(".gif")) {
            mimeType = "image/gif";
        } else if (fileName.endsWith(".webp")) {
            mimeType = "image/webp";
        } else if (fileName.endsWith(".bmp")) {
            mimeType = "image/bmp";
        } else if (fileName.endsWith(".tiff") || fileName.endsWith(".tif")) {
            mimeType = "image/tiff";
        } else if (fileName.endsWith(".ico")) {
            mimeType = "image/x-icon";
        } else if (fileName.endsWith(".heic")) {
            mimeType = "image/heic";
        } else if (fileName.endsWith(".heif")) {
            mimeType = "image/heif";
        }
        
        // 返回Data URL格式
        return String.format("data:%s;base64,%s", mimeType, base64Content);
    }
    
    /**
     * 解析Vision API响应
     * @param responseBody 响应JSON字符串
     * @return 解析结果
     */
    private VisionResult parseVisionResponse(String responseBody) {
        try {
            JsonObject response = gson.fromJson(responseBody, JsonObject.class);
            
            // 检查ResponseMetadata中的错误
            if (response.has("ResponseMetadata")) {
                JsonObject metadata = response.getAsJsonObject("ResponseMetadata");
                
                if (metadata.has("Error")) {
                    JsonObject error = metadata.getAsJsonObject("Error");
                    String errorMsg = error.has("Message") ? 
                        error.get("Message").getAsString() : "未知错误";
                    Log.e(TAG, "后端返回错误: " + errorMsg);
                    return new VisionResult(false, errorMsg, true);
                }
            }
            
            // 检查Result字段
            if (!response.has("Result")) {
                Log.e(TAG, "响应中缺少Result字段");
                return new VisionResult(false, "响应格式错误：缺少Result字段", true);
            }
            
            JsonObject resultObj = response.getAsJsonObject("Result");
            
            // 检查answer字段
            if (!resultObj.has("answer")) {
                Log.e(TAG, "Result中缺少answer字段");
                return new VisionResult(false, "响应格式错误：缺少answer字段", true);
            }
            
            // 构造成功结果
            VisionResult result = new VisionResult(true, resultObj.get("answer").getAsString());
            
            // 解析usage信息（可选）
            if (resultObj.has("usage")) {
                JsonObject usageObj = resultObj.getAsJsonObject("usage");
                UsageInfo usage = new UsageInfo();
                
                if (usageObj.has("prompt_tokens")) {
                    usage.promptTokens = usageObj.get("prompt_tokens").getAsInt();
                }
                if (usageObj.has("completion_tokens")) {
                    usage.completionTokens = usageObj.get("completion_tokens").getAsInt();
                }
                if (usageObj.has("total_tokens")) {
                    usage.totalTokens = usageObj.get("total_tokens").getAsInt();
                }
                
                result.usage = usage;
            }
            
            // 解析model信息（可选）
            if (resultObj.has("model")) {
                result.model = resultObj.get("model").getAsString();
            }
            
            Log.i(TAG, "图片理解成功: " + result.toString());
            return result;
            
        } catch (Exception e) {
            Log.e(TAG, "解析响应失败", e);
            return new VisionResult(false, "解析响应失败: " + e.getMessage(), true);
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
        
        Response response = null;
        try {
            response = httpClient.newCall(request).execute();
            
            if (!response.isSuccessful()) {
                String errorBody = response.body() != null ? response.body().string() : "";
                throw new IOException(String.format("HTTP请求失败: code=%d, body=%s", 
                    response.code(), errorBody));
            }
            
            String responseBody = response.body().string();
            Log.d(TAG, "响应: " + responseBody);
            
            return responseBody;
            
        } finally {
            if (response != null) {
                response.close();
            }
        }
    }
    
    // ==================== FunctionCall 工具函数 ====================
    
    /**
     * 图片理解工具函数
     * 供ToolsService注册使用
     */
    @FunctionCall(
        description = "使用LLM分析图片并回答问题。需要提供问题和图片URL列表，支持多张图片",
        paramDescriptions = {
            "要询问的问题",
            "图片URL列表，多个URL用逗号分隔",
            "图片理解精细度（可选，low或high，默认low）",
            "最大返回token数（可选，默认300）"
        },
        requiredParams = {"question", "imageUrls"},
        allParamsAsString = true,
        notifyLLM = true
    )
    public String visionUnderstandingTool(String question, String imageUrls, String detail, String maxTokens) {
        Log.i(TAG, "[工具函数] 图片理解");
        
        // 解析图片URL列表
        List<String> urlList = new ArrayList<>();
        if (imageUrls != null && !imageUrls.isEmpty()) {
            String[] urls = imageUrls.split(",");
            for (String url : urls) {
                String trimmed = url.trim();
                if (!trimmed.isEmpty()) {
                    urlList.add(trimmed);
                }
            }
        }
        
        // 构造请求
        VisionRequest request = new VisionRequest(question, urlList);
        
        // 设置可选参数
        if (detail != null && !detail.isEmpty()) {
            request.detail = detail;
        }
        
        if (maxTokens != null && !maxTokens.isEmpty()) {
            try {
                request.maxTokens = Integer.parseInt(maxTokens);
            } catch (NumberFormatException e) {
                Log.w(TAG, "maxTokens解析失败，使用默认值");
            }
        }
        
        // 调用服务
        VisionResult result = askQuestion(request);
        
        if (result.success) {
            return String.format("LLM回答：%s\n(使用模型：%s，消耗tokens：%s)", 
                result.answer, 
                result.model != null ? result.model : "默认模型",
                result.usage != null ? result.usage.toString() : "未知");
        } else {
            return "图片理解失败：" + result.errorMessage;
        }
    }
}
