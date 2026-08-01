## ADDED Requirements

### Requirement: 系统在本地解析自然语言账单
系统 SHALL 在设备内从中文文本中提取金额、日期、类型、分类和备注，且 MUST 不调用网络或在线模型。该能力 SHALL 作为可复用的内部能力保留，并 SHALL NOT 提供独立页面或设置入口。

#### Scenario: 解析完整支出文本
- **WHEN** 本地调用方提交“昨天午饭花了32元”执行解析
- **THEN** 系统 SHALL 生成金额 32 元、昨天日期和支出类型的候选账单
- **AND** SHALL 尝试匹配餐饮分类

#### Scenario: 解析收入文本
- **WHEN** 文本包含工资、奖金、到账或收入语义
- **THEN** 系统 SHALL 生成收入类型候选账单并匹配收入分类

#### Scenario: 缺少金额
- **WHEN** 文本中没有可识别的正金额
- **THEN** 系统 SHALL 显示校验错误且不打开保存流程

### Requirement: 智能解析结果必须可编辑确认
解析结果 SHALL 进入现有新增账单页，用户 MUST 能修改所有字段并确认保存。

#### Scenario: 存在不确定字段
- **WHEN** 日期或分类只能使用默认值
- **THEN** 系统 SHALL 向用户显示需要检查的提示
- **AND** SHALL 不自动保存账单
