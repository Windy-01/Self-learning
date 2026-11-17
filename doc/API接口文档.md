# SelfLearning 错题整理平台 · API 接口文档

> 代码基线：`src/main/java/com/_work/selflearning`（controller / service / repositoty / mapper 全量）
> 生成时间：2026-11-16
> 覆盖范围：5 个 Controller，共 35 个接口

---

## 1. 总览

### 1.1 基础信息

| 项目 | 值 |
|---|---|
| 协议 | HTTP |
| 端口 | `${SERVER_PORT}`（无默认值，必须由环境变量提供） |
| Context Path | 无，接口直接挂在根路径 |
| 请求编码 | UTF-8 |
| JSON 库 | Jackson 2（`com.fasterxml.jackson`） |
| 时间格式 | `yyyy-MM-ddTHH:mm:ss`，**不带时区偏移**（`LocalDateTime`，即库里存什么就返回什么） |
| 小数格式 | JSON number（`BigDecimal` 原样输出，如 `0.75`、`12.50`） |

### 1.2 认证与身份

当前为 demo 阶段，**不需要登录**：

- `AuthFilter` 对每个请求无条件写入一个认证对象，principal 固定为 `Long 1`；
- `WebSecurityConfig` 只要求 `anyRequest().authenticated()`，而上面的过滤器已经满足，所以任何请求都能通过；
- **客户端不需要传 token、不需要传 userid**。所有接口的「当前学生」都由服务端从 `SecurityContextHolder` 取，路径与请求体里都没有 `userid` 参数。

> 换成真实登录时，只需让 `AuthFilter` 从 token 解析出 userid 塞进 principal，接口签名不变。

### 1.3 请求约定

| 场景 | 用法 |
|---|---|
| 查询参数 | `@RequestParam`，既可走 query string，也可走 `application/x-www-form-urlencoded` 表单体 |
| JSON 请求体 | `Content-Type: application/json`（仅 `PUT /api/question/{id}`、`POST /api/overview/{id}/submit`） |
| 文件上传 | `Content-Type: multipart/form-data`，**part 名称见各接口说明，不能改** |
| 路径参数 | `{id}` 一律是 `Long`，传非数字返回 400（不是 500） |

### 1.4 响应约定

统一返回 `ResponseEntity`，成功为 `200 OK`，无 `204`、无统一包装层（没有 `code/message/data` 外壳）。

**⚠️ 字段命名风格不统一（前端务必注意）**

| 出参类型 | 命名风格 | 示例 |
|---|---|---|
| DTO（`dto/` 包下的 record） | **camelCase** | `questionId`、`imageUrls`、`createdAt` |
| 实体（`entity/` 包下直接返回的类） | **snake_case** | `tag_id`、`review_sheet_id`、`score_rate` |

具体哪些接口返回实体，在每节都标注了。**这是当前代码的真实行为，不是笔误**；后续若统一，会是一次破坏性变更。

**布尔结果的语义**：`{"deleted": false}`、`{"renamed": false}`、`{"removed": false}` 这类返回 **仍然是 200**，表示「目标不存在 / 无权限操作 / 本来就没这条」，不是错误。真正的前置校验失败（如题目不存在）才会返回 404。

### 1.5 错误响应

所有异常由 `GlobalExceptionHandler` 转成 `{"error": "..."}`：

```json
{ "error": "题目不存在或不属于当前学生：42" }
```

| 异常类型 | HTTP 状态 | 典型场景 |
|---|---|---|
| `NoSuchElementException` | **404** | 题目 / 复习卷不存在或不属于当前学生 |
| `IllegalArgumentException` | **400** | 参数缺失、题干 JSON 不合法、得分越界、没有可抽的题目 |
| `IllegalStateException` | **409** | 复习卷已提交 / 已作废后又提交 |
| 其他 `Exception` | **500** | 数据库、MinIO、ES 不可用；错误体固定为 `{"error":"Internal Server Error"}`，详情只在服务端日志 |

框架层的 400（如路径参数类型不匹配、请求体缺失、multipart 缺 part）由 Spring 自己处理，返回的不是 `{"error": ...}` 结构，前端需同时兼容。

---

## 2. 数据结构

### 2.1 `QuestionContent` —— 题干 JSON

题目的 `content` 字段在库里存的就是这段 JSON 的字符串，接口里作为**对象**返回、作为**字符串**提交。

```json
{
  "question_id": 12,
  "userid": 1,
  "type": "single_choice",
  "choice_mode": "single",
  "stem_markup": "已知函数 $f(x)=x^2$，则 $f(1)$ 等于（  ）",
  "options": [
    { "key": "A", "markup": "1" },
    { "key": "B", "markup": "2" }
  ]
}
```

| 字段 | 类型 | 说明 |
|---|---|---|
| `question_id` | number \| null | **不可信**，见下方警告 |
| `userid` | number \| null | **不可信**，同上 |
| `type` | string | 题型，如 `single_choice`、`fill_blank`、`solution` |
| `choice_mode` | string | 选择模式，如 `single`、`multiple` |
| `stem_markup` | string | 题干，Markdown + LaTeX |
| `options` | array | 选项列表，非选择题可为 `null` 或空数组；元素为 `{key, markup}` |

> ⚠️ **`content.question_id` 和 `content.userid` 可能为 `null`**。
> `POST /api/question/upload` 是把客户端传来的 JSON 原样落库，服务端不会回填这两个字段；读取时也不会。
> **永远以响应顶层的 `questionId` 为准**，不要从 `content` 里取 ID。

### 2.2 枚举值

**题目状态 `question.status`**

