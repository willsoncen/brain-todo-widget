# Brain Todo Widget

Android 桌面小组件：勾选 / 快速新建 Willson OS 的 brain.db 待办。

## 接口（服务端 rag-mcp）
- 默认 base：`https://mcp.arm.202237.xyz/api/device-todo`
- `GET /tasks?include_done=1`、`POST /tasks {title,due?}`、`POST /tasks/:id/complete|reopen`
- 字段：`id/title/status(open|done)/due(YYYY-MM-DD)`
- 鉴权：`Authorization: Bearer <设备令牌>`，服务端 settings 只存 SHA-256 hash，限流。

## 使用
1. 打开 https://calendar.arm.202237.xyz/auth/device-todo/setup （auth-gate 登录后）生成设备令牌——只显示一次，重新生成会使旧令牌失效。
2. 装 APK，打开 App 填入令牌（API 根地址默认已填好），保存同步。
3. 桌面长按 → 小组件 → 添加「Brain Todo」。

## 构建
GitHub Actions（push main）构建 debug APK，产物在 Actions artifact 与 Release v1.0.0。
