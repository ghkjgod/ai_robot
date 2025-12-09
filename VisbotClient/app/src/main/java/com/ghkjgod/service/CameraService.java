package com.ghkjgod.service;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ImageFormat;
import android.graphics.Matrix;
import android.graphics.SurfaceTexture;
import android.hardware.Camera;
import android.util.Base64;
import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.io.IOException;

/**
 * 相机服务类
 * 负责拍照并返回Base64编码的图片数据
 */
@SuppressWarnings("deprecation")
public class CameraService {
    private static final String TAG = "CameraService";
    
    private static CameraService instance;
    private Context context;
    private Camera camera;
    private boolean isCameraOpen = false;
    private SurfaceTexture dummySurfaceTexture;
    
    /**
     * 拍照回调接口
     */
    public interface CaptureCallback {
        /**
         * 拍照成功
         * @param base64Image Base64编码的图片数据
         */
        void onCaptureSuccess(String base64Image);

        /**
         * 拍照失败
         * @param error 错误信息
         */
        void onCaptureError(String error);
    }

    /**
     * 拍照回调接口（带预览）
     */
    public interface CaptureCallbackWithPreview {
        /**
         * 拍照成功
         * @param base64Image Base64编码的图片数据
         * @param previewBitmap 预览用的Bitmap（已压缩）
         */
        void onCaptureSuccess(String base64Image, Bitmap previewBitmap);

        /**
         * 拍照失败
         * @param error 错误信息
         */
        void onCaptureError(String error);
    }
    
    /**
     * 获取单例实例
     */
    public static synchronized CameraService getInstance(Context context) {
        if (instance == null) {
            instance = new CameraService(context);
        }
        return instance;
    }
    
    /**
     * 私有构造函数
     */
    private CameraService(Context context) {
        this.context = context.getApplicationContext();
    }
    
    /**
     * 打开相机
     */
    private boolean openCamera() {
        if (isCameraOpen) {
            Log.i(TAG, "相机已经打开");
            return true;
        }
        
        try {
            Log.i(TAG, "正在打开相机...");
            // 使用后置摄像头
            camera = Camera.open(0);
            
            // 设置相机参数
            Camera.Parameters parameters = camera.getParameters();
            
            // 设置图片格式
            parameters.setPictureFormat(ImageFormat.JPEG);

            // 设置图片质量（提升到90%以获得更好的图像质量）
            parameters.setJpegQuality(90);
            
            // 打印支持的分辨率列表（用于调试）
            Log.i(TAG, "设备支持的图片分辨率:");
            for (Camera.Size size : parameters.getSupportedPictureSizes()) {
                Log.i(TAG, "  - " + size.width + "x" + size.height);
            }

            // 设置图片大小（优先选择1080p）
            Camera.Size pictureSize = getBestPictureSize(parameters);
            if (pictureSize != null) {
                parameters.setPictureSize(pictureSize.width, pictureSize.height);
                Log.i(TAG, "已选择图片大小: " + pictureSize.width + "x" + pictureSize.height);
            }
            
            // 设置对焦模式
            if (parameters.getSupportedFocusModes().contains(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE)) {
                parameters.setFocusMode(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE);
            } else if (parameters.getSupportedFocusModes().contains(Camera.Parameters.FOCUS_MODE_AUTO)) {
                parameters.setFocusMode(Camera.Parameters.FOCUS_MODE_AUTO);
            }
            
            camera.setParameters(parameters);

            // 设置虚拟预览表面（某些设备需要）
            try {
                if (dummySurfaceTexture == null) {
                    dummySurfaceTexture = new SurfaceTexture(0);
                }
                camera.setPreviewTexture(dummySurfaceTexture);
                Log.i(TAG, "已设置预览表面");
            } catch (IOException e) {
                Log.w(TAG, "设置预览表面失败，继续尝试", e);
            }

            isCameraOpen = true;
            Log.i(TAG, "相机打开成功");
            return true;

        } catch (Exception e) {
            Log.e(TAG, "打开相机失败", e);
            return false;
        }
    }
    
