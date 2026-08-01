## ADDED Requirements

### Requirement: 两套 OCR 引擎必须随 APK 提供并完全离线运行
系统 SHALL 提供 `PP-OCRv5 mobile + ncnn` 和 `ML Kit Chinese bundled` 两套 OCR 引擎处理用户选择的本地图片，两套引擎所需模型 MUST 随 APK 提供，MUST 不在首次使用或运行期间下载模型，且 App MUST 不声明 `INTERNET` 权限。

#### Scenario: 无网络环境识别图片
- **WHEN** 设备没有网络且用户选择清晰的中文支付截图
- **THEN** 系统 SHALL 在设备本地返回识别文本
- **AND** 图片和识别文本 MUST 不上传或写入远程日志

#### Scenario: 无 Google 服务设备使用 ML Kit bundled
- **WHEN** 设备没有安装 Google Play Services 且用户选择 `ML Kit Chinese bundled`
- **THEN** 系统 SHALL 使用 APK 内置模型完成本地识别
- **AND** 系统 MUST 不请求安装服务或下载模型

#### Scenario: 使用 PP-OCRv5 本地识别
- **WHEN** 用户选择 `PP-OCRv5 mobile + ncnn` 并提交简体、繁体或混排中文图片
- **THEN** 系统 SHALL 使用 APK 内置的 PP-OCRv5 模型和 ncnn 原生运行库完成本地识别
- **AND** 系统 MUST 不调用云端 OCR、HMS 或其他厂商服务

#### Scenario: 无法识别文字
- **WHEN** 图片中没有可识别文字
- **THEN** 系统 SHALL 显示可读提示并允许重新选择图片

### Requirement: 用户可以选择并切换 OCR 模型
系统 SHALL 在 OCR 界面提供 `PP-OCRv5 mobile + ncnn` 和 `ML Kit Chinese bundled` 模型选择，首次使用 SHALL 默认选择 PP-OCRv5，后续 SHALL 恢复用户上次明确选择的模型。

#### Scenario: 首次进入 OCR 页面
- **WHEN** 用户从未选择过 OCR 模型
- **THEN** 系统 SHALL 默认选中 `PP-OCRv5 mobile + ncnn`

#### Scenario: 保存模型选择
- **WHEN** 用户在 OCR 界面选择另一模型
- **THEN** 系统 SHALL 将选择保存在 App 私有本地设置中
- **AND** 下次进入 OCR 页面 SHALL 恢复该选择

#### Scenario: 使用另一模型重试
- **WHEN** 当前模型识别失败或结果不可用且用户点击使用另一模型重新识别
- **THEN** 系统 SHALL 使用另一套 bundled 模型重新处理当前会话图片
- **AND** 系统 MUST 不静默修改持久化模型选择
- **AND** 重试结果 MUST 不在用户确认前写入数据库

### Requirement: OCR 结果作为独立文字内容
系统 SHALL 将 OCR 文字显示为可编辑内容并提供复制操作，且 MUST NOT 将 OCR 结果解析为账单、生成账单 draft、打开新增账单页或写入账单数据库。

#### Scenario: OCR 后复制文字
- **WHEN** OCR 返回非空文字
- **THEN** 系统 SHALL 显示完整的可编辑识别文字
- **AND** 用户 SHALL 可以一键复制当前编辑后的全部文字
- **AND** 系统 MUST NOT 显示账单候选项或进入账单保存流程

### Requirement: 图片访问遵循最小权限
系统 SHALL 使用 Android 系统文件选择器读取用户明确选择的图片，并 SHALL 不申请全盘文件访问权限。

#### Scenario: 用户取消选择图片
- **WHEN** 用户取消系统图片选择器
- **THEN** 系统 SHALL 保持当前页面且不读取任何文件

#### Scenario: OCR 会话结束
- **WHEN** 用户离开 OCR 页面或识别会话结束
- **THEN** 系统 SHALL 释放 ML Kit recognizer 和 ncnn native 资源
- **AND** 系统 MUST 不永久保留原始图片副本或仅供识别使用的文本
