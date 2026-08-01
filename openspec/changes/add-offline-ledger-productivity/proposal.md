## Why

KeepAccount 已具备完整的离线手工记账、统计和本地备份能力，但账单数量增长后缺少查找、分类维护、批量数据交换和快速录入手段。新增这些能力可以在继续保持零网络权限和本地数据所有权的前提下，让 App 从基础记账工具升级为高效的日常账务工具。

## What Changes

- 增加本地账单搜索和组合筛选，支持关键字、金额、分类、类型和日期范围。
- 将固定分类扩展为可持久化的自定义分类，支持新增、重命名、排序、停用和图标选择，同时兼容现有 19 个内置分类及历史账单。
- 增加 CSV 和 Excel 兼容表格的本地导入导出，并提供字段校验、预览、错误报告和重复数据处理。
- 增加支付宝、微信支付账单文件的离线解析、预览和导入，不连接第三方服务。
- 增加常用账单模板，支持保存、排序、一键套用和管理。
- 增加 Android 桌面小组件和应用快捷方式，提供快速支出、快速收入和常用模板入口。
- 增加收支日历，按月查看每日收支、结余和账单列表。
- 增加完全本地的智能文字记账，从自然语言中解析金额、日期、收支类型、分类和备注，并在保存前要求用户确认。
- 增加 APK 内置的 `PP-OCRv5 mobile + ncnn` 和 `ML Kit Chinese bundled` 两套中文 OCR 引擎，默认使用 PP-OCRv5，允许用户在界面选择并记住上次使用的模型，从本地图片和支付截图中提取账单候选信息，图片和识别文本不离开设备。
- 保持 App 不声明 `android.permission.INTERNET`，所有新增数据、模型、文件和计算均在设备本地处理。

## Capabilities

### New Capabilities
- `offline-bill-search`: 本地账单关键字搜索、组合筛选、结果展示和快速编辑。
- `custom-categories`: 可持久化自定义分类、内置分类迁移、排序、停用和图标配置。
- `tabular-data-transfer`: CSV 与 Excel 兼容表格的本地导入、导出、校验和错误报告。
- `payment-bill-import`: 支付宝与微信账单文件的本地识别、字段映射、预览和导入。
- `bill-templates`: 常用账单模板的创建、编辑、排序、删除和一键套用。
- `quick-entry-surfaces`: Android 桌面小组件、动态快捷方式和快速记账路由。
- `transaction-calendar`: 按月展示每日收支和选中日期账单的日历视图。
- `local-smart-entry`: 无网络的自然语言账单解析、候选结果确认和错误反馈。
- `offline-receipt-ocr`: 使用两套 APK 内置模型进行本地图片 OCR，支持模型选择、切换重试并生成可编辑账单候选项。

### Modified Capabilities

无。

## Impact

- Room 数据库将新增分类、模板等实体，并对账单表增加稳定的分类引用及相应迁移。
- Repository、ViewModel 和 Compose UI 将增加搜索、工具、日历、模板和智能录入状态及页面。
- 设置页或工具入口将承载分类管理、数据导入导出和支付账单导入。
- Android Manifest 将增加本地 Activity、`AppWidgetProvider`、快捷方式元数据及图片读取相关声明，但不会增加网络权限。
- 构建依赖将增加 PP-OCRv5 mobile 模型、ncnn 原生库和 ML Kit Chinese bundled 模型；双引擎会使发布包体积明显增加，并引入原生 ABI 打包和生命周期管理要求。
- 本地备份格式需要升级并兼容旧版本，以覆盖自定义分类和模板数据。
- 单元测试、Room 迁移测试、文件解析测试、Compose/真机测试和离线权限测试需要扩展。
