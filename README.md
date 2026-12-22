<h1 align="center">
  <img src="docs/keyflow.svg" width="100%" alt="KeyFlow · Android 实体按键映射模块">
</h1>

<p align="center">
  <strong>双击切歌，长按开灯。把常用操作放到指尖。</strong>
</p>
<p align="center">
  <a href="#快速上手">快速上手</a> ·
  <a href="#手势速查">手势速查</a> ·
  <a href="#常见问题">常见问题</a> ·
  <a href="#从源码构建">从源码构建</a>
</p>

KeyFlow 是一款为 **realme RMX8899** 设计的 LSPosed 模块。它在 Android 系统框架中识别音量键和电源键手势，提供 **16 个可配置位置**和 **19 种动作**。内置的离线 WebUI 可以直接同步规则、查看按键事件，无需开启无障碍服务。

> **项目已停止开发** · 最后版本 [v0.3.0](https://github.com/lyrnoxfan/KeyFlow/tree/v0.3.0) · [MIT 许可](LICENSE)
>
> GitHub Release 中的 v0.3.0 APK 附件格式有误，无法通过安装包校验。请使用已有的有效安装包，或按下文说明从源码构建。

## 快速上手

适配目标为 **realme RMX8899 · Android 17**，仅面向主用户。APK 最低安装版本为 Android 13。框架需支持现代 libxposed API（最低 101，目标 102）、系统框架作用域和远程配置。其他机型及系统版本的兼容性未经确认。

1. **激活模块**　安装 KeyFlow，在框架管理器中启用模块，仅勾选「系统框架」`system`，然后重启手机。
2. **试一次双击**　打开「启用手势」，保持「替换原按键动作」关闭。在「音量＋」页将「双击」设为「短振动 · 测试」，点「保存并同步」。
3. **确认生效**　在「系统端回执」点「检测 15 秒」，双击 <kbd>音量＋</kbd>。手机短振动、按键计数增加，且回执显示「与保存一致」，就可以继续配置了。

首次激活或覆盖升级后需要重启。日常修改规则，保存并同步即可。

### 一套适合听歌的配置

| 手势 | 绑定动作 |
| :--- | :--- |
| 双击 <kbd>音量＋</kbd> | 下一首 |
| 双击 <kbd>音量－</kbd> | 上一首 |
| 同时短按 <kbd>音量＋</kbd> <kbd>音量－</kbd> | 播放 / 暂停 |
| 长按 <kbd>音量＋</kbd> | 开关手电筒 |

默认采用**叠加模式**，切歌时音量也可能变化。想让手势单独生效，可以开启「替换原按键动作」。开启后，未匹配的音量操作会补调音量，长按连续调音、原生截图和无障碍快捷键也可能受影响。

## 手势速查

| 按键 | 可绑定手势 | 数量 |
| :--- | :--- | ---: |
| 音量＋、音量－ | 各自支持单击、双击、三击、长按 | 8 |
| 电源 | 单击、双击、三击 | 3 |
| 双音量 | 同时短按、同时长按 | 2 |
| 音量与电源 | 音量＋、音量－或双音量搭配电源 | 3 |

**组合键有先后顺序。** 先按住音量键，在长按动作触发前按下电源键。使用双音量时，两键按下的时间差需在 **120 ms** 以内。组合命中后，模块会尝试拦截这次电源事件，即使在叠加模式下也是如此。

音量键的连击间隔默认 **280 ms**，可调范围为 160–500 ms。长按时间默认 **550 ms**，可调范围为 300–1500 ms。电源键沿用系统计时，单独按一次仍保留亮灭屏功能。长按电源和紧急呼叫不提供映射选项。

<details>
<summary><strong>查看全部 19 种动作</strong></summary>

| 类别 | 动作 |
| :--- | :--- |
| 媒体与音量 | 播放 / 暂停、上一首、下一首、切换静音、音量增加、音量减少 |
| 系统导航 | 返回、返回桌面、最近任务、展开通知、系统设置、关闭屏幕 |
| 快捷工具 | 开关手电筒、系统截图、打开相机、开始 / 停止录音、打开真我录音机 |
| 调试 | 短振动、显示触摸位置开关（需 Root） |

</details>

## 常见问题

<details>
<summary><strong>框架已连接，按键却没反应？</strong></summary>

先看「系统端回执」中的音量和电源挂接状态，再对照生效规则数与最近一次事件。若没有回执，请核对系统框架作用域，重启后按一次音量键并刷新。通话期间，模块会暂停识别音量手势。

若显示「框架写入失败」，请在框架连接恢复后重新保存，否则重启时可能载入旧规则。「调用已返回」只说明系统接口已返回，实际动作仍可能受厂商策略限制。

</details>

<details>
<summary><strong>录音如何停止和导出？锁屏时有哪些限制？</strong></summary>

首次使用时，解锁手机，在「我的录音」点「开始 / 停止」，授予麦克风和通知权限。实体键触发时，KeyFlow 不弹出执行提示。录音期间保留前台服务通知，点击通知即可停止并保存。

停止后点「刷新」，在「我的录音」中选择文件，导出为 M4A。录音保存在应用私有目录，清除数据或卸载前请先导出。「打开真我录音机」会启动原厂应用，录音由原厂应用管理。

锁屏时，模块会跳过截图、返回桌面、打开系统设置、打开真我录音机和切换触摸位置显示。**息屏或锁屏启动内置录音，以及电源组合键的实际拦截效果，尚未在目标设备上验证。**

</details>

<details>
<summary><strong>怎样恢复系统按键？</strong></summary>

关闭「启用手势」并点「保存并同步」，确认回执显示「0 条生效」。若要彻底停用，在框架管理器中关闭 KeyFlow 并重启手机。

</details>

## 从源码构建

<details>
<summary><strong>构建环境、签名与本地测试</strong></summary>

使用 JDK 17、Kotlin 2.5.0、R8/D8 9.6.3 和 Android SDK 36。将 `zipalign`、`apksigner`、`openssl`、`zip` 加入 `PATH`。WebUI 测试还需要 Node.js。

在仓库根目录运行 [构建脚本](build.sh) 前，按本机安装位置设置环境变量。

| 变量 | 指向 |
| :--- | :--- |
| `JAVA_HOME` | JDK 17 根目录 |
| `KOTLIN_HOME` | 含 `bin/kotlinc` 和 `lib` 的目录 |
| `ANDROID_JAR` | Android SDK 36 的 `android.jar` |
| `R8_JAR` | 包含 D8 的 `r8.jar` |
| `AAPT2` | `aapt2` 可执行文件 |

```sh
bash build.sh
```

输出为 `build/KeyFlow.apk`。首次构建会生成 `signing.p12` 和 `signing.pass`，请私下保管。自行签名的 APK 与原版签名不同，不能直接覆盖原版。卸载前请先导出录音。

运行手势、配置回归和 WebUI 测试。

```sh
K="$KOTLIN_HOME"
bash "$K/bin/kotlinc" -jvm-target 17 \
  -cp "build/code.jar:$ANDROID_JAR:$K/lib/kotlin-stdlib.jar" \
  tests/*.kt -d build/check.jar
CP="build/code.jar:build/check.jar:$K/lib/kotlin-stdlib.jar"
java -cp "$CP" CheckKt
java -cp "$CP" DeviceKt
node tests/web.cjs
```

本地测试覆盖手势识别和配置交互。设备上的系统按键拦截、锁屏策略及麦克风权限仍需单独验证。

</details>

[系统按键入口](src/Module.kt) · [手势识别](src/Gestures.kt) · [动作实现](src/Actions.kt) · [离线 WebUI](assets/index.html) · [第三方组件](THIRD_PARTY_NOTICES.md)
