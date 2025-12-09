# Node Server

## 启动命令
```
yarn

yarn dev
```

## 使用须知
Node 服务启动时会自动读取 `Server/scenes` 下的所有文件作为可用的场景, 并通过接口 API 返回相关信息。

因此，您需要：
1. 在 `Server/scenes` 目录下参考其它 JSON 的格式, 自定义创建一个 `xxxx.json` 文件，用于描述您的场景，其中 xxxx 为场景名称。
2. 确保您的 `.json` 文件符合模版定义(可参考 Custom.json), 大小写敏感。
3. 新增场景 JSON 后须重启 Node 服务，保证场景信息被正常读取。
4. JSON 文件中, 若 `RTCConfig.RoomId`、`RTCConfig.UserId`、`RTCConfig.Token` 其中之一未填写, Node 服务将自动生成对应的值以保证对话可以正常启动。


## 相关参数获取
- AccountConfig
    - 可在 https://console.volcengine.com/iam/keymanage/ 获取 AK/SK。
- RTCConfig
    - AppId、AppKey 可从 https://console.volcengine.com/rtc/aigc/listRTC 中获取。
    - RoomId、UserId 可自定义也可不填，交由服务端生成。
- VoiceChat
    - 可参考 https://www.volcengine.com/docs/6348/1558163 中参数描述
    - 可通过 [快速跑通 Demo](https://console.volcengine.com/rtc/aigc/run?s=g) 快速获取参数, 跑通后点击右上角 `接入 API` 按钮复制相关代码贴到 JSON 配置文件中即可。
- ARKConfig（用于 LLM 图片理解接口）
    - apiKey: 可在 https://console.volcengine.com/ark/region:ark+cn-beijing/apikey 获取 ARK API Key
    - baseUrl: 默认为 `https://ark.cn-beijing.volces.com/api/v3/chat/completions`
    - model: 支持视觉理解的模型 ID（如 doubao-1.5-vision 系列）


## API 接口

### 1. 语音对话相关接口
- `proxy` - 代理 AIGC 的 OpenAPI 请求（StartVoiceChat、StopVoiceChat、UpdateVoiceChat）
- `generateToken` - 生成 RTC Token

### 2. TOS 对象存储接口
- `uploadToTOS` - 上传文件到 TOS
- `downloadFromTOS` - 从 TOS 下载文件
- `deleteFromTOS` - 从 TOS 删除文件
- `listTOSObjects` - 列出 TOS 存储桶中的对象
- `getTOSPresignedUrl` - 获取 TOS 对象的预签名 URL

详细说明请参考 [TOS_API.md](./TOS_API.md)

### 3. LLM 图片理解接口
- `visionUnderstanding` - LLM 图片理解接口，支持传入问题和图片 URL 数组

详细说明请参考 [VISION_API.md](./VISION_API.md)

**快速测试**：
```bash
# 运行测试脚本
node test-vision-api.js
```


## 注意
- 相关错误会通过服务端接口返回。
- Node 服务会根据您配置的 `VoiceChat` 中是否存在视觉模型相关的配置返回相关信息给前端页面, 从而控制相关 UI 是否展示。
- 使用时请留意相关服务已开通。
- 使用 LLM 图片理解接口前，请确保在 `scenes/Custom.json` 中配置好 `ARKConfig`。