# LabFlow · 实验室设备共享平台

高级软件和数据库设计技术课程项目第一版。Java 后端、独立前端、设备预约、审批、借还、维修、权限管理和统计分析已实现。

配套文档：[三人分工](docs/三人分工.md) · [数据库设计与验收](docs/数据库设计与验收.md) · [真实性能测试报告](performance/results/性能测试报告.md)。

![桌面界面预览](docs/screenshots/desktop.jpg)

## 先运行看看

Windows 版交付包包含精简 Java 21 运行环境，无需使用电脑已有的 Java 8。

1. 完整解压项目 ZIP。
2. 双击项目根目录的 **start.bat**。
3. 等待窗口出现 `Started LabFlowApplication`。
4. 浏览器打开 **http://127.0.0.1:8080**。

演示环境自动进入系统管理员工作空间。右上角头像可切换学生、实验室管理员和系统管理员。登录页也支持以下体验账号：

| 账号 | 密码 | 权限 |
|---|---|---|
| admin | Labflow123! | 全部实验室、用户权限 |
| manager | Labflow123! | 电子创新实验室 |
| student | Labflow123! | 提交预约、查看自己的预约和借用 |

关闭运行窗口可停止服务。默认模式的数据保存在项目 `data/` 中，重启后保留。

## 两种运行模式

| 模式 | 用途 | 关系数据库 | 报告存储 | 数据库高级特性 |
|---|---|---|---|---|
| 默认演示模式 | 开箱查看界面、体验交互 | H2 文件数据库 | 本地 JSON 文件 | Java 事务实现等价业务流程；不执行 MySQL 存储过程/触发器 |
| mysql 课程模式 | 课程数据库验收与压测 | MySQL 8.4 | MongoDB | 实际调用存储过程、数据库函数，并执行触发器 |

**老师要求的 MySQL＋NoSQL、触发器、函数和存储过程，应使用课程模式演示。默认模式不能替代这些要求。**

## 启动课程模式

已安装 Docker Desktop 或 Docker Engine 时，在项目根目录运行：

```sh
docker compose up --build -d
```

访问 http://127.0.0.1:8080。首次初始化会导入 `database/01-schema.sql` 和 `02-routines.sql`，然后创建演示设备与账号。已有初始化数据卷不会自动重新执行 SQL；后续修改数据库结构时应编写增量迁移。

本项目已用本机独立 MySQL 8.4.13 和 MongoDB 8.0.4 实例实际验收。Docker Compose 文件已提供，但本机没有 Docker，未执行容器启动验证。

也可连接自行安装的 MySQL/MongoDB：

1. 创建 UTF-8 数据库 `labflow`，依次导入两个 SQL 文件；导入账号需要创建函数、触发器与存储过程的权限。
2. 为应用配置 `MYSQL_URL`、`MYSQL_USER`、`MYSQL_PASSWORD`、`MONGO_URI`。
3. 执行：

```sh
java -jar labflow.jar --spring.profiles.active=mysql
```

Windows 使用附带环境时，将 `java` 换为 `runtime\bin\java.exe`。MongoDB 报告集合为 `labflow.equipment_reports`。默认端口为 8080，可用 `--server.port=8081` 修改。

## 技术结构

- Java 21、Spring Boot 3.5.7、Spring JDBC：全部核心查询使用手写参数化 SQL。
- 前端采用独立 HTML / CSS / JavaScript，通过 JSON RESTful API 访问后端，无服务端页面模板；静态文件可独立部署，交付 JAR 同时打包前端以方便启动。
- MySQL：业务表、4 张预约分表、索引、事务、行锁、触发器、数据库函数和存储过程。
- MongoDB：不同设备类型的归还验收与维修报告。SQL outbox 负责可靠投递和幂等重试。
- 图片：服务端验证 PNG/JPEG，重新编码并生成缩略图；数据库保存路径和归属。
- k6：真实 HTTP 性能测试。JUnit：事务、权限、并发和维修联动集成测试。

