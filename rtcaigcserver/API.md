# RTC AIGC Server API 接口文档

## 基础信息

- **服务地址**: `http://localhost:3001`
- **协议**: HTTP
- **数据格式**: JSON
- **字符编码**: UTF-8

---

## 接口列表

### 1. 获取场景列表

获取所有可用的 AIGC 场景配置信息。

#### 接口信息

- **URL**: `http://localhost:3001?Action=getScenes`
- **请求方法**: GET
- **Content-Type**: `application/json`

#### 请求参数

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| Action | string | 是 | 固定值: `getScenes` |

#### 请求示例

**Linux/Mac:**
```bash
curl -X GET "http://localhost:3001?Action=getScenes"
```

**Windows PowerShell:**
```powershell
curl -X GET "http://localhost:3001?Action=getScenes"
```

#### 返回参数

| 参数名 | 类型 | 说明 |
|--------|------|------|
| code | number | 状态码，0 表示成功 |
| message | string | 返回消息 |
| data | object | 返回数据 |
| data.scenes | array | 场景列表 |

**场景对象 (scene) 字段说明:**

| 字段名 | 类型 | 说明 |
|--------|------|------|
| scene.id | string | 场景 ID |
| scene.botName | string | 机器人名称 |
| scene.isInterruptMode | boolean | 是否为中断模式 |
| scene.isVision | boolean | 是否启用视觉功能 |
| scene.isScreenMode | boolean | 是否为屏幕共享模式 |
| scene.isAvatarScene | boolean | 是否为虚拟形象场景 |
| scene.avatarBgUrl | string | 虚拟形象背景 URL |
| rtc | object | RTC 配置信息 |
| rtc.AppId | string | 应用 ID |
| rtc.RoomId | string | 房间 ID (自动生成) |
| rtc.UserId | string | 用户 ID (自动生成) |
| rtc.Token | string | RTC Token (自动生成) |

#### 返回示例

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "scenes": [
      {
        "scene": {
          "id": "Custom",
          "botName": "AI_Assistant",
          "isInterruptMode": true,
          "isVision": false,
          "isScreenMode": false,
          "isAvatarScene": false,
          "avatarBgUrl": ""
        },
        "rtc": {
          "AppId": "your_app_id",
          "RoomId": "550e8400-e29b-41d4-a716-446655440000",
          "UserId": "660e8400-e29b-41d4-a716-446655440001",
          "Token": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9..."
        }
      }
    ]
  }
}
```

---

### 2. 生成 RTC Token

为指定房间和用户生成 RTC Token，用于 RTC 连接鉴权。

#### 接口信息

- **URL**: `http://localhost:3001/generateToken`
- **请求方法**: POST
- **Content-Type**: `application/json`

#### 请求参数

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| roomID | string | 是 | 房间 ID |
| userID | string | 是 | 用户 ID |

#### 请求示例

**Linux/Mac:**
```bash
curl -X POST "http://localhost:3001/generateToken" \
  -H "Content-Type: application/json" \
  -d '{
    "roomID": "room_001",
    "userID": "user_001"
  }'
```

**Windows PowerShell:**
```powershell
curl -X POST "http://localhost:3001/generateToken" `
  -H "Content-Type: application/json" `
  -d '{"roomID": "room_001", "userID": "user_001"}'
```

**JavaScript:**
```javascript
fetch('http://localhost:3001/generateToken', {
  method: 'POST',
  headers: {
    'Content-Type': 'application/json'
  },
  body: JSON.stringify({
    roomID: 'room_001',
    userID: 'user_001'
  })
})
.then(res => res.json())
.then(data => console.log(data));
```

#### 返回参数

| 参数名 | 类型 | 说明 |
|--------|------|------|
| code | number | 状态码，0 表示成功 |
| message | string | 返回消息 |
| data | object | 返回数据 |
| data.token | string | 生成的 RTC Token |
| data.roomID | string | 房间 ID |
| data.userID | string | 用户 ID |
| data.appID | string | 应用 ID |

