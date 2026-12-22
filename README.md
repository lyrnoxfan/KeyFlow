# KeyFlow

为 realme RMX8899（Android 17）制作的实体按键自定义 LSPosed 模块。复用系统按键事件，不使用无障碍服务、常驻轮询或后台网络请求。

- 源码仓库：<https://github.com/lyrnoxfan/KeyFlow>
- 当前版本：0.3.0
- 包名：`io.lyrnox.keyflow`
- 许可证：MIT

## 功能

- 音量＋、音量－：单击、双击、三击、长按
- 电源键：单击、双击、三击
- 双音量键：同时短按、同时长按
- 音量键 + 电源键：音量＋ + 电源、音量－ + 电源、双音量 + 电源
- 19 种动作：手电筒、截图、静默录音、打开相机/录音机、媒体控制、音量、返回、最近任务、通知栏、系统设置、关屏、振动、Root 触摸位置开关等
- 内置离线 WebUI，配置同时保存在本机和 LSPosed 远程配置
- 系统端回执，可查看规则数量、挂接状态、最近一次按键和动作结果

共 16 个可配置位置。

## 静默录音

- 实体键触发的录音不显示“正在执行”界面，也不弹出 Toast。
- 通过透明、无动画、不点亮屏幕的 Activity 启动前台服务，锁屏和息屏时也会尝试启动。
- 首次使用前，请在 KeyFlow 里点一次「开始 / 停止」并授予麦克风和通知权限。
- 录音期间通知栏保留「KeyFlow 正在录音」通知，点击即可停止并保存。这是系统对麦克风前台服务的要求，也是停止录音的入口。
- 文件保存在应用私有目录，可在 KeyFlow 里导出；清数据或卸载前请先备份。

## 组合键说明

- 双音量组合：两个音量键的按下时间差不超过 120 ms。
- 音量 + 电源组合：先按住音量键，再按电源键。组合命中时会拦截这次电源事件，不会灭屏。
- 先按电源键时系统会立即执行原生亮灭屏，无法再组成组合键。
- 电源单击始终保留原生亮灭屏。单击电源绑定「关闭屏幕」时沿用系统原生行为。
- 电源长按和紧急呼叫路径不参与映射。

## 安装

1. 安装 APK，在 LSPosed 中激活模块，作用域勾选系统框架（system），重启。
2. 打开 KeyFlow，确认显示框架已连接、已选系统作用域。
3. 打开「启用手势」，建议先关闭「替换原按键动作」，保存并同步。
4. 按音量键，在「系统端回执」中确认规则数量、挂接状态和按键计数。
5. 确认正常后再按需开启替换。

覆盖升级 0.2.x 到 0.3.0 后需要重启一次，让系统进程加载新代码。正常修改规则后不需要重启。

## 限制

- 需要兼容 libxposed API 101/102 的现代框架；Vector、LSPosed 等实际支持情况取决于版本。
- 锁屏静默录音依赖系统允许从系统进程启动透明 Activity 并启动麦克风前台服务，需要在真机上验证。
- 部分系统动作通过反射或按键注入实现，厂商策略可能忽略。
- 截图使用系统 SYSRQ 按键；手电筒首次触发时假定灯初始关闭。
- Root 动作只执行固定命令切换「显示触摸位置」，不支持自由命令。
- 仅主用户使用。没有真机功耗数据。

## 构建

需要 JDK 17、Kotlin 2.5.0、R8/D8 9.6.3、Android SDK 36、aapt2、zipalign、apksigner、openssl、zip。

`libs/` 包含从 libxposed API、service、interface 102 AAR 提取的 `classes.jar`，API 仅参与编译。按环境设置 `KOTLIN_HOME`、`ANDROID_JAR`、`R8_JAR`、`AAPT2` 后在项目目录运行：

```sh
bash build.sh
```

测试：

```sh
K="$KOTLIN_HOME"
bash "$K/bin/kotlinc" -cp "build/code.jar:$ANDROID_JAR:$K/lib/kotlin-stdlib.jar" tests/*.kt -d build/check.jar
java -cp "build/code.jar:build/check.jar:$K/lib/kotlin-stdlib.jar" CheckKt
java -cp "build/code.jar:build/check.jar:$K/lib/kotlin-stdlib.jar" DeviceKt
node tests/web.cjs
```

构建会在本地生成 `signing.p12` 和 `signing.pass`，已被 `.gitignore` 排除。请自行保存签名文件，不要提交到仓库。