| 值 | 含义 |
|---|---|
| `unresolved` | 未解决（新建时默认） |
| `resolved` | 已解决 |

筛选参数按字符串精确匹配，传其他值不会报错，只会返回空列表。

**复习卷状态 `reviewsheet.status`**

| 值 | 含义 | 说明 |
|---|---|---|
| `0` | 已生成待作答 | 生成后的初始状态 |
| `1` | 作答中 | 预留，当前没有接口会置为 1 |
| `2` | 已提交 | 只能由 `POST /{id}/submit` 产生 |
| `3` | 已作废 | 由 `POST /{id}/cancel` 产生 |

**作答来源 `answerrecord.source_type`**

| 值 | 含义 |
|---|---|
| `review_sheet` | 复习卷作答（服务端写入，客户端不能指定） |
| `question_practice` | 单题练习作答（当前无对应接口） |

### 2.3 出参对象

**`TagEntity`**（snake_case）

| 字段 | 类型 | 说明 |
|---|---|---|
| `tag_id` | number | 标签 ID |
| `userid` | number | 归属学生；`0` 表示系统预置 |
| `name` | string | 标签名 |

**`KnowledgePointEntity`**（snake_case）

| 字段 | 类型 | 说明 |
|---|---|---|
| `knowledge_point_id` | number | 知识点 ID |
| `userid` | number | 归属学生；`0` 表示系统预置 |
| `name` | string | 知识点名 |

**`LabelStat`**（snake_case，聚合结果，非表实体）

| 字段 | 类型 | 说明 |
|---|---|---|
| `tag_id` | number | 标签 ID |
| `name` | string | 标签名 |
| `question_count` | number | 该标签下当前学生的题目数 |
| `attempted_count` | number | 其中至少完成过一次已评分作答的题目数；`0` 表示这批题都还没做过 |
| `score_rate` | number \| null | 通过率 = 累计得分 / 累计满分；**没有任何已评分作答时为 `null`** |

**`KnowledgeStat`**（snake_case，聚合结果，非表实体）

| 字段 | 类型 | 说明 |
|---|---|---|
| `knowledge_point_id` | number | 知识点 ID |
| `name` | string | 知识点名 |
| `question_count` | number | 该知识点下当前学生的题目数 |
| `attempt_count` | number | 已评分作答次数合计 |
| `total_score` | number | 累计得分 |
| `total_max_score` | number | 累计满分 |
| `score_rate` | number \| null | `total_score / total_max_score`；**从未有效作答时为 `null`** |

**`LearningStat`**（snake_case，聚合结果，非表实体）

| 字段 | 类型 | 说明 |
|---|---|---|
| `total_questions` | number | 题目总数 |
| `resolved_count` | number | 已解决题目数（`status = resolved`） |
| `unresolved_count` | number | 未解决题目数（`status = unresolved`） |
| `attempted_questions` | number | 至少完成过一次已评分作答的题目数 |
| `attempt_count` | number | 已评分作答次数合计 |
| `total_score` | number | 累计得分 |
| `total_max_score` | number | 累计满分 |
| `score_rate` | number \| null | 总体得分率；没有任何已评分作答时为 `null` |

**`ReviewSheetEntity`**（snake_case）

| 字段 | 类型 | 说明 |
|---|---|---|
| `review_sheet_id` | number | 复习卷 ID |
| `userid` | number | 归属学生 |
| `title` | string \| null | 卷标题 |
| `status` | number | 0/1/2/3，见 2.2 |
| `question_count` | number | 实际写入的题目数 |
| `total_score` | number | 总分（未提交时为 0） |
| `total_max_score` | number | 总满分（未提交时为 0） |
| `score_rate` | number \| null | 总得分率；`total_max_score` 为 0 时为 `null` |
| `created_at` | string | 生成时间 |
| `submitted_at` | string \| null | 提交时间，未提交为 `null` |
| `updated_at` | string | 更新时间 |

**`QuestionStatEntity`**（snake_case，题目维度统计）

| 字段 | 类型 | 说明 |
|---|---|---|
| `userid` | number | 学生 |
| `question_id` | number | 题目 |
| `attempt_count` | number | 已评分作答次数 |
| `total_score` | number | 累计得分 |
| `total_max_score` | number | 累计满分 |
| `score_rate` | number \| null | 得分率，未作答时为 `null` |
| `updated_at` | string | 更新时间 |

---

## 3. 接口索引

