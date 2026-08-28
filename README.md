<p align="center">
<pre>
   SSSSSSSSSSSSSSS                                         iiii                                                     AAA               IIIIIIIIII
 SS:::::::::::::::S                                       i::::i                                                   A:::A              I::::::::I
S:::::SSSSSS::::::S                                        iiii                                                   A:::::A             I::::::::I
S:::::S     SSSSSSS                                                                                              A:::::::A            II::::::II
S:::::S           ppppp   ppppppppp   rrrrr   rrrrrrrrr  iiiiiiinnnn  nnnnnnnn       ggggggggg   ggggg          A:::::::::A             I::::I  
S:::::S           p::::ppp:::::::::p  r::::rrr:::::::::r i:::::in:::nn::::::::nn    g:::::::::ggg::::g         A:::::A:::::A            I::::I  
 S::::SSSS        p:::::::::::::::::p r:::::::::::::::::r i::::in::::::::::::::nn  g:::::::::::::::::g        A:::::A A:::::A           I::::I  
  SS::::::SSSSS   pp::::::ppppp::::::prr::::::rrrrr::::::ri::::inn:::::::::::::::ng::::::ggggg::::::gg       A:::::A   A:::::A          I::::I  
    SSS::::::::SS  p:::::p     p:::::p r:::::r     r:::::ri::::i  n:::::nnnn:::::ng:::::g     g:::::g       A:::::A     A:::::A         I::::I  
       SSSSSS::::S p:::::p     p:::::p r:::::r     rrrrrrri::::i  n::::n    n::::ng:::::g     g:::::g      A:::::AAAAAAAAA:::::A        I::::I  
            S:::::Sp:::::p     p:::::p r:::::r            i::::i  n::::n    n::::ng:::::g     g:::::g     A:::::::::::::::::::::A       I::::I  
            S:::::Sp:::::p    p::::::p r:::::r            i::::i  n::::n    n::::ng::::::g    g:::::g    A:::::AAAAAAAAAAAAA:::::A      I::::I  
SSSSSSS     S:::::Sp:::::ppppp:::::::p r:::::r           i::::::i n::::n    n::::ng:::::::ggggg:::::g   A:::::A             A:::::A   II::::::II
S::::::SSSSSS:::::Sp::::::::::::::::p  r:::::r           i::::::i n::::n    n::::n g::::::::::::::::g  A:::::A               A:::::A  I::::::::I
S:::::::::::::::SS p::::::::::::::pp   r:::::r           i::::::i n::::n    n::::n  gg::::::::::::::g A:::::A                 A:::::A I::::::::I
 SSSSSSSSSSSSSSS   p::::::pppppppp     rrrrrrr           iiiiiiii nnnnnn    nnnnnn    gggggggg::::::gAAAAAAA                   AAAAAAAIIIIIIIIII
                   p:::::p                                                                    g:::::g                                           
                   p:::::p                                                        gggggg      g:::::g                                           
                  p:::::::p                                                       g:::::gg   gg:::::g                                           
                  p:::::::p                                                        g::::::ggg:::::::g                                           
                  p:::::::p                                                         gg:::::::::::::g                                            
                  ppppppppp                                                           ggg::::::ggg                                              
                                                                                         gggggg                                                 
</pre>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Java-17-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white" alt="Java 17"/>
  <img src="https://img.shields.io/badge/Spring_Boot-3.4.6-6DB33F?style=for-the-badge&logo=spring&logoColor=white" alt="Spring Boot 3"/>
  <img src="https://img.shields.io/badge/Spring_AI-1.1.0-6AA519?style=for-the-badge&logo=spring&logoColor=white" alt="Spring AI"/>
  <img src="https://img.shields.io/badge/DashScope-Agent_Framework-FF6B00?style=for-the-badge&logo=alibaba&logoColor=white" alt="DashScope"/>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/MySQL-8-44791A?style=for-the-badge&logo=mysql&logoColor=white" alt="MySQL"/>
  <img src="https://img.shields.io/badge/Neo4j-Graph_Database-008CC3?style=for-the-badge&logo=neo4j&logoColor=white" alt="Neo4j"/>
  <img src="https://img.shields.io/badge/Elasticsearch-Vector_Store-005571?style=for-the-badge&logo=elasticsearch&logoColor=white" alt="Elasticsearch"/>
  <img src="https://img.shields.io/badge/Redis-Key%2FValue-FF4438?style=for-the-badge&logo=redis&logoColor=white" alt="Redis"/>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/MyBatis--Plus-3.5.11-BE1E52?style=for-the-badge&logo=mybatis&logoColor=white" alt="MyBatis-Plus"/>
  <img src="https://img.shields.io/badge/DashScope-qwen3.8--max-FF8C00?style=for-the-badge&logo=alibaba-cloud&logoColor=white" alt="qwen3.8-max"/>
  <img src="https://img.shields.io/badge/Embedding-text--embedding--v4-FF6B9D?style=for-the-badge&logo=alibaba-cloud&logoColor=white" alt="Embedding v4"/>
  <img src="https://img.shields.io/badge/Rerank-gte--rerank--v2-9B59B6?style=for-the-badge&logo=alibaba-cloud&logoColor=white" alt="Rerank v2"/>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Lombok-Project-2D3748?style=for-the-badge&logo=lombok&logoColor=white" alt="Lombok"/>
  <img src="https://img.shields.io/badge/MapStruct-1.6.3-E2231A?style=for-the-badge&logo=mapstruct&logoColor=white" alt="MapStruct"/>
  <img src="https://img.shields.io/badge/JWT-JJWT-000000?style=for-the-badge&logo=json-web-tokens&logoColor=white" alt="JWT"/>
  <img src="https://img.shields.io/badge/Maven-Build-C71A36?style=for-the-badge&logo=apache-maven&logoColor=white" alt="Maven"/>
