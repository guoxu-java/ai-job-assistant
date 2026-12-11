# AI 求职助手 · AI Job Assistant

一个面向求职场景的 AI 应用：粘贴岗位 JD 自动结构化分析，拿简历与 JD 对比打分，输出可执行的改进建议。

**🔗 在线体验：https://ai-job-assistant-production-1366a80b.up.railway.app**

后端 Spring Boot 3 + LLM API，数据落 SQLite，前端静态页面通过 `fetch` 调用接口。

---

## 功能

| 功能 | 说明 |
|---|---|
| **JD 结构化分析** | 输入岗位描述原文 → 调用 LLM 提取公司、岗位、高频关键词、硬性要求、隐性偏好 → 落库 → 支持历史查询 |
| **简历匹配打分** | 输入简历 + JD → 输出 0–100 评分、匹配项、缺失项、逐条改进建议 → 落库 |

## 技术栈

- **Java 21** / **Spring Boot 3.4**
- **SQLite** + JDBC（`PreparedStatement` 参数化查询）
- **Jackson**（JSON 解析与序列化）
- **LLM API**（OpenAI 兼容格式，默认 DeepSeek）
- 前端：静态 HTML + `fetch`（无框架）

## 接口

### 1. 分析 JD

```http
POST /api/jd/analyze
Content-Type: application/json

{"jdText": "招聘Java后端工程师，要求3年以上经验，熟悉Spring Boot、MySQL…"}
```

```json
{
  "id": "5",
  "company": "",
  "title": "Java后端工程师",
  "keywords": "[\"Java\",\"Spring Boot\",\"MySQL\"]",
  "requirements": "[\"3年以上经验\",\"熟悉Spring Boot\"]",
  "preferences": "[\"有AI应用经验优先\"]",
  "created_at": "2026-12-09 14:30:47"
}
```

### 2. 查询分析历史

```http
GET /api/jd/list
```

```json
[{"id":"5","company":"","title":"Java后端工程师","created_at":"2026-12-09 14:30:47"}]
```

> 列表接口只 `select` 必要字段，不返回 `raw_text`（JD 原文可能上千字），避免列表页响应体过大。

### 3. 简历匹配打分

```http
POST /api/resume/match
Content-Type: application/json

{"resumeText": "3年Java开发，熟悉Spring Boot…", "jdText": "招聘Java后端…"}
```

```json
{
  "id": "2",
  "score": "82",
  "matched": "[\"3年Java开发经验\",\"熟悉Spring Boot\"]",
  "missing": "[\"缺少AI应用经验\"]",
  "advice": "[\"补充AI相关项目经历\",\"用量化成果说明项目贡献\"]"
}
```

## 运行

**1. 准备配置**

```bash
cp src/main/resources/application.properties.example src/main/resources/application.properties
```

填入自己的模型服务信息。仓库中的 `application.properties` 只包含占位符，真实值通过环境变量注入：

```properties
ai.api-key=${AI_API_KEY:}
ai.url=${AI_URL:https://api.deepseek.com/chat/completions}
ai.model=${AI_MODEL:deepseek-flash}
server.port=${PORT:8080}
```

然后设置环境变量（IDEA：Run → Edit Configurations → Environment variables）：

```
AI_API_KEY=你的key;AI_URL=https://api.deepseek.com/chat/completions;AI_MODEL=deepseek-flash
```

**2. 建表**

运行 `Database.main()`，会在项目根生成 `job.db` 并创建 `jd_analysis`、`resume_match` 两张表。

**3. 启动**

运行 `Application.main()`，访问 `http://localhost:8080/`。

**4. 测试**

```bash
curl -X POST http://localhost:8080/api/jd/analyze \
  -H "Content-Type: application/json" \
  -d "{\"jdText\":\"招聘Java后端，要求熟悉Spring Boot、MySQL\"}"
```

## 设计要点

### 让 LLM 稳定输出结构化数据

模型默认会输出"好的，以下是分析结果：```json … ``` 希望有帮助"这类文本，无法直接解析。三层处理：

1. **提示词约束**：明确要求"只输出 JSON，不要任何解释，不要 markdown 代码块"，并给出字段模板
2. **片段提取容错**：即使模型加了包裹，也能通过定位首个 `{` 与末个 `}` 提取出合法 JSON 片段
3. **异常兜底**：解析失败、网络异常、数据库异常分别处理，不把脏数据写进库

### 其他取舍

- **不手工拼 JSON**：请求体用 `ObjectMapper.writeValueAsString()` 生成。手工拼接时，提示词里自带的 JSON 模板（大量双引号）会把请求体撑破
- **统一错误出口**：`@RestControllerAdvice` 收敛全部接口的异常，客户端统一拿到 `{error, type}`，不泄漏堆栈
- **配置外置**：API Key 走配置文件 + 构造器注入（`@Value` + `final` 字段），代码库不含密钥
- **连接管理**：当前为每次请求建立 SQLite 连接（`try-with-resources` 自动关闭）；生产环境应换连接池

## 开发中踩过的坑（真实记录）

| 问题 | 原因 | 解决 |
|---|---|---|
| 请求返回 401，header 格式报错 | `"Bearer"` 与 key 之间漏了空格 | 补空格；诊断代码与实际代码共用同一个变量，避免"打印是对的、发出去是错的" |
| 第二次调用 400 | JSON 分隔符用了**全角逗号** `，` | 改半角；中文输入法下极易混入 |
| 列表返回两条一模一样的数据 | `Map` 声明在循环外，多次 `add` 的是同一个引用 | 容器元素在循环内 `new` |
| 存库时间字段为空 | 从 AI 返回的 JSON 里取 `created_at`，但提示词从未要求该字段 | 时间由服务端生成 |
| 配置注入为空，`URI with undefined scheme` | `@Value("$(ai.url)")` 用了圆括号，正确的是 `${}` | 改 `${}` |
| 提示词含双引号导致请求体非法 | 手工拼接 JSON | 改用 Jackson 序列化 |

## 后续计划

- [x] Redis 缓存热点分析结果（以 JD 文本哈希为 key，TTL 1 小时，Redis 不可用时优雅降级）
- [ ] SQLite 迁移到持久化存储（云挂载卷或 PostgreSQL），避免容器重启丢数据
- [ ] 数据访问层迁移到 MyBatis
- [ ] 多步智能体：分析 JD → 匹配简历 → 生成面试问题
- [ ] 部署上线（Railway / 阿里云）

---

**作者**：郭旭 · [github.com/guoxu-java](https://github.com/guoxu-java)