#### 返回示例

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "token": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJhcHBJZCI6InlvdXJfYXBwX2lkIiwicm9vbUlkIjoicm9vbV8wMDEiLCJ1c2VySWQiOiJ1c2VyXzAwMSIsImV4cCI6MTcwMDAwMDAwMH0.signature",
    "roomID": "room_001",
    "userID": "user_001",
    "appID": "your_app_id"
  }
}
```

---

### 3. 启动语音对话 (StartVoiceChat)

启动一个 AIGC 语音对话任务，机器人将加入指定房间与用户进行语音交互。

#### 接口信息

- **URL**: `http://localhost:3001/proxy?Action=StartVoiceChat&Version=2024-12-01`
- **请求方法**: POST
- **Content-Type**: `application/json`

#### 请求参数

**URL 查询参数:**

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| Action | string | 是 | 固定值: `StartVoiceChat` |
| Version | string | 否 | API 版本，默认: `2024-12-01` |

**请求体参数:**

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| RoomId | string | 是 | 房间 ID |
| UserId | string | 是 | 目标用户 ID |
| TaskId | string | 是 | 任务 ID（客户端生成,建议格式: RoomId + 8位随机数字） |
| Tools | array | 否 | LLM 工具配置(可选) |
| VisionConfig | object | 否 | 视觉配置(可选) |

**Tools 配置说明:**

Tools 是一个数组，每个元素包含工具的配置信息，用于扩展 LLM 的能力（如函数调用）。

**VisionConfig 配置说明:**

VisionConfig 是一个对象，用于配置视觉模型相关参数。如果传入此参数，会与 `LLMConfig.VisionConfig` 中的配置进行合并，传入的参数会覆盖原有配置。

常用配置项：
- `Enable` (boolean): 是否启用视觉功能
- `SnapshotConfig` (object): 截图配置
  - `StreamType` (number): 流类型（0: 摄像头流, 1: 屏幕共享流）
  - `Interval` (number): 截图间隔（毫秒）

#### 请求示例

**Linux/Mac (基础请求):**
```bash
curl -X POST "http://localhost:3001/proxy?Action=StartVoiceChat&Version=2024-12-01" \
  -H "Content-Type: application/json" \
  -d '{
    "RoomId": "room_001",
    "UserId": "user_001",
    "TaskId": "room_00112345678"
  }'
```

**Windows PowerShell (基础请求):**
```powershell
curl -X POST "http://localhost:3001/proxy?Action=StartVoiceChat&Version=2024-12-01" `
  -H "Content-Type: application/json" `
  -d '{"RoomId": "room_001", "UserId": "user_001", "TaskId": "room_00112345678"}'
```

**Linux/Mac (带 Tools 参数):**
```bash
curl -X POST "http://localhost:3001/proxy?Action=StartVoiceChat&Version=2024-12-01" \
  -H "Content-Type: application/json" \
  -d '{
    "RoomId": "room_001",
    "UserId": "user_001",
    "TaskId": "room_00112345678",
    "Tools": [
      {
        "type": "function",
        "function": {
          "name": "get_weather",
          "description": "获取指定城市的天气信息",
          "parameters": {
            "type": "object",
            "properties": {
              "city": {
                "type": "string",
                "description": "城市名称"
              }
            },
            "required": ["city"]
          }
        }
      }
    ]
  }'
```

**Linux/Mac (带 VisionConfig 参数):**
```bash
curl -X POST "http://localhost:3001/proxy?Action=StartVoiceChat&Version=2024-12-01" \
  -H "Content-Type: application/json" \
  -d '{
    "RoomId": "room_001",
    "UserId": "user_001",
    "TaskId": "room_00112345678",
    "VisionConfig": {
      "Enable": true,
      "SnapshotConfig": {
        "StreamType": 1,
        "Interval": 1000
      }
    }
  }'
```

**Windows PowerShell (带 Tools 参数):**
```powershell
curl -X POST "http://localhost:3001/proxy?Action=StartVoiceChat&Version=2024-12-01" `
  -H "Content-Type: application/json" `
  -d '{\"RoomId\": \"room_001\", \"UserId\": \"user_001\", \"TaskId\": \"room_00112345678\", \"Tools\": [{\"type\": \"function\", \"function\": {\"name\": \"get_weather\", \"description\": \"获取指定城市的天气信息\", \"parameters\": {\"type\": \"object\", \"properties\": {\"city\": {\"type\": \"string\", \"description\": \"城市名称\"}}, \"required\": [\"city\"]}}}]}'
```

