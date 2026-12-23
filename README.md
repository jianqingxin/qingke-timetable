<p align="center">
  <img src="docs/screenshots/hero-banner.png" alt="轻刻课表 QingKe Timetable 宣传图" width="100%" />
</p>

# 轻刻课表 · QingKe Timetable

> 一款好看、顺手、纯粹无广的原生 Android 大学课程表应用。  
> 融合 **Linear 极简质感 × 柔和莫兰迪卡片 × 实时液态玻璃（Liquid Glass）** 设计，纯本地存储隐私优先，原生适配 **Android 16 实时更新 / ColorOS 16 流体云**。

---

## 界面预览

<table>
  <tr>
    <td align="center" width="25%"><img src="docs/screenshots/01-week-timetable.jpg" alt="周课表" /><br /><sub><b>莫兰迪周课表</b></sub></td>
    <td align="center" width="25%"><img src="docs/screenshots/02-today-timeline.jpg" alt="今日时间轴" /><br /><sub><b>今日时间轴与早八预警</b></sub></td>
    <td align="center" width="25%"><img src="docs/screenshots/03-import-hub.jpg" alt="AI 双图识课" /><br /><sub><b>AI 双图自动识课</b></sub></td>
    <td align="center" width="25%"><img src="docs/screenshots/04-friend-radar.jpg" alt="好友空课雷达" /><br /><sub><b>好友课表与空课雷达</b></sub></td>
  </tr>
  <tr>
    <td align="center" width="25%"><img src="docs/screenshots/05-holiday-override.jpg" alt="法定调休设置" /><br /><sub><b>法定调休与整日放假</b></sub></td>
    <td align="center" width="25%"><img src="docs/screenshots/06-study-tasks.jpg" alt="伴学清单" /><br /><sub><b>伴学清单与考试倒计时</b></sub></td>
    <td align="center" width="25%"><img src="docs/screenshots/07-settings-glass.jpg" alt="液态玻璃与外观" /><br /><sub><b>液态玻璃与陀螺仪流光</b></sub></td>
    <td align="center" width="25%"><img src="docs/screenshots/08-settings-island-widget.jpg" alt="流体云与桌面小组件" /><br /><sub><b>流体云与一键桌面卡片</b></sub></td>
  </tr>
</table>

---

## 核心功能亮点

### 1. 莫兰迪美学 × 液态玻璃交互
- **10 套明暗双模式莫兰迪色盘**：低饱和柔和配色，支持**晨曦极光 / 暮色流光 / 海盐薄荷 / 极简纯色**与自定义相册壁纸、玻璃模糊强度无级调节及**陀螺仪微倾流光**。
- **120fps 顺滑交互**：左右整周丝滑翻页、快速跳周面板、底部液态玻璃悬浮导航栏支持**按住横向滑动切换**（附带细腻震动刻度），搭配连贯的应用启动过渡动画。
- **全新课程编辑器**：实时莫兰迪课程卡片预览、无边框分组表单、7 列对称星期分段条、节次加减步进器与柔和周次点选网格，一门课支持多个时段、单双周与任意离散周次。

### 2. AI 双图自动识课 & 零门槛分享
- **AI 拍照 / 截屏双通道识别**：针对「教务系统只给一张课表图」的痛点，分别提供**课表照片**与**作息时间表照片**双识图入口（兼容 OpenAI / 通义千问 VL / 硅基流动等接口，API Key 仅保存在本机）。
- **全能口令 2.0（`QINGKE2:`）**：一条口令完整打包课程、开学日期、总周数、每节作息与**多教学楼/场地特殊作息规则**，室友或同班同学粘贴即可 1 秒同步全套课表。
- **教务网页辅助抓取 & `.ics` 导出**：内置教务网页提取入口，同时支持一键导出标准 `.ics` 日历文件至手机系统日历、手表或电脑日历。

### 3. Android 16 流体云（灵动岛）与磨砂桌面小组件
- **原生 Android 16 Live Updates / ColorOS 16 流体云**：课前与上课期间自动在顶部实况胶囊与锁屏卡片展示当前课程、教室与实时进度条，极简两行排版，清晰不打扰。
- **双尺寸自适应毛玻璃桌面卡片**：
  - **2×2「轻刻 · 下节课」**：一眼看清下节课、教室、倒计时与进度细线。
  - **4×2「轻刻 · 今日课表」**：展示今日多节课程时间轴与当前上课状态。
  - 明暗模式自动适配，支持在设置页一键固定到手机桌面。

### 4. 专为国内大学打造的暖心功能
- **法定调休 & 临时调课引擎**：原生支持「国庆/五一调休（如周日按周三上课）」「整日放假停课」与「单次临时调换教室/停课」，绝不破坏原有每周排课规律，桌面组件与 `.ics` 自动同步。
- **好友课表 & 共同空课雷达**：粘贴好友的 `QINGKE` 口令，随时查看 TA 当前有没课，并一键列出双方今日共同空闲时段，约饭自习更省心。
- **睡前早八预警 / 安心赖床提醒**：每晚自动检查明早课表，有早八提前温和提醒定闹钟，无早八则提示安心休息。
- **下节课随堂便签（Next-Class Memo）**：给任意课程贴上便签（如「带实验报告」「点名」「带计算器」），会在顶部实时胶囊、今日视图、小组件及课前通知中自动浮现。
- **伴学清单 & 学期进度**：按课程关联作业、实验、测验与考试任务，自动置顶重要考试倒计时，并支持出勤 / 缺勤记录。

---

## 技术栈与本地构建

- **技术架构**：Kotlin + Jetpack Compose + Material 3 + MVVM + Room（SQLite 本地优先）
- **视觉渲染**：`dev.chrisbanes.haze` 硬件加速实时毛玻璃 + 物理弹簧动效
- **系统支持**：Android 8.0+（`minSdk = 26`，`compileSdk = 36`，`targetSdk = 35`），JDK 17

```bash
# 运行单元测试并构建 Release APK
gradle testDebugUnitTest assembleRelease
```

---

## 隐私与开源

- **纯净无广，零追踪**：所有课表、作息、伴学清单、API Key 与好友课表数据均**仅保存在用户本地设备**，无需注册登录。
- **GPL-3.0 开源协议**：本项目基于 [GNU General Public License v3.0](LICENSE) 开源，欢迎自由 Fork、二次创作、提交 Issue 或 PR（基于本项目的衍生修改版本需同样遵守 GPL-3.0 保持开源）。
