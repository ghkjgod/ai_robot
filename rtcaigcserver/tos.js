/**
 * Copyright 2025 Beijing Volcano Engine Technology Co., Ltd. All Rights Reserved.
 * SPDX-license-identifier: BSD-3-Clause
 */

const TosSDK = require('@volcengine/tos-sdk');
const fs = require('fs');
const path = require('path');

/**
 * 创建 TOS 客户端
 * @param {Object} config - TOS 配置对象
 * @param {string} config.accessKeyId - 访问密钥 ID
 * @param {string} config.accessKeySecret - 访问密钥 Secret
 * @param {string} config.region - 区域，例如 'cn-beijing'
 * @param {string} config.endpoint - 可选，自定义 endpoint
 * @returns {TosSDK.TosClient} TOS 客户端实例
 */
function createTOSClient(config) {
  const { accessKeyId, accessKeySecret, region, endpoint } = config;

  if (!accessKeyId || !accessKeySecret || !region) {
    throw new Error('TOS 配置不完整: accessKeyId, accessKeySecret 和 region 是必需的');
  }

  const clientConfig = {
    accessKeyId,
    accessKeySecret,
    region,
  };

  if (endpoint) {
    clientConfig.endpoint = endpoint;
  }

  return new TosSDK.TosClient(clientConfig);
}

/**
 * 上传文件到 TOS
 * @param {TOS} client - TOS 客户端实例
 * @param {string} bucket - 存储桶名称
 * @param {string} key - 对象键（文件路径）
 * @param {Buffer|Stream|string} content - 文件内容，可以是 Buffer、Stream 或文件路径
 * @param {Object} options - 可选参数
 * @returns {Promise<Object>} 上传结果
 */
async function uploadFile(client, bucket, key, content, options = {}) {
  try {
    let body = content;
    
    // 如果 content 是文件路径字符串，读取文件
    if (typeof content === 'string' && fs.existsSync(content)) {
      body = fs.createReadStream(content);
    }

    const result = await client.putObject({
      bucket,
      key,
      body,
      ...options,
    });

    return {
      success: true,
      etag: result.data.ETag,
      versionId: result.data.VersionId,
      requestId: result.data.RequestId,
    };
  } catch (error) {
    console.error('上传文件失败:', error);
    throw error;
  }
}

/**
 * 下载文件从 TOS
 * @param {TOS} client - TOS 客户端实例
 * @param {string} bucket - 存储桶名称
 * @param {string} key - 对象键（文件路径）
 * @param {string} savePath - 可选，保存到本地的路径
 * @returns {Promise<Object>} 下载结果
 */
async function downloadFile(client, bucket, key, savePath = null) {
  try {
    const result = await client.getObject({
      bucket,
      key,
    });

    // result.data 本身就是 Buffer
    const content = Buffer.isBuffer(result.data) ? result.data : Buffer.from(result.data);

    if (savePath) {
      // 确保目录存在
      const dir = path.dirname(savePath);
      if (!fs.existsSync(dir)) {
        fs.mkdirSync(dir, { recursive: true });
      }

      // 保存文件
      fs.writeFileSync(savePath, content);

      return {
        success: true,
        filePath: savePath,
        contentType: result.headers?.['content-type'],
        contentLength: result.headers?.['content-length'],
      };
    }

    return {
      success: true,
      content: content,
      contentType: result.headers?.['content-type'],
      contentLength: result.headers?.['content-length'],
    };
  } catch (error) {
    console.error('下载文件失败:', error);
    throw error;
  }
}

/**
 * 删除文件从 TOS
 * @param {TOS} client - TOS 客户端实例
 * @param {string} bucket - 存储桶名称
 * @param {string} key - 对象键（文件路径）
 * @returns {Promise<Object>} 删除结果
 */