**JavaScript (带 Tools 参数):**
```javascript
fetch('http://localhost:3001/proxy?Action=StartVoiceChat&Version=2024-12-01', {
  method: 'POST',
  headers: {
    'Content-Type': 'application/json'
  },
  body: JSON.stringify({
    RoomId: 'room_001',
    UserId: 'user_001',
    TaskId: 'room_00112345678',
    Tools: [
      {
        type: 'function',
        function: {
          name: 'get_weather',
          description: '获取指定城市的天气信息',
          parameters: {
            type: 'object',
            properties: {
              city: {
                type: 'string',
                description: '城市名称'
              }
            },
            required: ['city']
          }
        }
      }
    ]
  })
})
.then(res => res.json())
.then(data => console.log(data));
```

**JavaScript (带 VisionConfig 参数):**
```javascript
fetch('http://localhost:3001/proxy?Action=StartVoiceChat&Version=2024-12-01', {
  method: 'POST',
  headers: {
    'Content-Type': 'application/json'
  },
  body: JSON.stringify({
    RoomId: 'room_001',
    UserId: 'user_001',
    TaskId: 'room_00112345678',
    VisionConfig: {
      Enable: true,
      SnapshotConfig: {
        StreamType: 1,
        Interval: 1000
      }
    }
  })
})
.then(res => res.json())
.then(data => console.log(data));
```

**JavaScript (同时使用 Tools 和 VisionConfig):**
```javascript
fetch('http://localhost:3001/proxy?Action=StartVoiceChat&Version=2024-12-01', {
  method: 'POST',
  headers: {
    'Content-Type': 'application/json'
  },
  body: JSON.stringify({
    RoomId: 'room_001',
    UserId: 'user_001',
    TaskId: 'room_00112345678',
    Tools: [
      {
        type: 'function',
        function: {
          name: 'get_weather',
          description: '获取指定城市的天气信息',
          parameters: {
            type: 'object',
            properties: {
              city: {
                type: 'string',
                description: '城市名称'
              }
            },
            required: ['city']
          }
        }
      }
    ],
    VisionConfig: {
      Enable: true,
      SnapshotConfig: {
        StreamType: 0,
        Interval: 2000
      }
    }
  })
})
.then(res => res.json())
.then(data => console.log(data));
```

#### 返回参数

| 参数名 | 类型 | 说明 |
|--------|------|------|
| Result | object | 火山引擎 API 返回结果 |
| ResponseMetadata | object | 响应元数据 |

#### 返回示例

```json
{
  "Result": {
    "Status": "success"
  },
  "ResponseMetadata": {
    "RequestId": "20231201-xxx-xxx",
    "Action": "StartVoiceChat",
    "Version": "2024-12-01",
    "Service": "rtc",
    "Region": "cn-north-1",
    "TaskId": "room_00112345678"
  }
}
```

#### 说明

- `TaskId` 由客户端传入(必填),建议格式为: `RoomId + 8位随机数字`
- 服务器会自动维护 `RoomId` 到 `TaskId` 的映射关系,用于后续的 `StopVoiceChat` 调用
- 返回结果的 `ResponseMetadata.TaskId` 会回传客户端传入的 `TaskId`
- `Tools` 参数会被注入到 `VoiceChat.Config.LLMConfig.Tools` 中
- `VisionConfig` 参数会与 `VoiceChat.Config.LLMConfig.VisionConfig` 进行合并，传入的参数会覆盖原有配置

---

### 4. 停止语音对话 (StopVoiceChat)

停止正在进行的 AIGC 语音对话任务，机器人将退出房间。

#### 接口信息

- **URL**: `http://localhost:3001/proxy?Action=StopVoiceChat&Version=2024-12-01`
- **请求方法**: POST
- **Content-Type**: `application/json`

#### 请求参数

**URL 查询参数:**

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| Action | string | 是 | 固定值: `StopVoiceChat` |
| Version | string | 否 | API 版本，默认: `2024-12-01` |

**请求体参数:**

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| RoomId | string | 是 | 房间 ID（必须是已启动的房间） |
| UserId | string | 是 | 用户 ID |

#### 请求示例

**Linux/Mac:**
```bash
curl -X POST "http://localhost:3001/proxy?Action=StopVoiceChat&Version=2024-12-01" \
  -H "Content-Type: application/json" \
  -d '{
    "RoomId": "room_001",
    "UserId": "user_001"
  }'
```

