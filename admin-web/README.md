# admin-web

管理端 · 题库/名单/统计/可视化（后台）（Vue 2.6 + vue-cli 5 + Element UI）

## 开发

```bash
npm install          # 首次
npm run serve        # 启动，端口 8091
npm run build        # 打包到 dist/
```

## 约定

- 端口：**8091**
- 接口前缀：`/api`，由 `vue.config.js` 代理到后端 `http://localhost:8190`
- axios 统一封装在 `src/utils/request.js`（自动带 token、统一解包 `{code,message,data}`）
- `@` 指向 `src/`
- 只面向现代浏览器，构建不生成 IE10 legacy 包，也不跑 `exam-web` 的旧浏览器审计

## 用 VSCode 打开

推荐装扩展 **Vetur**（Vue 2 语法高亮/补全）。工程内 `.vscode/` 已放好推荐配置。