async function deleteFile(client, bucket, key) {
  try {
    const result = await client.deleteObject({
      bucket,
      key,
    });

    return {
      success: true,
      deleteMarker: result.data.DeleteMarker,
      versionId: result.data.VersionId,
    };
  } catch (error) {
    console.error('删除文件失败:', error);
    throw error;
  }
}

/**
 * 列出存储桶中的对象
 * @param {TOS} client - TOS 客户端实例
 * @param {string} bucket - 存储桶名称
 * @param {Object} options - 可选参数
 * @param {string} options.prefix - 对象键前缀
 * @param {number} options.maxKeys - 最大返回数量，默认 1000
 * @returns {Promise<Object>} 对象列表
 */
async function listObjects(client, bucket, options = {}) {
  try {
    const { prefix = '', maxKeys = 1000 } = options;
    
    const result = await client.listObjects({
      bucket,
      prefix,
      maxKeys,
    });

    return {
      success: true,
      objects: result.data.Contents || [],
      isTruncated: result.data.IsTruncated,
      nextMarker: result.data.NextMarker,
    };
  } catch (error) {
    console.error('列出对象失败:', error);
    throw error;
  }
}

/**
 * 获取对象的预签名 URL
 * @param {TOS} client - TOS 客户端实例
 * @param {string} bucket - 存储桶名称
 * @param {string} key - 对象键（文件路径）
 * @param {number} expires - 过期时间（秒），默认 3600 秒（1小时）
 * @returns {Promise<Object>} 预签名 URL
 */
async function getPresignedUrl(client, bucket, key, expires = 3600) {
  try {
    const signedUrl = await client.getPreSignedUrl({
      bucket,
      key,
      expires,
    });

    return {
      success: true,
      url: signedUrl,
    };
  } catch (error) {
    console.error('获取预签名 URL 失败:', error);
    throw error;
  }
}

/**
 * 批量删除对象
 * @param {TOS} client - TOS 客户端实例
 * @param {string} bucket - 存储桶名称
 * @param {Array<string>} keys - 对象键数组
 * @returns {Promise<Object>} 删除结果
 */
async function deleteMultipleFiles(client, bucket, keys) {
  try {
    const objects = keys.map(key => ({ Key: key }));
    
    const result = await client.deleteMultiObjects({
      bucket,
      objects,
    });

    return {
      success: true,
      deleted: result.data.Deleted || [],
      errors: result.data.Error || [],
    };
  } catch (error) {
    console.error('批量删除文件失败:', error);
    throw error;
  }
}

/**
 * 复制对象
 * @param {TOS} client - TOS 客户端实例
 * @param {string} sourceBucket - 源存储桶
 * @param {string} sourceKey - 源对象键
 * @param {string} destBucket - 目标存储桶
 * @param {string} destKey - 目标对象键
 * @returns {Promise<Object>} 复制结果
 */
async function copyObject(client, sourceBucket, sourceKey, destBucket, destKey) {
  try {
    const result = await client.copyObject({
      bucket: destBucket,
      key: destKey,
      srcBucket: sourceBucket,
      srcKey: sourceKey,
    });

    return {
      success: true,
      etag: result.data.ETag,
      lastModified: result.data.LastModified,
    };
  } catch (error) {
    console.error('复制对象失败:', error);
    throw error;
  }
}

/**
 * 检查对象是否存在
 * @param {TOS} client - TOS 客户端实例
 * @param {string} bucket - 存储桶名称
 * @param {string} key - 对象键
 * @returns {Promise<boolean>} 是否存在
 */
async function objectExists(client, bucket, key) {
  try {
    await client.headObject({
      bucket,
      key,
    });
    return true;
  } catch (error) {
    if (error.statusCode === 404) {
      return false;
    }
    throw error;
  }
}

module.exports = {
  createTOSClient,
  uploadFile,
  downloadFile,
  deleteFile,
  listObjects,
  getPresignedUrl,
  deleteMultipleFiles,
  copyObject,
  objectExists,
};