| 编号 | 方法 | 路径 | 说明 | 成功响应 |
|---|---|---|---|---|
| Q1 | GET | `/api/question/search` | 关键词搜索（ES） | `SearchResponse` |
| Q2 | POST | `/api/question/img/upload` | 单图上传 | `UploadedImage` |
| Q3 | POST | `/api/question/upload` | 试卷图 + 题干建题 | `{questionId}` |
| Q4 | GET | `/api/question/history` | 题目列表 | `QuestionSummary[]` |
| Q5 | GET | `/api/question/{id}` | 题目详情 | `QuestionDetail` |
| Q6 | PUT | `/api/question/{id}` | 局部更新 | `QuestionDetail` |
| Q7 | DELETE | `/api/question/{id}` | 删除题目（级联） | `{deleted}` |
| Q8 | GET | `/api/question/{id}/labels` | 题目标签 | `TagEntity[]` |
| Q9 | PUT | `/api/question/{id}/label/add` | 挂标签 | `{added}` |
| Q10 | DELETE | `/api/question/{id}/label/del` | 摘标签 | `{removed}` |
| Q11 | GET | `/api/question/{id}/knowledges` | 题目知识点 | `KnowledgePointEntity[]` |
| Q12 | PUT | `/api/question/{id}/knowledge/add` | 挂知识点 | `{added}` |
| Q13 | DELETE | `/api/question/{id}/knowledge/del` | 摘知识点 | `{removed}` |
| Q14 | GET | `/api/question/{id}/history` | 该题作答历史 | `AnswerRecordView[]` |
| L1 | GET | `/api/label` | 标签列表（含系统） | `TagEntity[]` |
| L2 | GET | `/api/label/search` | 标签名搜索 | `TagEntity[]` |
| L3 | POST | `/api/label/create` | 创建标签（幂等） | `TagEntity` |
| L4 | PUT | `/api/label/{id}/rename` | 改名 | `{renamed}` |
| L5 | DELETE | `/api/label/{id}` | 删除标签 | `{deleted}` |
| L6 | POST | `/api/label/merge` | 合并标签 | `{merged}` |
| L7 | GET | `/api/label/statistics` | 标签题目数统计 | `LabelStat[]` |
| K1 | GET | `/api/knowledge` | 知识点列表（含系统） | `KnowledgePointEntity[]` |
| K2 | GET | `/api/knowledge/mine` | 只看自己的 | `KnowledgePointEntity[]` |
| K3 | GET | `/api/knowledge/statistics` | 掌握度统计 | `KnowledgeStat[]` |
| K4 | GET | `/api/knowledge/search` | 知识点名搜索 | `KnowledgePointEntity[]` |
| K5 | POST | `/api/knowledge/create` | 创建（幂等） | `KnowledgePointEntity` |
| K6 | PUT | `/api/knowledge/{id}/rename` | 改名 | `{renamed}` |
| K7 | DELETE | `/api/knowledge/{id}` | 删除 | `{deleted}` |
| O1 | POST | `/api/overview/generate` | 生成复习卷 | `ReviewSheetDetail` |
| O2 | GET | `/api/overview/{id}` | 复习卷详情 | `ReviewSheetDetail` |
| O3 | DELETE | `/api/overview/{id}` | 删除复习卷 | `{deleted}` |
| O4 | POST | `/api/overview/{id}/submit` | 交卷 | `ReviewSheetEntity` |
| O5 | POST | `/api/overview/{id}/cancel` | 作废 | `{cancelled}` |
| O6 | GET | `/api/overview/history` | 复习卷历史 | `ReviewSheetEntity[]` |
| S1 | GET | `/api/statistics/overview` | 学情总览 | `LearningStat` |

---

## 4. 题目接口 `/api/question`

### Q1 搜索题目

```
GET /api/question/search?keyword=函数&page=0&size=10
```

走 Elasticsearch，**只搜题干与选项文本**，不搜答案；结果强制按当前学生过滤，不会跨学生返回。

| 参数 | 类型 | 必填 | 默认 | 说明 |
|---|---|---|---|---|
| `keyword` | string | 否 | — | 空或空白 = 返回该学生全部题目 |
| `page` | int | 否 | `0` | **从 0 开始** |
| `size` | int | 否 | `10` | 每页条数；`<=0` 取 10，**服务端上限 100** |

```json
{
  "total": 37,
  "page": 0,
  "size": 10,
  "items": [
    {
      "questionId": 128,
      "type": "single_choice",
      "choiceMode": "single",
      "stemMarkup": "已知函数 $f(x)=x^2$，则 $f(1)$ 等于（  ）"
    }
  ]
}
```

**说明**

- 响应里的 `page` / `size` 是**请求原样回显**；如果传了 `size=500`，响应仍显示 `500`，但实际只返回 100 条。
- `total` 受 ES `track_total_hits` 默认上限 10000 影响，超过会截断在 10000（分页本身不受影响）。
- ES 是近实时索引（默认 1 秒 refresh），**新建/修改题目后立刻搜索可能搜不到**。
- 搜索只返回题干，**不带图片**；需要图片请再调 Q5。
- ES 不可用时返回 500。

### Q2 单图上传

```
POST /api/question/img/upload
Content-Type: multipart/form-data

img=<file>
```

| part | 类型 | 必填 | 说明 |
|---|---|---|---|
| `img` | file | 是 | **part 名固定为 `img`** |

```json
{
  "key": "q/2026/11/8f3c1a2e-....jpg",
  "url": "http://minio:9000/selflearning/q/2026/11/8f3c...jpg?X-Amz-...=..."
}
```

**说明**

- `key` 是要落库到 `image_keys` 的值，`url` 是**预签名地址，有效期 30 分钟**，不要缓存到库或前端本地存储。
- 前端裁切流程：先用本接口逐张上传，拿到 key 列表，再调 Q3 或 Q6 提交。
- 文件为空 → 400 `上传文件为空`。
- MinIO 不可用 → 500。

### Q3 上传试卷图并建题

```
POST /api/question/upload
Content-Type: multipart/form-data

file=<图片>
content={"type":"single_choice","choice_mode":"single","stem_markup":"...","options":[...]}
```

| part | 类型 | 必填 | 说明 |
|---|---|---|---|
| `file` | file | 是 | **part 名固定为 `file`** |
| `content` | string | 是 | 题干 JSON **字符串**（`QuestionContent` 序列化后的文本） |

```json
{ "questionId": 129 }
```

**服务端行为**

1. 校验 `content` 必须是合法 JSON（结构见 2.1），否则 400 `题干 JSON 不合法：...`；
2. 图片写入 MinIO，key 前缀 `q/`；
3. 建一条上传批次（`questionbatch`，`source_type = "photo"`，原图 key 前缀 `b/`）；
4. 建题目：`status` 固定 `unresolved`，`source` 为 `null`，`image_keys` 只含这一张图；
5. 事务提交后异步同步 ES（同步失败只记 `searchsync` 待重试，不影响接口成功）。

