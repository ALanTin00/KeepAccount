## Context

KeepAccount 当前采用单模块 Android App、Room 3、Compose UI 和 Activity 级 `LedgerViewModel`。账单只保存固定整数分类 ID，分类来自代码常量；导入导出只有 App 私有目录中的 JSON 备份；Manifest 不声明 `INTERNET` 权限。此次变更跨越数据模型、文件格式、系统组件和多条用户流程，同时必须维持完全离线、旧数据无损迁移和现有统计兼容。

## Goals / Non-Goals

**Goals:**

- 在本地实现搜索、自定义分类、CSV/XLSX 数据交换、支付宝/微信账单导入、模板、快捷入口、收支日历、文字解析和 OCR。
- 所有文件解析、自然语言解析和图片识别均在设备内完成，构建产物和最终 Manifest 均不得包含 `INTERNET` 权限。
- 将现有 19 个分类迁移为可查询的持久化分类，同时保留原 ID、现有本地化名称、图标主题和历史账单。
- 为批量导入提供预览、校验、确认和去重边界，避免静默写入错误数据。
- 让模板、文字解析、小组件和快捷方式最终复用现有新增账单确认页，而不是绕过用户确认直接写库；OCR 仅作为独立文字提取工具，不连接账单生成流程。

**Non-Goals:**

- 不实现账号、云同步、在线共享账本、银行卡直连或服务端备份。
- 不调用在线 AI、在线 OCR、在线语音识别或远程分类接口。
- 不监听支付 App 通知，不使用 Accessibility 自动抓取支付界面。
- 不承诺解析第三方未来所有未知格式；只支持已识别的支付宝、微信和本 App 表格格式，并对不支持格式给出明确错误。

## Decisions

### 1. Room 升级到 version 4，并新增分类和模板实体

新增 `bill_categories` 和 `bill_templates`。`bill_categories` 保留内置分类 ID 1..14、101..105，并保存 `name`、`type`、`iconIndex`、`sortOrder`、`isActive`、`isBuiltIn` 和时间戳；`bill_templates` 保存名称、类型、分类、可选金额、备注和排序。账单表继续保存整数 `category`，避免重建大表和破坏统计查询；已被账单或模板引用的分类只能停用，不能物理删除。

Alternative: 继续只在代码中维护分类并把自定义分类放在 SharedPreferences。该方案无法建立稳定引用、排序查询和备份一致性，因此不采用。

### 2. 内置分类由数据库负责可用性，显示名仍使用本地化资源

迁移时插入 19 个内置分类。内置分类在 UI 中按 ID 使用现有多语言资源，自定义分类显示用户输入名称。`CategoryRepository` 对外提供 active/all Flow，新增账单、筛选、导入和模板统一消费该数据源。

Alternative: 将每种语言名称都存入数据库。会造成语言切换和用户重命名边界复杂，因此不采用。

### 3. 搜索使用 Room 组合查询，批量文件处理使用纯本地 service

账单搜索由 DAO 的可选参数查询实现，匹配备注和分类名，并支持类型、分类、金额及日期范围。CSV/XLSX、支付账单和 OCR 分别由无 UI 的 parser/service 处理，Activity/ViewModel 只负责选择文件、显示预览和确认写入。

Alternative: 将所有账单加载到内存再筛选。数据量增长后性能和内存不可控，因此不采用。

### 4. CSV 使用 RFC 4180 风格解析，XLSX 使用受控 Open XML 子集

CSV 支持 BOM、引号、逗号和换行；字符集按 UTF-8 BOM、严格 UTF-8、GB18030 顺序探测。XLSX 使用 `ZipInputStream/ZipOutputStream`、XML parser 和固定工作表 schema 读写首个账单表，避免引入在 Android 上体积大且兼容性复杂的 Apache POI。导出的列为 `type/category/amount/date/time/note`，导入同时接受中文列名。

Alternative: 只支持 CSV。不能覆盖用户明确要求的 Excel 工作流，因此不采用。

### 5. 支付账单导入采用格式 adapter 和统一候选模型

`AlipayBillAdapter`、`WeChatBillAdapter` 根据表头识别来源，把方向、金额、时间、交易对方、商品和状态映射为 `ImportCandidate`。未知分类使用当前类型下的“其他”或首个 active 分类；预览允许逐项选择和修改分类，确认后复用 Repository 去重写入。

### 6. 所有快速入口都只生成 AddBill draft

模板、动态快捷方式和 AppWidget 通过 Intent extras 或共享 draft model 打开 `AddBillActivity`。用户必须在现有确认页检查类型、分类、金额、日期和备注后保存。动态快捷方式提供支出、收入和模板；小组件提供相同三个入口，模板入口打开模板选择页。文字解析不提供独立 UI，OCR 不属于快速记账入口，只返回可编辑、可复制的纯文字。

新增账单页进入模板页时使用 Activity Result 选择模式，模板页将选中的模板字段回传给当前 `AddBillActivity`，由现有 `LedgerViewModel` 更新当前表单，不新建第二个记账 Activity。回传时保留当前表单日期，更新类型、分类、金额和备注，并显示已套用模板名称。设置页、桌面小组件和应用快捷方式仍可使用管理/快速入口模式；模板列表在选择模式下整行可点击，管理操作不与选择操作混排。

### 7. 智能文字解析使用确定性本地规则

