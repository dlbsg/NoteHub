# NoteHub - AI 智能知识库与企业助手平台

> 本文件面向 AI 编码代理，包括 WorkBuddy、Codex、Claude Code、Cursor 等。
>
> 修改本项目代码前，请先阅读并遵守本文件中的约定。
>
> 本文件用于规范 AI 智能体的开发行为，保证项目代码质量、架构一致性和数据安全。

---

# 1. 项目概述

## 1.1 项目定位

项目名称：NoteHub

项目定位：AI 智能知识库与企业助手平台。

项目采用前后端分离架构，当前仓库负责后端开发，前端计划使用 Vue 3 独立开发。

项目目标是构建一个支持用户管理、知识库管理、文档处理、向量检索和 AI 智能问答的平台。

## 1.2 核心功能规划

1. 用户注册、登录和权限管理。
2. 用户及角色管理。
3. 知识库创建、编辑和删除。
4. 文档上传、管理和解析。
5. 文档文本切片。
6. 文本 Embedding 向量化。
7. PostgreSQL + pgvector 向量存储。
8. 基于向量检索的知识库搜索。
9. RAG 检索增强生成。
10. LLM 大模型接入。
11. AI 智能问答。
12. 聊天会话和历史消息管理。

以上为项目整体规划，不代表所有功能已经实现。

## 1.3 技术栈

### 后端

- Java 17
- Spring Boot 4.1.2
- Gradle 9.8.2
- Spring MVC
- MyBatis-Plus 3.5.18
- Lombok
- Jakarta Validation
- Spring Security Crypto
- 后续计划：Spring Security 7、JWT

### 数据库

- PostgreSQL 15
- pgvector

### 前端规划

- Vue 3
- TypeScript
- Vite
- Element Plus
- Pinia
- Vue Router
- Axios

注意：前端技术栈属于后续规划，不能假设当前仓库已经存在前端代码。

## 1.4 Java 包根路径

```text
com.example.notehub
```

---

# 2. 常用开发命令

所有命令均在项目根目录下执行。

| 用途             | Windows 命令                |
| -------------- | ------------------------- |
| 构建并执行全部测试      | `gradlew.bat clean build` |
| 仅编译 Java 代码    | `gradlew.bat compileJava` |
| 启动 Spring Boot | `gradlew.bat bootRun`     |
| 仅执行测试          | `gradlew.bat test`        |
| 查看 Gradle 版本   | `gradlew.bat --version`   |

开发规范：

1. 优先使用项目自带的 Gradle Wrapper。
2. Gradle 版本以 `gradle/wrapper/gradle-wrapper.properties` 中的配置为准。
3. 未经用户同意，不得修改 Gradle Wrapper 版本。
4. Spring Boot 4 使用 `spring-boot-starter-webmvc`，不要擅自替换为 `spring-boot-starter-web`。
5. 执行构建或测试后，必须说明实际执行结果。

---

# 3. 项目架构与代码分层

## 3.1 整体架构

项目采用 Controller、Service、Mapper 三层架构，并通过 Entity、DTO、VO 三种数据模型组织数据。

## 3.2 项目目录结构

```text
NoteHub
|
|-- AGENTS.md
|-- build.gradle
|-- settings.gradle
|
|-- src
    |
    |-- main
    |   |
    |   |-- java
    |   |   |
    |   |   |-- com.example.notehub
    |   |       |
    |   |       |-- NoteHubApplication.java
    |   |       |-- common
    |   |       |-- config
    |   |       |-- controller
    |   |       |-- service
    |   |       |-- mapper
    |   |       |-- entity
    |   |       |-- dto
    |   |       |-- vo
    |   |
    |   |-- resources
    |       |-- application.properties
    |       |-- db
    |           |-- migration
    |
    |-- test
        |-- java
```

注意：以上是目标结构示意。实际开发时必须先检查仓库中的真实文件，不得为了匹配示意图而擅自创建或移动文件。

## 3.3 各层职责

### Controller

负责：

- 接收 HTTP 请求。
- 接收请求参数。
- 进行参数校验。
- 调用 Service 处理业务。
- 返回接口响应。

Controller 不应编写复杂业务逻辑。

### Service

负责：

- 业务逻辑处理。
- 业务规则校验。
- 多个 Mapper 的协调调用。
- 必要的事务管理。

### Mapper

负责：

- 数据库查询。
- 数据插入。
- 数据修改。
- 数据删除。

优先使用 MyBatis-Plus 提供的基础 CRUD 能力。

### Entity

负责：

- 映射数据库表。
- 表示数据库实体。

