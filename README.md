# 🤖 AI 智能助手平台

> 基于 Spring Boot 3 + Vue 3 的全栈 AI 应用，集成本地大模型对话、RAG 知识库问答与 AI 绘画功能。
>

--

## ✨ 功能特性

| 模块 | 功能说明 |
|------|---------|
| 💬 **AI 对话** | 基于 Ollama 本地大模型（qwen2.5:3b），支持 SSE 流式打字机输出、多轮上下文 |
| 📚 **RAG 知识库** | 上传 TXT / MD / PDF 文档，关键词检索增强问答，智能分块存储 |
| 🎨 **AI 绘画** | 调用智谱 AI CogView-3-Plus，支持多种画风、提示词 AI 优化、收藏与历史管理 |
| 🔐 **用户认证** | JWT 无状态认证，BCrypt 密码加密，Spring Security 全局保护 |
| 📊 **数据统计** | 首页展示对话数、消息数、绘画数、知识库数等个人使用概览 |
| 📤 **对话导出** | 一键将对话记录导出为可打印的 HTML 页面 |
| 👤 **个人资料** | 支持 Emoji 头像选择、邮箱修改、密码修改 |

---

## 🛠 技术栈

### 后端
- **框架**：Spring Boot 3.2.0 + Spring Security 6
- **数据层**：Spring Data JPA + MySQL 8
- **AI 集成**：Ollama HTTP API（本地） + 智谱 AI REST API（绘画）
- **认证**：JWT（jjwt 0.12）
- **PDF 解析**：Apache PDFBox 3.0.1
- **工具**：Lombok、Commons-Lang3

### 前端
- **框架**：Vue 3（Composition API）+ Vite
- **UI 组件库**：Element Plus
- **状态管理**：Pinia（含 localStorage 持久化）
- **路由**：Vue Router 4
- **HTTP 请求**：Axios
- **Markdown 渲染**：marked.js
- **流式通信**：Fetch API + ReadableStream（SSE）

---

## 📁 项目结构

```
aiapp/
├── backend/                          # Spring Boot 后端
│   └── src/main/java/com/example/aiapp/
│       ├── config/                   # 安全配置、CORS、密码编码器
│       │   ├── CorsConfig.java
│       │   ├── PasswordConfig.java
│       │   └── SecurityConfig.java
│       ├── controller/               # REST 接口层
│       │   ├── AuthController.java   # 注册 / 登录
│       │   ├── ChatController.java   # 对话（普通 + SSE 流式）
│       │   ├── DrawController.java   # AI 绘画
│       │   ├── KnowledgeController.java # 知识库管理
│       │   ├── StatsController.java  # 数据统计
│       │   └── UserController.java   # 个人资料
│       ├── service/                  # 业务逻辑层
│       │   ├── ChatService.java
│       │   ├── DrawService.java
│       │   ├── KnowledgeService.java
│       │   ├── OllamaService.java
│       │   └── UserService.java
│       ├── entity/                   # JPA 实体
│       ├── repository/               # Spring Data 仓库
│       ├── dto/                      # 请求 / 响应 DTO
│       ├── filter/                   # JWT 认证过滤器
│       └── util/                     # JWT 工具类
│
└── frontend/                         # Vue 3 前端
    └── src/
        ├── views/
        │   ├── Login.vue / Register.vue
        │   ├── Layout.vue            # 侧边栏布局
        │   ├── Home.vue              # 数据统计首页
        │   ├── Chat.vue              # AI 对话页
        │   ├── Draw.vue              # AI 绘画页
        │   ├── Knowledge.vue         # 知识库管理页
        │   └── Profile.vue           # 个人资料页
        ├── api/index.js              # Axios 封装
        ├── stores/auth.js            # Pinia 认证状态
        └── router/index.js           # 路由守卫
```

---

## 🚀 快速开始

### 环境要求

| 依赖 | 版本要求 |
|------|---------|
| JDK | 17+ |
| Node.js | 18+ |
| MySQL | 8.0+ |
| Ollama | 最新版 |

### 1. 安装并启动 Ollama

