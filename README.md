# NoteHub

基于 Spring Boot + Vue 3 的 AI 智能知识库与问答系统。支持文档上传解析、pgvector 语义检索，以及带引用溯源的 RAG 问答。

## 功能概览

- 用户注册登录（JWT 鉴权）
- 知识库与文档管理（上传、解析、切片）
- 文本向量化（智谱 embedding-3）与语义检索（PostgreSQL + pgvector）
- RAG 问答（多轮会话、引用来源、历史消息）
- 角色权限控制（管理员 / 普通用户）
- Web 前端界面（Vue 3 + Element Plus）

## 技术栈

| 层 | 技术 |
|---|---|
| 后端 | Spring Boot 4.1、Java 17、MyBatis-Plus、Spring Security + JJWT |
| 数据库 | PostgreSQL 15 + pgvector（向量检索） |
| AI | 智谱 GLM：`embedding-3`（1024 维嵌入）、`glm-4-flash`（对话） |
| 前端 | Vue 3、TypeScript、Vite 6、Element Plus、Pinia、Vue Router、Axios |

## 目录结构

```
D:\NoteHub\
├── NoteHub\              # 后端（Spring Boot）
│   ├── docs\sql\         # 数据库初始化与变更脚本
│   └── src\main\resources\application.properties
└── NoteHub-frontend\     # 前端（Vue 3）
```

两个目录是**独立 Git 仓库**，各自推送到：
- 后端：`https://github.com/dlbsg/NoteHub`
- 前端：`https://github.com/dlbsg/NoteHub-frontend`

---

## 一、环境要求

| 软件 | 版本 | 说明 |
|---|---|---|
| JDK | 17+ | 后端编译运行 |
| PostgreSQL | 15+ | 数据库，需安装 **pgvector 扩展包** |
| Node.js | 18+（实测 22） | 前端构建运行 |
| npm | 随 Node 安装 | 前端包管理 |

### pgvector 扩展安装

`document_chunk.embedding` 列使用 `vector(1024)` 类型，依赖 pgvector 扩展。若数据库未安装：

