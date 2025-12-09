# LLM 图片理解 API 文档

本文档描述了集成到 AIGC Server 中的 LLM 图片理解接口。

## 配置

在 `scenes/Custom.json` 中配置 ARK API 参数：

```json
{
  "ARKConfig": {
    "apiKey": "YOUR_ARK_API_KEY",
    "baseUrl": "https://ark.cn-beijing.volces.com/api/v3/chat/completions",
    "model": "doubao-seed-1-6-251015"
  }
}
```

### 配置说明

- `apiKey`: 火山引擎 ARK API Key，可在 [API Key 管理页面](https://console.volcengine.com/ark/region:ark+cn-beijing/apikey) 获取
- `baseUrl`: ARK API 的基础 URL，默认为 `https://ark.cn-beijing.volces.com/api/v3/chat/completions`
- `model`: 默认使用的模型 ID，支持视觉理解的模型（如 doubao-1.5-vision 系列）

## API 接口

### 图片理解接口

**接口名称**: `visionUnderstanding`

**请求方法**: `POST`

**接口地址**: `http://localhost:3001/visionUnderstanding`

**请求参数**:

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| question | string | 是 | 希望模型根据图片回答的问题 |
| imageUrls | array | 是 | 图片 URL 数组，支持多张图片 |
| model | string | 否 | 模型 ID，不传则使用配置文件中的默认模型 |
| detail | string | 否 | 图片理解精细度，可选值：`low`（默认）或 `high` |
| maxTokens | number | 否 | 最大返回 token 数，默认 300 |

**请求示例**:

```json
{
  "question": "支持输入图片的模型系列是哪个？",
  "imageUrls": [
    "https://ark-project.tos-cn-beijing.volces.com/doc_image/ark_demo_img_1.png"
  ],
  "detail": "low",
  "maxTokens": 300
}
```

**多图片请求示例**:

```json
{
  "question": "支持输入图片的模型系列是哪个？同时，豆包应用场景有哪些？",
  "imageUrls": [
    "https://ark-project.tos-cn-beijing.volces.com/doc_image/ark_demo_img_1.png",
    "https://ark-project.tos-cn-beijing.volces.com/doc_image/ark_demo_img_2.png"
  ],
  "detail": "high",
  "maxTokens": 500
}
```

**响应格式**:

```json
{
  "ResponseMetadata": {
    "Action": "visionUnderstanding"
  },
  "Result": {
    "answer": "根据表格中的信息，支持输入图片的模型系列是 **Doubao-1.5-vision**。",
    "usage": {
      "prompt_tokens": 1234,
      "completion_tokens": 56,
      "total_tokens": 1290
    },
    "model": "doubao-seed-1-6-251015",
    "rawResponse": {
      // ARK API 原始响应
    }
  }
}
```

**错误响应示例**:

```json
{
  "ResponseMetadata": {
    "Action": "visionUnderstanding",
    "Error": {
      "Code": -1,
      "Message": "Error: question 不能为空"
    }
  }
}
```

## 使用说明

### 图片传入方式

支持以下两种方式传入图片：

1. **图片 URL**（推荐）：直接传入可访问的图片 URL
2. **Base64 编码**：传入格式为 `data:image/<格式>;base64,<编码>` 的字符串

### 图片要求

- **像素要求**：
  - 宽 > 14 且 高 > 14
  - 宽 × 高范围：[196, 3600万] px
  
- **文件大小**：
  - 单张图片小于 10 MB
  - 使用 base64 编码时，请求体大小不可超过 64 MB

- **支持格式**：
  - JPEG (.jpg, .jpeg)
  - PNG (.png)
  - GIF (.gif)
  - WEBP (.webp)
  - BMP (.bmp)
  - TIFF (.tiff, .tif)
  - ICO (.ico)
  - HEIC (.heic) - doubao-1.5-vision-pro 及以后模型支持
  - HEIF (.heif) - doubao-1.5-vision-pro 及以后模型支持

### 图片理解精细度控制

通过 `detail` 参数控制模型理解图片的精细度：

- **`low`**（默认）："低分辨率"模式
  - 处理速度更快
  - 适合图片细节较少或只需理解大致信息的场景
  - 图片像素范围：[3136, 1048576] px
  
- **`high`**："高分辨率"模式
  - 理解更多图片细节
  - 处理速度较慢
  - 适合需要关注图片细节的场景
  - 图片像素范围：[3136, 4014080] px

### Token 用量说明

图片转化为 token 的计算公式：

```
min(图片宽 × 图片高 ÷ 784, 单图 token 限制)
```

- `detail: high` 模式：单图 token 限制为 5120
- `detail: low` 模式：单图 token 限制为 1312

**示例**：
- 图片尺寸 1280×720 px，detail: low
  - 计算：1280 × 720 ÷ 784 = 1176
  - 消耗 token：1176（小于 1312）

- 图片尺寸 1920×1080 px，detail: low
  - 计算：1920 × 1080 ÷ 784 = 2645
  - 消耗 token：1312（大于 1312，会压缩）

### 多图片输入建议

- 单次请求传入图片数量受限于模型最大上下文长度
- 建议合理控制传入图片数量，避免影响回复质量
- 提示词支持图片和文字混排，但建议将文字放在最后

### 使用 TOS 存储图片（推荐）

为了获得更低的时延和成本，建议使用火山引擎 TOS（对象存储）存储图片：

1. 使用 `uploadToTOS` 接口上传图片到 TOS
2. 使用 `getTOSPresignedUrl` 接口获取图片的访问 URL
3. 将获取的 URL 传入 `visionUnderstanding` 接口

**优势**：
- 高速访问，降低模型回复时延
- 降低公网流量费用
- 方舟与 TOS 网络打通，可使用内网通信

## 完整使用示例

### 使用公网图片 URL

```bash
curl -X POST http://localhost:3001/visionUnderstanding \
  -H "Content-Type: application/json" \
  -d '{
    "question": "这张图片里有什么？",
    "imageUrls": [
      "https://example.com/image.jpg"
    ],
    "detail": "high",
    "maxTokens": 500
  }'
```

### 使用 TOS 存储的图片

```javascript
// 1. 上传图片到 TOS
const uploadResponse = await fetch('http://localhost:3001/uploadToTOS', {
  method: 'POST',
  headers: { 'Content-Type': 'application/json' },
  body: JSON.stringify({
    bucket: 'my-bucket',
    key: 'images/test.jpg',
    content: 'data:image/jpeg;base64,/9j/4AAQSkZJRg...',
    contentType: 'image/jpeg'
  })
});

// 2. 获取预签名 URL
const urlResponse = await fetch('http://localhost:3001/getTOSPresignedUrl', {
  method: 'POST',
  headers: { 'Content-Type': 'application/json' },
  body: JSON.stringify({
    bucket: 'my-bucket',
    key: 'images/test.jpg',
    expires: 3600
  })
});
const { Result: { url } } = await urlResponse.json();

// 3. 调用图片理解接口
const visionResponse = await fetch('http://localhost:3001/visionUnderstanding', {
  method: 'POST',
  headers: { 'Content-Type': 'application/json' },
  body: JSON.stringify({
    question: '这张图片里有什么？',
    imageUrls: [url],
    detail: 'high'
  })
});
const result = await visionResponse.json();
console.log(result.Result.answer);
```

## 注意事项

1. **API Key 安全**：请妥善保管您的 ARK API Key，不要将其提交到代码仓库
2. **图片访问权限**：确保传入的图片 URL 可被服务器访问
3. **模型选择**：确保选择的模型支持视觉理解能力（如 doubao-1.5-vision 系列）
4. **成本控制**：注意控制图片数量和精细度，避免产生过高的 token 消耗
5. **隐私保护**：方舟不会保留您提交的图片、视频以及文本信息等用户数据来训练模型

## 相关链接

- [火山方舟 API 文档](https://www.volcengine.com/docs/82379/1099455)
- [API Key 管理](https://console.volcengine.com/ark/region:ark+cn-beijing/apikey)
- [模型列表](https://www.volcengine.com/docs/82379/1099455)

