# 分诊助手

<p align="center">
  <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 700 320" width="700" height="320">
  <defs>
    <!-- 主标题渐变：粉色 → 橙色 → 粉色 流动 -->
    <linearGradient id="titleGrad" x1="0%" y1="0%" x2="100%" y2="0%">
      <stop offset="0%" style="stop-color:#FF6B9D">
        <animate attributeName="stop-color" values="#FF6B9D;#FF8A5C;#FFB347;#FF8A5C;#FF6B9D" dur="4s" repeatCount="indefinite"/>
      </stop>
      <stop offset="50%" style="stop-color:#FF8A5C">
        <animate attributeName="stop-color" values="#FF8A5C;#FFB347;#FF6B9D;#FF8A5C" dur="4s" repeatCount="indefinite"/>
      </stop>
      <stop offset="100%" style="stop-color:#FFB347">
        <animate attributeName="stop-color" values="#FFB347;#FF6B9D;#FF8A5C;#FFB347" dur="4s" repeatCount="indefinite"/>
      </stop>
    </linearGradient>

    <!-- 副标题渐变 -->
    <linearGradient id="subGrad" x1="0%" y1="0%" x2="100%" y2="0%">
      <stop offset="0%" stop-color="#FF8A5C"/>
      <stop offset="50%" stop-color="#FFB347"/>
      <stop offset="100%" stop-color="#FF6B9D"/>
    </linearGradient>

    <!-- 飘带渐变 -->
    <linearGradient id="ribbon1" x1="0%" y1="0%" x2="100%" y2="0%">
      <stop offset="0%" stop-color="#FF6B9D" stop-opacity="0.35"/>
      <stop offset="50%" stop-color="#FFB347" stop-opacity="0.5"/>
      <stop offset="100%" stop-color="#FF6B9D" stop-opacity="0.35"/>
    </linearGradient>

    <linearGradient id="ribbon2" x1="0%" y1="0%" x2="100%" y2="0%">
      <stop offset="0%" stop-color="#FF8A5C" stop-opacity="0.3"/>
      <stop offset="50%" stop-color="#FF6B9D" stop-opacity="0.45"/>
      <stop offset="100%" stop-color="#FF8A5C" stop-opacity="0.3"/>
    </linearGradient>

    <!-- ===== 荧光发光滤镜 ===== -->
    <filter id="neonGlow">
      <!-- 外层光晕（粉色） -->
      <feGaussianBlur in="SourceGraphic" stdDeviation="8" result="glow1"/>
      <feColorMatrix in="glow1" type="matrix" values="1 0 0 0 0
                                                      0 0.3 0 0 0
                                                      0 0.5 0 0 0
                                                      0 0 0 0.8 0" result="pinkGlow"/>
      <!-- 中层光晕（橙色） -->
      <feGaussianBlur in="SourceGraphic" stdDeviation="4" result="glow2"/>
      <feColorMatrix in="glow2" type="matrix" values="1 0 0 0 0
                                                      0 0.5 0 0 0
                                                      0 0.1 0 0 0
                                                      0 0 0 0.6 0" result="orangeGlow"/>
      <!-- 合并所有光晕 + 原始文字 -->
      <feMerge>
        <feMergeNode in="pinkGlow"/>
        <feMergeNode in="orangeGlow"/>
        <feMergeNode in="glow2"/>
        <feMergeNode in="SourceGraphic"/>
      </feMerge>
    </filter>

    <!-- 柔和发光（副标题用） -->
    <filter id="softNeon">
      <feGaussianBlur in="SourceGraphic" stdDeviation="3" result="blur"/>
      <feColorMatrix in="blur" type="matrix" values="1 0 0 0 0
                                                     0 0.3 0 0 0
                                                     0 0.5 0 0 0
                                                     0 0 0 0.5 0"/>
      <feMerge>
        <feMergeNode in="blur"/>
        <feMergeNode in="SourceGraphic"/>
      </feMerge>
    </filter>

    <!-- 樱花滤镜（边缘柔化） -->
    <filter id="sakuraBlur">
      <feGaussianBlur stdDeviation="0.5"/>
    </filter>
  </defs>

  <!-- ==================== 樱花 ==================== -->

  <!-- 樱花 1 号 -->
  <g transform="translate(80, 40)">
    <animateTransform attributeName="transform" type="translate" 
      values="80,40; 70,80; 60,120; 50,160; 40,200" dur="8s" repeatCount="indefinite"/>
    <g opacity="0.8">
      <circle cx="0" cy="0" r="4" fill="#FFB7C5" filter="url(#sakuraBlur)">
        <animate attributeName="opacity" values="0.8;0.4;0.8" dur="2s" repeatCount="indefinite"/>
      </circle>
      <circle cx="-3" cy="-2" r="3" fill="#FF9CB5" opacity="0.6"/>
      <circle cx="3" cy="-2" r="3" fill="#FF9CB5" opacity="0.6"/>
      <circle cx="0" cy="2" r="2.5" fill="#FFD1DC" opacity="0.5"/>
    </g>
  </g>

  <!-- 樱花 2 号 -->
  <g transform="translate(620, 20)">
    <animateTransform attributeName="transform" type="translate" 
      values="620,20; 630,70; 640,120; 650,170; 660,220" dur="10s" repeatCount="indefinite" begin="1s"/>
    <g opacity="0.7">
      <circle cx="0" cy="0" r="3.5" fill="#FFC8D6" filter="url(#sakuraBlur)">
        <animate attributeName="opacity" values="0.7;0.3;0.7" dur="2.5s" repeatCount="indefinite" begin="0.5s"/>
      </circle>
      <circle cx="-2.5" cy="-1.5" r="2.5" fill="#FFAFC5" opacity="0.5"/>
      <circle cx="2.5" cy="-1.5" r="2.5" fill="#FFAFC5" opacity="0.5"/>
    </g>
  </g>

  <!-- 樱花 3 号 -->
  <g transform="translate(150, 250)">
    <animateTransform attributeName="transform" type="translate" 
      values="150,250; 140,210; 130,170; 120,130; 110,90" dur="9s" repeatCount="indefinite" begin="0.5s"/>
    <g opacity="0.6">
      <circle cx="0" cy="0" r="3" fill="#FFB7C5" filter="url(#sakuraBlur)">
        <animate attributeName="opacity" values="0.6;0.2;0.6" dur="3s" repeatCount="indefinite" begin="1s"/>
      </circle>
      <circle cx="-2" cy="-1.5" r="2" fill="#FF9CB5" opacity="0.4"/>
      <circle cx="2" cy="-1.5" r="2" fill="#FF9CB5" opacity="0.4"/>
    </g>
  </g>

  <!-- 樱花 4 号 -->
  <g transform="translate(550, 230)">
    <animateTransform attributeName="transform" type="translate" 
      values="550,230; 560,190; 570,150; 580,110; 590,70" dur="11s" repeatCount="indefinite" begin="2s"/>
    <g opacity="0.65">
      <circle cx="0" cy="0" r="3.5" fill="#FFD1DC" filter="url(#sakuraBlur)">
        <animate attributeName="opacity" values="0.65;0.25;0.65" dur="2.8s" repeatCount="indefinite" begin="0.3s"/>
      </circle>
      <circle cx="-3" cy="-1" r="2.5" fill="#FFB7C5" opacity="0.45"/>
      <circle cx="3" cy="-1" r="2.5" fill="#FFB7C5" opacity="0.45"/>
    </g>
  </g>

  <!-- 樱花 5 号 -->
  <g transform="translate(350, -20)">
    <animateTransform attributeName="transform" type="translate" 
      values="350,-20; 345,40; 340,100; 335,160; 330,220" dur="12s" repeatCount="indefinite" begin="3s"/>
    <g opacity="0.55">
      <circle cx="0" cy="0" r="2.5" fill="#FFC8D6" filter="url(#sakuraBlur)">
        <animate attributeName="opacity" values="0.55;0.15;0.55" dur="3.2s" repeatCount="indefinite" begin="0.8s"/>
      </circle>
      <circle cx="-2" cy="-1" r="1.8" fill="#FFAFC5" opacity="0.35"/>
      <circle cx="2" cy="-1" r="1.8" fill="#FFAFC5" opacity="0.35"/>
    </g>
  </g>

  <!-- 樱花 6 号（右侧飘落） -->
  <g transform="translate(680, 60)">
    <animateTransform attributeName="transform" type="translate" 
      values="680,60; 670,110; 660,160; 650,210; 640,260" dur="7s" repeatCount="indefinite" begin="1.5s"/>
    <g opacity="0.6">
      <circle cx="0" cy="0" r="3" fill="#FFB7C5" filter="url(#sakuraBlur)">
        <animate attributeName="opacity" values="0.6;0.2;0.6" dur="2.2s" repeatCount="indefinite" begin="0.6s"/>
      </circle>
      <circle cx="-2" cy="-1.5" r="2" fill="#FF9CB5" opacity="0.4"/>
      <circle cx="2" cy="-1.5" r="2" fill="#FF9CB5" opacity="0.4"/>
    </g>
  </g>

  <!-- ===== 飘带 1：上方弧形 ===== -->
  <path d="M 60 100 Q 200 60 350 85 Q 500 110 640 100" stroke="url(#ribbon1)" stroke-width="3.5" fill="none" stroke-linecap="round">
    <animate attributeName="d" 
      values="M 60 100 Q 200 60 350 85 Q 500 110 640 100;
              M 60 105 Q 200 65 350 90 Q 500 115 640 105;
              M 60 100 Q 200 60 350 85 Q 500 110 640 100" 
      dur="5s" repeatCount="indefinite"/>
    <animate attributeName="opacity" values="0.5;0.25;0.5" dur="3s" repeatCount="indefinite"/>
  </path>
  <!-- 飘带 1 伴影 -->
  <path d="M 60 100 Q 200 60 350 85 Q 500 110 640 100" stroke="url(#ribbon2)" stroke-width="7" fill="none" stroke-linecap="round" opacity="0.12">
    <animate attributeName="d" 
      values="M 60 100 Q 200 60 350 85 Q 500 110 640 100;
              M 60 105 Q 200 65 350 90 Q 500 115 640 105;
              M 60 100 Q 200 60 350 85 Q 500 110 640 100" 
      dur="5s" repeatCount="indefinite"/>
  </path>

  <!-- ===== 飘带 2：下方弧形 ===== -->
  <path d="M 80 210 Q 250 250 400 220 Q 550 190 620 210" stroke="url(#ribbon2)" stroke-width="3" fill="none" stroke-linecap="round">
    <animate attributeName="d" 
      values="M 80 210 Q 250 250 400 220 Q 550 190 620 210;
              M 80 205 Q 250 245 400 215 Q 550 185 620 205;
              M 80 210 Q 250 250 400 220 Q 550 190 620 210" 
      dur="4.5s" repeatCount="indefinite"/>
    <animate attributeName="opacity" values="0.4;0.2;0.4" dur="3.5s" repeatCount="indefinite"/>
  </path>
  <path d="M 80 210 Q 250 250 400 220 Q 550 190 620 210" stroke="url(#ribbon1)" stroke-width="6" fill="none" stroke-linecap="round" opacity="0.1">
    <animate attributeName="d" 
      values="M 80 210 Q 250 250 400 220 Q 550 190 620 210;
              M 80 205 Q 250 245 400 215 Q 550 185 620 205;
              M 80 210 Q 250 250 400 220 Q 550 190 620 210" 
      dur="4.5s" repeatCount="indefinite"/>
  </path>

  <!-- ===== 左右装饰飘带 ===== -->
  <path d="M 35 160 Q 20 170 30 210 Q 40 240 25 260" stroke="url(#ribbon1)" stroke-width="2.5" fill="none" stroke-linecap="round">
    <animate attributeName="d" 
      values="M 35 160 Q 20 170 30 210 Q 40 240 25 260;
              M 35 155 Q 25 165 35 205 Q 45 235 30 255;
              M 35 160 Q 20 170 30 210 Q 40 240 25 260" 
      dur="6s" repeatCount="indefinite"/>
    <animate attributeName="opacity" values="0.4;0.15;0.4" dur="4s" repeatCount="indefinite"/>
  </path>

  <path d="M 665 130 Q 680 140 670 180 Q 660 210 675 240" stroke="url(#ribbon2)" stroke-width="2.5" fill="none" stroke-linecap="round">
    <animate attributeName="d" 
      values="M 665 130 Q 680 140 670 180 Q 660 210 675 240;
              M 665 135 Q 675 145 665 185 Q 655 215 670 245;
              M 665 130 Q 680 140 670 180 Q 660 210 675 240" 
      dur="5.5s" repeatCount="indefinite"/>
    <animate attributeName="opacity" values="0.35;0.12;0.35" dur="3.8s" repeatCount="indefinite"/>
  </path>

  <!-- ===== 装饰光点 ===== -->
  <circle cx="160" cy="72" r="2" fill="#FF6B9D" opacity="0.4">
    <animate attributeName="opacity" values="0.4;0.05;0.4" dur="2.5s" repeatCount="indefinite"/>
    <animate attributeName="cy" values="72;68;72" dur="3s" repeatCount="indefinite"/>
  </circle>
  <circle cx="540" cy="85" r="1.8" fill="#FFB347" opacity="0.35">
    <animate attributeName="opacity" values="0.35;0.05;0.35" dur="2.8s" repeatCount="indefinite" begin="0.5s"/>
    <animate attributeName="cy" values="85;81;85" dur="3.2s" repeatCount="indefinite"/>
  </circle>
  <circle cx="320" cy="240" r="2" fill="#FF8A5C" opacity="0.35">
    <animate attributeName="opacity" values="0.35;0.05;0.35" dur="3s" repeatCount="indefinite" begin="1s"/>
    <animate attributeName="cy" values="240;236;240" dur="3.5s" repeatCount="indefinite"/>
  </circle>
  <circle cx="480" cy="205" r="1.8" fill="#FF6B9D" opacity="0.3">
    <animate attributeName="opacity" values="0.3;0.03;0.3" dur="2.2s" repeatCount="indefinite" begin="1.5s"/>
    <animate attributeName="cy" values="205;201;205" dur="2.8s" repeatCount="indefinite"/>
  </circle>
  <circle cx="55" cy="195" r="1.5" fill="#FFB347" opacity="0.25">
    <animate attributeName="opacity" values="0.25;0.03;0.25" dur="3.5s" repeatCount="indefinite" begin="0.8s"/>
  </circle>
  <circle cx="650" cy="160" r="1.5" fill="#FF8A5C" opacity="0.25">
    <animate attributeName="opacity" values="0.25;0.03;0.25" dur="3s" repeatCount="indefinite" begin="1.2s"/>
  </circle>

  <!-- ===== 主标题：分诊助手（花体适度 + 荧光） ===== -->
  <text x="350" y="140" text-anchor="middle" font-family="'华文楷体','KaiTi','华文行楷','Microsoft YaHei',cursive" font-size="78" font-weight="bold" fill="url(#titleGrad)" filter="url(#neonGlow)">
    分诊助手
    <animate attributeName="letter-spacing" values="4;10;4" dur="4s" repeatCount="indefinite"/>
  </text>

  <!-- ===== 副标题（荧光） ===== -->
  <text x="350" y="188" text-anchor="middle" font-family="'Microsoft YaHei','PingFang SC',sans-serif" font-size="22" fill="url(#subGrad)" opacity="0.9" filter="url(#softNeon)">
    基于 SpringAI, Neo4j 实现
    <animate attributeName="opacity" values="0.9;0.55;0.9" dur="3s" repeatCount="indefinite"/>
    <animate attributeName="dy" values="0;-2;0" dur="3s" repeatCount="indefinite"/>
  </text>

  <!-- ===== 底部装饰线 ===== -->
  <line x1="180" y1="250" x2="520" y2="250" stroke="url(#ribbon1)" stroke-width="1.2" opacity="0.2">
    <animate attributeName="x1" values="180;200;180" dur="6s" repeatCount="indefinite"/>
    <animate attributeName="x2" values="520;500;520" dur="6s" repeatCount="indefinite"/>
    <animate attributeName="opacity" values="0.2;0.05;0.2" dur="4s" repeatCount="indefinite"/>
  </line>

</svg>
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