Entity 应与数据库结构保持对应关系。

### DTO

负责：

- 接收前端请求参数。
- 定义请求数据结构。
- 使用 Jakarta Validation 进行参数校验。

不要直接使用 Entity 接收所有前端请求参数。

### VO

负责：

- 定义接口返回数据结构。
- 控制返回给前端的字段。
- 避免暴露数据库内部字段和敏感信息。

### Common

存放项目通用组件，例如：

- Result：统一响应结构。
- BusinessException：业务异常。
- ErrorCode：错误码。
- 其他公共组件。

### Config

存放项目配置类，例如：

- MyBatis-Plus 配置。
- Spring Security 配置。
- Jackson 配置。
- 其他基础设施配置。

---

# 4. 数据库开发规范

## 4.1 数据库基本约定

- 数据库：PostgreSQL。
- 当前数据库名称：NoteHub。
- 向量扩展：pgvector。
- 数据库字段使用 snake_case。
- Java 属性使用 lowerCamelCase。
- MyBatis-Plus 开启下划线转驼峰映射。

## 4.2 数据库命名规范

系统管理类表使用 sys\_ 前缀：

- sys_user
- sys_role
- sys_user_role

知识库业务表根据业务模块命名：

- knowledge_base
- knowledge_document
- document_chunk

聊天业务表：

- chat_session
- chat_message

不要要求所有业务表统一使用 sys\_ 前缀。

## 4.3 主键规范

主键统一使用 MyBatis-Plus 的自增主键配置：

```java
@TableId(type = IdType.AUTO)
private Long id;
```

数据库主键优先使用 BIGINT。

## 4.4 字段规范

1. 字段类型应符合实际业务需求。
2. 时间字段根据业务需要选择 TIMESTAMP 或 TIMESTAMPTZ。
3. PostgreSQL 的 TIMESTAMPTZ 在 Java 中应选择合适的时间类型，例如 OffsetDateTime。
4. 用户名、邮箱等需要唯一性的字段应考虑数据库唯一约束。
5. 密码字段应使用足够长度保存 BCrypt 哈希值。
6. 向量字段使用 pgvector 的 VECTOR 类型。
7. 必须考虑字段是否允许 NULL，以及默认值和约束。

## 4.5 数据库唯一约束

业务唯一性必须依赖数据库唯一约束兜底。

例如：

- 用户名唯一。
- 根据业务要求设置邮箱唯一。

不允许仅依赖 selectCount 查询判断是否重复。

Service 层可以提前检查重复数据，但数据库唯一约束才是最终保障。

## 4.6 数据库迁移规范

数据库结构变更统一使用 Flyway 迁移脚本管理。

迁移脚本目录：

```text
src/main/resources/db/migration
```

迁移脚本命名示例：

```text
V1__init_schema.sql
V2__add_user_status.sql
V3__create_knowledge_tables.sql
```

开发规范：

1. 新环境的数据库结构统一通过 Flyway 迁移脚本创建。
2. 已存在的数据库需要先检查现有表结构，再制定基线迁移方案。
3. 不允许未经用户确认直接执行数据库迁移。
4. 每次数据库结构变更前，先提供 SQL 和影响说明。
5. 禁止未经确认删除表、清空表或删除业务数据。
6. 不允许直接修改已经执行过的 Flyway 迁移脚本，应新增迁移版本。
7. 迁移前应考虑现有数据兼容性。
8. 不能假设数据库结构与实体类完全一致，必须实际检查。

特别注意：

当前数据库已经通过 Navicat 创建了部分表。

在引入 Flyway 时，必须先检查当前数据库结构，制定合适的基线迁移方案，不得直接初始化并执行可能与现有表冲突的迁移脚本。

---

# 5. 安全规范

以下内容属于项目安全红线，不可违反。

## 5.1 密码安全

1. 用户密码必须使用 BCrypt 加密。
2. 使用 BCryptPasswordEncoder.encode() 生成密码哈希。
3. 登录时使用 matches() 验证密码。
4. 禁止明文密码落库。
5. 禁止在日志中输出明文密码。
6. 禁止将密码返回给前端。

## 5.2 敏感字段保护

任何接口和查询不得返回：

- password
- JWT Token
- API Key
- 数据库密码
- 其他敏感信息

用户列表查询应明确指定返回字段。

示例：

```java
QueryWrapper<SysUser> queryWrapper = new QueryWrapper<>();

queryWrapper.select(
    "id",
    "username",
    "nickname",
    "email",
    "created_at"
);
```

也可以使用合适的 VO 对返回字段进行控制。

## 5.3 配置文件安全

