## ADDED Requirements

### Requirement: 用户可以导出 CSV 和 XLSX
系统 SHALL 通过 Android 文件选择器将全部或指定日期范围的账单导出为 CSV 或 XLSX，文件处理 MUST 完全在本地完成。

#### Scenario: 导出 CSV
- **WHEN** 用户选择 CSV 并确认保存位置
- **THEN** 系统 SHALL 写出包含类型、分类、金额、日期、时间和备注的 UTF-8 CSV

#### Scenario: 导出 XLSX
- **WHEN** 用户选择 XLSX 并确认保存位置
- **THEN** 系统 SHALL 写出可由常见 Excel 软件打开的单工作表文件

#### Scenario: 用户取消导出
- **WHEN** 用户取消系统文件选择器
- **THEN** 系统 SHALL 不写入文件且保持当前数据不变

### Requirement: 用户可以预览并导入表格账单
系统 SHALL 解析本 App schema 的 CSV 和 XLSX，校验每行必填字段，并在写入数据库前显示候选预览。

#### Scenario: 导入有效文件
- **WHEN** 用户选择有效表格文件
- **THEN** 系统 SHALL 显示有效行、无效行和错误原因
- **AND** 只有用户确认的有效行 SHALL 被导入

#### Scenario: 文件格式不支持
- **WHEN** 文件不是支持的 CSV 或 XLSX schema
- **THEN** 系统 SHALL 拒绝导入并显示格式错误

#### Scenario: 重复账单
- **WHEN** 候选账单与本地已有账单内容重复
- **THEN** 系统 SHALL 跳过重复项并报告数量
