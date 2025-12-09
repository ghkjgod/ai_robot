package com.ghkjgod.utils;

import android.content.Context;
import android.util.Log;

import com.example.visbotclient.R;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * 讯飞SDK资源管理器
 * 负责检查和解压resource.zip到工作目录
 */
public class ResourceManager {
    private static final String TAG = "ResourceManager";

    // 资源标记文件，用于判断资源是否已解压
    private static final String RESOURCE_FLAG_FILE = ".resource_extracted";

    // 需要检查的关键资源文件/目录
    // 注意：resource.zip 已经不包含 resource 文件夹了，直接解压到工作目录
    private static final String[] REQUIRED_RESOURCES = {
        "ivw",           // 语音唤醒资源
        "xtts"           // 离线TTS资源
    };

    /**
     * 进度回调接口
     */
    public interface ProgressCallback {
        /**
         * 进度更新
         * @param message 当前状态消息
         * @param progress 当前进度
         * @param total 总进度（0表示不确定）
         */
        void onProgress(String message, int progress, int total);

        /**
         * 完成回调
         * @param success 是否成功
         */
        void onComplete(boolean success);
    }
    
    /**
     * 检查并初始化资源（无回调版本）
     * @param context 上下文
     * @param workDir 工作目录（应使用context.getExternalFilesDir(null) + "/iflytek/"）
     * @return 是否成功
     */
    public static boolean checkAndInitResources(Context context, String workDir) {
        return checkAndInitResources(context, workDir, null);
    }

    /**
     * 检查并初始化资源（带回调版本）
     * @param context 上下文
     * @param workDir 工作目录（应使用context.getExternalFilesDir(null) + "/iflytek/"）
     * @param callback 进度回调
     * @return 是否成功
     */
    public static boolean checkAndInitResources(Context context, String workDir, ProgressCallback callback) {
        Log.i(TAG, "========== 开始检查SDK资源 ==========");
        Log.i(TAG, "工作目录: " + workDir);

        if (callback != null) {
            callback.onProgress("正在检查资源...", 0, 0);
        }

        // 确保工作目录存在
        File workDirFile = new File(workDir);
        if (!workDirFile.exists()) {
            if (!workDirFile.mkdirs()) {
                Log.e(TAG, "❌ 创建工作目录失败: " + workDir);
                if (callback != null) {
                    callback.onComplete(false);
                }
                return false;
            }
            Log.i(TAG, "✅ 创建工作目录: " + workDir);
        }

        // 检查资源是否已存在
        if (isResourcesExtracted(workDir)) {
            Log.i(TAG, "✅ 资源已存在，跳过解压");
            if (callback != null) {
                // 模拟进度，让用户看到反馈
                for (int i = 0; i <= 100; i += 20) {
                    callback.onProgress("验证资源完整性...", i, 100);
                    try {
                        Thread.sleep(50);
                    } catch (InterruptedException e) {
                        // 忽略
                    }
                }
                callback.onProgress("资源已就绪", 100, 100);
                callback.onComplete(true);
            }
            return true;
        }

        // 解压资源
        Log.i(TAG, "📦 开始解压资源文件...");
        if (callback != null) {
            callback.onProgress("正在解压资源...", 0, 100);
        }

        boolean success = extractResources(context, workDir, callback);

        if (success) {
            // 创建标记文件
            createFlagFile(workDir);
            Log.i(TAG, "✅ 资源解压完成");
            if (callback != null) {
                callback.onProgress("解压完成", 100, 100);
                callback.onComplete(true);
            }
        } else {
            Log.e(TAG, "❌ 资源解压失败");
            if (callback != null) {
                callback.onComplete(false);
            }
        }

        return success;
    }
    
    /**
     * 检查资源是否已解压
     */
    private static boolean isResourcesExtracted(String workDir) {
        // 方法1: 检查标记文件
        File flagFile = new File(workDir, RESOURCE_FLAG_FILE);
        if (flagFile.exists()) {
            Log.i(TAG, "发现资源标记文件");
            
            // 进一步验证关键资源是否存在
            boolean allExists = true;
            for (String resource : REQUIRED_RESOURCES) {
                File resourceFile = new File(workDir, resource);
                if (!resourceFile.exists()) {
                    Log.w(TAG, "关键资源缺失: " + resource);
                    allExists = false;
                    break;
                }
            }
            
            if (allExists) {
                return true;
            } else {
                Log.w(TAG, "标记文件存在但资源不完整，需要重新解压");
                flagFile.delete();
                return false;
            }
        }
        
        // 方法2: 检查关键资源文件
        for (String resource : REQUIRED_RESOURCES) {
            File resourceFile = new File(workDir, resource);
            if (!resourceFile.exists()) {
                Log.i(TAG, "资源不存在: " + resource);
                return false;
            }
        }
        
        Log.i(TAG, "所有关键资源都存在");
        return true;
    }
    
