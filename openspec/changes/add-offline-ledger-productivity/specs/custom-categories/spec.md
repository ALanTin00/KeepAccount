## ADDED Requirements

### Requirement: 系统持久化内置和自定义分类
系统 SHALL 在 Room 中保存分类，并在数据库升级时以原 ID 创建现有 14 个支出分类和 5 个收入分类。

#### Scenario: 升级已有数据库
- **WHEN** version 3 数据库升级到新版本
- **THEN** 系统 SHALL 保留全部历史账单
- **AND** SHALL 创建与历史分类 ID 对应的内置分类记录

### Requirement: 用户可以管理自定义分类
用户 SHALL 可以新增、重命名、排序、停用和重新启用自定义分类，并为分类选择一个可用图标槽位。

#### Scenario: 新增自定义分类
- **WHEN** 用户输入有效名称、选择收支类型和图标并确认
- **THEN** 系统 SHALL 保存分类并立即在新增账单分类列表中显示

#### Scenario: 分类名称重复
- **WHEN** 同一收支类型下已存在相同的 active 分类名称
- **THEN** 系统 SHALL 阻止保存并显示重复名称错误

#### Scenario: 停用已使用分类
- **WHEN** 用户停用已被账单引用的分类
- **THEN** 系统 SHALL 从新增账单选择器隐藏该分类
- **AND** 历史账单 SHALL 继续显示原分类名称和图标

### Requirement: 分类操作保持安全边界
系统 MUST 保证每种可记账类型至少有一个 active 分类，并且 MUST 不允许物理删除已被账单或模板引用的分类。

#### Scenario: 停用最后一个分类
- **WHEN** 用户尝试停用某类型最后一个 active 分类
- **THEN** 系统 SHALL 拒绝操作并说明原因

#### Scenario: 删除未使用自定义分类
- **WHEN** 用户删除一个未被任何账单或模板引用的自定义分类
- **THEN** 系统 SHALL 从数据库物理删除该分类
