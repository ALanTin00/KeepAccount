## ADDED Requirements

### Requirement: 用户可以管理常用账单模板
系统 SHALL 允许用户创建、编辑、排序和删除包含名称、类型、分类、可选金额及备注的本地模板。

#### Scenario: 创建模板
- **WHEN** 用户填写有效模板名称和 active 分类并确认
- **THEN** 系统 SHALL 保存模板并显示在模板列表

#### Scenario: 模板分类被停用
- **WHEN** 模板引用的分类被停用
- **THEN** 模板 SHALL 保留但 SHALL 标记为不可直接使用，直到用户更换分类

### Requirement: 模板只预填账单而不自动保存
用户 SHALL 可以从模板列表一键打开新增账单页，系统 MUST 要求用户确认后才能写入账单。

#### Scenario: 套用模板
- **WHEN** 用户点击一个有效模板
- **THEN** 系统 SHALL 使用模板类型、分类、金额和备注预填新增账单页
- **AND** 日期 SHALL 默认为当天