```text
labflow/
├─ start.bat / start.sh       启动脚本
├─ labflow.jar               已构建的应用
├─ runtime/                  Windows 精简 Java 21 环境
├─ frontend/                 页面、样式、交互、原创 SVG 设备插画
├─ backend/                  Maven 工程与 JUnit 集成测试
├─ database/                 MySQL 建表及高级数据库对象
├─ performance/              数据校验、API 验收和 k6 脚本
│  └─ results/               原始测试结果和定量性能报告
├─ docs/                     数据库设计、三人分工、验收说明
├─ Dockerfile
└─ docker-compose.yml
```

## 已有页面与交互

- 工作台：设备状态、借用信息、最新动态。
- 设备资源：类别筛选、名称/型号搜索、状态筛选、后端分页、网格/列表切换、收藏、详情、添加/编辑、上传图片。
- 预约管理：申请、审批、驳回、取消、状态筛选、分页、CSV 导出。
- 借还记录：借出登记、逾期提示、归还验收、异常转维修。
- 维修管理：工单看板、开始处理、完成维修、查看报告。
- 数据统计：借用趋势、类别分布、设备排行、月份×类别及实验室×故障类型交叉分析、CSV 导出。
- 用户与权限：多角色配置与实验室管理范围。

按钮包含悬停上浮、颜色过渡、阴影、扫光与按下反馈。设备卡片和插画有轻微悬停动效，弹窗和消息提示有入场动画；系统开启“减少动态效果”时自动减弱动画。手机宽度使用折叠导航和两列卡片。

## 编译与测试

修改后端源码需要 JDK 21 和 Maven 3.9；附带 `runtime/` 仅用于运行，不包含编译器。

```sh
cd backend
mvn package
```

结果位于 `backend/target/labflow-1.0.0.jar`。将其复制为项目根目录 `labflow.jar` 即可使用启动脚本。`mvn package` 会执行 5 项集成测试。运行中的 JAR 在 Windows 上可能被锁定，更新前先停止对应应用。

独立开发前端时可用任意静态服务器提供 `frontend/`，并在加载 `app.js` 前设置 `window.LABFLOW_API='http://127.0.0.1:8080'`。后端默认允许本机 5173 端口跨域。直接编辑前端文件后，重新打包或将静态资源位置指向该目录，再刷新浏览器。

## 生成每表 10 万条数据

在已初始化的课程数据库上，停止应用后带参数启动：

```sh
java -jar labflow.jar --spring.profiles.active=mysql --app.generate-count=100000
```

生成器在四张分表分别插入 100000 条历史模拟预约，使用每批 1000 条的事务，并跳过已生成的连续批次。历史记录均为已完成状态，不占用当前设备。生成器运行完成会打印各分表真实条数。

Docker 方式可在 `app` 服务的 `command` 中加入 `--app.generate-count=100000`，再执行 `docker compose up -d app`。生成数据不重复打包进源码 ZIP，可用同一生成器重现。

## 性能测试与验收

安装 k6 后，在项目根目录运行：

```sh
k6 run -e REQUIRE_LARGE_DATA=true performance/load-test.js
python performance/smoke_api.py --require-large-data
```

`performance/results/` 已包含本次真实测试的 JSON、控制台输出、数据库对象核验与查询计划。测试会新增带 `QA-` 编号的验收设备和业务记录。大数据模式检查每个分表是否达到 100000 条；不能用小数据结果冒充大数据结果。

详细设计见 [数据库设计与验收](docs/数据库设计与验收.md)，分工见 [三人分工](docs/三人分工.md)，实测指标见 [性能测试报告](performance/results/性能测试报告.md)。

## 当前边界

这是一版可运行的课程项目。已实现单个 MySQL 实例内的物理分表，未实现跨多个数据库实例的分库；国产数据库/Deepin 迁移尚未验证。邮件提醒未加入。H2 模式使用本地报告文件，真实 MongoDB 功能在 mysql 模式运行。默认账号和快捷身份切换用于本地教学演示。

Windows 运行环境来自 Eclipse Temurin 21，其法律与许可证文件保留在 `runtime/legal/`。构建要求可参考 [Spring Boot 官方系统要求](https://docs.spring.io/spring-boot/3.5/system-requirements.html)。
