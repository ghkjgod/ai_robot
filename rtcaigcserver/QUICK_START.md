# 快速开始 - LLM 图片理解接口

本指南将帮助您在 5 分钟内快速开始使用 LLM 图片理解接口。

## 前置要求

- Node.js 12+ 已安装
- 已有火山引擎账号
- 已获取 ARK API Key

## 步骤 1: 获取 ARK API Key（2 分钟）

1. 访问 [API Key 管理页面](https://console.volcengine.com/ark/region:ark+cn-beijing/apikey)
2. 点击"创建 API Key"
3. 输入名称，点击"确定"
4. **立即复制并保存** API Key（只显示一次）

## 步骤 2: 配置项目（1 分钟）

编辑 `scenes/Custom.json`，添加 ARKConfig：

```json
{
  "ARKConfig": {
    "apiKey": "粘贴您的 API Key",
    "baseUrl": "https://ark.cn-beijing.volces.com/api/v3/chat/completions",
    "model": "doubao-seed-1-6-251015"
  }
}
```

**完整示例**：

```json
{
  "SceneConfig": {
    "icon": "https://lf3-rtc-demo.volccdn.com/obj/rtc-aigc-assets/DoubaoAvatar.png",
    "name": "自定义助手"
  },
  "AccountConfig": {
    "accessKeyId": "YOUR_ACCESS_KEY_ID",
    "secretKey": "YOUR_SECRET_KEY"
  },
  "ARKConfig": {
    "apiKey": "sk-abc123def456ghi789jkl",
    "baseUrl": "https://ark.cn-beijing.volces.com/api/v3/chat/completions",
    "model": "doubao-seed-1-6-251015"
  },
  "RTCConfig": {
    ...
  },
  "VoiceChat": {
    ...
  }
}
```

## 步骤 3: 启动服务（30 秒）

```bash
# 安装依赖（首次运行）
npm install

# 启动服务
npm run dev
```

看到以下输出表示启动成功：
```
AIGC Server is running at http://localhost:3001
```

## 步骤 4: 测试接口（1 分钟）

### 方法 1: 使用测试脚本（推荐）

打开新的终端窗口，运行：

```bash
node test-vision-api.js
```

### 方法 2: 使用 curl

```bash
curl -X POST http://localhost:3001/visionUnderstanding \
  -H "Content-Type: application/json" \
  -d '{
    "question": "这张图片的主要内容是什么？",
    "imageUrls": [
      "https://ark-project.tos-cn-beijing.volces.com/doc_image/ark_demo_img_1.png"
    ]
  }'
```

### 方法 3: 使用示例代码

```bash
node examples/vision-understanding-example.js
```

## 步骤 5: 查看结果

成功的响应示例：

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
    "rawResponse": { ... }
  }
}
```

## 常见问题

### Q1: 提示 "ARKConfig.apiKey 不能为空"

**解决方法**：
1. 检查 `scenes/Custom.json` 是否包含 `ARKConfig`
2. 确认 `apiKey` 字段已正确填写
3. 确保不是占位符 `YOUR_ARK_API_KEY`

### Q2: 提示 "ARK API 错误: Invalid API Key"

**解决方法**：
1. 检查 API Key 是否正确复制（没有多余空格）
2. 在控制台确认 API Key 是否有效
3. 如需要，重新创建 API Key

### Q3: 服务启动失败

**解决方法**：
```bash
# 清理并重新安装依赖
rm -rf node_modules
npm install

# 重新启动
npm run dev
```

### Q4: 端口 3001 被占用

**解决方法**：
```bash
# 查找占用端口的进程
lsof -i :3001  # macOS/Linux
netstat -ano | findstr :3001  # Windows

# 杀死进程或修改 app.js 中的端口号
```

## 下一步

恭喜！您已经成功运行了 LLM 图片理解接口。接下来您可以：

### 1. 学习更多用法

查看详细文档：
- [VISION_API.md](./VISION_API.md) - API 详细说明
- [CONFIG_GUIDE.md](./CONFIG_GUIDE.md) - 配置指南

### 2. 尝试更多示例

```bash
# 运行完整示例
node examples/vision-understanding-example.js

