# LabFlow · 实验室设备共享平台

项目沿用 Spring Boot、Spring JDBC 和原生 HTML、CSS、JavaScript，包含登录、工作台、设备、预约、借还、维修、统计和用户权限。

## 本地开发与手动启动

本项目采用前后端与数据库分别手动启动的方式运行，在本地安装 JDK 25（含 `jwebserver`）、Maven 以及 MySQL 8.4（可通过 Docker Desktop 运行，或使用本机已有实例）。

| 服务 | 地址 | 启动方式 |
|---|---|---|
| MySQL 8.4 | `127.0.0.1:3307` | 通过 `docker compose` 启动数据库容器，或连接已有 MySQL 8.4（库名 `labflow_modular`） |
| 后端 | http://127.0.0.1:8081/api/meta | Maven 启动 Spring Boot，修改 Java 代码后重启后端终端 |
| 前端 | http://127.0.0.1:5173 | `jwebserver` 直接提供 `frontend/` 下的 HTML、CSS、JS，修改后刷新浏览器即可 |

### 启动步骤

以下命令默认在项目根目录执行，数据库、后端、前端可分别独立启停。

**1. 启动数据库（MySQL 8.4）**

先启动 Docker Desktop，再启动 MySQL 容器并等待初始化就绪：

```powershell
docker compose up -d --wait mysql
```