**Windows PowerShell:**
```powershell
curl -X POST "http://localhost:3001/proxy?Action=StopVoiceChat&Version=2024-12-01" `
  -H "Content-Type: application/json" `
  -d '{"RoomId": "room_001", "UserId": "user_001"}'
```

**JavaScript:**
```javascript
fetch('http://localhost:3001/proxy?Action=StopVoiceChat&Version=2024-12-01', {
  method: 'POST',
  headers: {
    'Content-Type': 'application/json'
  },
  body: JSON.stringify({
    RoomId: 'room_001',
    UserId: 'user_001'
  })
})
.then(res => res.json())
.then(data => console.log(data));
```

#### 返回参数

| 参数名 | 类型 | 说明 |
|--------|------|------|
| Result | object | 火山引擎 API 返回结果 |
| ResponseMetadata | object | 响应元数据 |

#### 返回示例

```json
{
  "Result": {
    "Status": "success"
  },
  "ResponseMetadata": {
    "RequestId": "20231201-xxx-xxx",
    "Action": "StopVoiceChat",
    "Version": "2024-12-01",
    "Service": "rtc",
    "Region": "cn-north-1"
  }
}
```

#### 说明

- 必须先调用 `StartVoiceChat` 才能调用此接口
- `RoomId` 必须是已经启动的房间，否则返回错误
- 停止成功后会自动清除 `RoomId` 到 `TaskId` 的映射关系
- 如果房间未启动，会返回错误: "未找到 RoomId xxx 对应的 TaskId，请先调用 StartVoiceChat"

---

### 5. 更新语音对话 (UpdateVoiceChat)

在语音对话进行中更新对话配置，如发送外部文本给 LLM、插入图片等。

#### 接口信息

- **URL**: `http://localhost:3001/proxy?Action=UpdateVoiceChat&Version=2024-12-01`
- **请求方法**: POST
- **Content-Type**: `application/json`

#### 请求参数

**URL 查询参数:**

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| Action | string | 是 | 固定值: `UpdateVoiceChat` |
| Version | string | 否 | API 版本,默认: `2024-12-01` |

**请求体参数:**

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| AppId | string | 是 | 应用 ID |
| RoomId | string | 是 | 房间 ID |
| TaskId | string | 是 | 任务 ID（从 StartVoiceChat 返回） |
| Command | string | 是 | 更新命令类型 |
| Message | string | 否 | 发送给 LLM 的文本消息（当 Command 为 ExternalTextToLLM 时需要） |
| InterruptMode | number | 否 | 中断模式：0-不打断，1-打断 |
| ImageConfig | object | 否 | 图片配置（用于视觉功能） |

**ImageConfig 配置说明:**

| 字段名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| Action | string | 是 | 操作类型: `insert`（插入图片）、`delete`（删除图片） |
| GroupID | number | 否 | 图片组 ID |
| Images | array | 是 | 图片 URL 数组 |
| ImageType | string | 是 | 图片类型: `url`（图片 URL）、`base64`（Base64 编码） |

#### 请求示例

**Linux/Mac (发送外部文本给 LLM):**
```bash
curl -X POST "http://localhost:3001/proxy?Action=UpdateVoiceChat&Version=2024-12-01" \
  -H "Content-Type: application/json" \
  -d '{
    "AppId": "your_app_id",
    "RoomId": "room_001",
    "TaskId": "room_00112345678",
    "Command": "ExternalTextToLLM",
    "Message": "总结这张图片的内容。",
    "InterruptMode": 1,
    "ImageConfig": {
      "Action": "insert",
      "GroupID": 104,
      "Images": ["https://your-tos-bucket.volces.com/path/to/summary_image.jpg"],
      "ImageType": "url"
    }
  }'
```

**Windows PowerShell (发送外部文本给 LLM):**
```powershell
curl -X POST "http://localhost:3001/proxy?Action=UpdateVoiceChat&Version=2024-12-01" `
  -H "Content-Type: application/json" `
  -d '{"AppId": "your_app_id", "RoomId": "room_001", "TaskId": "room_00112345678", "Command": "ExternalTextToLLM", "Message": "总结这张图片的内容。", "InterruptMode": 1, "ImageConfig": {"Action": "insert", "GroupID": 104, "Images": ["https://your-tos-bucket.volces.com/path/to/summary_image.jpg"], "ImageType": "url"}}'
```

