# AI助手平台 🤖

基于 Spring Boot 3 + Vue3 的AI助手平台，支持免费本地运行。

## 功能特性

| 功能 | 说明 |
|------|------|
| 🗨️ AI 对话 | 基于Ollama本地大模型，支持多轮对话、上下文记忆 |
| 📚 RAG知识库 | 上传文档，AI基于文档内容精准回答 |
| 🎨 AI 绘画 | Pollinations.ai免费接口，支持多种风格 |
| 👤 用户系统 | 注册/登录，JWT认证，数据隔离 |
| 📝 历史记录 | 对话历史、绘画历史完整保存 |

## 快速开始

### 环境要求
- Java JDK 17+
- Maven 3.6+
- MySQL 8.0+
- Node.js 18+
- Ollama（免费AI引擎）

### 第一步：安装Ollama
```bash
# 访问 https://ollama.com/download 下载安装
# 安装后下载AI模型（约4GB）：
ollama pull qwen2.5:7b
# 启动服务：
ollama serve
```

### 第二步：初始化数据库
```sql
# 在MySQL中执行：
source backend/src/main/resources/sql/init.sql
```

### 第三步：修改配置
编辑 `backend/src/main/resources/application.yml`：
```yaml
spring:
  datasource:
    password: 你的MySQL密码  # ← 修改这里
```

### 第四步：一键启动
双击运行 `start.bat`，等待启动完成后浏览器自动打开。

或手动启动：
```bash
# 终端1：启动后端
cd backend
mvn spring-boot:run

# 终端2：启动前端
cd frontend
npm install
npm run dev
```

### 访问地址
- 前端：http://localhost:5173
- 后端：http://localhost:8080

### 默认账号
| 账号 | 密码 |
|------|------|
| admin | admin123 |

## 技术架构

```
前端（Vue3）                     后端（Spring Boot 3）
┌─────────────────┐              ┌──────────────────────┐
│  Element Plus   │ HTTP/JSON    │  Spring Security     │
│  Vue Router     │ ──────────► │  JWT认证             │
│  Pinia          │              │  Spring Data JPA     │
│  Axios          │              │  MySQL               │
└─────────────────┘              └──────────┬───────────┘
                                            │
                                 ┌──────────▼───────────┐
                                 │   Ollama（本地AI）    │
                                 │   qwen2.5:7b 模型    │
                                 └──────────────────────┘
                                 ┌──────────────────────┐
                                 │ Pollinations.ai      │
                                 │ 免费AI绘画接口        │
                                 └──────────────────────┘
```

## 项目结构

```
aiapp/
├── start.bat              # Windows一键启动
├── backend/               # Spring Boot后端
│   ├── pom.xml
│   └── src/main/java/com/example/aiapp/
│       ├── AiAppApplication.java
│       ├── config/        # 安全、跨域配置
│       ├── controller/    # 接口层
│       ├── service/       # 业务层
│       ├── entity/        # 数据实体
│       ├── repository/    # 数据访问层
│       ├── dto/           # 请求/响应对象
│       ├── filter/        # JWT过滤器
│       └── util/          # 工具类
└── frontend/              # Vue3前端
    ├── package.json
    ├── vite.config.js
    └── src/
        ├── views/         # 页面组件
        ├── stores/        # 状态管理
        ├── api/           # 接口封装
        └── router/        # 路由配置
```

## 常见问题

**Q: AI回复很慢？**
A: 本地大模型首次运行需要预热，qwen2.5:7b约需10-30秒，属正常现象。

**Q: 如何更换AI模型？**
A: 修改 `application.yml` 中的 `ollama.chat-model`，可换成 `llama3.2`, `gemma2` 等。

**Q: 图片生成失败？**
A: Pollinations.ai是国外免费服务，可能需要稳定的网络。

**Q: Maven下载很慢？**
A: 在 `~/.m2/settings.xml` 中添加阿里云镜像：
```xml
<mirror>
  <id>aliyun</id>
  <mirrorOf>central</mirrorOf>
  <url>https://maven.aliyun.com/repository/central</url>
</mirror>
```