如果使用本机或外部已有的 MySQL 8.4 实例，可跳过此步，先按 [MySQL 连接与初始化](#mysql-连接与初始化) 完成建库初始化，再在启动后端前配置 `MYSQL_URL`、`MYSQL_USER`、`MYSQL_PASSWORD` 环境变量。

**2. 启动后端（终端一）**

```powershell
mvn -f backend/pom.xml spring-boot:run
```

也可进入 `backend` 目录后执行 `mvn spring-boot:run`，或在 IDE 中直接运行 `LabFlowApplication`。后端已默认在开发模式关闭内置静态资源映射，并自动将上传文件目录解析为项目根目录下的 `data/uploads/`，无需额外设置 `APP_DATA_DIR` 或命令行参数。

**3. 启动前端（终端二）**

```powershell
cd frontend
jwebserver -b 127.0.0.1 -p 5173 -o none
```

等待后端 Spring Boot 启动完成后，在浏览器打开 [开发页面](http://127.0.0.1:5173)。

**停止服务**：在后端、前端各自终端按 `Ctrl+C` 停止；如需停止 MySQL 容器，在项目根目录执行 `docker compose stop mysql`。

浏览器通过 HTTP 请求后端的 `/api/`，上传图片从后端的 `/uploads/` 读取。只有后端连接数据库。本地上传文件默认保存在 `data/uploads/`。

### 账号与数据初始化

点击登录页的“注册学生账号”，填写账号、姓名及两次密码，注册成功后使用新账号登录。自助注册接口 `POST /api/auth/register` 仅创建学生，不分配实验室管理权限。管理员角色只能由系统管理员分配。

登录统一使用账号和密码。服务端从 MySQL 读取 BCrypt 哈希进行验证，每次请求重新查询角色和实验室归属。退出后令牌失效，切换身份需要重新登录。登录页不展示演示账号，不提供快捷登录。

- **已有数据库**　直接按上面的命令启动。目录已改为 `labflow`。Compose 项目名保留 `labflow-modular`，继续使用原数据卷和 `labflow_modular` 数据库，避免重建或覆盖现有数据。
- **新建正式库**　执行建表脚本后，在首次启动后端前通过环境变量 `INITIAL_ADMIN_PASSWORD` 提供初始密码（至少 12 个字符，最多 72 个 UTF-8 字节）。只初始化角色和 `admin`。启动后移除该环境变量。在系统管理员工作台添加实验室和设备分类后即可添加设备。在“用户与权限”中为老师分配实验室。可选标签通过 SQL 维护。
- **独立教学库** 默认关闭样例初始化。8 个教学账号、初始密码和管理范围见[演示账号](docs/演示账号.md)。正式部署请使用独立数据库和独立密码，并配置 HTTPS。

## 角色和业务操作

登录后默认显示工作台。点击头像查看当前账号和角色，选择退出后可重新登录。页面可见且未打开弹窗时，每 8 秒同步工作台、借还或预约页面，切回窗口时立即检查更新。

- **系统管理员工作台** 可直接添加实验室、设备分类及设备。借用概况用两行表格分别统计逾期未还和未到期的当前借用，点击数量查看明细。预约管理和借还记录各以一张分页表展示全部实验室的数据，借还记录包含已归还的历史记录。
- **设备资源** 按实验室、分类、名称和型号分组，卡片显示当前可用台数 / 总台数。点击编号列表可选择单台预约。汇总卡按实际设备计数，学生可查看全部、可预约、维护中三类明细，系统管理员还可查看正在使用的设备。实验室管理员在设备资源页按编号查看本实验室每台设备的状态、借用人和应还时间，支持搜索、状态筛选和详情查看。接口根据会话限制实验室范围。
- **预约** 本人对同一台设备的待审批、已批准或借用中记录不能与新申请重叠。相邻时段可以首尾相接，取消或驳回后可以重新申请。其他人的待审批申请不影响提交，重叠时段只能批准一份。改约成功后原记录取消，新申请需要重新审批。改约失败时保留原记录。
- **领取设备** 审批通过后，工作台显示“待借出”。系统保留预约时段，其他不冲突的时段仍可预约。管理员登记借出后，设备才进入“当前借用”。预约结束后不能再办理该次借出。
- **借还** 未逾期可自助归还本人设备，到期前可调整应还时间，受预约冲突和总时长 7 天限制。逾期未还记录在预约列表显示红色“已逾期”，仍归入借出中。逾期后仅对应实验室管理员能确认归还，系统管理员身份本身不授予跨实验室逾期验收权限。
- **维修** 学生提交工单后由所属实验室管理员通过并检修。借出中的设备先归还。管理员建单或异常归还会暂停预约，维修验收通过后恢复可用。
- **提醒** 在到期前 24 小时和逾期后分别提醒。最近动态按角色展示，包含近 30 天最多 100 条预约的最新状态和最近 20 张工单。提醒随工作台数据同步。点击记录或消息标为已读，“知道了”清空当前提醒。已读状态按账号及角色保存在本浏览器，换浏览器或清除站点数据会重新显示。
- **统计** 点击近六个月任意柱形或交叉表表头，按北京时间和实际借出月份查看分类占比、热门设备、涉及台数、归还与逾期情况和逐笔记录。发生逾期包括超期后已归还的记录。故障分析保留累计口径。

### 演示库存与图片

显式初始化教学库时，`CatalogSeed` 在原始样例库中补充 2 个实验室、4 个管理员和 15 台设备。标准演示库共 27 台设备。设备配置为演示数据，图片为示意。

- 机器狗使用 [Unitree Go2 of Salvamont close up](https://commons.wikimedia.org/wiki/File:Unitree_Go2_of_Salvamont_close_up.jpg)，作者 HotNews Romania – Adi Iacob、Ovidiu Popica，按 [CC BY 3.0](https://creativecommons.org/licenses/by/3.0/) 使用。
- 云服务器使用 [Unsplash 机房照片](https://images.unsplash.com/photo-1558494949-ef010cbdcc31?w=900&q=85)。

## MySQL 连接与初始化

| 配置 | 本地开发默认值 |
|---|---|
| 用户名 | `labflow` |
| 密码 | `labflow_modular_dev_password` |
| JDBC 地址 | `jdbc:mysql://127.0.0.1:3307/labflow_modular?characterEncoding=UTF-8&connectionTimeZone=Asia/Shanghai&rewriteBatchedStatements=true` |
| MySQL 持久卷 | `labflow-modular_mysql-data` |
| 设备报告 | `equipment_report` 表 |

默认密码只用于本机开发。使用已有 MySQL 实例时，无需启动 Docker Compose 中的 MySQL 服务，只需在启动后端前设置 `MYSQL_URL`、`MYSQL_USER`、`MYSQL_PASSWORD`。使用其他库名时也要调整 SQL 中的 `CREATE DATABASE` 和 `USE` 语句。

Docker 首次初始化空数据卷时自动执行 [database/mysql](database/mysql) 中的 SQL。手动建库时使用有建库、建表、视图、触发器及例程权限的账号，在支持 `DELIMITER` 的 MySQL 客户端中按文件名从 `00` 到 `25` 依次执行。业务账号需有对应库的读写权限。

| 文件编号 | 创建的对象 |
|---|---|
| `00` | 数据库 `labflow_modular`，字符集 utf8mb4 |
| `01–10` | 实验室、角色、用户、用户角色、分类、标签、设备、设备标签、附件、ID 序列 |
| `11–14` | 四张预约分表 `reservation_0` 到 `reservation_3` |
| `15–17` | 预约草案、审批记录、状态审计 |
| `18–21` | 借还、维修工单、活动、设备报告 |
| `22–25` | 预约合并视图、函数、触发器、审批存储过程 |

已有数据卷启动时不会重复执行初始化脚本。若沿用缺少 `equipment_report` 的旧 MySQL 项目库，先备份并检查表结构，再补执行 [21-equipment-report.sql](database/mysql/21-equipment-report.sql)。历史 SQLite 脚本和 `data/labflow.sqlite3` 保留供查阅，启动时不会读取或同步旧文件。

## 测试

`mvn -f backend/pom.xml test` 使用独立的 H2 内存库（MySQL 兼容模式），不会访问本地业务库。审批、借还和维修在事务内先锁定设备行。MySQL 触发器负责记录预约状态变化。在教学测试库中使用 `performance/smoke_api.py` 验证真实接口会新增设备、预约和维修记录，建议专门准备测试库。

## 开发目录

| 模块 | 前端页面目录 | Java 业务包 |
|---|---|---|
| 登录与账号 | `auth/` | `auth` |
| 工作台 | `overview/` | `overview` |
| 设备资源 | `devices/` | `device` |
| 预约申请和审批 | `reservations/` | `reservation` |
| 借还 | `loans/` | `loan` |
| 维修和报告展示 | `maintenance/` | `maintenance`、`report` |
| 数据统计 | `statistics/` | `statistics` |
| 用户和角色 | `users/` | `user` |

前端从 `frontend/src/main.js` 启动。页面入口是 `frontend/src/pages/<页面>/index.js`，专属组件在各自的 `components/`，例如 [设备卡片](frontend/src/pages/devices/components/device-card.js)和[预约弹窗](frontend/src/pages/reservations/components/booking-dialog.js)。共享导航、弹窗、徽标和提示位于 `frontend/src/components/`。

Java 源码从 `backend/src/main/java/com/labflow/` 按业务包进入。`database` 提供首次建账、可选教学数据初始化、JDBC 和预约分表路由，`upload` 负责图片，`config` 与 `error` 管理公共配置和错误响应。集成测试位于 `backend/src/test/java/com/labflow/integration/`。使用外部静态服务器开发前端时，可在加载 `main.js` 前设置 `window.LABFLOW_API = 'http://127.0.0.1:8081'`。后端默认允许本机 5173 端口跨域。

验收脚本位于 `performance/`，包括 HTTP 冒烟验证、k6 压测和 MySQL 分表核对。可参考[三人分工](docs/三人分工.md)定位代码。
