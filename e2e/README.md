# plugin-7dtd E2E 测试基建

插件自带的端到端测试，**不随插件发布**（ADR-0001）。用途：在没有宿主、没有真实游戏服的情况下，独立验证 REST 契约与前端渲染。

## 组成

| 文件 | 作用 |
|------|------|
| `mock-server.mjs` | 零依赖 Node HTTP 服务，实现 `/api/plugin/sdtd/**` 的 Result 信封契约，内存态支持写操作回环 |
| `playwright.config.ts` | 自动拉起 mock server（`webServer`），api / ui 两个 project |
| `tests/api.spec.ts` | API 契约测试：信封、字段、状态流转、错误边界 |
| `tests/ui.spec.ts` | 前端渲染测试：路由不白屏、无未捕获异常（需先构建 dist） |

## 运行

```bash
cd e2e
npm install
npx playwright install chromium   # 仅 UI 测试需要

npm run test:api     # API 契约（不需要浏览器、不需要 dist）
npm run test:ui      # 前端渲染（需先 cd ../frontend && npm run build）

npm test             # 全部
npm run mock         # 单独起 mock server 手工调试（默认 18080）
```

## 契约来源

mock server 的路径与字段必须与后端保持一致，改动后端 Controller 时同步更新：

- 信封：`com.gameplatform.common.result.Result` → `{ code, message, data, timestamp }`
- 前缀：`SdtdConstants.API_PREFIX` = `/api/plugin/sdtd`
- 端点：插件内 6 个 Controller（P0 范围见 `docs/adr/0005-v1-scope-tiers.md`）

## 与主仓库 E2E 的分工

- **本目录**：插件自身契约与页面能否跑起来，脱离宿主。
- **主仓库 `frontend/e2e/plugins/sdtd/`**：插件被主应用装上之后的样子（Wujie 容器、宿主侧边栏、平台 REST、实例部署）。

两者不重复。新增 P1 功能时优先在本目录补契约用例。