</p>

---

## 项目简介

**分诊助手** 是一个基于 Spring Boot + Spring AI 构建的医疗智能分诊系统。用户通过自然语言描述症状，系统利用大语言模型、向量检索与知识图谱技术，完成症状识别、疾病推断、科室分诊及病历生成。

## 核心功能

- **智能问诊对话**：通过 Agent 框架驱动多轮对话，动态追问以补全症状信息
- **症状归一与对齐**：将自由文本症状映射到标准医学术语，结合向量相似度 + 重排模型精准匹配
- **疾病证据检索**：基于 Elasticsearch 向量库从病例库中检索相似病例，结合 Rerank 精排评分
- **知识图谱推理**：利用 Neo4j 构建的医学知识图谱辅助疾病推断与科室分诊
- **紧急程度评估**：基于生命体征自动识别紧急情况并触发优先处理
- **病历自动生成**：综合对话内容、症状、疾病证据，自动输出结构化病历
- **会话记忆管理**：支持上下文压缩与历史摘要，保障长对话质量
- **用户认证鉴权**：基于 JWT 的无状态认证，支持登录与身份校验

## 💬 普通聊天

> 🍃 不是每一次对话都要分诊。
> 闲聊问候、查询历史分诊记录、追问已有结论，都由**聊天 Agent** 自然承接，并依靠会话记忆与上下文压缩保障长对话连贯。

<p align="center">
  <img src="文档/普通聊天.png" width="88%" alt="普通聊天演示" />
</p>

<p align="center">
  <sub>✨ 普通聊天演示：自由对话、边界清晰，不触发分诊流程 ✨</sub>
</p>

## 技术栈

### 后端框架
| 类别 | 技术 | 版本 |
|------|------|------|
| 语言 | Java | 17 |
| 框架 | Spring Boot | 3.4.6 |
| AI 框架 | Spring AI (Alibaba) | 1.1.2.0 |
| 构建工具 | Maven | - |

### AI / 大模型
| 类别 | 技术 | 说明 |
|------|------|------|
| 对话模型 | qwen3.8-max (DashScope) | 阿里通义，参数规模 2.4 万亿 |
| 向量模型 | text-embedding-v4 | 1536 维嵌入 |
| 重排模型 | gte-rerank-v2 | 精排打分 |
| Agent 框架 | Spring AI Alibaba Agent Framework | ReAct 路由 + 工具调用 |

### 数据存储
| 类别 | 技术 | 说明 |
|------|------|------|
| 关系数据库 | MySQL 8 | 用户、会话、病例等结构化数据 |
| 图数据库 | Neo4j | 医学知识图谱存储与推理 |
| 向量检索 | Elasticsearch 8 | 病例/症状向量索引与相似度检索 |
| 缓存 | Redis (Redisson) | 会话状态缓存、分布式锁 |

### 持久层 / 工具库
| 类别 | 技术 | 版本 |
|------|------|------|
| ORM | MyBatis-Plus | 3.5.11 |
| 对象映射 | MapStruct | 1.6.3 |
| 简化 | Lombok | - |
| 认证 | JJWT | 0.12.5 |
| 工具 | xk-time | 3.2.4 |

## 项目结构