> 只支持**一图一题**。多题裁切请走 Q2 上传多张图 → Q6 更新 `imageKeys`。
>
> ⚠️ 本接口的形态**待重构**：与「前端先裁切/OCR，再提交全量题目信息」的流程不符，且整卷原图与题目图共用同一 key（删题会误删批次原图）。详见 10.1。

### Q4 题目列表

```
GET /api/question/history?status=unresolved
```

| 参数 | 类型 | 必填 | 说明 |
|---|---|---|---|
| `status` | string | 否 | `unresolved` / `resolved`；不传 = 全部；空白等同不传 |

```json
[
  {
    "questionId": 129,
    "type": "single_choice",
    "choiceMode": "single",
    "stemMarkup": "已知函数 $f(x)=x^2$……",
    "status": "unresolved",
    "source": null,
    "imageUrls": ["http://minio:9000/...?X-Amz-..."],
    "createdAt": "2026-11-16T18:10:56"
  }
]
```

**说明**

- **不分页，返回全量**。数据量大时需要注意响应体积。
- 不返回答案。
- `imageUrls` 是预签名地址（30 分钟有效），**每张图都会单独发一次签名请求**，图片多时这个接口会变慢。
- `content` 解析失败的脏数据不会让整个列表失败，对应项的 `type` / `choiceMode` / `stemMarkup` 返回 `null`。

### Q5 题目详情

```
GET /api/question/{id}
```

```json
{
  "questionId": 129,
  "content": {
    "question_id": null,
    "userid": null,
    "type": "single_choice",
    "choice_mode": "single",
    "stem_markup": "已知函数 $f(x)=x^2$……",
    "options": [{ "key": "A", "markup": "1" }]
  },
  "imageUrls": ["http://minio:9000/...?X-Amz-..."],
  "answer": "A",
  "answerImageUrls": [],
  "status": "unresolved",
  "source": null,
  "createdAt": "2026-11-16T18:10:56",
  "tags": [{ "tag_id": 3, "userid": 1, "name": "三角函数" }],
  "knowledgePoints": [{ "knowledge_point_id": 7, "userid": 0, "name": "三角恒等变换" }],
  "stat": {
    "userid": 1,
    "question_id": 129,
    "attempt_count": 2,
    "total_score": 12.00,
    "total_max_score": 20.00,
    "score_rate": 0.6000,
    "updated_at": "2026-11-16T18:00:00"
  }
}
```

**说明**

- `answer` 为 `null` 表示这题还没录答案；`answerImageUrls` 无图时是 `[]` 而不是 `null`。
- `stat` 为 `null` 表示这题从未被评分过。
- `tags` / `knowledgePoints` 是**实体直出，snake_case**。
- 题目不存在或不属于当前学生 → 404。

### Q6 局部更新题目

```
PUT /api/question/{id}
Content-Type: application/json
```

```json
{
  "content": "{\"type\":\"single_choice\",\"stem_markup\":\"...\"}",
  "source": "2026 秋期中考",
  "status": "resolved",
  "imageKeys": ["q/2026/11/a.jpg", "q/2026/11/b.jpg"],
  "answer": "A",
  "answerImageKeys": ["a/2026/11/c.jpg"]
}
```

| 字段 | 类型 | 必填 | 说明 |
|---|---|---|---|
| `content` | string | 否 | 题干 JSON **字符串**；必须合法，否则 400 |
| `source` | string | 否 | 来源文本 |
| `status` | string | 否 | `unresolved` / `resolved` |
| `imageKeys` | string[] | 否 | 整体覆盖题干图片；传 `[]` 即清空图片 |
| `answer` | string | 否 | 答案/解析正文；**非 null 时才处理答案** |
| `answerImageKeys` | string[] | 否 | 答案图片；**仅当 `answer` 非 null 时生效** |

**核心语义：字段为 `null`（或未出现）= 不修改该字段。**

- 因此**无法通过本接口把 `source` 或答案清空成 `null`**（只能改成空字符串）。
- `answerImageKeys` 传 `null` 时保留原答案图片；传 `[]` 才是清空。
- `content` 变化会触发 ES 重新索引（事务提交后）；只改 `status` 不触发（status 不进索引）。
- 返回更新后的完整 `QuestionDetail`（同 Q5）。
- 题目不存在 → 404。

### Q7 删除题目

```
DELETE /api/question/{id}
```

```json
{ "deleted": true }
```

**级联行为（同一事务）**

1. 删答案（`questionanswer`）
2. 删标签关联（`questiontag`）
3. 删知识点关联（`questionknowledgepoint`）
4. 删**当前学生**的作答记录（`answerrecord`）
5. 删题目统计（`questionstat`）
6. 删题目本身
7. 事务提交后：删 MinIO 图片对象、删 ES 文档、清 `searchsync` 残留

**说明**

- 题目不存在时返回 **200 + `{"deleted": false}`**，不是 404。
- **物理删除，不可恢复**。
- 复习卷里已生成的题目快照不受影响（快照是独立副本）。
- MinIO 删图失败只记日志，不阻断接口。

### Q8 查询题目标签

```
GET /api/question/{id}/labels
```

```json
[{ "tag_id": 3, "userid": 1, "name": "三角函数" }]
```

题目不存在 → 404。

### Q9 给题目挂标签

```
PUT /api/question/{id}/label/add?tagId=3
```

```json
{ "added": true }
```

- **幂等**：重复挂同一个标签仍返回 `true`（唯一键冲突被吞掉）。
- 题目不存在 → 404；标签不存在 → 数据库外键报错 → 500（当前未做前置校验）。

