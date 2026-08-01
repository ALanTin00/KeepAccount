## ADDED Requirements

### Requirement: 用户可以离线搜索账单
系统 SHALL 在本地数据库中按关键字搜索账单备注和分类显示名，且搜索过程 MUST 不访问网络。

#### Scenario: 按备注搜索
- **WHEN** 用户输入非空关键字并执行搜索
- **THEN** 系统 SHALL 显示备注包含该关键字的账单
- **AND** 结果 SHALL 按发生时间和 ID 倒序排列

#### Scenario: 无匹配结果
- **WHEN** 搜索条件没有匹配账单
- **THEN** 系统 SHALL 显示统一空状态而不是空白页面

### Requirement: 用户可以组合筛选搜索结果
系统 SHALL 支持类型、分类、最小金额、最大金额、开始日期和结束日期的可选组合筛选。

#### Scenario: 应用多个筛选条件
- **WHEN** 用户同时选择支出类型、一个分类和日期范围
- **THEN** 系统 SHALL 只显示同时满足全部条件的账单

#### Scenario: 金额范围无效
- **WHEN** 最小金额大于最大金额
- **THEN** 系统 SHALL 阻止搜索并显示可读校验错误

### Requirement: 搜索结果支持打开账单
搜索结果 SHALL 复用现有账单行样式，并允许用户进入现有编辑和删除流程。

#### Scenario: 打开搜索结果
- **WHEN** 用户点击一条搜索结果
- **THEN** 系统 SHALL 显示该账单详情并提供编辑和删除操作