```bash
# 安装 Ollama（参考 https://ollama.com）
ollama serve

# 拉取对话模型
ollama pull qwen2.5:3b
```

### 2. 初始化数据库

```sql
CREATE DATABASE aiapp DEFAULT CHARACTER SET utf8mb4;
```

> 数据库表结构由 JPA `ddl-auto: update` 自动创建，首次启动后端即可生成所有表。

### 3. 配置后端

编辑 `backend/src/main/resources/application.yml`：

```yaml
spring:
  datasource:
    url: jdbc:mysql://localhost:3306/aiapp?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai
    username: root
    password: MySQL密码      

ollama:
  base-url: http://localhost:11434
  chat-model: qwen2.5:3b         

zhipu:
  api-key: 智谱API密钥        
```


### 4. 启动后端

```bash
cd backend
mvn spring-boot:run
# 服务运行在 http://localhost:8080
```

### 5. 启动前端

```bash
cd frontend
npm install
npm run dev
# 页面运行在 http://localhost:5173
```

### 6. 访问系统

打开浏览器访问 [http://localhost:5173](http://localhost:5173)

**演示账号**：`admin` / `admin123`（首次使用请先注册）

---

## 📡 API 接口文档

### 认证接口
| 方法 | 路径 | 说明 |
|------|------|------|
| POST | `/api/auth/register` | 用户注册 |
| POST | `/api/auth/login` | 用户登录，返回 JWT Token |

### 对话接口
| 方法 | 路径 | 说明 |
|------|------|------|
| POST | `/api/chat/send` | 发送消息（普通模式） |
| POST | `/api/chat/stream` | 发送消息（SSE 流式模式） |
| GET | `/api/chat/conversations` | 获取会话列表 |
| GET | `/api/chat/{id}/messages` | 获取消息历史 |
| GET | `/api/chat/{id}/export` | 导出对话为 HTML |
| DELETE | `/api/chat/{id}` | 删除会话 |

### 知识库接口
| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/api/kb` | 获取知识库列表 |
| POST | `/api/kb` | 创建知识库 |
| DELETE | `/api/kb/{id}` | 删除知识库 |
| POST | `/api/kb/{id}/upload` | 上传文档（TXT/MD/PDF） |
| GET | `/api/kb/{id}/docs` | 获取文档列表 |

### 绘画接口
| 方法 | 路径 | 说明 |
|------|------|------|
| POST | `/api/draw/generate` | 生成图片 |
| POST | `/api/draw/optimize` | AI 优化提示词 |
| GET | `/api/draw/history` | 获取绘画历史 |
| DELETE | `/api/draw/{id}` | 删除记录 |
| PUT | `/api/draw/{id}/favorite` | 收藏 / 取消收藏 |

---

## 🗄 数据库表结构

```
user              用户表（id, username, password, email, avatar, role）
conversation      会话表（id, user_id, title, model）
message           消息表（id, conversation_id, role, content, tokens）
draw_record       绘画记录（id, user_id, prompt, image_url, style, favorite）
knowledge_base    知识库（id, user_id, name, description, doc_count）
knowledge_doc     文档块（id, kb_id, filename, content, chunk_index）
```

---

## 🔒 安全说明

- JWT Token 有效期 24 小时，存储于 `localStorage`
- 密码使用 BCrypt 加密存储（强度系数 10）
- 所有非公开接口均需 Bearer Token 认证
- 文件上传做了路径遍历防护（过滤 `..` / `\` 等字符）

> ⚠️ **生产部署前请务必**：更换 `jwt.secret`、修改数据库密码、删除演示账号

---

## 📸 页面截图

| 首页统计 | AI 对话 |
|---------|---------|
| ![home](docs/home.png) | ![chat](docs/chat.png) |

| AI 绘画 | 知识库管理 |
|---------|----------|
| ![draw](docs/draw.png) | ![kb](docs/knowledge.png) |

---

## 📝 开发日志

- **v1.0** — 基础对话、用户认证、知识库 RAG
- **v2.0** — SSE 流式输出、AI 绘画（CogView）、数据统计首页、PDF 上传、对话导出、个人资料页

---