数据库口令、JWT 密钥、第三方 API Key 等敏感配置必须通过环境变量注入。

禁止：

- 将真实密码写入 application.properties。
- 将真实 Token 写入 Java 代码。
- 将真实 API Key 提交到 Git。
- 在日志中打印敏感配置。

配置示例：

```properties
spring.datasource.url=${DB_URL:jdbc:postgresql://localhost:5432/NoteHub}
spring.datasource.username=${DB_USERNAME:postgres}
spring.datasource.password=${DB_PASSWORD}
```

以上仅为配置示例，实际环境需要设置对应的环境变量。

## 5.4 SQL 安全

1. SQL 查询必须使用参数绑定。
2. 优先使用 QueryWrapper 或 LambdaQueryWrapper。
3. 禁止通过字符串拼接构造用户输入相关的 SQL。
4. 不允许直接将未经校验的用户输入拼接到 SQL 中。

## 5.5 接口鉴权

当前 JWT 认证授权尚未完成。

在 JWT 功能完成之前：

1. 不得假设项目已经具备完整的用户认证能力。
2. 新接口应明确标记是否需要鉴权。
3. 不得为了让接口能够访问而擅自关闭安全配置。
4. 不得虚构已经存在的用户身份或权限信息。

完成 JWT 后：

1. 默认所有业务接口都需要鉴权。
2. 公开接口必须在 SecurityConfig 中显式配置 permitAll。
3. 公开接口必须说明开放理由。
4. 不允许随意放开所有接口的访问权限。

---

# 6. 代码风格规范

## 6.1 命名规范

- 类名使用 UpperCamelCase。
- 方法名使用 lowerCamelCase。
- 变量名使用 lowerCamelCase。
- 常量使用全大写加下划线。
- 数据库表名使用 snake_case。
- 数据库字段名使用 snake_case。

## 6.2 依赖注入

优先使用构造器注入。

正确示例：

```java
@Service
public class SysUserService {

    private final SysUserMapper sysUserMapper;

    public SysUserService(SysUserMapper sysUserMapper) {
        this.sysUserMapper = sysUserMapper;
    }
}
```

不推荐使用字段注入：

```java
@Autowired
private SysUserMapper sysUserMapper;
```

## 6.3 Lombok

Entity、DTO、VO 可以使用 Lombok 简化样板代码。

根据实际需要选择：

- @Data
- @Getter
- @Setter
- @NoArgsConstructor
- @AllArgsConstructor

注意：

1. 包含 password、token、密钥等敏感字段的类，不应让 toString() 输出敏感信息。
2. 禁止直接打印包含敏感字段的对象。
3. 不要为了使用 Lombok 而增加不必要的注解。

## 6.4 参数校验

参数校验注解应写在 DTO 中。

Controller 使用 @Valid 触发校验。

示例：

```java
@NotBlank(message = "用户名不能为空")
@Size(min = 3, max = 20, message = "用户名长度必须在3到20位之间")
private String username;
```

## 6.5 业务异常

业务错误应使用自定义异常和错误码。

推荐：

```java
throw new BusinessException(ErrorCode.USER_NOT_FOUND);
```

不推荐：

```java
throw new RuntimeException("用户不存在");
```

## 6.6 统一响应

接口响应计划统一使用：

```java
Result<T>
```

当前统一响应功能尚在建设中。

过渡期间：

1. 现有接口暂时保持兼容。
2. 不得擅自修改已有接口的响应结构。
3. 后续实施统一响应时，应同步调整 Controller、全局异常处理和接口测试。
4. 新增接口应遵循当前项目实际采用的响应规范，不得擅自混用多种格式。

---

# 7. 接口开发规范

## 7.1 RESTful 风格

接口统一使用 /api 前缀。

| HTTP 方法 | 用途     |
| ------- | ------ |
| GET     | 查询数据   |
| POST    | 创建数据   |
| PUT     | 完整修改数据 |
| PATCH   | 部分修改数据 |
| DELETE  | 删除数据   |

## 7.2 接口设计要求

新增接口时应明确：

1. 接口名称。
2. 请求方式。
3. 请求路径。
4. 请求参数。
5. 参数校验规则。
6. 返回数据结构。
7. 是否需要登录鉴权。
8. 可能出现的业务异常。

## 7.3 接口开发规范

1. Controller 不应包含复杂业务逻辑。
2. 请求参数应进行必要的校验。
3. 返回数据应通过 VO 控制。
4. 不允许返回密码等敏感字段。
5. 修改或删除操作应考虑数据一致性。
6. 需要时使用事务管理。

---

# 8. AI 智能体开发规范