### Q10 摘掉题目标签

```
DELETE /api/question/{id}/label/del?tagId=3
```

```json
{ "removed": true }
```

`removed: false` 表示本来就没挂这个标签（仍是 200）。

### Q11 查询题目知识点

```
GET /api/question/{id}/knowledges
```

```json
[{ "knowledge_point_id": 7, "userid": 0, "name": "三角恒等变换" }]
```

### Q12 给题目挂知识点

```
PUT /api/question/{id}/knowledge/add?knowledgePointId=7
```

```json
{ "added": true }
```

幂等，语义同 Q9。

### Q13 摘掉题目知识点

```
DELETE /api/question/{id}/knowledge/del?knowledgePointId=7
```

```json
{ "removed": true }
```

### Q14 查询该题作答历史

```
GET /api/question/{id}/history
```

```json
[
  {
    "answerRecordId": 88,
    "questionId": 129,
    "reviewSheetQuestionId": 301,
    "sourceType": "review_sheet",
    "userAnswer": "B",
    "score": 0.00,
    "maxScore": 5.00
  }
]
```

**说明**

- `sourceType` 见 2.2；单题练习产生的记录 `reviewSheetQuestionId` 为 `null`。
- `score` / `maxScore` 都为 `null` 表示该次作答未评分。
- **记录本身没有时间字段**（`answerrecord` 表没有创建时间列），所以无法按时间排序或展示「什么时候做的」。

---

## 5. 标签接口 `/api/label`

标签是学生私有数据。`userid = 0` 是系统预置标签：

- **读**：包含系统标签；
- **写**：只能改/删/合并**自己创建的**标签，对系统标签操作返回 `false`（200）。

### L1 标签列表

```
GET /api/label
```

```json
[
  { "tag_id": 3, "userid": 1, "name": "三角函数" },
  { "tag_id": 1, "userid": 0, "name": "选择题" }
]
```

**不分页**，返回自己的 + 系统的全部标签。

### L2 标签搜索

```
GET /api/label/search?keyword=三角
```

| 参数 | 类型 | 必填 | 说明 |
|---|---|---|---|
| `keyword` | string | 否 | 名称模糊匹配；空或空白 = 等同 L1 全量 |

### L3 创建标签

```
POST /api/label/create?name=三角函数
```

```json
{ "tag_id": 3, "userid": 1, "name": "三角函数" }
```

- **同名幂等**：只在自己的标签里判重，已存在则直接返回已有的那条（不会报错、不会产生重复）。
- `name` 会 `trim()`；为空或空白 → 400 `标签名不能为空`。
- 系统标签同名不冲突（唯一键是 `userid + name`）。

### L4 标签改名

```
PUT /api/label/{id}/rename?name=三角恒等变换
```

```json
{ "renamed": true }
```

- 系统标签（`userid = 0`）→ `{"renamed": false}`（200）。
- 标签不存在 → `false`。
- 改成与已有标签重名 → 数据库唯一键冲突 → 500（未做前置校验）。

### L5 删除标签

```
DELETE /api/label/{id}
```

```json
{ "deleted": true }
```

- 同时删除该标签与题目的所有关联（`questiontag`），**题目本身不受影响**。
- 系统标签 → `false`。

### L6 合并标签

```
POST /api/label/merge?fromTagId=3&toTagId=8
```

```json
{ "merged": true }
```

- 把 `fromTagId` 上的题目整体迁到 `toTagId`，然后删掉 `fromTagId`。
- `fromTagId` 必须是**自己的**标签；`toTagId` 可以是系统标签（等于把自己的题目并入公共标签）。
- 以下情况返回 `{"merged": false}`（200）：任一为 `null`、两者相同、`from` 不是自己的、`to` 不存在。

### L7 标签维度统计（题目数 + 通过率）

```
GET /api/label/statistics
```

```json
[
  {
    "tag_id": 3,
    "name": "三角函数",
    "question_count": 12,
    "attempted_count": 8,
    "score_rate": 0.6250
  },
  {
    "tag_id": 1,
    "name": "选择题",
    "question_count": 5,
    "attempted_count": 0,
    "score_rate": null
  }
]
```

**说明**

- 按 `question_count` **倒序**，同数按 `tag_id` 升序。只统计当前学生自己的题目。
- **只返回挂了题目的标签**：没有任何题目的标签不会出现在结果里。
- `score_rate` 是**通过率**（累计得分 / 累计满分），不是"做对的题数占比"。为 `null` 表示该标签下所有题都没做过，前端应显示「未练习」而不是 0%。
- `attempted_count` 用来区分「没做过」和「做过但全错」：前者为 0，后者 `score_rate = 0`。
- 对应使用流程「对单个标签内的题目统计通过率和题目数量，生成图表」。

---

## 6. 知识点接口 `/api/knowledge`

与标签完全独立：标签是自由维度，知识点是结构化维度，用于**学情统计与抽题**。

### K1 知识点列表

```
GET /api/knowledge
```

自己的 + 系统预置（`userid = 0`），不分页。

```json
[
  { "knowledge_point_id": 7, "userid": 0, "name": "三角恒等变换" },
  { "knowledge_point_id": 9, "userid": 1, "name": "导数应用" }
]
```

### K2 只看自己创建的知识点

```
GET /api/knowledge/mine
```

不含系统预置。

### K3 知识点掌握度统计

```
GET /api/knowledge/statistics
```