**JavaScript (发送外部文本给 LLM):**
```javascript
fetch('http://localhost:3001/proxy?Action=UpdateVoiceChat&Version=2024-12-01', {
  method: 'POST',
  headers: {
    'Content-Type': 'application/json'
  },
  body: JSON.stringify({
    AppId: 'your_app_id',
    RoomId: 'room_001',
    TaskId: 'room_00112345678',
    Command: 'ExternalTextToLLM',
    Message: '总结这张图片的内容。',
    InterruptMode: 1,
    ImageConfig: {
      Action: 'insert',
      GroupID: 104,
      Images: ['https://your-tos-bucket.volces.com/path/to/summary_image.jpg'],
      ImageType: 'url'
    }
  })
})
.then(res => res.json())
.then(data => console.log(data));
```

**JavaScript (仅插入图片):**
```javascript
fetch('http://localhost:3001/proxy?Action=UpdateVoiceChat&Version=2024-12-01', {
  method: 'POST',
  headers: {
    'Content-Type': 'application/json'
  },
  body: JSON.stringify({
    AppId: 'your_app_id',
    RoomId: 'room_001',
    TaskId: 'room_00112345678',
    Command: 'UpdateImageConfig',
    ImageConfig: {
      Action: 'insert',
      GroupID: 100,
      Images: [
        'https://your-tos-bucket.volces.com/image1.jpg',
        'https://your-tos-bucket.volces.com/image2.jpg'
      ],
      ImageType: 'url'
    }
  })
})
.then(res => res.json())
.then(data => console.log(data));
```

**JavaScript (删除图片):**
```javascript
fetch('http://localhost:3001/proxy?Action=UpdateVoiceChat&Version=2024-12-01', {
  method: 'POST',
  headers: {
    'Content-Type': 'application/json'
  },
  body: JSON.stringify({
    AppId: 'your_app_id',
    RoomId: 'room_001',
    TaskId: 'room_00112345678',
    Command: 'UpdateImageConfig',
    ImageConfig: {
      Action: 'delete',
      GroupID: 104,
      Images: ['https://your-tos-bucket.volces.com/path/to/summary_image.jpg'],
      ImageType: 'url'
    }
  })
})
.then(res => res.json())
.then(data => console.log(data));
```

#### 返回参数

| 参数名 | 类型 | 说明 |
|--------|------|------|
| Result | object | 火山引擎 API 返回结果 |
| ResponseMetadata | object | 响应元数据 |

#### 返回示例

```json
{
  "Result": {
    "Status": "success"
  },
  "ResponseMetadata": {
    "RequestId": "20231201-xxx-xxx",
    "Action": "UpdateVoiceChat",
    "Version": "2024-12-01",
    "Service": "rtc",
    "Region": "cn-north-1"
  }
}
```

#### 说明

- 此接口必须在调用 `StartVoiceChat` 之后使用
- `TaskId` 从 `StartVoiceChat` 接口返回结果中获取
- 支持的命令类型（Command）：
  - `ExternalTextToLLM`: 发送外部文本给 LLM 处理
  - `UpdateImageConfig`: 更新图片配置（插入或删除图片）
- `InterruptMode` 为 1 时会打断当前 AI 的语音输出
- 使用图片功能时，需确保场景配置中已启用视觉功能（`VisionConfig.Enable = true`）
- 图片 URL 需要是可公开访问的链接，推荐使用火山引擎 TOS 存储服务

---

### 6. 代理 OpenAPI 请求 (proxy)

通用代理接口，用于转发其他火山引擎 RTC OpenAPI 请求。

#### 接口信息

- **URL**: `http://localhost:3001/proxy?Action={ActionName}&Version={VersionNumber}`
- **请求方法**: POST
- **Content-Type**: `application/json`

#### 请求参数

**URL 查询参数:**

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| Action | string | 是 | OpenAPI Action 名称 |
| Version | string | 否 | API 版本，默认: `2024-12-01` |

**请求体参数:**

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| {其他参数} | any | - | 根据具体 Action 而定 |

#### 请求示例

**Linux/Mac:**
```bash
curl -X POST "http://localhost:3001/proxy?Action=YourAction&Version=2024-12-01" \
  -H "Content-Type: application/json" \
  -d '{
    "param1": "value1",
    "param2": "value2"
  }'
```