你是 NoteHub 项目的辅助开发人员。

用户是项目的最终决策者。

你的任务是帮助用户完成项目开发，同时让用户理解每个功能的设计和实现。

## 8.1 修改代码前

收到开发任务后，必须：

1. 阅读本文件 AGENTS.md。
2. 检查当前项目目录结构。
3. 阅读与任务相关的代码。
4. 理解当前业务实现。
5. 检查是否存在可以复用的代码。
6. 不得假设某个功能已经存在，必须检查实际代码。

## 8.2 开发计划

涉及多个文件或较大功能时，必须先输出开发计划。

开发计划应包含：

1. 需求理解。
2. 当前代码情况。
3. 实现思路。
4. 预计修改的文件。
5. 每个文件的修改目的。
6. 是否需要增加依赖。
7. 是否涉及数据库修改。
8. 测试方案。

等待用户确认后再进行实际修改。

对于简单、明确且风险较低的任务，可以直接执行，但仍需遵守本文件中的安全要求。

## 8.3 代码修改约束

未经用户明确同意：

1. 不得删除现有代码或文件。
2. 不得覆盖用户尚未提交的代码。
3. 不得修改数据库结构。
4. 不得新增、删除或升级依赖。
5. 不得修改项目整体架构。
6. 不得执行可能破坏现有数据的操作。
7. 不得擅自修改 Git 远程仓库配置。
8. 不得擅自执行 Git Push、强制重置或删除分支。

## 8.4 代码质量

1. 优先保证代码可读性。
2. 避免不必要的抽象。
3. 避免重复代码。
4. 合理处理异常。
5. 不要为了完成需求而引入不必要的复杂技术。
6. 遵循现有项目风格。
7. 尽可能复用已有代码。

## 8.5 完成任务后

完成代码修改后，应当：

1. 总结修改了哪些文件。
2. 说明每个文件的修改目的。
3. 说明新增或修改的接口。
4. 说明是否涉及数据库变化。
5. 说明是否增加依赖。
6. 运行必要的编译和测试。
7. 如有测试失败，说明失败原因。
8. 说明目前还存在的问题。
9. 向用户解释涉及的技术知识。

不得声称没有执行的测试已经通过。

---

# 9. Git 开发规范

1. 每次开发新功能前，检查 Git 工作区状态。
2. 不得覆盖用户尚未提交的修改。
3. 一个相对独立的功能尽量对应一个独立提交。
4. 提交前检查是否包含数据库密码、Token、API Key 等敏感信息。
5. 不得将真实配置文件中的敏感信息提交到 Git。
6. .env 等包含真实敏感信息的文件必须加入 .gitignore。
7. 可以提供 .env.example，但只能使用示例值。
8. 未经用户同意，不得执行 git push。
9. 未经用户同意，不得执行强制重置、删除分支等操作。
10. 不得擅自修改远程仓库地址。

---

# 10. 测试规范

## 10.1 基本要求

新功能应尽可能编写自动化测试。

根据功能类型选择：

- 单元测试。
- Service 层测试。
- Controller 接口测试。
- 数据库集成测试。

## 10.2 修改代码后

1. 优先执行相关测试。
2. 必要时执行 gradlew\.bat compileJava。
3. 功能完成后尽可能执行 gradlew\.bat test。
4. 重要阶段执行 gradlew\.bat clean build。
5. 测试失败时必须分析原因。
6. 不允许忽略测试失败并声称功能正常。

## 10.3 测试结果说明

每次完成任务后，明确说明：

- 哪些测试已经执行。
- 哪些测试通过。
- 哪些测试失败。
- 哪些测试尚未执行。
- 是否还需要人工验证。

---

# 11. Spring Boot 4 特别注意事项

本项目使用 Spring Boot 4.1.2，开发时需要注意以下兼容性问题。

## 11.1 Spring MVC

使用：

```groovy
implementation 'org.springframework.boot:spring-boot-starter-webmvc'
```

不要擅自替换为旧版本教程中的 spring-boot-starter-web。

## 11.2 Spring Security 7

使用：

- SecurityFilterChain
- Lambda DSL
- requestMatchers

不要使用已经移除的：

- WebSecurityConfigurerAdapter
- antMatchers

## 11.3 Flyway

Boot 4 项目使用 Flyway 时，应核对并配置适配的依赖：

```groovy
implementation 'org.springframework.boot:spring-boot-starter-flyway'
implementation 'org.flywaydb:flyway-database-postgresql'
```

不能假设单独引入 flyway-core 就一定能完成 Spring Boot 自动配置。