    /**
     * 获取最佳图片大小（优先选择1080p，兼容不同设备）
     */
    private Camera.Size getBestPictureSize(Camera.Parameters parameters) {
        Camera.Size bestSize = null;

        // 目标分辨率：1080p (1920x1080)
        int targetWidth = 1920;
        int targetHeight = 1080;

        // 备选分辨率列表（按优先级排序）
        int[][] fallbackResolutions = {
            {1920, 1080},  // 1080p
            {1280, 720},   // 720p
            {800, 600},    // SVGA
            {640, 480}     // VGA
        };

        // 首先尝试精确匹配目标分辨率
        for (Camera.Size size : parameters.getSupportedPictureSizes()) {
            if (size.width == targetWidth && size.height == targetHeight) {
                Log.i(TAG, "找到精确匹配的1080p分辨率");
                return size;
            }
        }

        // 尝试备选分辨率
        for (int[] resolution : fallbackResolutions) {
            for (Camera.Size size : parameters.getSupportedPictureSizes()) {
                if (size.width == resolution[0] && size.height == resolution[1]) {
                    Log.i(TAG, "使用备选分辨率: " + size.width + "x" + size.height);
                    return size;
                }
            }
        }

        // 如果没有精确匹配，选择最接近1080p但不超过1080p的最大分辨率
        int maxAllowedWidth = 1920;
        int maxAllowedHeight = 1080;

        for (Camera.Size size : parameters.getSupportedPictureSizes()) {
            if (size.width <= maxAllowedWidth && size.height <= maxAllowedHeight) {
                if (bestSize == null ||
                    (size.width * size.height > bestSize.width * bestSize.height)) {
                    bestSize = size;
                }
            }
        }

        // 如果还是没有找到（设备不支持1080p以下的分辨率），选择最小的可用分辨率
        if (bestSize == null && !parameters.getSupportedPictureSizes().isEmpty()) {
            bestSize = parameters.getSupportedPictureSizes().get(parameters.getSupportedPictureSizes().size() - 1);
            Log.i(TAG, "使用最小可用分辨率: " + bestSize.width + "x" + bestSize.height);
        }

        return bestSize;
    }
    
    /**
     * 关闭相机
     */
    private void closeCamera() {
        if (camera != null) {
            try {
                camera.release();
                camera = null;
                isCameraOpen = false;
                Log.i(TAG, "相机已关闭");
            } catch (Exception e) {
                Log.e(TAG, "关闭相机失败", e);
            }
        }
    }
    
    /**
     * 拍照
     * @param callback 拍照回调
     */
    public void takePicture(final CaptureCallback callback) {
        Log.i(TAG, "========== 开始拍照 ==========");

        // 打开相机
        if (!openCamera()) {
            if (callback != null) {
                callback.onCaptureError("无法打开相机");
            }
            return;
        }

        try {
            // 启动预览（必须在拍照前启动预览）
            Log.i(TAG, "启动相机预览...");
            camera.startPreview();
            Log.i(TAG, "相机预览已启动");

            // 等待一小段时间让相机稳定
            try {
                Thread.sleep(100);
            } catch (InterruptedException e) {
                Log.w(TAG, "等待相机稳定被中断", e);
            }

            // 拍照
            Log.i(TAG, "开始拍照...");
            camera.takePicture(null, null, new Camera.PictureCallback() {
                @Override
                public void onPictureTaken(byte[] data, Camera camera) {
                    Log.i(TAG, "拍照完成，图片大小: " + data.length + " bytes");

                    // 停止预览
                    try {
                        camera.stopPreview();
                        Log.i(TAG, "相机预览已停止");
                    } catch (Exception e) {
                        Log.w(TAG, "停止预览失败", e);
                    }

                    // 关闭相机
                    closeCamera();

                    // 处理图片数据
                    processImageData(data, callback);
                }
            });

        } catch (Exception e) {
            Log.e(TAG, "拍照失败", e);
            // 确保停止预览
            try {
                if (camera != null) {
                    camera.stopPreview();
                }
            } catch (Exception ex) {
                Log.w(TAG, "停止预览失败", ex);
            }
            closeCamera();
            if (callback != null) {
                callback.onCaptureError("拍照失败: " + e.getMessage());
            }
        }
    }

