## MODIFIED Requirements

### Requirement: 本地账单数据导出
The app SHALL 允许用户在设置页将当前本地账单、分类和模板导出为可验证的备份文件，并 MUST 在完整写入和回读校验成功前保留上一份正式备份。

#### Scenario: 用户生成数据库数据
- **WHEN** 用户点击“生成数据库数据”
- **THEN** App SHALL 在后台读取 Room 中的全部账单、分类和模板
- **AND** App SHALL 使用固定批次将数据写入同目录临时文件
- **AND** App SHALL 在文件同步及回读校验成功后原子替换正式备份文件
- **AND** App SHALL 显示导出的账单数量和校验成功状态

#### Scenario: 导出文件包含完整性元数据
- **WHEN** version 3 备份文件写入完成
- **THEN** 文件 SHALL 包含版本号、导出时间、账单数量、分类数量、模板数量和 SHA-256 摘要
- **AND** 摘要 SHALL 覆盖全部业务字段及其稳定顺序

#### Scenario: 导出期间失败
- **WHEN** 临时文件写入、同步、校验或原子替换任一步失败
- **THEN** App SHALL 报告导出失败
- **AND** App MUST NOT 用不完整文件替换上一份正式备份

#### Scenario: 大量账单导出
- **WHEN** 本地包含至少 20,000 条账单
- **THEN** App SHALL 分页读取并流式写入文件
- **AND** App MUST NOT 构建包含全部账单的 JSON 对象树或完整 JSON 字符串

#### Scenario: 没有账单时生成备份
- **WHEN** 本地 Room 数据库没有账单记录
- **THEN** App SHALL 生成数量为零且摘要有效的合法备份

### Requirement: 本地账单数据导入
The app SHALL 在写数据库前验证备份快照，并 MUST 在单一 Room transaction 内恢复分类、模板和账单。

#### Scenario: 导入有效 version 3 备份
- **WHEN** 用户读取有效 version 3 备份
- **THEN** App SHALL 先创建固定私有快照并完成结构、字段、数量和 SHA-256 校验
- **AND** App SHALL 在单一 Room transaction 中按分类、模板、账单顺序恢复
- **AND** App SHALL 分批插入账单并跳过本地或备份内的重复项

#### Scenario: 备份文件不存在或格式错误
- **WHEN** 正式备份不存在、JSON 被截断或必要字段无效
- **THEN** App SHALL NOT 修改 Room 数据库
- **AND** App SHALL 显示明确失败原因

#### Scenario: 数量或摘要不一致
- **WHEN** 实际解析数量与声明数量不同或重算 SHA-256 与文件摘要不同
- **THEN** App MUST 拒绝恢复
- **AND** App MUST NOT 修改任何分类、模板或账单

#### Scenario: 恢复事务中途失败
- **WHEN** 分类、模板或任一账单批次写入失败
- **THEN** App SHALL 回滚本次恢复产生的全部数据库修改
- **AND** 恢复前的本地数据 SHALL 保持不变

#### Scenario: 导入结果数量核对
- **WHEN** 恢复 transaction 成功提交
- **THEN** `导入账单数量 + 重复账单数量` SHALL 等于已验证的备份账单数量
- **AND** App SHALL 显示备份总数、导入数、重复数和完整性校验状态

#### Scenario: 导入旧版备份
- **WHEN** 用户读取合法 version 1 或 version 2 备份
- **THEN** App SHALL 兼容恢复旧字段
- **AND** App SHALL 在单一 Room transaction 中提交恢复数据

### Requirement: 本地迁移流程提示
The app SHALL 在换机页面显示备份位置、操作状态和可核对的迁移结果。

#### Scenario: 设置页显示备份目录
- **WHEN** 用户打开换机页面
- **THEN** App SHALL 显示 App 专属外部备份目录和固定文件名
- **AND** App SHALL 说明只有显示“完整性校验通过”的正式文件才应复制到新手机

#### Scenario: 导入成功
- **WHEN** 备份恢复成功
- **THEN** App SHALL 显示备份账单总数、实际导入数量、重复跳过数量及完整性校验结果
- **AND** 明细页和统计页 SHALL 立即基于恢复后的本地数据刷新

### Requirement: 离线备份恢复
The app SHALL 在无网络环境下完成原子备份、完整性校验和事务恢复。

#### Scenario: 无网络时处理大备份
- **WHEN** 设备没有网络且用户导出或导入大量账单
- **THEN** App SHALL 仅使用本地 Room、App 专属目录和 App 私有 cache 完成操作
- **AND** App SHALL NOT 请求网络、全盘文件或额外存储权限

#### Scenario: 用户重复点击操作
- **WHEN** 备份或恢复正在执行
- **THEN** App SHALL 阻止再次启动相同或冲突的数据操作
