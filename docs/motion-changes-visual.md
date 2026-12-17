# 动效改动可视化演示（v3.0.0-test 动效版）

> 真机截图需连接设备；本文用界面示意图 + 真实代码 diff 定位每一处改动。

## ① 查看器双击弹簧（OriginalViewer.kt）

```
 ┌─────────────────────────────┐
 │      照片查看器（全屏）        │
 │                             │
 │    ┌───────────────┐        │
 │    │               │        │
 │    │   双击放大     │ ← 双击 │
 │    │   ┌───────┐  │        │
 │    │   │ 图片  │  │        │
 │    │   └───────┘  │        │
 │    └───────────────┘        │
 │                             │
 └─────────────────────────────┘
```

- **改前**：`tween(220)` 匀速缩放——像机器，无生命感
- **改后**：`spring(0.8/420)` 弹簧——轻微过冲一下再落定（≈1 次回弹）
- 减少动效：瞬时切换不变

## ② 徽章弹跳统一（三页共用 BadgePop）

```
 ┌────────────┐   ┌────────────┐   ┌────────────┐
 │ 选照片页    │   │ 修复时间页  │   │ 找回位置页  │
 │ ┌────┐     │   │ ┌────┐     │   │ ┌────┐     │
 │ │① 2│←徽章│   │ │① 2│←徽章│   │ │① 2│←徽章│
 │ └────┘     │   │ └────┘     │   │ └────┘     │
 └────────────┘   └────────────┘   └────────────┘
      └────────┴────────┴────────┘
          三处 badgeScale 统一 → BadgePop
          数字切换 scaleIn 0.5f → 0.8f
```

- **改前**：`spring(MediumBouncy/Medium)`（0.4/350，相当弹）——连选时数字来回荡
- **改后**：`BadgePop = spring(0.7/520)`——≈180ms 一次轻微过冲，连选不荡
- 三页手感完全一致

## ③ 权限页分批揭示（PermissionScreen.kt）

```
 ┌─────────────────────────────┐
 │ 权限页                       │
 │                             │
 │ 标题 ────── 自上而下扫入 ↓   │ ← 360ms 分批
 │ 说明 ──────                  │
 │ 按钮 ──────                  │
 └─────────────────────────────┘
     改前：620ms 整页糊上来
     改后：360ms，0.08 步进分批拉开
```

## ④ 动效令牌整理（MotionTokens.kt，纯搬家）

```
 ┌────────────────────────────────────┐
 │ MotionTokens.kt（唯一出处）         │
 │  Snappy / Standard / Gentle        │
 │  BadgePop ← 新增                    │
 │  SliderThumb/Value/Snap ← 新增      │
 │  DockLensEnter/Release/Collapse ←  │
 │  PressWobbleX/Y ← 新增              │
 │  PanelRise ← 新增                    │
 │  SegmentedThumb/Travel ← 新增       │
 └────────────────────────────────────┘
        │ 11 个别名
        ▼ 1:1 引用（数值照抄，行为零变化）
 ┌──────────┐ ┌──────────┐ ┌──────────┐
 │LiquidSlider│ │LiquidDock│ │Components│ ...
 └──────────┘ └──────────┘ └──────────┘
```

## ⑤ 完成时刻脉搏环（LiquidDock.kt ConvertSlot）

```
 ┌─────────────────────────────┐
 │ 底栏：  [选择] (开始转换) [设置] │
 │         ┌──────────┐          │
 │         │ 开始转换 │ ← 主键   │
 │         └──────────┘          │
 │    完成瞬间：                  │
 │    ╭─ ─ ─ ─ ─ ─╮ ← success 色 │
 │   ╭┤  开始转换  ├╮   扩散环     │
 │    ╰─ ─ ─ ─ ─ ─╯   ≈500ms淡出 │
 └─────────────────────────────┘
```

- 与对勾弹入同帧起，环在按钮边缘、对勾在中心——两拍不打架
- 减少动效：无环

## 真实代码 diff（grep 可复查）

```bash
git diff app/src/main/java/com/viveconvert/app/ui/motion/MotionTokens.kt  # 11 别名
git diff app/src/main/java/com/viveconvert/app/picker/OriginalViewer.kt  # 弹簧
git diff app/src/main/java/com/viveconvert/app/ui/PermissionScreen.kt  # 360ms
git diff app/src/main/java/com/viveconvert/app/ui/dock/LiquidDock.kt  # 脉搏环
```

