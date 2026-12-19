# 用户与角色表验收

从仓库根目录运行以下命令。使用项目的 JDK 25 和 H2 2.3.232，将 `$h2Jar` 指向本机的 H2 JAR 文件。

```powershell
$h2Jar = 'C:\path\to\h2-2.3.232.jar'
java --class-path $h2Jar database/tests/UserSchemaSmoke.java
```

验收程序在 H2 的 MySQL 兼容模式下加载 `database/00-users-and-labs.sql`，创建一次性内存数据库。通过时输出 `PASS: all 9 user and role schema checks`。用例覆盖多个角色、共享角色和实验室、可空的管理范围、用户名和角色分配去重，以及实验室、用户和角色的外键约束。
