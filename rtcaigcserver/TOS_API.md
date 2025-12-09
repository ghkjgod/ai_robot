# TOS 对象存储 API 文档

本文档描述了集成到 AIGC Server 中的 TOS（火山引擎对象存储）API 接口。

## 配置

在 `scenes/Custom.json` 中配置 TOS 参数：

```json
{
  "TOSConfig": {
    "accessKeyId": "your-access-key-id",
    "accessKeySecret": "your-access-key-secret",
    "region": "cn-beijing",
    "endpoint": "tos-cn-beijing.volces.com"
  }
}
```

## API 接口

### 1. 上传文件

**接口**: `POST /uploadToTOS`

**请求参数**:
```json
{
  "bucket": "存储桶名称",
  "key": "对象键（文件路径）",
  "content": "base64,<base64编码的文件内容>",
  "contentType": "文件MIME类型（可选）"
}
```

**响应**:
```json
{
  "ResponseMetadata": {
    "Action": "uploadToTOS"
  },
  "Result": {
    "success": true
  }
}
```

**curl 示例**:
```bash
curl -X POST http://localhost:3001/uploadToTOS \
  -H "Content-Type: application/json" \
  -d '{
    "bucket": "my-bucket",
    "key": "images/photo.jpg",
    "content": "base64,/9j/4AAQSkZJRgABAQEAYABgAAD...",
    "contentType": "image/jpeg"
  }'
```

---

### 2. 下载文件

**接口**: `POST /downloadFromTOS`

**请求参数**:
```json
{
  "bucket": "存储桶名称",
  "key": "对象键（文件路径）"
}
```

**响应**:
```json
{
  "ResponseMetadata": {
    "Action": "downloadFromTOS"
  },
  "Result": {
    "success": true,
    "contentBase64": "base64编码的文件内容",
    "contentType": "image/jpeg",
    "contentLength": "204641"
  }
}
```

**curl 示例**:
```bash
curl -X POST http://localhost:3001/downloadFromTOS \
  -H "Content-Type: application/json" \
  -d '{
    "bucket": "my-bucket",
    "key": "images/photo.jpg"
  }'
```

---

### 3. 删除文件

**接口**: `POST /deleteFromTOS`

**请求参数**:
```json
{
  "bucket": "存储桶名称",
  "key": "对象键（文件路径）"
}
```

**响应**:
```json
{
  "ResponseMetadata": {
    "Action": "deleteFromTOS"
  },
  "Result": {
    "success": true
  }
}
```

**curl 示例**:
```bash
curl -X POST http://localhost:3001/deleteFromTOS \
  -H "Content-Type: application/json" \
  -d '{
    "bucket": "my-bucket",
    "key": "images/photo.jpg"
  }'
```

---

### 4. 列出对象

**接口**: `POST /listTOSObjects`

**请求参数**:
```json
{
  "bucket": "存储桶名称",
  "prefix": "对象键前缀（可选）",
  "maxKeys": 100
}
```

**响应**:
```json
{
  "ResponseMetadata": {
    "Action": "listTOSObjects"
  },
  "Result": {
    "success": true,
    "objects": [
      {
        "Key": "images/photo1.jpg",
        "Size": 204641,
        "LastModified": "2025-11-16T14:04:59.000Z"
      },
      {
        "Key": "images/photo2.jpg",
        "Size": 156789,
        "LastModified": "2025-11-16T15:20:30.000Z"
      }
    ]
  }
}
```

**curl 示例**:
```bash
curl -X POST http://localhost:3001/listTOSObjects \
  -H "Content-Type: application/json" \
  -d '{
    "bucket": "my-bucket",
    "prefix": "images/",
    "maxKeys": 100
  }'
```

---

### 5. 获取预签名 URL

**接口**: `POST /getTOSPresignedUrl`

**请求参数**:
```json
{
  "bucket": "存储桶名称",
  "key": "对象键（文件路径）",
  "expires": 3600
}
```

**响应**:
```json
{
  "ResponseMetadata": {
    "Action": "getTOSPresignedUrl"
  },
  "Result": {
    "success": true,
    "url": "https://my-bucket.tos-cn-beijing.volces.com/images/photo.jpg?X-Tos-Algorithm=..."
  }
}
```

**curl 示例**:
```bash
curl -X POST http://localhost:3001/getTOSPresignedUrl \
  -H "Content-Type: application/json" \
  -d '{
    "bucket": "my-bucket",
    "key": "images/photo.jpg",
    "expires": 3600
  }'
```

---

## 错误处理

当操作失败时，响应格式如下：

```json
{
  "ResponseMetadata": {
    "Action": "uploadToTOS",
    "Error": {
      "Code": -1,
      "Message": "错误描述信息"
    }
  }
}
```

## 注意事项

1. **文件内容格式**: 上传时需要使用 `base64,<内容>` 格式，前缀 `base64,` 是必需的
2. **存储桶权限**: 确保配置的 AccessKey 有相应存储桶的操作权限
3. **区域配置**: `region` 和 `endpoint` 必须与存储桶所在区域一致
4. **预签名 URL**: `expires` 参数单位为秒，默认 3600 秒（1小时）

## 参考资料

- [火山引擎 TOS JavaScript SDK](https://github.com/volcengine/ve-tos-js-sdk)
- [火山引擎 TOS 官方文档](https://www.volcengine.com/docs/6349/74820)