`LocalBillTextParser` 识别阿拉伯数字金额、今天/昨天/前天、常见日期格式、收入/支出关键词和 active 分类名称。无法确定的字段使用安全默认值并返回 warnings，原始文本作为备注候选。解析器不使用网络或模型，结果可重复且易测试；它作为可复用的内部能力保留，不提供独立页面或设置入口。

### 8. OCR 使用两套 APK bundled 引擎提供独立文字提取

定义统一的 `OcrEngine` 接口，由 `OfflineOcrService` 根据用户选择分发到两套完全本地的实现：默认引擎为 `PP-OCRv5 mobile + ncnn`，备用引擎为 `ML Kit Chinese bundled`。PP-OCRv5 的检测模型、识别模型、字典和 ncnn 原生库随 APK 提供；ML Kit 只依赖 `com.google.mlkit:text-recognition-chinese` 的 bundled artifact，禁止使用 `com.google.android.gms:play-services-mlkit-text-recognition-chinese` 或任何 Play Services 动态下载版本。两套引擎均不得在首次使用或运行期间下载模型，也不得依赖设备安装 Google Play Services、HMS 或其他厂商服务。

OCR 页面提供模型选择，初始默认 PP-OCRv5，并在 App 私有本地设置中保存用户上次选择。识别失败时显示错误和“使用另一模型重新识别”操作，但不得静默切换模型。用户通过 SAF 选择本地图片，选定引擎在设备内提取文字后可以编辑并复制；切换引擎只重新处理当前会话图片。OCR 不调用 `LocalBillTextParser`，不解析金额、日期或分类，不生成账单 draft，也不打开账单确认页。Activity 或识别会话结束时关闭 ML Kit recognizer、释放 ncnn native 资源，并清除不再需要的图片引用和识别文本；图片 URI、识别文本、置信度和错误内容均不上传、不进入日志。

Alternative: 只接入 ML Kit bundled。该方案接入简单，但不能让用户针对简繁混排、支付截图和实拍小票选择另一套识别模型，因此不采用。

Alternative: 同时接入 Paddle Lite 或 ONNX Runtime 运行相同 PP-OCRv5 模型。推理引擎增加不会提供足够独立的识别差异，却会扩大包体和维护面，因此不采用。

### 9. 日历、文件工具和管理页面使用独立 Activity

新增 `SearchActivity`、`CategoryManagementActivity`、`DataTransferActivity`、`TemplateActivity`、`TransactionCalendarActivity` 和 `OfflineOcrActivity`。主账本顶部提供搜索和日历入口，设置页提供分类、数据、模板和 OCR 工具入口。独立 Activity 延续当前 AddBill、排行和换机页面模式，减少主 `LedgerUiState` 膨胀。

### 10. 备份格式升级并向后兼容

JSON 备份 version 升级，新增 categories 和 templates；导入旧版本时自动使用内置分类并保留现有行为。新版本恢复时先合并分类，再导入模板和账单，引用不存在时回退到对应类型的默认分类。

## Risks / Trade-offs

- [Risk] 两套 bundled 中文 OCR 模型和 ncnn 原生库会显著增加 APK 体积 → 只打包受支持 ABI 和必要模型文件，并分别检查 APK/AAB 产物体积及模型完整性。
- [Risk] ncnn native 资源、ABI 或模型转换不一致导致部分设备崩溃或识别异常 → 固定经过验证的引擎与模型版本，覆盖目标 ABI 真机测试，并保证每次会话释放 native 资源。
- [Risk] 两套模型对简体、繁体、截图和实拍小票的结果不同 → 使用代表性离线样本分别测试金额、日期和商户字段，界面显示当前模型并允许用户手动切换重试。
- [Risk] 支付宝或微信调整导出表头 → adapter 使用别名集合、表头探测和可读错误；解析测试保留代表性 fixture。
- [Risk] XLSX 生态格式复杂 → 明确只支持首个工作表、字符串/数值/日期单元格和本 App schema，不执行公式或宏。
- [Risk] 大文件导入占用内存 → 限制预览行数和最大导入行数，使用流式 CSV/ZIP 读取并在后台 dispatcher 处理。
- [Risk] 自定义分类被停用后历史账单无法展示 → 查询包含停用分类，只有新增账单选择器过滤 inactive。
- [Risk] 小组件读取 Room 存在异步刷新延迟 → 小组件只提供稳定动作入口，不在 RemoteViews 中渲染实时复杂列表。
- [Risk] 规则解析可能误判 → 永不自动保存，始终展示可编辑 draft 和 warnings。
- [Risk] 第三方依赖合并网络权限 → 增加 Manifest 合并检查和离线权限测试，发现 `INTERNET` 即构建失败。

## Migration Plan

1. 数据库从 3 升级到 4，创建分类和模板表并插入固定 ID 的内置分类。
2. 应用启动后 Repository 校验内置分类齐全，防止部分迁移或恢复文件缺项。
3. 备份导出使用新版本；导入继续接受旧版本。
4. 新 UI 逐项接入持久化数据源，旧账单和统计查询保持原表字段不变。
5. 若版本回滚，旧 APK 无法识别新数据库版本，因此发布前必须通过 1→4、2→4、3→4 migration 测试；数据回滚依赖新版本导出的兼容 CSV。

## Open Questions

无。实现阶段按上述离线边界和受控格式推进。
