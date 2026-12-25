# EmbManagementSpring — 设备借用与作业批改平台（后端）

浙江工商大学物联网课程教学平台的 Spring Boot 后端（本科毕业设计）。配套前端位于仓库根目录的 `mini/vue-element-plus-admin`。

A Spring Boot backend for an IoT-course teaching platform (undergraduate capstone): equipment borrowing, group homework
with collaborative editing, grading, an excellent-work showcase, and Excel / PDF exports. English summary at the end.

## 功能

- **器材管理与借用**：器材目录、借用申请与审批、归还（`/zjgsEmb/EquipMent`）
- **班级与学生管理**：Excel 批量导入 / 导出学生与分组（Apache POI；`/zjgsEmb/TeacherClass`、`/zjgsEmb/TeacherManageStu`、`/zjgsEmb/TeacherImGro`、`/downloadExcel`）
- **作业**：教师布置与批改，小组协同编辑作业文档，作业导出为 PDF（html2pdf；`/zjgsEmb/TeacherWork`、`/zjgsEmb/Stu`）
- **优秀作业展示**：按年份与课程类型筛选（`/zjgsEmb/GreatWork`）
- **文件与视频**：图片、项目视频、资料压缩包存储在 MinIO；大文件由 MinIO SDK 自动分片（multipart）上传（`/upload`）
- **账户**：登录、注册、验证码、按角色（教师 / 学生）拦截（`/Usr`）

## 技术栈

Java 17 · Spring Boot 2.7 · MyBatis-Plus · MySQL · **Redis** · MinIO · Apache POI · iText html2pdf · Swagger · Kaptcha

## Redis 的使用（2026-09 升级）

| 用途 | 实现 | 说明 |
|---|---|---|
| 协同编辑锁 | `RedisLockService`：`SET key token NX PX 30s` 加锁，Lua 脚本校验持有者后释放 | 锁粒度为单份作业（`emb:lock:group-work:{workId}`）。取代原先整个进程共用的 `ReentrantReadWriteLock`（所有小组互相阻塞、无法跨实例）。TTL 保证持锁进程崩溃后自动释放 |
| 热点数据缓存 | Spring Cache + `RedisCacheManager`（JSON 序列化，键前缀 `emb:cache:`） | 缓存器材目录（5 分钟）与优秀作业展示（30 分钟）；所有写操作都会清空对应缓存。Redis 不可用时自动回退到数据库，不影响请求 |

同一次升级修复的问题：

- 作业编辑 / 读取的权限校验误用 `selectById(queryWrapper)`，改为 `selectOne`
- 未配置 STOMP 消息代理时，作业保存后推送通知会抛出空指针；现改为可选注入并判空
- 跨域白名单改为配置项 `CORS_ALLOWED_ORIGINS`，代码中不再写死服务器 IP；所有密钥改由环境变量提供

## 配置与运行

所有密钥与主机地址都来自环境变量，见 [`.env.example`](.env.example)。本地开发可把个人配置放在
`src/main/resources/application-local.yml`（已加入 `.gitignore`，默认激活 `local` 配置）。

```bash
# 1. 启动依赖（示例：Docker 运行 Redis）
docker run -d --name emb-redis -p 6379:6379 redis:7-alpine

# 2. 设置环境变量（或使用 application-local.yml）
export DB_URL='jdbc:mysql://localhost:3306/emb?useSSL=false&serverTimezone=Asia/Shanghai'
export DB_USERNAME=root DB_PASSWORD=... MINIO_ENDPOINT=http://localhost:9000/ MINIO_ACCESS_KEY=... MINIO_SECRET_KEY=...

# 3. 运行（Java 17）
./mvnw spring-boot:run
```

服务默认端口 `8090`，Swagger 文档随应用启动。

## English summary

- **What it is:** the backend of a teaching platform for an IoT course: equipment borrowing with approval, class and
  group management with Excel import/export, homework assignment and grading, collaborative group editing, PDF export,
  a showcase of excellent work, and media storage in MinIO.
- **Redis (added 2026-09):**
  - a per-homework distributed edit lock (`SET NX PX` + Lua compare-and-delete), replacing a JVM-wide read/write lock;
  - a Redis-backed Spring Cache for the equipment catalog and the showcase, evicted on every write, falling back to
    MySQL if Redis is unavailable.
- **Configuration:** secrets come from environment variables (`.env.example`); local values go in the git-ignored
  `application-local.yml`.
