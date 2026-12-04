# UI 打磨样图 · 方向 A / 静镜

本组样图用于验证 UI 打磨方向，不对应产品代码改动。

- `00-overview.png`：三张样图总览。
- `01-main-light.png`：主界面。减少状态层级、完整显示相机文件名、统一 48dp 操作热区，状态胶囊改为“转换详情”语义。
- `02-settings-dark.png`：深色设置页。拆分转换性能与玻璃效果，强化分段标题与正文层级，减少玻璃卡片的阴影和外层装饰。
- `03-viewer-error-dark.png`：大图异常态。用“影中影”双层照片隐喻构建视觉锚点，并提供重试、系统相册、移除三个明确动作。
- `design-philosophy.md`：视觉方向说明。
- `render_mockups.py`：本地静态样图生成脚本。

重新生成：

```bash
python3 docs/design-previews/ui-polish-v3/render_mockups.py
```