    /**
     * 解压资源文件（无回调版本）
     */
    private static boolean extractResources(Context context, String workDir) {
        return extractResources(context, workDir, null);
    }

    /**
     * 解压资源文件（带回调版本）
     */
    private static boolean extractResources(Context context, String workDir, ProgressCallback callback) {
        InputStream inputStream = null;
        ZipInputStream zipInputStream = null;

        try {
            // 从raw资源中读取zip文件
            inputStream = context.getResources().openRawResource(R.raw.resource);
            zipInputStream = new ZipInputStream(new BufferedInputStream(inputStream));

            // 先统计总文件数（用于进度计算）
            int totalFiles = 0;
            ZipEntry zipEntry;
            while ((zipEntry = zipInputStream.getNextEntry()) != null) {
                String entryName = zipEntry.getName();
                if (!entryName.contains("__MACOSX") && !entryName.contains(".DS_Store") && !zipEntry.isDirectory()) {
                    totalFiles++;
                }
                zipInputStream.closeEntry();
            }

            // 重新打开流进行解压
            if (zipInputStream != null) {
                zipInputStream.close();
            }
            if (inputStream != null) {
                inputStream.close();
            }

            inputStream = context.getResources().openRawResource(R.raw.resource);
            zipInputStream = new ZipInputStream(new BufferedInputStream(inputStream));

            byte[] buffer = new byte[8192];
            int count = 0;

            Log.i(TAG, "总共需要解压 " + totalFiles + " 个文件");

            while ((zipEntry = zipInputStream.getNextEntry()) != null) {
                String entryName = zipEntry.getName();

                // 跳过macOS的隐藏文件
                if (entryName.contains("__MACOSX") || entryName.contains(".DS_Store")) {
                    continue;
                }

                File targetFile = new File(workDir, entryName);

                if (zipEntry.isDirectory()) {
                    // 创建目录
                    if (!targetFile.exists()) {
                        if (targetFile.mkdirs()) {
                            Log.d(TAG, "创建目录: " + entryName);
                        }
                    }
                } else {
                    // 确保父目录存在
                    File parentDir = targetFile.getParentFile();
                    if (parentDir != null && !parentDir.exists()) {
                        parentDir.mkdirs();
                    }

                    // 解压文件
                    BufferedOutputStream outputStream = null;
                    try {
                        outputStream = new BufferedOutputStream(new FileOutputStream(targetFile));
                        int len;
                        while ((len = zipInputStream.read(buffer)) != -1) {
                            outputStream.write(buffer, 0, len);
                        }
                        outputStream.flush();
                        count++;

                        // 更新进度
                        if (callback != null) {
                            String message = "正在解压资源... (" + count + "/" + totalFiles + ")";
                            callback.onProgress(message, count, totalFiles);

                            // 添加小延迟，让用户能看到进度变化
                            try {
                                Thread.sleep(10);
                            } catch (InterruptedException e) {
                                // 忽略
                            }
                        }

                        if (count % 10 == 0) {
                            Log.d(TAG, "已解压 " + count + " 个文件...");
                        }
                    } finally {
                        if (outputStream != null) {
                            outputStream.close();
                        }
                    }
                }

                zipInputStream.closeEntry();
            }

            Log.i(TAG, "✅ 共解压 " + count + " 个文件");
            return true;

        } catch (Exception e) {
            Log.e(TAG, "❌ 解压资源失败", e);
            return false;
        } finally {
            try {
                if (zipInputStream != null) {
                    zipInputStream.close();
                }
                if (inputStream != null) {
                    inputStream.close();
                }
            } catch (Exception e) {
                Log.e(TAG, "关闭流失败", e);
            }
        }
    }
    
    /**
     * 创建标记文件
     */
    private static void createFlagFile(String workDir) {
        try {
            File flagFile = new File(workDir, RESOURCE_FLAG_FILE);
            if (flagFile.createNewFile()) {
                Log.i(TAG, "创建资源标记文件: " + flagFile.getAbsolutePath());
            }
        } catch (Exception e) {
            Log.e(TAG, "创建标记文件失败", e);
        }
    }
    
    /**
     * 强制重新解压资源（用于调试或资源更新）
     */
    public static boolean forceExtractResources(Context context, String workDir) {
        Log.i(TAG, "========== 强制重新解压资源 ==========");
        
        // 删除标记文件
        File flagFile = new File(workDir, RESOURCE_FLAG_FILE);
        if (flagFile.exists()) {
            flagFile.delete();
        }
        
        // 删除旧资源
        File resourceDir = new File(workDir, "resource");
        if (resourceDir.exists()) {
            deleteDirectory(resourceDir);
        }
        
        // 重新解压
        return checkAndInitResources(context, workDir);
    }
    
    /**
     * 递归删除目录
     */
    private static void deleteDirectory(File directory) {
        if (directory.isDirectory()) {
            File[] files = directory.listFiles();
            if (files != null) {
                for (File file : files) {
                    deleteDirectory(file);
                }
            }
        }
        directory.delete();
    }
}

