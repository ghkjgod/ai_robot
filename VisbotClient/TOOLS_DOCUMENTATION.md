# VisbotClient 工具文档

本文档列出了 `com.ghkjgod.tools` 包下所有可供 LLM 调用的 Function Call 工具。

## 目录

1. [提醒工具 (AdvTools)](#提醒工具-advtools)
2. [视觉理解工具 (AdvTools)](#视觉理解工具-advtools)
3. [音量控制工具 (AdvTools)](#音量控制工具-advtools)
4. [聊天控制工具 (AdvTools)](#聊天控制工具-advtools)
5. [舵机动作工具 (BasicToolsService)](#舵机动作工具-basictoolsservice)
6. [移动控制工具 (BasicToolsService)](#移动控制工具-basictoolsservice)
7. [表情与动作组合工具 (BasicToolsService)](#表情与动作组合工具-basictoolsservice)
8. [Home Assistant 设备查询工具 (HomeAssistantTools)](#home-assistant-设备查询工具-homeassistanttools)
9. [Home Assistant 设备控制工具 (HomeAssistantTools)](#home-assistant-设备控制工具-homeassistanttools)

---

## 提醒工具 (AdvTools)

### 1. getCurrentTime
- **描述**: 获取当前的日期和时间信息，包括年月日时分秒和星期几。用于计算提醒的延迟时间
- **参数**: 无
- **返回**: String - 包含当前时间的详细信息
- **notifyLLM**: true

### 2. createReminderByDateTime
- **描述**: 创建一个定时提醒，到时间会自动语音提醒用户。支持一次性、每天、每周、每月重复提醒。对于一次性提醒需要完整日期时间，对于重复提醒只需要时间部分
- **参数**:
  - `message` (必需): 提醒内容，到时间会播放这段话
  - `datetime` (必需): 提醒时间。格式根据重复类型而定：ONCE时使用'yyyy-MM-dd HH:mm'（如'2025-11-21 08:30'），DAILY时使用'HH:mm'（如'08:30'），WEEKLY时使用'周几 HH:mm'（如'周一 08:30'），MONTHLY时使用'dd HH:mm'（如'15 08:30'表示每月15号）
  - `repeatType` (可选): 重复类型：ONCE(一次性，需要完整日期)、DAILY(每天重复)、WEEKLY(每周重复)、MONTHLY(每月重复)。默认ONCE
- **返回**: String - 提醒创建结果
- **notifyLLM**: true

### 3. createReminder
- **描述**: 创建一个定时提醒，到时间会自动语音提醒用户。需要传入精确的延迟秒数和重复类型。建议先调用get_current_time获取当前时间，然后计算延迟秒数
- **参数**:
  - `message` (必需): 提醒内容，到时间会播放这段话
  - `delaySeconds` (必需): 延迟秒数，从现在开始多少秒后触发提醒
  - `repeatType` (必需): 重复类型：ONCE(一次性)、DAILY(每天重复)、WEEKLY(每周重复)
  - `repeatIntervalSeconds` (必需): 重复间隔秒数，ONCE时传0，DAILY时传86400(一天的秒数)，WEEKLY时传604800(一周的秒数)
- **返回**: String - 提醒创建结果
- **notifyLLM**: true

### 4. listReminders
- **描述**: 查询当前所有的提醒列表
- **参数**: 无
- **返回**: String - 提醒列表
- **notifyLLM**: true

### 5. deleteReminder
- **描述**: 删除指定的提醒
- **参数**:
  - `reminderId` (必需): 提醒ID
- **返回**: String - 删除结果
- **notifyLLM**: true

### 6. clearAllReminders
- **描述**: 清空所有提醒
- **参数**: 无
- **返回**: String - 清空结果
- **notifyLLM**: true

---

## 视觉理解工具 (AdvTools)

### 7. takePictureAndAsk
- **描述**: 拍照并让Vision AI识别图片内容。调用此工具后会拍照、上传图片并获取AI分析结果，整个过程约3秒。你调用一次后等待结果返回，结果会包含AI的分析内容，你需要基于这个结果回答用户
- **参数**:
  - `question` (必需): 关于图片的问题，例如：'这是什么？'、'图片中有什么？'
- **返回**: String - Vision AI的分析结果
- **notifyLLM**: true
- **ttsMessage**: ""

---

## 音量控制工具 (AdvTools)

### 8. adjustVolume
- **描述**: 调整系统音量。你可以主动判断：当用户说'大声点'、'小声点'、'声音太小了'、'太吵了'、'音量调大'、'音量调小'等涉及音量调节的话时调用。参数action: increase(增大)、decrease(减小)、max(最大音量)、min(最小音量)
- **参数**:
  - `action` (必需): 调整动作：increase(增大)、decrease(减小)、max(最大音量)、min(最小音量)
- **返回**: boolean
- **notifyLLM**: true
- **ttsMessage**: "好的，已调整音量"

### 9. getVolume
- **描述**: 获取当前系统音量信息，包括当前音量和最大音量。当用户询问'现在音量多大'、'音量是多少'等问题时调用
- **参数**: 无
- **返回**: String - 当前音量信息
- **notifyLLM**: true

---

## 聊天控制工具 (AdvTools)

### 10. endChat
- **描述**: 当用户表达要结束对话的意图时调用此工具，例如用户说'再见'、'拜拜'、'下次聊'、'我走了'、'不聊了'等告别语句。调用后会结束当前聊天会话
- **参数**: 无
- **返回**: boolean
- **notifyLLM**: true
- **ttsMessage**: "好的，再见！"

---

## 舵机动作工具 (BasicToolsService)

### 11. nodHead
- **描述**: 让机器人做点头动作，适合表达同意、肯定、打招呼或确认的场景。你可以主动判断：如果用户的话题或问题适合用点头来回应，就调用这个工具
- **参数**: 无
- **返回**: boolean
- **notifyLLM**: true

### 12. lookUp
- **描述**: 让机器人抬头向上看。你可以主动判断：如果场景适合向上看（例如用户提到天空、天花板、上方的东西），就调用这个工具
- **参数**: 无
- **返回**: boolean
- **notifyLLM**: true

### 13. lookDown
- **描述**: 让机器人低头向下看。你可以主动判断：如果场景适合向下看（例如用户提到地面、下方的东西），就调用这个工具
- **参数**: 无
- **返回**: boolean
- **notifyLLM**: true

---

## 移动控制工具 (BasicToolsService)

### 14. moveForward
- **描述**: 让机器人向前移动。你可以主动判断：如果场景需要机器人前进（例如用户说'过来'、'往前走'、'靠近点'），就调用这个工具
- **参数**: 无
- **返回**: boolean
- **notifyLLM**: true

### 15. moveBackward
- **描述**: 让机器人向后移动。你可以主动判断：如果场景需要机器人后退（例如用户说'退后'、'离远点'、'往后退'），就调用这个工具
- **参数**: 无
- **返回**: boolean
- **notifyLLM**: true

### 16. turnLeft
- **描述**: 让机器人向左转。你可以主动判断：如果场景需要机器人左转（例如用户说'往左转'、'左边转'、'转到左边'），就调用这个工具
- **参数**: 无
- **返回**: boolean
- **notifyLLM**: true

### 17. turnRight
- **描述**: 让机器人向右转。你可以主动判断：如果场景需要机器人右转（例如用户说'往右转'、'右边转'、'转到右边'），就调用这个工具
- **参数**: 无
- **返回**: boolean
- **notifyLLM**: true

---

## 表情与动作组合工具 (BasicToolsService)

### 18. showHappyEmotionWithAction
- **描述**: 表达愉悦开心情绪，配合活泼小跳动作。你可以主动判断：当需要表达开心、愉快、兴奋的情绪时调用。适用场景：听到好消息、用户表扬、愉快对话、活力对话、兴奋情绪、欢快氛围。调用后请继续用语言回应用户
- **参数**: 无
- **返回**: boolean
- **notifyLLM**: true

### 19. showCuriosityEmotionWithAction
- **描述**: 表达好奇探索情绪，配合转圈点头动作。你可以主动判断：当需要表达好奇、探索、疑问的情绪时调用。适用场景：听到新鲜事物、产生疑问、想要了解更多、表演、展示、惊喜效果。调用后请继续用语言回应用户
- **参数**: 无
- **返回**: boolean
- **notifyLLM**: true

### 20. showDefaultEmotionWithAction
- **描述**: 恢复平静自然状态，配合点头动作。你可以主动判断：当需要恢复平静或表达确认时调用。适用场景：对话结束、情绪平复、回到正常状态、确认、打招呼。调用后请继续用语言回应用户
- **参数**: 无
- **返回**: boolean
- **notifyLLM**: true

---

## Home Assistant 设备查询工具 (HomeAssistantTools)

### 21. listDevices
- **描述**: 【必须首先调用】列出所有 Home Assistant 设备及其状态和位置信息。这是操作设备的第一步，必须先调用此工具获取设备列表，才能进行后续操作。返回设备列表，包含实体ID、友好名称、状态、所属区域等信息。
- **参数**: 无
- **返回**: String - 设备列表
- **notifyLLM**: true

### 22. listAreas
- **描述**: 列出所有 Home Assistant 区域。返回区域列表，包含区域ID和名称
- **参数**: 无
- **返回**: String - 区域列表
- **notifyLLM**: true

### 23. listDevicesInArea
- **描述**: 列出指定区域的所有设备。需要提供区域名称，返回该区域内的设备列表
- **参数**:
  - `areaName` (必需): 区域名称，例如：'客厅'、'卧室'、'厨房'
- **返回**: String - 区域内的设备列表
- **notifyLLM**: true

### 24. getDeviceState
- **描述**: 【操作设备前必须调用】获取设备当前状态、属性和该类型设备支持的服务。在控制设备之前，必须先调用此工具了解设备的当前状态、属性和可用服务。需要提供设备的实体ID（如 'light.living_room'），可从 listDevices 获取。
- **参数**:
  - `entityId` (必需): 设备实体ID，格式为 'domain.name'，例如：'light.living_room'，可通过 listDevices 工具获取
- **返回**: String - 设备状态、属性信息和该类型设备支持的服务列表
- **notifyLLM**: true

---

## Home Assistant 设备控制工具 (HomeAssistantTools)

### 25. turnOn
- **描述**: 打开指定的设备（灯光、开关等）。操作前建议先调用 getDeviceState 查看设备当前状态。需要提供设备的实体ID。
- **参数**:
  - `entityId` (必需): 设备实体ID，格式为 'domain.name'，例如：'light.living_room'，可通过 listDevices 工具获取
- **返回**: String - 操作结果
- **notifyLLM**: true

### 26. turnOff
- **描述**: 关闭指定的设备（灯光、开关等）。操作前建议先调用 getDeviceState 查看设备当前状态。需要提供设备的实体ID。
- **参数**:
  - `entityId` (必需): 设备实体ID，格式为 'domain.name'，例如：'light.living_room'，可通过 listDevices 工具获取
- **返回**: String - 操作结果
- **notifyLLM**: true

### 27. setLightBrightness
- **描述**: 设置灯光的亮度。操作前建议先调用 getDeviceState 查看设备当前状态和支持的属性。需要提供灯光实体ID和亮度值（0-255）。
- **参数**:
  - `entityId` (必需): 灯光实体ID，格式为 'light.name'，例如：'light.living_room'，可通过 listDevices 工具获取
  - `brightness` (必需): 亮度值，范围 0-255，0为最暗，255为最亮
- **返回**: String - 操作结果
- **notifyLLM**: true

### 28. controlDevice
- **描述**: 【重要】通用设备控制接口，可以执行任意服务调用。使用此工具前必须完成以下步骤：1. 调用 listDevices 获取设备列表和实体ID；2. 调用 getDeviceState 查看设备当前状态、属性和可用服务；3. 然后调用此工具执行控制操作。需要提供实体ID、动作名称和可选参数。
- **参数**:
  - `entityId` (必需): 设备实体ID，格式为 'domain.name'，可通过 listDevices 工具获取
  - `action` (必需): 动作名称，例如：'turn_on'、'turn_off'、'set_temperature'等。从 getDeviceState 返回的可用服务中选择
  - `params` (可选): 额外参数，JSON格式字符串，例如：'{"brightness":255}' 或 '{"temperature":22}'。参数格式参考 getDeviceState 返回的服务说明
- **返回**: String - 操作结果
- **notifyLLM**: true

### 29. controlDeviceInArea
- **描述**: 控制指定区域内的设备。会验证设备是否在该区域内。使用前建议先调用 listDevicesInArea 查看区域内的设备，然后调用 getDeviceState 了解设备信息和可用服务。
- **参数**:
  - `areaName` (必需): 区域名称，可通过 listAreas 工具获取
  - `entityId` (必需): 设备实体ID，可通过 listDevicesInArea 工具获取
  - `action` (必需): 动作名称，从 getDeviceState 返回的可用服务中选择
  - `params` (可选): 额外参数，JSON格式字符串。参数格式参考 getDeviceState 返回的服务说明
- **返回**: String - 操作结果
- **notifyLLM**: true

---

## 工具统计

- **总工具数**: 31个
- **表情工具**: 3个
- **提醒工具**: 6个
- **视觉理解工具**: 1个
- **音量控制工具**: 2个
- **聊天控制工具**: 1个
- **舵机动作工具**: 3个
- **移动控制工具**: 4个
- **卖萌动作工具**: 2个
- **Home Assistant 设备查询工具**: 4个（listDevices, listAreas, listDevicesInArea, getDeviceState）
- **Home Assistant 设备控制工具**: 5个（turnOn, turnOff, setLightBrightness, controlDevice, controlDeviceInArea）

---

## 注意事项

1. **所有工具都设置了 `notifyLLM = true`**，确保即使发生异常也能正常通知LLM。

2. **已删除的工具**（不再可用）:
   - `cuteSwing` - 左右摇摆卖萌动作
   - `toggleDevice` - 切换设备状态
   - `activateScene` - 激活场景
   - `visionUnderstandingFromFilesTool` - 本地图片理解

3. **Home Assistant 工具使用流程**:
   - 第一步：调用 `listDevices` 获取设备列表
   - 第二步：调用 `getDeviceState` 查看设备状态、属性和可用服务（已合并原 getAvailableServices 功能）
   - 第三步：调用具体的控制工具（如 `turnOn`、`controlDevice` 等）

4. **提醒工具使用建议**:
   - 使用 `createReminderByDateTime` 时，根据重复类型使用不同的时间格式
   - 使用 `createReminder` 时，建议先调用 `getCurrentTime` 获取当前时间

5. **视觉理解工具**:
   - `takePictureAndAsk` 会自动拍照、上传并分析，整个过程约3秒

---

**文档生成时间**: 2025-11-20
**版本**: 1.0

