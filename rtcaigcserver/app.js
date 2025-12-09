/**
 * Copyright 2025 Beijing Volcano Engine Technology Co., Ltd. All Rights Reserved.
 * SPDX-license-identifier: BSD-3-Clause
 */

const Koa = require('koa');
const uuid = require('uuid');
const bodyParser = require('koa-bodyparser');
const cors = require('koa2-cors');
const { Signer } = require('@volcengine/openapi');
const fetch = require('node-fetch');
const { wrapper, assert, readFiles } = require('./util');
const TokenManager = require('./token');
const Privileges = require('./token').privileges;
const TOSManager = require('./tos');

const Scenes = readFiles('./scenes', '.json');

// 存储 RoomId -> TaskId 的映射关系
const roomTaskMap = new Map();

// 生成8位随机数字
const generateRandomDigits = () => {
  return Math.floor(10000000 + Math.random() * 90000000).toString();
};

const app = new Koa();

app.use(cors({
  origin: '*'
}));

app.use(bodyParser());

app.use(async ctx => {
  /**
   * @brief 代理 AIGC 的 OpenAPI 请求
   */
  await wrapper({
    ctx,
    apiName: 'proxy',
    containResponseMetadata: false,
    logic: async () => {
      const { Action, Version = '2024-12-01' } = ctx.query || {};
      assert(Action, 'Action 不能为空');
      assert(Version, 'Version 不能为空');

      // 固定使用 Custom.json 配置
      const JSONData = Scenes['Custom'];
      assert(JSONData, 'Custom.json 不存在, 请先在 Server/scenes 下定义 Custom.json');

      const { VoiceChat = {}, AccountConfig = {} } = JSONData;
      assert(AccountConfig.accessKeyId, 'AccountConfig.accessKeyId 不能为空');
      assert(AccountConfig.secretKey, 'AccountConfig.secretKey 不能为空');

      let body = {};
      let taskId; // 用于存储 StartVoiceChat 的 TaskId
      switch(Action) {
        case 'StartVoiceChat':
          // 从请求中获取 RoomId、UserId、TaskId、Tools、VisionConfig、SystemMessages 和 WelcomeMessage
          const { RoomId: inputRoomId, UserId: inputUserId, TaskId: inputTaskId, Tools, VisionConfig, SystemMessages, WelcomeMessage } = ctx.request.body;
          assert(inputRoomId, 'RoomId 不能为空');
          assert(inputUserId, 'UserId 不能为空');
          assert(inputTaskId, 'TaskId 不能为空');

          // 使用客户端传入的 TaskId
          taskId = inputTaskId;

          // 存储映射关系
          roomTaskMap.set(inputRoomId, taskId);

          // 深拷贝 VoiceChat 配置并更新参数
          const voiceChatConfig = JSON.parse(JSON.stringify(VoiceChat));
          voiceChatConfig.RoomId = inputRoomId;
          voiceChatConfig.TaskId = taskId;
          voiceChatConfig.AgentConfig.TargetUserId = [inputUserId];

          // 如果传入了 WelcomeMessage 参数,替换 AgentConfig.WelcomeMessage
          if (WelcomeMessage) {
            if (!voiceChatConfig.AgentConfig) {
              voiceChatConfig.AgentConfig = {};
            }
            voiceChatConfig.AgentConfig.WelcomeMessage = WelcomeMessage;
          }

          // 如果传入了 Tools 参数,添加到 LLMConfig 中
          if (Tools) {
            if (!voiceChatConfig.Config) {
              voiceChatConfig.Config = {};
            }
            if (!voiceChatConfig.Config.LLMConfig) {
              voiceChatConfig.Config.LLMConfig = {};
            }
            voiceChatConfig.Config.LLMConfig.Tools = Tools;
          }

          // 如果传入了 SystemMessages 参数,替换 LLMConfig.SystemMessages
          if (SystemMessages) {
            if (!voiceChatConfig.Config) {
              voiceChatConfig.Config = {};
            }
            if (!voiceChatConfig.Config.LLMConfig) {
              voiceChatConfig.Config.LLMConfig = {};
            }
            voiceChatConfig.Config.LLMConfig.SystemMessages = SystemMessages;
          }

          // 如果传入了 VisionConfig 参数,替换 LLMConfig.VisionConfig 的部分配置
          if (VisionConfig) {
            if (!voiceChatConfig.Config) {
              voiceChatConfig.Config = {};
            }
            if (!voiceChatConfig.Config.LLMConfig) {
              voiceChatConfig.Config.LLMConfig = {};
            }
            // 合并 VisionConfig，传入的参数会覆盖原有配置
            voiceChatConfig.Config.LLMConfig.VisionConfig = {
              ...voiceChatConfig.Config.LLMConfig.VisionConfig,
              ...VisionConfig
            };
          }

          body = voiceChatConfig;
          break;
        case 'StopVoiceChat':
          // 从请求中获取 RoomId 和 UserId
          const { RoomId: stopRoomId, UserId: stopUserId } = ctx.request.body;
          assert(stopRoomId, 'RoomId 不能为空');
          assert(stopUserId, 'UserId 不能为空');

          // 从映射中获取 TaskId
          const stopTaskId = roomTaskMap.get(stopRoomId);
          assert(stopTaskId, `未找到 RoomId ${stopRoomId} 对应的 TaskId，请先调用 StartVoiceChat`);

          const { AppId } = VoiceChat;
          assert(AppId, 'VoiceChat.AppId 不能为空');

          body = {
            AppId,
            RoomId: stopRoomId,
            TaskId: stopTaskId
          };

          // 清除映射关系
          roomTaskMap.delete(stopRoomId);
          break;
        case 'UpdateVoiceChat':
          // 从请求中获取参数
          const {
            AppId: updateAppId,
            RoomId: updateRoomId,
            TaskId: updateTaskId,
            Command,
            Message,
            InterruptMode,
            ImageConfig
          } = ctx.request.body;

          assert(updateAppId, 'AppId 不能为空');
          assert(updateRoomId, 'RoomId 不能为空');
          assert(updateTaskId, 'TaskId 不能为空');
          assert(Command, 'Command 不能为空');

          // 构建请求体
          body = {
            AppId: updateAppId,
            RoomId: updateRoomId,
            TaskId: updateTaskId,
            Command
          };

          // 根据 Command 类型验证和添加 Message 参数
          const commandsRequireMessage = ['function', 'ExternalTextToSpeech', 'ExternalPromptsForLLM', 'ExternalTextToLLM'];
          if (commandsRequireMessage.includes(Command)) {
            assert(Message, `Command 为 ${Command} 时，Message 不能为空`);
            body.Message = Message;
          }

          // 根据 Command 类型验证和添加 InterruptMode 参数
          const commandsRequireInterruptMode = ['ExternalTextToSpeech', 'ExternalTextToLLM'];
          if (commandsRequireInterruptMode.includes(Command)) {
            assert(InterruptMode, `Command 为 ${Command} 时，InterruptMode 不能为空`);
            body.InterruptMode = InterruptMode;
          }

          // 如果传入了 ImageConfig 参数，添加到请求体中
          if (ImageConfig) {
            assert(ImageConfig.Action, 'ImageConfig.Action 不能为空');
            assert(ImageConfig.GroupID !== undefined, 'ImageConfig.GroupID 不能为空');

            if (ImageConfig.Action === 'insert') {
              assert(ImageConfig.ImageType, 'ImageConfig.Action 为 insert 时，ImageConfig.ImageType 不能为空');
              assert(ImageConfig.Images && ImageConfig.Images.length > 0, 'ImageConfig.Action 为 insert 时，ImageConfig.Images 不能为空');
            }

            body.ImageConfig = ImageConfig;
          }
          break;
        default:
          break;
      }

      /** 参考 https://github.com/volcengine/volc-sdk-nodejs 可获取更多 火山 TOP 网关 SDK 的使用方式 */
      const openApiRequestData = {
        region: 'cn-north-1',
        method: 'POST',
        params: {
          Action,
          Version,
        },
        headers: {
          Host: 'rtc.volcengineapi.com',
          'Content-type': 'application/json',
        },
        body,
      };
      const signer = new Signer(openApiRequestData, "rtc");
      signer.addAuthorization(AccountConfig);

      /** 参考 https://www.volcengine.com/docs/6348/69828 可获取更多 OpenAPI 的信息 */
      const result = await fetch(`https://rtc.volcengineapi.com?Action=${Action}&Version=${Version}`, {
        method: 'POST',
        headers: openApiRequestData.headers,
        body: JSON.stringify(body),
      });
      const resultJson = await result.json();

      // 如果是 StartVoiceChat 接口，在返回结果中回传 TaskId
      if (Action === 'StartVoiceChat' && resultJson.ResponseMetadata) {
        resultJson.ResponseMetadata.TaskId = taskId;
      }

      return resultJson;
    }
  });

  /**
   * @brief 生成 RTC Token
   */
  await wrapper({
    ctx,
    apiName: 'generateToken',
    logic: () => {
      const { roomID, userID } = ctx.request.body || {};
      assert(roomID, 'roomID 不能为空');
      assert(userID, 'userID 不能为空');

      // 固定使用 Custom.json 配置
      const JSONData = Scenes['Custom'];
      assert(JSONData, 'Custom.json 不存在, 请先在 Server/scenes 下定义 Custom.json');

      const { RTCConfig = {} } = JSONData;
      const { AppId, AppKey } = RTCConfig;
      assert(AppId, 'RTCConfig.AppId 不能为空');
      assert(AppKey, 'RTCConfig.AppKey 不能为空');

      // 使用 AccessToken 生成 token
      const key = new TokenManager.AccessToken(AppId, AppKey, roomID, userID);
      key.addPrivilege(Privileges.PrivSubscribeStream, 0);
      key.addPrivilege(Privileges.PrivPublishStream, 0);
      key.expireTime(Math.floor(new Date() / 1000) + (24 * 3600));
      const token = key.serialize();

      return {
        token,
        roomID,
        userID,
        appID: AppId
      };
    }
  });

  await wrapper({
    ctx,
    apiName: 'getScenes',
    logic: () => {
      const scenes = Object.keys(Scenes).map((scene) => {
        const { SceneConfig, RTCConfig = {}, VoiceChat } = Scenes[scene];
        const { AppId, RoomId, UserId, AppKey, Token } = RTCConfig;
        assert(AppId, `${scene} 场景的 RTCConfig.AppId 不能为空`);
        if (AppId && (!Token || !UserId || !RoomId)) {
          RTCConfig.RoomId = VoiceChat.RoomId = RoomId || uuid.v4();
          RTCConfig.UserId = VoiceChat.AgentConfig.TargetUserId[0] = UserId || uuid.v4();

          assert(AppKey, `自动生成 Token 时, ${scene} 场景的 AppKey 不可为空`);
          const key = new TokenManager.AccessToken(AppId, AppKey, RTCConfig.RoomId, RTCConfig.UserId);
          key.addPrivilege(Privileges.PrivSubscribeStream, 0);
          key.addPrivilege(Privileges.PrivPublishStream, 0);
          key.expireTime(Math.floor(new Date() / 1000) + (24 * 3600));
          RTCConfig.Token = key.serialize();
        }
        SceneConfig.id = scene;
        SceneConfig.botName = VoiceChat?.AgentConfig?.UserId;
        SceneConfig.isInterruptMode = VoiceChat?.Config?.InterruptMode === 0;
        SceneConfig.isVision = VoiceChat?.Config?.LLMConfig?.VisionConfig?.Enable;
        SceneConfig.isScreenMode = VoiceChat?.Config?.LLMConfig?.VisionConfig?.SnapshotConfig?.StreamType === 1;
        SceneConfig.isAvatarScene = VoiceChat?.Config?.AvatarConfig?.Enabled;
        SceneConfig.avatarBgUrl = VoiceChat?.Config?.AvatarConfig?.BackgroundUrl;
        delete RTCConfig.AppKey;
        return {
          scene: SceneConfig || {},
          rtc: RTCConfig,
        };
      });
      return {
        scenes,
      };
    }
  });

  /**
   * @brief 上传文件到 TOS
   */
  await wrapper({
    ctx,
    apiName: 'uploadToTOS',
    logic: async () => {
      const { bucket, key, content, contentType } = ctx.request.body || {};
      assert(bucket, 'bucket 不能为空');
      assert(key, 'key 不能为空');
      assert(content, 'content 不能为空');

      // 固定使用 Custom.json 配置
      const JSONData = Scenes['Custom'];
      assert(JSONData, 'Custom.json 不存在, 请先在 Server/scenes 下定义 Custom.json');

      const { TOSConfig = {} } = JSONData;
      assert(TOSConfig.accessKeyId, 'TOSConfig.accessKeyId 不能为空');
      assert(TOSConfig.accessKeySecret, 'TOSConfig.accessKeySecret 不能为空');
      assert(TOSConfig.region, 'TOSConfig.region 不能为空');

      const client = TOSManager.createTOSClient(TOSConfig);

      // 将 base64 内容转换为 Buffer（如果是 base64 格式）
      let fileContent = content;
      if (typeof content === 'string' && content.includes('base64,')) {
        const base64Data = content.split('base64,')[1];
        fileContent = Buffer.from(base64Data, 'base64');
      }

      const options = {};
      if (contentType) {
        options.contentType = contentType;
      }

      const result = await TOSManager.uploadFile(client, bucket, key, fileContent, options);
      return result;
    }
  });

  /**
   * @brief 从 TOS 下载文件
   */
  await wrapper({
    ctx,
    apiName: 'downloadFromTOS',
    logic: async () => {
      const { bucket, key } = ctx.request.body || {};
      assert(bucket, 'bucket 不能为空');
      assert(key, 'key 不能为空');

      // 固定使用 Custom.json 配置
      const JSONData = Scenes['Custom'];
      assert(JSONData, 'Custom.json 不存在, 请先在 Server/scenes 下定义 Custom.json');

      const { TOSConfig = {} } = JSONData;
      assert(TOSConfig.accessKeyId, 'TOSConfig.accessKeyId 不能为空');
      assert(TOSConfig.accessKeySecret, 'TOSConfig.accessKeySecret 不能为空');
      assert(TOSConfig.region, 'TOSConfig.region 不能为空');

      const client = TOSManager.createTOSClient(TOSConfig);
      const result = await TOSManager.downloadFile(client, bucket, key);

      // 将 Buffer 转换为 base64 返回
      if (result.content) {
        result.contentBase64 = result.content.toString('base64');
        delete result.content; // 删除原始 Buffer，避免序列化问题
      }

      return result;
    }
  });

  /**
   * @brief 从 TOS 删除文件
   */
  await wrapper({
    ctx,
    apiName: 'deleteFromTOS',
    logic: async () => {
      const { bucket, key } = ctx.request.body || {};
      assert(bucket, 'bucket 不能为空');
      assert(key, 'key 不能为空');

      // 固定使用 Custom.json 配置
      const JSONData = Scenes['Custom'];
      assert(JSONData, 'Custom.json 不存在, 请先在 Server/scenes 下定义 Custom.json');

      const { TOSConfig = {} } = JSONData;
      assert(TOSConfig.accessKeyId, 'TOSConfig.accessKeyId 不能为空');
      assert(TOSConfig.accessKeySecret, 'TOSConfig.accessKeySecret 不能为空');
      assert(TOSConfig.region, 'TOSConfig.region 不能为空');

      const client = TOSManager.createTOSClient(TOSConfig);
      const result = await TOSManager.deleteFile(client, bucket, key);
      return result;
    }
  });

  /**
   * @brief 列出 TOS 存储桶中的对象
   */
  await wrapper({
    ctx,
    apiName: 'listTOSObjects',
    logic: async () => {
      const { bucket, prefix, maxKeys } = ctx.request.body || {};
      assert(bucket, 'bucket 不能为空');

      // 固定使用 Custom.json 配置
      const JSONData = Scenes['Custom'];
      assert(JSONData, 'Custom.json 不存在, 请先在 Server/scenes 下定义 Custom.json');

      const { TOSConfig = {} } = JSONData;
      assert(TOSConfig.accessKeyId, 'TOSConfig.accessKeyId 不能为空');
      assert(TOSConfig.accessKeySecret, 'TOSConfig.accessKeySecret 不能为空');
      assert(TOSConfig.region, 'TOSConfig.region 不能为空');

      const client = TOSManager.createTOSClient(TOSConfig);
      const result = await TOSManager.listObjects(client, bucket, { prefix, maxKeys });
      return result;
    }
  });

  /**
   * @brief 获取 TOS 对象的预签名 URL
   */
  await wrapper({
    ctx,
    apiName: 'getTOSPresignedUrl',
    logic: async () => {
      const { bucket, key, expires } = ctx.request.body || {};
      assert(bucket, 'bucket 不能为空');
      assert(key, 'key 不能为空');

      // 固定使用 Custom.json 配置
      const JSONData = Scenes['Custom'];
      assert(JSONData, 'Custom.json 不存在, 请先在 Server/scenes 下定义 Custom.json');

      const { TOSConfig = {} } = JSONData;
      assert(TOSConfig.accessKeyId, 'TOSConfig.accessKeyId 不能为空');
      assert(TOSConfig.accessKeySecret, 'TOSConfig.accessKeySecret 不能为空');
      assert(TOSConfig.region, 'TOSConfig.region 不能为空');

      const client = TOSManager.createTOSClient(TOSConfig);
      const result = await TOSManager.getPresignedUrl(client, bucket, key, expires);
      return result;
    }
  });

  /**
   * @brief LLM图片理解接口
   */
  await wrapper({
    ctx,
    apiName: 'visionUnderstanding',
    logic: async () => {
      const { question, imageUrls, model, detail = 'low', maxTokens = 300 } = ctx.request.body || {};
      assert(question, 'question 不能为空');
      assert(imageUrls && Array.isArray(imageUrls) && imageUrls.length > 0, 'imageUrls 不能为空且必须是数组');

      // 固定使用 Custom.json 配置
      const JSONData = Scenes['Custom'];
      assert(JSONData, 'Custom.json 不存在, 请先在 Server/scenes 下定义 Custom.json');

      const { ARKConfig = {} } = JSONData;
      assert(ARKConfig.apiKey, 'ARKConfig.apiKey 不能为空');
      assert(ARKConfig.baseUrl, 'ARKConfig.baseUrl 不能为空');

      // 使用配置中的模型或请求参数中的模型
      const modelId = model || ARKConfig.model;
      assert(modelId, 'model 不能为空，请在请求中指定或在配置文件中设置 ARKConfig.model');

      // 构建消息内容，支持多图片
      const content = [
        // 先添加所有图片
        ...imageUrls.map(url => ({
          type: 'image_url',
          image_url: {
            url: url,
            detail: detail  // 支持 'low' 或 'high' 模式
          }
        })),
        // 最后添加文本问题（根据文档建议，文字放在最后）
        {
          type: 'text',
          text: question
        }
      ];

      // 构建请求体
      const requestBody = {
        model: modelId,
        messages: [
          {
            role: 'user',
            content: content
          }
        ],
        max_tokens: maxTokens
      };

      // 调用火山引擎 ARK API
      const result = await fetch(ARKConfig.baseUrl, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          'Authorization': `Bearer ${ARKConfig.apiKey}`
        },
        body: JSON.stringify(requestBody)
      });

      const resultJson = await result.json();

      // 检查是否有错误
      if (resultJson.error) {
        throw new Error(`ARK API 错误: ${resultJson.error.message || JSON.stringify(resultJson.error)}`);
      }

      // 返回结果
      return {
        answer: resultJson.choices?.[0]?.message?.content || '',
        usage: resultJson.usage || {},
        model: resultJson.model || modelId,
        rawResponse: resultJson
      };
    }
  });
});

app.listen(3001, () => {
  console.log('AIGC Server is running at http://localhost:3001');
});