- **Windows**：从 [pgvector 官方 releases](https://github.com/pgvector/pgvector/releases) 下载对应 PostgreSQL 版本的预编译包，解压后将 `vector.dll`、`vector.control`、`vector--*.sql` 等文件分别复制到 PostgreSQL 安装目录的 `lib\`、`share\extension\` 下，**重启 PostgreSQL 服务**。
- **Linux**：`apt install postgresql-15-pgvector`（版本号按实际调整）。
- **验证**：连接数据库执行 `CREATE EXTENSION IF NOT EXISTS vector;` 不报错即安装成功。

---

## 二、数据库初始化

先创建一个空数据库（例如 `NoteHub`），然后**按顺序**执行以下脚本（都在后端 `docs/sql/` 目录）：

| 顺序 | 脚本 | 作用 | 是否必须 |
|---|---|---|---|
| 1 | `init_schema.sql` | 创建全部 8 张表、约束、外键、pgvector 向量索引 | ✅ 全新库必须 |
| 2 | `init_roles.sql` | 插入 `admin`/`user` 两个角色，并给 admin 用户授权 | ✅ 必须 |
| 3 | `reset_admin_password.sql` | 把 admin 密码重置为已知值 | 按需 |

执行方式（任选其一）：

```bash
# psql 方式
PGPASSWORD=你的密码 psql -h localhost -U postgres -d NoteHub -f docs/sql/init_schema.sql
PGPASSWORD=你的密码 psql -h localhost -U postgres -d NoteHub -f docs/sql/init_roles.sql
```

或用 Navicat 连接 `NoteHub` 库后直接执行 SQL 文件。

> **注意**
> - `init_schema.sql` 只适用于**空库首次部署**，脚本不含 `IF NOT EXISTS`，重复执行会报"表已存在"。
> - `init_roles.sql`、`reset_admin_password.sql` 是幂等的，可重复执行。
> - 已有旧库（阶段三遗留 `text` 类型 embedding 列）不要执行 `init_schema.sql`，改用 `init_pgvector.sql` 做增量升级。
> - `reset_admin_password.sql` 会把 admin 密码重置为脚本注释里写明的明文值，**登录后请立即改掉**。

---

## 三、环境变量配置

后端通过环境变量注入敏感配置，在启动前设置：

| 变量 | 说明 | 默认值 |
|---|---|---|
| `DB_PASSWORD` | PostgreSQL 密码 | 无（**必填**） |
| `ZHIPU_API_KEY` | 智谱 API Key（`id.secret` 格式） | 空（无此 Key 向量化/问答不可用） |
| `JWT_SECRET` | JWT 签名密钥 | 有开发默认值，**生产必须改** |
| `JWT_EXPIRATION` | Token 有效期（毫秒） | `86400000`（24 小时） |
| `STORAGE_ROOT` | 上传文件存储目录 | `./uploads` |
| `MAX_FILE_SIZE` | 上传大小上限（字节） | `20971520`（20MB） |
| `SEARCH_MIN_SCORE` | 语义检索相似度阈值 | `0.0`（不过滤） |
| `RAG_TOP_K` | RAG 检索切片数 | `5` |
| `RAG_HISTORY_LIMIT` | RAG 历史消息条数 | `10` |
| `ZHIPU_LLM_MODEL` | 对话模型名 | `glm-4-flash` |

> 智谱 Key 形如 `xxxxxxxx.xxxxxxxx`，应用在调用时会自动用 secret 签发 HS256 JWT 鉴权，不要手动改造成 Bearer Token。

Windows PowerShell 临时设置示例：

```powershell
$env:DB_PASSWORD = "你的数据库密码"
$env:ZHIPU_API_KEY = "你的智谱Key"
$env:JWT_SECRET = "换成你自己的随机强密钥"
```

---

## 四、启动应用

### 后端

项目自带 Gradle Wrapper，无需单独安装 Gradle。在 `NoteHub` 目录执行：

```bash
./gradlew bootRun          # Linux / macOS
gradlew.bat bootRun        # Windows CMD
```

默认监听 `http://localhost:8080`。

Windows PowerShell 下若需指定环境变量，用：

```powershell
$env:DB_PASSWORD = "123456"
$env:ZHIPU_API_KEY = "你的智谱Key"
.\gradlew.bat bootRun
```

打包运行：

```bash
./gradlew build                              # 构建（含测试）
java -jar build\libs\NoteHub-0.0.1-SNAPSHOT.jar
```

### 前端

在 `NoteHub-frontend` 目录执行：

```bash
npm install
npm run dev
```

默认监听 `http://localhost:5173`，浏览器打开即可。前端 API 地址默认指向 `http://localhost:8080`，如后端不在本机，用 `VITE_API_BASE_URL` 覆盖：

```bash
# Linux / macOS
VITE_API_BASE_URL=http://服务器IP:8080 npm run dev
# Windows PowerShell
$env:VITE_API_BASE_URL = "http://服务器IP:8080"; npm run dev
```

生产构建：

```bash
npm run build     # 产物在 dist\ 目录，部署到任意静态服务器
```

> **跨域**：后端已配置 CORS，默认放行 `localhost:5173`、`127.0.0.1:5173`、`5174`。若前端换端口或域名，需在后端 `config/CorsConfig.java` 中同步加上允许的来源。

---

## 五、验证部署

1. 浏览器打开前端 `http://localhost:5173`。
2. 注册一个新用户并登录（新用户自动获得 `user` 角色）。
3. 创建知识库 → 上传一个 TXT 文档（上传后自动解析、切片、向量化）。
4. 到「语义检索」页输入问题，能看到命中切片和相似度。
5. 到「AI 问答」页新建会话并提问，能看到带引用来源的回答。

后端接口冒烟测试（返回 `{"code":200,...}` 即正常）：

```bash
curl -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"你的用户名","password":"你的密码"}'
```

---

## 六、常见问题

**Q：上传文档后检索不到？**
A：确认已执行 `init_pgvector.sql`（或全新库的 `init_schema.sql`）且 pgvector 扩展已装；确认 `ZHIPU_API_KEY` 已设置，向量化失败只会记日志不中断上传。

**Q：登录报 401 或"令牌已过期或验证不正确"？**
A：检查 `ZHIPU_API_KEY` 是否有效（这是智谱接口鉴权，与登录无关）；登录 401 请检查用户名密码，或执行 `reset_admin_password.sql` 重置 admin。

**Q：普通用户访问角色管理接口 403？**
A：这是预期行为——`/api/roles` 等管理接口仅 `ADMIN` 角色可访问。

**Q：换了前端端口后接口全部跨域失败？**
A：在后端 `CorsConfig.java` 里把新端口加入允许来源。

---

## 七、数据库脚本说明

| 脚本 | 用途 | 幂等 |
|---|---|---|
| `init_schema.sql` | 全新库建表（8 张表 + 约束 + pgvector 索引） | ❌ 仅首次执行 |
| `init_pgvector.sql` | 旧库增量升级：把 text 列转成 vector(1024) 并建 HNSW 索引 | ✅ |
| `init_roles.sql` | 插入 admin/user 角色并给 admin 用户授权 | ✅ |
| `reset_admin_password.sql` | 重置 admin 密码为已知值 | ✅ |
