## ADDED Requirements

### Requirement: App 提供离线桌面小组件
系统 SHALL 提供 Android AppWidget，包含快速支出、快速收入和常用模板三个入口，并 MUST 不依赖网络数据。

#### Scenario: 点击快速支出
- **WHEN** 用户点击小组件的支出入口
- **THEN** 系统 SHALL 打开预选支出类型的新增账单页

#### Scenario: 点击模板入口
- **WHEN** 用户点击小组件的模板入口
- **THEN** 系统 SHALL 打开本地模板选择页

### Requirement: App 提供应用快捷方式
系统 SHALL 发布快速支出、快速收入和常用模板的应用快捷方式。

#### Scenario: 使用快捷方式
- **WHEN** 用户从 Launcher 选择一个快捷方式
- **THEN** 系统 SHALL 路由到对应的离线页面

### Requirement: 快速入口保持确认流程
所有小组件和快捷方式 MUST 只打开预填页面，不得直接创建账单。

#### Scenario: 取消快速记账
- **WHEN** 用户从快速入口打开新增账单后返回
- **THEN** 系统 SHALL 不保存任何账单