```json
[
  {
    "knowledge_point_id": 7,
    "name": "三角恒等变换",
    "question_count": 6,
    "attempt_count": 9,
    "total_score": 31.00,
    "total_max_score": 60.00,
    "score_rate": 0.5167
  },
  {
    "knowledge_point_id": 9,
    "name": "导数应用",
    "question_count": 3,
    "attempt_count": 0,
    "total_score": 0.00,
    "total_max_score": 0.00,
    "score_rate": null
  }
]
```

**排序规则：按 `score_rate` 升序 —— 最薄弱的排在前面；`score_rate` 为 `null`（从未作答）的排在最后。**

这是「学情分析」页面的主数据源。

### K4 知识点搜索

```
GET /api/knowledge/search?keyword=三角
```

空关键词 = 等同 K1 全量。

### K5 创建知识点

```
POST /api/knowledge/create?name=导数应用
```

```json
{ "knowledge_point_id": 9, "userid": 1, "name": "导数应用" }
```

同名幂等；`name` 空白 → 400 `知识点名不能为空`。

### K6 知识点改名

```
PUT /api/knowledge/{id}/rename?name=导数综合应用
```

```json
{ "renamed": true }
```

系统知识点 / 不存在 → `false`。

### K7 删除知识点

```
DELETE /api/knowledge/{id}
```

```json
{ "deleted": true }
```

同时删除题目关联（`questionknowledgepoint`），题目本身保留。系统知识点 → `false`。

---

## 7. 复习卷接口 `/api/overview`

`{id}` 是复习卷 ID（`reviewsheet.review_sheet_id`）。

**生成时的抽题策略**：在「当前学生 + 可选标签/知识点」范围内，按 `questionstat.score_rate` 升序取题（**薄弱题优先**），从未做过的题排在做过之后，同档按 `question_id` 倒序。

### O1 生成复习卷

```
POST /api/overview/generate?number=10&tagId=3&knowledgePointId=7&title=三角函数专项
```

| 参数 | 类型 | 必填 | 默认 | 说明 |
|---|---|---|---|---|
| `number` | int | 否 | `10` | 抽题数量；`null` 或 `<=0` 取 10 |
| `tagId` | number | 否 | — | 按标签筛选，`null` 不限 |
| `knowledgePointId` | number | 否 | — | 按知识点筛选，`null` 不限 |
| `title` | string | 否 | `null` | 卷标题 |

```json
{
  "sheet": {
    "review_sheet_id": 41,
    "userid": 1,
    "title": "三角函数专项",
    "status": 0,
    "question_count": 10,
    "total_score": 0.00,
    "total_max_score": 0.00,
    "score_rate": null,
    "created_at": "2026-11-16T18:10:56",
    "submitted_at": null,
    "updated_at": "2026-11-16T18:10:56"
  },
  "items": [
    {
      "reviewSheetQuestionId": 501,
      "seqNo": 1,
      "questionId": 128,
      "content": { "type": "single_choice", "stem_markup": "……", "options": [] },
      "imageUrls": ["http://minio:9000/...?X-Amz-..."]
    }
  ]
}
```

**服务端行为**

1. 按条件抽题；一道都没有 → 400 `没有符合条件的题目，无法生成复习卷`；
2. 去重保序，逐题校验存在性（不存在的跳过）；
3. 建卷头（`status = 0`，`question_count` 取**实际写入数**）；
4. 按 `seq_no` 从 1 开始写题目快照：题干、图片 key、**答案快照**；
5. 返回详情（不含答案）。

> 快照的意义：之后题目被修改或删除，这张卷的判分依据不变。

### O2 复习卷详情

```
GET /api/overview/{id}
```

结构同 O1 的响应。

**说明**

- `items` 按 `seq_no` 升序。
- **不返回答案快照**（答案只在服务端用于判分），作答端拿不到答案。
- `imageUrls` 来自快照里的 key，**即使原题图片已改，这里仍是抽题当时的图**。
- 卷不存在或不属于当前学生 → 404。

### O3 删除复习卷

```
DELETE /api/overview/{id}
```

```json
{ "deleted": true }
```

- 删卷头 + 卷内题目实例。
- **作答记录保留**（属于学情历史，仍可按 `question_id` 查到）；此时记录的 `review_sheet_question_id` 变成悬空值。
- 不存在 → `{"deleted": false}`（200）。

### O4 提交复习卷

```
POST /api/overview/{id}/submit
Content-Type: application/json
```

```json
{
  "answers": [
    {
      "reviewSheetQuestionId": 501,
      "questionId": 128,
      "userAnswer": "B",
      "score": 0,
      "maxScore": 5
    },
    {
      "reviewSheetQuestionId": 502,
      "questionId": 129,
      "userAnswer": "……",
      "score": null,
      "maxScore": null
    }
  ]
}
```

| 字段 | 类型 | 必填 | 说明 |
|---|---|---|---|
| `answers` | array | 否 | 可为 `null`/空数组，等价于「全部未作答」 |
| `answers[].reviewSheetQuestionId` | number | **是** | 卷内题目实例 ID（来自 O2 的 `items[].reviewSheetQuestionId`） |
| `answers[].questionId` | number | **是** | 原始题目 ID |
| `answers[].userAnswer` | string | 否 | 学生作答内容 |
| `answers[].score` | number | 否 | 得分；与 `maxScore` **必须同时给或同时不给** |
| `answers[].maxScore` | number | 否 | 满分 |

响应：提交后的 `ReviewSheetEntity`（`status = 2`，带 `submitted_at` 与总分）。

```json
{
  "review_sheet_id": 41,
  "userid": 1,
  "title": "三角函数专项",
  "status": 2,
  "question_count": 10,
  "total_score": 32.00,
  "total_max_score": 50.00,
  "score_rate": 0.6400,
  "created_at": "2026-11-16T18:10:56",
  "submitted_at": "2026-11-16T18:30:12",
  "updated_at": "2026-11-16T18:30:12"
}
```

