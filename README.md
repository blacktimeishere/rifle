<p align="center">
  <img src="docs/shots/02-her.jpg" width="210" alt="Rifle 首页「她」形态">
</p>

<h1 align="center">Rifle · 今天几点做什么</h1>

<p align="center">把一天排成二十四格的本地待办 App</p>

<p align="center">
  <a href="https://blacktimeishere.github.io/rifle/"><b>在线发布页</b></a> ·
  <a href="https://github.com/blacktimeishere/rifle/releases/latest/download/app-release.apk">直接下载 APK</a> ·
  <a href="https://github.com/blacktimeishere/rifle/releases">版本记录</a>
</p>

---

## 这是什么

一个 Android 待办 / 日程应用。核心是**二十四格**——把一天切成 24 个小时块，安排落在格子里，空着的地方一眼可见，不用在列表里数还剩几个小时。

它不催你，也不评价你。数据只存在手机本地，没有账号、没有云端同步、没有统计上报。不联网也能用完全部日程功能。

包体 149 KB，无第三方 UI 框架。

## 功能

### 日程

| 功能 | 说明 |
|---|---|
| 二十四格 | 一天 24 格，已排的填色；点空格直接安排，点有内容的格子跳到对应任务 |
| 今日清单 | 按上午 / 下午 / 晚上分组，显示完成数与总数 |
| 打勾完成 | 点任务右侧方框完成，已完成整行变淡 |
| 重要标记 | 点星标置顶，清单里排在最前 |
| 手动排序 | 按住行左侧把手拖动调整顺序，顺序会记住；标题栏可一键恢复按时间排序 |
| 子任务 | 一件事最多拆 12 步，清单里显示进度和下一步；勾完最后一步自动完成整件事 |
| 备注 | 每条任务可写 200 字，清单里两行预览，可参与搜索 |
| 日期切换 | 左右翻看任意一天，可预排未来 90 天 |
| 逾期承接 | 前 3 天没做完的一次性任务会汇总提示，可一键搬到今天，也可忽略 |
| 跨日期搜索 | 按标题或时间搜所有日期；重复任务按标题归并，显示「共 N 天」 |
| 重复任务 | 每天 / 工作日 / 周末 / 每周固定某天 |
| 课表导入 | 导入 Excel（.xlsx）或 CSV，按表格行列一键生成整周日程 |
| 原生提醒 | 到点由系统闹钟弹通知，提前 5 分钟一次、到点一次；关掉页面也生效，重启后自动重排 |
| 通知栏完成 | 通知上直接点「完成」，不用打开 App，回前台自动同步 |
| 桌面小组件 | 今日前四条任务上桌面，点整行进 App，点圆圈直接勾完；头部可一键清空 |
| 撤销删除 | 删除后 5 秒内可撤销 |

### 锻炼

- **两种模式**：按周模板（固定每周几练什么）/ 自主训练（当天临时挑动作）。
- **动作库**：存常用动作的组数、次数、重量，一键加入今天，按使用频率排序。
- **逐组打卡**：每个动作按组点，完成度用格子与进度条显示。
- **训练记录**：按天保存完成情况，可回看历史。

### 日记

- 一天一篇，存本机。
- 五种心情：平静 / 不错 / 有点累 / 低落 / 心乱。
- 「这一天」会自动汇总当天的日程完成度与锻炼打卡，不用手写。
- 可选授权给她读——开启后她会在聊天里提起你写过的事，并记进记忆。**默认关闭**。

### 她（AI 伴侣）

- **一句话安排**：在首页输入「明天下午三点开会」，她会调用工具改日程、加训练、查安排。
- **角色设定**：可写她是谁、怎么说话、在意什么；留空用预设（寡言、内敛、话短）。
- **记忆**：记住你的偏好、近况、心情，跨对话保留，可在「我的」里查看和删除。
- **十种首页形态**：原案 / 她 / 珠环 / 绸带 / 年轮 / 拼块 / 齿轮 / 拖影 / 墨点 / 柱环。每种都有独立的呼吸、说话、状态动画；「她」会眨眼、说话时嘴型开合、按情绪换表情。
- **新手引导**：首次打开由圆球带你逛 13 步，每步高亮真实控件并说明能做什么；可随时在「我的」重看。

### 数据

- 全部存在本机 `localStorage`。
- 支持全量导出 / 导入（JSON），换机可迁移。
- 无账号、无云同步、无埋点。

## 截图

| 日程 | 锻炼 | 日记 |
|---|---|---|
| <img src="docs/shots/03-day.jpg" width="240"> | <img src="docs/shots/04-lab.jpg" width="240"> | <img src="docs/shots/05-journal.jpg" width="240"> |

## 安装

### Android

1. 下载 [`app-release.apk`](https://github.com/blacktimeishere/rifle/releases/latest/download/app-release.apk)
2. 在系统设置里允许「安装未知来源应用」
3. 安装并打开

要求 **Android 8.0（API 26）** 及以上，targetSdk 36。

首次打开会请求通知权限（用于到点提醒），可以拒绝，之后在系统设置里再开。

### 浏览器

直接用浏览器打开 `index.html` 即可。原生功能（闹钟提醒、桌面小组件、通知栏完成）在浏览器里不可用，其余功能一致。

## 关于 AI 接口

App 不自带模型。要在「我的 → 对话」里填自己的接口地址、密钥和模型名，她才会开口。

- 接口需兼容 **OpenAI Chat Completions** 格式。
- 不填也能用全部日程、锻炼、日记功能，只是首页的对话入口不会响应。
- 密钥只存在本机，不会上传到别处。

## 技术实现

```
index.html              单文件界面（HTML + CSS + 原生 JS），无框架、无构建步骤
android/                Android 工程（Java + WebView）
  app/src/main/assets/index.html    构建时从根目录自动复制
  .../MainActivity.java             WebView 容器 + JS Bridge
  .../Reminders.java                AlarmManager 精确提醒
  .../ReminderReceiver.java         到点发通知
  .../TaskActionReceiver.java       通知栏完成 / 小组件勾选
  .../TodayWidget.java              桌面小组件
  .../BootReceiver.java             重启后重排闹钟
docs/                发布页 + 正式 APK + 截图
server.js               PWA 版本地服务器（可选，含 Web Push）
```

- **界面**：单文件 `index.html`，约 440 KB，包含全部样式、逻辑与绘制代码。
- **容器**：Android WebView，JS 通过 `window.AndroidRifle` 调用原生能力。
- **原生层**：Java。`AlarmManager` 做精确提醒，`AppWidget` 做桌面小组件，`BroadcastReceiver` 处理通知动作，`BOOT_COMPLETED` 后重排闹钟。
- **存储**：`localStorage`，四个键分别存日程、日记、锻炼、AI 记忆。
- **包体**：149 KB。

## 构建

需要 JDK 17+、Android SDK 36。

```bash
cd android
gradle assembleRelease
```

产物在 `android/app/build/outputs/apk/release/app-release.apk`。

签名配置从 `android/keystore.properties` 读取（该文件不入库）：

```properties
storeFile=app/your-release.jks
storePassword=****
keyAlias=your-alias
keyPassword=****
```

没有这个文件时仍能构建，只是产出未签名包。

## 隐私

- 不收集任何数据，不接入任何统计 SDK。
- 除你自己配置的 AI 接口外，不发起网络请求。
- 日记默认不给 AI 读，需在「我的 → 读我的日记」手动开启。
- 卸载 App 即删除全部数据；需要保留请先导出备份。

## 说明

个人项目，未指定开源许可证。如需复用代码，请先联系作者。
