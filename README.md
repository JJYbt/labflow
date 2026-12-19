# LabFlow · 实验室设备共享平台

## 设备资料与标签

`equipment` 保存设备资料，每台设备通过 `category_id` 关联一个分类。`tag` 和 `equipment_tag` 支持为同一台设备设置多个标签。关联表使用设备 ID 和标签 ID 作为复合主键，防止重复添加同一个标签。

[查看建表 SQL](database/01-schema.sql) · [查看设备模块提交记录](https://github.com/JJYbt/labflow/commits/feat/a-equipment/)

## 用户权限、预约和借还

[运行 B 模块与查看验收说明](docs/b-booking.md)。