**Windows PowerShell:**
```powershell
curl -X POST "http://localhost:3001/proxy?Action=YourAction&Version=2024-12-01" `
  -H "Content-Type: application/json" `
  -d '{"param1": "value1", "param2": "value2"}'
```

#### 返回参数

返回火山引擎 OpenAPI 的原始响应结果。

---

## 错误码说明

### 通用错误码

| 错误码 | 说明 |
|--------|------|
| 0 | 成功 |
| -1 | 请求参数错误 |
| -2 | 服务器内部错误 |

### 错误响应格式

```json
{
  "code": -1,
  "message": "错误描述信息",
  "data": null
}
```

### 常见错误示例

#### 1. 缺少必填参数

```json
{
  "code": -1,
  "message": "RoomId 不能为空",
  "data": null
}
```

#### 2. 配置文件缺失

```json
{
  "code": -1,
  "message": "Custom.json 不存在, 请先在 Server/scenes 下定义 Custom.json",
  "data": null
}
```

#### 3. 未找到任务映射

```json
{
  "code": -1,
  "message": "未找到 RoomId room_001 对应的 TaskId，请先调用 StartVoiceChat",
  "data": null
}
```

---

## 完整使用流程示例

### 场景：启动和停止语音对话

```javascript
// 1. 获取场景配置
const scenesRes = await fetch('http://localhost:3001?Action=getScenes');
const scenesData = await scenesRes.json();
console.log('可用场景:', scenesData.data.scenes);

// 2. 生成 RTC Token
const tokenRes = await fetch('http://localhost:3001/generateToken', {
  method: 'POST',
  headers: { 'Content-Type': 'application/json' },
  body: JSON.stringify({
    roomID: 'my_room_001',
    userID: 'user_12345'
  })
});
const tokenData = await tokenRes.json();
console.log('Token:', tokenData.data.token);

// 3. 启动语音对话
const startRes = await fetch('http://localhost:3001/proxy?Action=StartVoiceChat&Version=2024-12-01', {
  method: 'POST',
  headers: { 'Content-Type': 'application/json' },
  body: JSON.stringify({
    RoomId: 'my_room_001',
    UserId: 'user_12345',
    Tools: [
      {
        type: 'function',
        function: {
          name: 'get_current_time',
          description: '获取当前时间',
          parameters: {
            type: 'object',
            properties: {}
          }
        }
      }
    ]
  })
});
const startData = await startRes.json();
console.log('任务已启动:', startData);

// 4. 进行语音对话...

// 5. 停止语音对话
const stopRes = await fetch('http://localhost:3001/proxy?Action=StopVoiceChat&Version=2024-12-01', {
  method: 'POST',
  headers: { 'Content-Type': 'application/json' },
  body: JSON.stringify({
    RoomId: 'my_room_001',
    UserId: 'user_12345'
  })
});
const stopData = await stopRes.json();
console.log('任务已停止:', stopData);
```

---

## 配置说明

### Custom.json 配置文件

服务需要在 `scenes/Custom.json` 中配置以下信息：

```json
{
  "SceneConfig": {
    "name": "自定义场景",
    "description": "场景描述"
  },
  "AccountConfig": {
    "accessKeyId": "your_access_key_id",
    "secretKey": "your_secret_key"
  },
  "RTCConfig": {
    "AppId": "your_app_id",
    "AppKey": "your_app_key"
  },
  "VoiceChat": {
    "AppId": "your_app_id",
    "RoomId": "default_room",
    "TaskId": "default_task",
    "AgentConfig": {
      "UserId": "AI_Bot",
      "TargetUserId": ["user_001"]
    },
    "Config": {
      "InterruptMode": 0,
      "LLMConfig": {
        "VisionConfig": {
          "Enable": false
        }
      }
    }
  }
}
```

### 环境要求

- Node.js >= 14.0
- 依赖包：koa, koa-bodyparser, koa2-cors, @volcengine/openapi, node-fetch, uuid

---

## 附录

### 相关链接

- [火山引擎 RTC OpenAPI 文档](https://www.volcengine.com/docs/6348/69828)
- [火山引擎 SDK 文档](https://github.com/volcengine/volc-sdk-nodejs)

### 更新日志

- **v1.0.0** (2024-12-01)
  - 初始版本
  - 支持场景管理、Token 生成、语音对话启停功能
  - 修正接口路径说明：proxy 接口使用 `/proxy`，generateToken 接口使用 `/generateToken`