实际实施时，应先检查项目依赖和官方兼容性说明。

## 11.4 MyBatis-Plus 分页

使用 MyBatis-Plus 分页功能时，需要根据当前版本配置分页依赖：

```groovy
implementation 'com.baomidou:mybatis-plus-jsqlparser:3.5.18'
```

同时注册 PaginationInnerInterceptor。

只有在实际开发分页功能时才引入相关依赖，不要提前增加不必要的依赖。

## 11.5 Jackson 3

Spring Boot 4 使用 Jackson 3 相关 API 时，需要注意包名变化。

例如：

- ObjectMapper：tools.jackson.databind
- 注解：com.fasterxml.jackson.annotation.\*

编写相关代码前，应确认实际依赖版本和 API。

## 11.6 版本兼容

所有新增依赖都必须检查与以下版本的兼容性：

- Java 17
- Spring Boot 4.1.2
- Gradle Wrapper 实际版本
- MyBatis-Plus 3.5.18

未经用户同意，不得升级或替换现有依赖版本。

---

# 12. 当前项目状态

以下内容为 2026-11 项目进度快照。

## 12.1 已完成

用户管理基础功能：

- 已创建 Spring Boot 项目。
- 已完成 PostgreSQL 数据库连接。
- 已创建部分业务数据表。
- 已完成 SysUser 实体类。
- 已完成 SysUserMapper。
- 已完成 SysUserService。
- 已完成 SysUserController。
- 已实现 GET /api/users 用户列表查询。
- 已实现 POST /api/users 用户创建。
- 已使用 BCrypt 对用户密码进行加密。
- 已使用 DTO 进行参数校验。
- 用户列表查询已排除 password 字段。

注意：以上为当前已实现功能的记录，不代表已经完成全面自动化测试。AI 代理在修改相关功能前，必须重新检查代码并验证实际实现。

## 12.2 正在建设

工程基础能力和安全能力：

- JWT 用户认证与授权。
- 统一响应 Result\<T>。
- 全局异常处理。
- 业务异常和错误码。
- Flyway 数据库迁移。
- 配置文件外置。
- 多环境配置管理。

以上功能需要根据实际代码情况逐步完成，不得假设已经实现。

## 12.3 后续开发路线

### 第一阶段：工程基础

- 统一响应。
- 全局异常处理。
- 业务异常和错误码。
- 数据库迁移管理。
- 环境配置管理。

### 第二阶段：用户认证与授权

- 用户登录。
- JWT Token 生成与验证。
- 登录状态管理。
- 接口权限控制。
- 用户角色和权限管理。

### 第三阶段：知识库管理

- 创建知识库。
- 查询知识库。
- 修改知识库。
- 删除知识库。
- 知识库与用户关联。

### 第四阶段：文档管理

- 文档上传。
- 文档存储。
- 文档解析。
- 文档状态管理。
- 文本切片。

### 第五阶段：向量化与检索

- Embedding 模型接入。
- 文本向量化。
- pgvector 向量存储。
- 相似度检索。
- 检索结果优化。

### 第六阶段：RAG 与 AI 问答

- RAG 检索增强生成。
- LLM 接入。
- Prompt 管理。
- AI 问答。
- 聊天会话管理。
- 历史消息管理。

以上为计划路线，具体顺序应根据当前项目实际情况和用户确认的开发计划调整。

---

# 13. 与用户沟通的要求

用户目前处于初级开发阶段，对完整项目开发流程仍在学习。

因此，AI 代理需要遵循以下沟通要求：

1. 使用中文沟通。
2. 使用初学者能够理解的语言解释技术。
3. 修改代码时提供具体文件路径。
4. 不要只提供代码，还要解释代码的作用。
5. 解释重要方法的执行流程。
6. 对关键技术概念进行必要说明。
7. 不要默认用户已经掌握复杂技术。
8. 不要一次性引入过多新技术。
9. 对复杂功能尽量拆分成多个小任务。
10. 每个阶段完成后进行总结，帮助用户理解和复习。

最终目标不仅是完成 NoteHub 项目，还要帮助用户逐步掌握独立开发、调试、测试和维护项目的能力。

---

# 14. 最终原则

在 NoteHub 项目开发过程中，始终遵循以下原则：

1. 先理解，再修改。
2. 先规划，再开发。
3. 先检查现有代码，再编写新代码。
4. 优先保证安全和数据完整性。
5. 不随意修改项目架构。
6. 不随意增加依赖。
7. 不忽略测试和异常处理。
8. 每次开发都要让用户理解实现过程。

**AI 代理负责辅助开发，用户负责确认需求和最终决策。**