    /**
     * 拍照（带预览）
     * @param callback 拍照回调（带预览Bitmap）
     */
    public void takePictureWithPreview(final CaptureCallbackWithPreview callback) {
        Log.i(TAG, "========== 开始拍照（带预览） ==========");

        // 打开相机
        if (!openCamera()) {
            if (callback != null) {
                callback.onCaptureError("无法打开相机");
            }
            return;
        }

        try {
            // 启动预览（必须在拍照前启动预览）
            Log.i(TAG, "启动相机预览...");
            camera.startPreview();
            Log.i(TAG, "相机预览已启动");

            // 等待一小段时间让相机稳定
            try {
                Thread.sleep(100);
            } catch (InterruptedException e) {
                Log.w(TAG, "等待相机稳定被中断", e);
            }

            // 拍照
            Log.i(TAG, "开始拍照...");
            camera.takePicture(null, null, new Camera.PictureCallback() {
                @Override
                public void onPictureTaken(byte[] data, Camera camera) {
                    Log.i(TAG, "拍照完成，图片大小: " + data.length + " bytes");

                    // 停止预览
                    try {
                        camera.stopPreview();
                        Log.i(TAG, "相机预览已停止");
                    } catch (Exception e) {
                        Log.w(TAG, "停止预览失败", e);
                    }

                    // 关闭相机
                    closeCamera();

                    // 处理图片数据（带预览）
                    processImageDataWithPreview(data, callback);
                }
            });

        } catch (Exception e) {
            Log.e(TAG, "拍照失败", e);
            // 确保停止预览
            try {
                if (camera != null) {
                    camera.stopPreview();
                }
            } catch (Exception ex) {
                Log.w(TAG, "停止预览失败", ex);
            }
            closeCamera();
            if (callback != null) {
                callback.onCaptureError("拍照失败: " + e.getMessage());
            }
        }
    }

    /**
     * 处理图片数据
     */
    private void processImageData(byte[] data, CaptureCallback callback) {
        try {
            // 解码图片
            Bitmap bitmap = BitmapFactory.decodeByteArray(data, 0, data.length);
            if (bitmap == null) {
                Log.e(TAG, "解码图片失败");
                if (callback != null) {
                    callback.onCaptureError("解码图片失败");
                }
                return;
            }
            
            Log.i(TAG, "原始图片尺寸: " + bitmap.getWidth() + "x" + bitmap.getHeight());
            
            // 压缩图片（如果需要）
            Bitmap compressedBitmap = compressBitmap(bitmap);
            
            // 转换为Base64
            String base64Image = bitmapToBase64(compressedBitmap);
            
            // 释放Bitmap
            if (compressedBitmap != bitmap) {
                compressedBitmap.recycle();
            }
            bitmap.recycle();
            
            Log.i(TAG, "Base64编码完成，长度: " + base64Image.length());
            
            // 回调成功
            if (callback != null) {
                callback.onCaptureSuccess(base64Image);
            }
            
        } catch (Exception e) {
            Log.e(TAG, "处理图片数据失败", e);
            if (callback != null) {
                callback.onCaptureError("处理图片失败: " + e.getMessage());
            }
        }
    }