```
Consultation_Assistant/
├── medical/                        # Spring Boot 后端
│   ├── src/main/java/com/medical/assistant/
│   │   ├── bo/                     # 业务对象
│   │   ├── config/                 # 配置类 (AI、ES、Neo4j、密码)
│   │   ├── constant/               # 常量定义
│   │   ├── controller/             # REST 控制器
│   │   ├── dto/                    # 数据传输对象
│   │   ├── entity/                 # 数据库实体
│   │   ├── exception/              # 异常处理
│   │   ├── mapper/                 # MyBatis Mapper
│   │   ├── properties/             # 配置属性类
│   │   ├── security/               # JWT 拦截与鉴权
│   │   ├── service/                # 业务逻辑层
│   │   ├── store/                  # 状态存储 (会话、知识图谱等)
│   │   ├── tool/                   # Agent 工具 (病例检索、急诊评估)
│   │   ├── util/                   # 工具类
│   │   ├── vo/                     # 视图对象
│   │   └── workflow/               # 分诊工作流 (节点编排)
│   └── src/main/resources/
│       └── application.yml         # 应用配置
├── front.jar                       # 前端构建产物
├── medical.sql                     # 数据库初始化脚本
└── neo4j.dump                      # Neo4j 知识图谱数据导出
```

## 分诊工作流

系统通过可编排的工作流节点驱动一次完整的分诊流程：

```
用户提问 → 意图路由 → 症状对齐 → 追问补全 → 证据检索(ES+Rerank)
    → 知识图谱推理 → 紧急评估 → 疾病推断 → 科室分诊 → 病历生成
```

核心节点包括：
- **SubjectResolveNode**：理解用户主诉
- **SymptomAlignAskNode / SelectNode**：症状归一与对齐
- **SlotExtractNode**：提取关键槽位信息
- **RetrieveEvidenceNode**：从病例库向量检索相似证据
- **EmergencyAssessNode**：紧急程度评估
- **ComposeAnswerNode**：最终病历与建议生成

### 🩺 分诊聊天实录

> 🏥 下面三张截图展示一次完整分诊的交互过程：
> 意图路由命中 → 工作流启动 → 节点多轮追问 → 中断等待用户补充 → 自动恢复执行。

<p align="center">
  <img src="文档/分诊聊天1.png" width="88%" alt="分诊聊天演示 1" />
</p>

<p align="center">
  <sub>① 🚪 分诊启动 —— <code>subject_resolve</code> 节点确认就诊人</sub>
</p>

<p align="center">
  <img src="文档/分诊聊天2.png" width="88%" alt="分诊聊天演示 2" />
</p>

<p align="center">
  <sub>② 📋 追问补全 —— <code>slot_extract / slot_plan / slot_ask</code> 节点采集生命体征与伴随症状</sub>
</p>

<p align="center">
  <img src="文档/分诊聊天3.png" width="88%" alt="分诊聊天演示 3" />
</p>

<p align="center">
  <sub>③ ⏳ 中断等待 —— 工作流在等待节点暂停，用户回复后自动恢复执行</sub>
</p>

## 快速开始

### 环境要求

- JDK 17+
- Maven 3.8+
- MySQL 8.0+
- Neo4j 5.x
- Elasticsearch 8.x
- Redis 6.0+

### 启动步骤

1. **初始化数据库**
   ```bash
   mysql -u root -p < medical.sql
   ```

2. **导入 Neo4j 知识图谱**
   ```bash
   neo4j-admin database load neo4j --path=neo4j.dump
   ```

3. **配置应用参数**（修改 `application.yml`）
   - 数据库连接地址、用户名、密码
   - Neo4j / Elasticsearch / Redis 地址
   - DashScope API Key（通过环境变量 `Alibaba_Key` 注入）

4. **启动后端服务**
   ```bash
   cd medical
   mvn spring-boot:run
   ```
   服务默认运行于 `http://localhost:9999`

5. **部署前端**
   - 将 `front.jar` 放入服务器或部署到 Nginx

## 接口概览

| 模块 | 路径 | 说明 |
|------|------|------|
| 认证 | `/api/auth/login` | 用户登录 |
| 认证 | `/api/auth/me` | 获取当前用户信息 |
| 对话 | `/api/chat/send` | 发送消息（流式响应） |
| 对话 | `/api/conversation/list` | 获取会话列表 |
| 对话 | `/api/conversation/detail` | 获取会话详情 |
| 管理 | `/api/admin/symptom-index/rebuild` | 重建症状向量索引 |

## 许可证

本项目仅供学习与研究使用。

---

<p align="center">
  <sub>🌸 Powered by Spring AI & DashScope 🌸</sub>
</p>