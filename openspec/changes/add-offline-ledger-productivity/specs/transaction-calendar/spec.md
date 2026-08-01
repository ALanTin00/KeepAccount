## ADDED Requirements

### Requirement: 用户可以按月查看收支日历
系统 SHALL 在日历中显示选中月份每天的支出、收入和结余摘要。

#### Scenario: 打开有账单的月份
- **WHEN** 用户打开收支日历并选择一个有账单的月份
- **THEN** 每个有账单日期 SHALL 显示可读的收支提示
- **AND** 页面 SHALL 显示该月支出、收入和结余汇总

#### Scenario: 切换月份
- **WHEN** 用户切换到上月或下月
- **THEN** 系统 SHALL 从本地数据库加载对应月份并更新日历

### Requirement: 用户可以查看某日账单
系统 SHALL 在用户选择日期后显示当天账单列表，并允许打开现有账单详情。

#### Scenario: 选择有账单的日期
- **WHEN** 用户点击有账单的日期
- **THEN** 系统 SHALL 显示当天账单并按时间倒序排列

#### Scenario: 选择空日期
- **WHEN** 用户点击没有账单的日期
- **THEN** 系统 SHALL 显示统一空状态和新增账单入口