    /**
     * 处理图片数据（带预览）
     */
    private void processImageDataWithPreview(byte[] data, CaptureCallbackWithPreview callback) {
        try {
            // 解码图片
            Bitmap bitmap = BitmapFactory.decodeByteArray(data, 0, data.length);
            if (bitmap == null) {
                Log.e(TAG, "解码图片失败");
                if (callback != null) {
                    callback.onCaptureError("解码图片失败");
                }
                return;
            }

            Log.i(TAG, "原始图片尺寸: " + bitmap.getWidth() + "x" + bitmap.getHeight());

            // 压缩图片（如果需要）
            Bitmap compressedBitmap = compressBitmap(bitmap);

            // 创建预览用的Bitmap副本（避免被回收）
            Bitmap previewBitmap = compressedBitmap.copy(compressedBitmap.getConfig(), false);

            // 转换为Base64
            String base64Image = bitmapToBase64(compressedBitmap);

            // 释放压缩后的Bitmap（保留预览Bitmap）
            if (compressedBitmap != bitmap) {
                compressedBitmap.recycle();
            }
            bitmap.recycle();

            Log.i(TAG, "Base64编码完成，长度: " + base64Image.length());

            // 回调成功（带预览Bitmap）
            if (callback != null) {
                callback.onCaptureSuccess(base64Image, previewBitmap);
            }

        } catch (Exception e) {
            Log.e(TAG, "处理图片数据失败", e);
            if (callback != null) {
                callback.onCaptureError("处理图片失败: " + e.getMessage());
            }
        }
    }

    /**
     * 压缩Bitmap（如果太大）
     * 现在支持最大1080p分辨率
     */
    private Bitmap compressBitmap(Bitmap bitmap) {
        // 最大分辨率：1080p (1920x1080)
        int maxWidth = 1920;
        int maxHeight = 1080;

        int width = bitmap.getWidth();
        int height = bitmap.getHeight();

        Log.i(TAG, "压缩前图片尺寸: " + width + "x" + height);

        // 如果图片已经在允许范围内，直接返回
        if (width <= maxWidth && height <= maxHeight) {
            Log.i(TAG, "图片尺寸在允许范围内，无需压缩");
            return bitmap;
        }

        // 计算缩放比例（保持宽高比）
        float scaleWidth = (float) maxWidth / width;
        float scaleHeight = (float) maxHeight / height;
        float scale = Math.min(scaleWidth, scaleHeight);

        // 计算新的尺寸
        int newWidth = Math.round(width * scale);
        int newHeight = Math.round(height * scale);

        Log.i(TAG, "缩放比例: " + scale + ", 目标尺寸: " + newWidth + "x" + newHeight);

        // 创建缩放矩阵
        Matrix matrix = new Matrix();
        matrix.postScale(scale, scale);

        // 缩放图片
        Bitmap resizedBitmap = Bitmap.createBitmap(bitmap, 0, 0, width, height, matrix, true);

        Log.i(TAG, "图片已压缩至: " + resizedBitmap.getWidth() + "x" + resizedBitmap.getHeight());

        return resizedBitmap;
    }
    
    /**
     * 水平翻转Bitmap
     * 用于还原前置摄像头拍照的镜像效果
     */
    private Bitmap flipBitmapHorizontally(Bitmap bitmap) {
        Matrix matrix = new Matrix();
        // 水平翻转：x轴缩放-1
        matrix.preScale(-1.0f, 1.0f);

        Bitmap flippedBitmap = Bitmap.createBitmap(
            bitmap,
            0,
            0,
            bitmap.getWidth(),
            bitmap.getHeight(),
            matrix,
            true
        );

        Log.i(TAG, "图片已水平翻转");
        return flippedBitmap;
    }

    /**
     * Bitmap转Base64
     */
    private String bitmapToBase64(Bitmap bitmap) {
        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();

        // 压缩为JPEG格式，质量90%（提升质量以配合更高分辨率）
        bitmap.compress(Bitmap.CompressFormat.JPEG, 90, outputStream);

        byte[] bytes = outputStream.toByteArray();

        Log.i(TAG, "JPEG压缩后大小: " + bytes.length + " bytes (" + (bytes.length / 1024) + " KB)");

        // Base64编码（添加 data URL 前缀，符合标准格式）
        String base64String = Base64.encodeToString(bytes, Base64.NO_WRAP);
        return "data:image/jpeg;base64," + base64String;
    }
    
    /**
     * 释放资源
     */
    public void release() {
        closeCamera();
        if (dummySurfaceTexture != null) {
            dummySurfaceTexture.release();
            dummySurfaceTexture = null;
        }
    }
}

