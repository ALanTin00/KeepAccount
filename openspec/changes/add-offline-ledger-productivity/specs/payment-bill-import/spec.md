## ADDED Requirements

### Requirement: 系统离线识别支付宝和微信账单文件
系统 SHALL 根据表头识别支付宝或微信支付导出的 CSV/XLSX，并 MUST 不连接第三方服务。

#### Scenario: 识别支付宝账单
- **WHEN** 用户选择包含支付宝标准交易表头的文件
- **THEN** 系统 SHALL 将交易方向、金额、时间、对方、商品和状态映射为账单候选项

#### Scenario: 识别微信账单
- **WHEN** 用户选择包含微信支付标准交易表头的文件
- **THEN** 系统 SHALL 将交易方向、金额、时间、对方、商品和状态映射为账单候选项

#### Scenario: 来源无法识别
- **WHEN** 文件表头不匹配任何受支持来源
- **THEN** 系统 SHALL 拒绝导入并列出缺少的关键列

### Requirement: 支付账单导入必须经过确认
系统 SHALL 显示候选账单预览，允许用户选择行和修改分类，且 MUST 不自动保存未确认数据。

#### Scenario: 未知分类回退
- **WHEN** 系统无法从交易描述匹配 active 分类
- **THEN** 系统 SHALL 使用对应类型的“其他”分类或第一个 active 分类
- **AND** SHALL 在预览中标记需要用户检查

#### Scenario: 确认导入
- **WHEN** 用户确认选中的候选项
- **THEN** 系统 SHALL 本地写入候选账单、跳过重复项并显示汇总