# 运行 curl 示例
bash examples/curl-examples.sh
```

### 3. 集成到您的应用

**JavaScript/Node.js 示例**：

```javascript
const fetch = require('node-fetch');

async function analyzeImage(imageUrl, question) {
  const response = await fetch('http://localhost:3001/visionUnderstanding', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({
      question: question,
      imageUrls: [imageUrl],
      detail: 'high',
      maxTokens: 500
    })
  });

  const result = await response.json();
  
  if (result.ResponseMetadata.Error) {
    console.error('错误:', result.ResponseMetadata.Error.Message);
    return null;
  }
  
  return result.Result.answer;
}

// 使用示例
analyzeImage(
  'https://example.com/image.jpg',
  '这张图片里有什么？'
).then(answer => {
  console.log('回答:', answer);
});
```

**Python 示例**：

```python
import requests

def analyze_image(image_url, question):
    response = requests.post(
        'http://localhost:3001/visionUnderstanding',
        json={
            'question': question,
            'imageUrls': [image_url],
            'detail': 'high',
            'maxTokens': 500
        }
    )
    
    result = response.json()
    
    if 'Error' in result.get('ResponseMetadata', {}):
        print('错误:', result['ResponseMetadata']['Error']['Message'])
        return None
    
    return result['Result']['answer']

# 使用示例
answer = analyze_image(
    'https://example.com/image.jpg',
    '这张图片里有什么？'
)
print('回答:', answer)
```

### 4. 优化性能

使用 TOS 存储图片以获得更好的性能：

```javascript
// 1. 上传图片到 TOS
const uploadResponse = await fetch('http://localhost:3001/uploadToTOS', {
  method: 'POST',
  headers: { 'Content-Type': 'application/json' },
  body: JSON.stringify({
    bucket: 'my-bucket',
    key: 'images/test.jpg',
    content: imageBase64,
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

// 3. 使用 TOS URL 进行图片理解
const visionResponse = await fetch('http://localhost:3001/visionUnderstanding', {
  method: 'POST',
  headers: { 'Content-Type': 'application/json' },
  body: JSON.stringify({
    question: '这张图片里有什么？',
    imageUrls: [url]
  })
});
```

## 进阶功能

### 多图片对比

```bash
curl -X POST http://localhost:3001/visionUnderstanding \
  -H "Content-Type: application/json" \
  -d '{
    "question": "请对比这两张图片的内容",
    "imageUrls": [
      "https://example.com/image1.jpg",
      "https://example.com/image2.jpg"
    ],
    "detail": "high",
    "maxTokens": 1000
  }'
```

### 高精度文字识别

```bash
curl -X POST http://localhost:3001/visionUnderstanding \
  -H "Content-Type: application/json" \
  -d '{
    "question": "请识别图片中的所有文字",
    "imageUrls": ["https://example.com/document.jpg"],
    "detail": "high",
    "maxTokens": 2000
  }'
```

### 指定特定模型

```bash
curl -X POST http://localhost:3001/visionUnderstanding \
  -H "Content-Type: application/json" \
  -d '{
    "question": "这张图片展示了什么？",
    "imageUrls": ["https://example.com/image.jpg"],
    "model": "doubao-1.5-vision-pro",
    "detail": "high"
  }'
```

## 获取帮助

如果遇到问题：

1. 查看 [常见问题](#常见问题)
2. 阅读 [CONFIG_GUIDE.md](./CONFIG_GUIDE.md)
3. 查看 [火山方舟官方文档](https://www.volcengine.com/docs/82379/1099455)
4. 访问 [火山引擎开发者社区](https://developer.volcengine.com/)

## 总结

您已经学会了：
- ✅ 获取和配置 ARK API Key
- ✅ 启动服务
- ✅ 调用图片理解接口
- ✅ 查看和理解返回结果

现在可以开始在您的项目中使用 LLM 图片理解功能了！