**校验规则（全部返回 400，`IllegalStateException` 的返回 409）**

| 条件 | 状态 | 消息 |
|---|---|---|
| 卷不存在 / 不属于当前学生 | 400 | `复习卷不存在或不属于当前学生` |
| 卷已是 `status = 2` | **409** | `复习卷已提交，不能重复提交` |
| 卷已是 `status = 3` | **409** | `复习卷已作废，不能提交` |
| 缺 `reviewSheetQuestionId` | 400 | `复习卷作答必须带 review_sheet_question_id` |
| 缺 `questionId` | 400 | `作答记录必须带 question_id` |
| `score` 与 `maxScore` 只给了一个 | 400 | `得分与满分必须同时为空或同时有值` |
| `maxScore <= 0` | 400 | `满分必须大于 0` |
| `score < 0` 或 `score > maxScore` | 400 | `得分必须在 0 到满分之间` |
| `reviewSheetQuestionId` 不属于该卷 | 400 | `作答记录不属于该复习卷: {id}` |

**服务端行为**

1. 校验状态与作答合法性；
2. 逐条写 `answerrecord`（`userid`、`source_type = "review_sheet"` 由服务端覆盖）；
3. **已评分的题**累加 `questionstat`（`attempt_count + 1`、`total_score` / `total_max_score` 累加）；
4. 汇总总分与总满分，回填卷头，置 `status = 2`、`submitted_at = 现在`、`score_rate = total_score / total_max_score`；
5. 全部在一个事务内完成。

**注意**

- **未评分的题**（`score` 与 `maxScore` 都为 `null`）不计入总分，也不进统计，但仍然会写一条作答记录。
- `score_rate` 在 `total_max_score = 0` 时为 `null`（除零保护）。
- 判分逻辑在客户端（自评或自动判分结果），服务端只做范围校验。**答案快照不参与判分**。
- 重复提交同一道题不会去重，会写多条记录。

### O5 作废复习卷

```
POST /api/overview/{id}/cancel
```

```json
{ "cancelled": true }
```

- 仅把 `status` 置为 `3`，不动总分与 `submitted_at`。
- 卷不存在 → `{"cancelled": false}`（200）。
- ⚠️ **当前实现不校验当前状态**：已提交（`status = 2`）的卷也能被作废，作废后 `status = 3` 但 `submitted_at` 与总分仍保留。若业务上不允许，需要在 service 层加判断。

### O6 复习卷历史

```
GET /api/overview/history?status=2
```

| 参数 | 类型 | 必填 | 说明 |
|---|---|---|---|
| `status` | int | 否 | `0`/`1`/`2`/`3`；不传 = 全部 |

```json
[
  {
    "review_sheet_id": 41,
    "userid": 1,
    "title": "三角函数专项",
    "status": 2,
    "question_count": 10,
    "total_score": 32.00,
    "total_max_score": 50.00,
    "score_rate": 0.6400,
    "created_at": "2026-11-16T18:10:56",
    "submitted_at": "2026-11-16T18:30:12",
    "updated_at": "2026-11-16T18:30:12"
  }
]
```

**不分页**。按 `review_sheet_id` 倒序（即最新生成的在前）。

---

## 8. 学情统计接口 `/api/statistics`

只放**跨业务域**的汇总。标签维度、知识点维度的统计仍挂在各自路径下（L7、K3），这里不重复。

### S1 学情总览

```
GET /api/statistics/overview
```

```json
{
  "total_questions": 128,
  "resolved_count": 41,
  "unresolved_count": 87,
  "attempted_questions": 63,
  "attempt_count": 94,
  "total_score": 412.00,
  "total_max_score": 700.00,
  "score_rate": 0.5886
}
```

**说明**

- 只统计当前学生，无参数。
- **一个题目都没有时仍返回 200**：各项计数为 `0`，`score_rate` 为 `null`（不是 404、不是除零错误）。
- `resolved_count + unresolved_count = total_questions`（除非 `status` 被写入了枚举外的值）。
- 区分两个"次数"：
  - `attempted_questions` = **做过至少一次的题目数**（同一题做 3 次只算 1）；
  - `attempt_count` = **已评分作答次数合计**（同一题做 3 次算 3）。
- `score_rate` 是总体得分率，不是"做对题数占比"。为 `null` 表示从未评分作答。
- 对应使用流程「A->>E 获取学习情况」。
- 数据来自 `question` + `questionstat` 两表聚合，`questionstat` 主键是 `(userid, question_id)`，一题最多一行，不会因 JOIN 重复计数。

---

## 9. 错误码汇总

| 状态 | 含义 | 触发点 |
|---|---|---|
| 200 | 成功（含 `deleted/renamed/merged/removed/added = false`） | 全部 |
| 400 | 参数非法 / 类型转换失败 / JSON 不合法 / 得分越界 / 无可抽题目 | 各接口 |
| 404 | 题目或复习卷不存在、不属于当前学生 | Q5–Q14、O2 |
| 409 | 状态冲突：重复交卷、作废后再交卷 | O4 |
| 500 | 数据库 / MinIO / ES 故障；外键冲突（如挂不存在的标签） | 全部 |

**常见 500 的排查方向**

| 现象 | 原因 |
|---|---|
| `CannotGetJdbcConnectionException` | 数据库不可达或凭据错误 |
| 搜索接口 500 | ES 不可达 / 索引不存在（需先建索引） |
| 上传接口 500 | MinIO 不可达 / bucket 不存在（需先建 bucket） |
| 挂标签 500 | `tagId` 不存在，触发外键约束 |

