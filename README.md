# 水印工坊 WatermarkStudio

一款轻量 Android 水印工具 App：选图 → 套水印 → 批量导出。内置 **37 套水印样式**，时间、地点、自定义文字等变量自动套入版式，预览与成品所见即所得。

## 功能特性

- **37 套水印样式**
  - 9 套自研样式：经典、简约商务、杂志双栏、复古胶片、文艺清新、打卡记录、工程记录、极简大字、拍立得
  - 28 套精调样式：按主流水印相机模板逐套复刻（含宝宝记录、星期心情、农历、打卡表格、经纬度等版式）
- **时间显示统一到时分**：所有时间格式（含自定义模板与内置样式）自动移除秒数，保留年月日与「时:分」
- **内置 5 款中文字体**：思源黑体、思源宋体、站酷快乐体、马善政楷书、站酷小薇体（另含系统默认），字体已按水印常用字集子集化并随 APK 打包、离线可用，选择后实时生效；超出子集的极生僻字自动回落系统字体
- **变量动态替换**：时间（多种格式 / EXIF 拍摄时间）、地点、自定义文字（支持 `{N}` 序号占位）、宝宝年龄、农历、星期、经纬度
- **分辨率自适应**：所有尺寸按图片短边等比缩放，不同分辨率下预览与输出比例一致，缩放旋转不模糊、不变形
- **批量处理**：多张图片一次导出，支持序号固定递增 / 随机区间两种批量编号模式
- **外观可调**：字号比例、透明度、颜色、描边、阴影实时调节
- **配置自动保存**：位置、样式、字体、外观、内容、批量递增、EXIF 等配置变更时实时保存，重启应用自动恢复；支持一键恢复默认配置
- **EXIF 读取**：优先使用照片原始拍摄时间，可手动指定时间
- **三行滑动样式选择器**：样式芯片固定 3 行排布，整体水平左右滑动，点击选择互不干扰

## 技术要点

- 纯 Java + Android SDK，**不依赖 Gradle / AndroidX**，直接以 aapt2 + javac + d8 命令行构建
- 渲染管线：`WatermarkConfig` → `WatermarkRenderer`（分发）→ `WatermarkStyles` / `TargetStyles`（节点树 measure→draw 两遍布局）
- 预览（`PreviewView`）与批量导出（`ImageProcessor`）共用同一套绘制代码，保证所见即所得
- 模板美术资源（字体、图标）位于 `assets/imported-mark/`

## 目录结构

```
java/com/zaka/watermark/   源码（Activity、渲染引擎、样式、EXIF、图片处理）
res/                       布局与资源
assets/imported-mark/      水印模板美术资源（ttf/png）
test/                      JVM 本地测试（含 android 桩件），361 项断言
build.sh                   命令行构建脚本
AndroidManifest.xml        清单（minSdk 24 / targetSdk 34）
```

## 构建

需要 Android SDK（build-tools 35.0.0、platform android-35）、JDK 8+。修改 `build.sh` 顶部的 `SDK` 路径后执行：

```bash
bash build.sh
```

产物为 `build/水印工坊.apk`（v1/v2 签名）。首次运行若无 `keystore.jks` 会自动生成调试密钥（正式密钥不入库）。

## 测试

测试在 JVM 上运行（使用 `test/stub/android` 桩件模拟 Canvas/Paint 等），覆盖全部样式的越界检查、变量替换、动态更新、跨分辨率比例一致性等：

```bash
javac -encoding UTF-8 -cp test/stub -d build/test test/RenderTest.java java/com/zaka/watermark/*.java
java -cp build/test:test/stub RenderTest
```

## 安装

从 [Releases](../../releases) 或仓库根目录下载 `水印工坊-v1.8.apk`，安装到 Android 7.0+ 设备：

```bash
adb install -r 水印工坊-v1.8.apk
```

## 版本

| 版本 | 说明 |
| ---- | ---- |
| v1.8 | 新增配置持久化：自动保存并恢复全部配置，支持恢复默认配置 |
| v1.7 | 字体子集化压缩，APK 体积显著减小；缺字自动回落系统字体 |
| v1.6 | 字体选项卡尺寸统一；批量递增默认改为 4~8 分钟随机范围 |
| v1.5 | 时间格式统一移除秒；新增 5 款内置中文字体选择 |
| v1.4 | 样式选择器改为三行横向滑动布局 |
| v1.3 | 移植 28 套精调水印模板样式 |
| v1.2 | 新增 9 套自研场景样式 |
| v1.1 | 基础版：时间/地点/自定义水印与批量处理 |

## License

仅供学习交流使用。