---

## 10. 已知限制与待补接口

以下是当前代码的**真实缺口**，写在这里避免前端按想象对接：

1. **建题流程待重构（已确认，暂不实施）**。当前 `POST /api/question/upload` 是「图片 + 题干一次性提交」，与 `doc/使用流程.md` 里「前端先裁切/OCR，再提交全量题目信息」的流程不符，具体表现为：
   - 不能建无图题（`file` 为空即 400），手动录入走不通；
   - 不能一次建多图题，只能建完再用 Q6 补；
   - **整卷原图与题目图共用同一个 key**（都走 `q/` 前缀），删题时会把批次原图一起删掉，`PREFIX_BATCH = "b"` 在 upload 路径未使用；
   - 建题时不能带答案 / 标签 / 知识点，需再发 3–4 个请求。

   计划方向：新增 `POST /api/question`（JSON 建题，`imageKeys` / `answer` / `tagIds` / `knowledgePointIds` 一次提交），Q2 只负责传图。批次接口去留、`content` 传对象还是字符串**待定**。
2. **单题练习作答没有接口**。`QuestionRespository.recordPracticeAnswer(...)` 已实现（写记录 + 累加统计，`source_type = "question_practice"`），但没有 Controller 暴露出来。若需要「错题本里直接练一题」，需补 `POST /api/question/{id}/answer`。
3. **题目列表与复习卷历史都不分页**。数据量上来后需要加分页参数（参考 Q1 的 `page`/`size`）。
4. **作答记录没有时间字段**。`answerrecord` 表没有创建时间列，Q14 无法按时间排序或展示作答时间；统计侧也因此**做不了「按周/按月得分率趋势」**。要加趋势图必须先给这张表补时间列（或改用 `questionstat.updated_at`，但那是最后一次更新的时间，不是每次作答的时间）。
5. **`searchsync` 没有消费方**。ES 同步失败会入队，但目前没有重试任务去消费这张表（缺一个定时 worker）。写入时已记录失败原因（`last_error`），同步成功后也会清掉该题的待重试行，但**表本身仍然只进不出**，需要 worker 才能闭环。
6. **ES 索引需要手动创建，代码里没有任何入口**。`ESRepo.ensureIndex()` / `recreateIndex()` 已实现，但没有 Controller、没有启动钩子，`/api/question/search` 在索引不存在时直接 500（`index_not_found_exception`）。首次部署要手动执行：

   ```bash
   curl -X PUT "http://127.0.0.1:9200/selflearning_question_content" \
     -H "Content-Type: application/json" \
     -d '{"mappings":{"properties":{"question_id":{"type":"long"},"userid":{"type":"long"},
          "type":{"type":"keyword"},"choice_mode":{"type":"keyword"},"stem_markup":{"type":"text"},
          "options":{"type":"nested","properties":{"key":{"type":"keyword"},"markup":{"type":"text"}}}}}}'
   ```

   ⚠️ 索引名**必须全小写**。历史版本用的 `selfLearningQuestionContentIndex` 含大写字母，ES 会直接拒绝（`invalid_index_name_exception`），已改为 `selflearning_question_content`。
7. **无法把 `source` / 答案清空为 `null`**。Q6 用 `null` 表示「不修改」，清空只能改成空字符串。
8. **O5 作废不校验当前状态**，已提交的卷可以被作废（作废后 `status = 3`，但 `submitted_at` 与总分仍保留）。
9. **字段命名风格混杂**（见 1.4），前端需按接口分别处理 snake_case / camelCase。
10. **`content` 内的 `question_id` / `userid` 不可信**（见 2.1），以顶层 `questionId` 为准。
11. **`application.yaml` 已开启 springdoc**（`/v3/api-docs`、`/swagger-ui.html`），但 springdoc 版本对 Spring Boot 4 的兼容性**未经验证**，启动后请自行确认是否可访问。
12. **真实往返已验证（2026-11-17）**：MySQL 9.7.1 / Elasticsearch 9.5.5 / MinIO 全部连通，35 个接口 + 5 个边界用例共 60 项断言全部通过，统计累加（3/4 → 2/4 = 5/8）与级联删除一致性已确认。**未覆盖**：并发、多学生数据隔离（demo 固定 userid=1）、大数据量性能、MinIO 删除失败分支。

---

## 附录：快速自测片段

```bash
# 1. 上传单图
curl -X POST "http://localhost:${SERVER_PORT}/api/question/img/upload" \
  -F "img=@/path/to/crop.jpg"

# 2. 用上一步返回的 key 建题
curl -X POST "http://localhost:${SERVER_PORT}/api/question/upload" \
  -F "file=@/path/to/paper.jpg" \
  -F 'content={"type":"single_choice","choice_mode":"single","stem_markup":"题干","options":[{"key":"A","markup":"1"}]}'

# 3. 生成复习卷（默认 10 题）
curl -X POST "http://localhost:${SERVER_PORT}/api/overview/generate?title=自测卷"

# 4. 交卷（score 与 maxScore 要么都给要么都不给）
curl -X POST "http://localhost:${SERVER_PORT}/api/overview/41/submit" \
  -H "Content-Type: application/json" \
  -d '{"answers":[{"reviewSheetQuestionId":501,"questionId":128,"userAnswer":"B","score":5,"maxScore":5}]}'

# 5. 学情总览 + 标签通过率
curl "http://localhost:${SERVER_PORT}/api/statistics/overview"
curl "http://localhost:${SERVER_PORT}/api/label/statistics"
```
