# 当前任务接续

更新于 2026-11-18，Asia/Shanghai。

## 当前执行入口

- **先接续 R1 原版 SystemUI 真机验收。** OTA `1794959802` 已构建并验证，排除 CPU 2/3，产物为 `runs/20261118-r1-systemui-ota-permissions/lineage-22.2-20261117-UNOFFICIAL-trident.zip`。整包与 A/B payload 签名通过，system.img 内的两项服务、原框架资源、两份权限清单及两个 WindowManager 字段均已核对，旧 SystemUI 路径已排除。见同目录 `ota-signature.log`、`verification.log`、`ota-metadata.txt`。等待用户刷入。先查构建号、system_server／两服务、锁屏出现及正常解锁，再验通知横幅、通知中心与控制中心，最后验证共享 View／Compose 读取实际 SystemUI 资源。上一版 `1794906928` 归档见 `runs/20261117-r1-current-ota/`。

- 用户确认原版界面复用与修改许可。完整 SystemUI／独立锁屏 APK 已重建、以现生产平台证书签名，通过两个新镜像服务入口与锁屏 Direct Boot／绑定权限检查。见 `runs/20261118-r1-systemui-integrated-candidate/`。镜像接入及最终验包见上方。R1 绑定与首窗待刷入验证。
- R1 1794906928 实机核对 vibrator HAL 只有 ON_CALLBACK，无预设效果，原 `imagis_phe.bin` 仍在。V2 稳定 AIDL 不提供命名效果，当前开关关闭时振动设置还会过滤这类反馈。证据 `runs/20261118-r1-vibmode-path/device-capabilities.log`。未触发马达，后续回归振动磁贴。

- 双卡选卡在锁屏开始退场时与熄屏、卸载共用取消路径，避免原 300ms 延迟退场留下旧请求，提交前同时检查宿主仍显示。A15 源码确认附着对话框沿用父窗口 token／显示和面板层级，补丁及联合 DEX 通过，见 `runs/20261118-r1-dual-sim-hide/`。R1 仍处于 Doze，未打开界面。

- 双卡弹窗窗口角色已适配。R1 原数值 2020 在 A15 指向音量浮层，候选改用宿主 token 的 ATTACHED_DIALOG。宿主失效、熄屏与卸载撤销待选请求，后两者关闭已挂载弹窗。补丁及联合 DEX 通过，见 `runs/20261118-r1-dual-sim-window/`。真实挂载与双卡交互尚未部署验证。

- 锁屏双卡数据选项接现代订阅 API。按原对话框 0／1 卡槽或 −1 回调，请求绑定当前选卡窗、凭据会话、两槽订阅和默认数据卡，熄屏／卸载作废。Java、补丁和联合 DEX 通过，见 `runs/20261118-r1-locked-dual-sim/`。R1 未切换真实数据，弹窗与双卡端到端仍待配套镜像。

- 锁屏认证后单卡移动数据已走 A15 TelephonyManager 用户原因开关。收到请求时记录默认数据订阅，实际提交前核对用户策略、会话和订阅有效性，且订阅仍是默认数据卡。补丁及联合 DEX 通过，见 `runs/20261118-r1-locked-mobile-data/`。双卡保留原选卡入口，其点选后的会话及订阅绑定待接入。R1 未部署或切换真实数据。

- 锁屏认证后的飞行模式已由 A15 ConnectivityManager 执行，检查凭据用户限制与会话，声明专用签名权限，系统负责状态和跨用户广播。补丁、联合 DEX 和候选清单核对通过，见 `runs/20261118-r1-locked-airplane/`。未部署或操作设备开关，移动数据支路仍待适配。

- 新版独立锁屏的三枚磁贴实际写入入口需要一次当前有效的设备凭据会话。无凭据的旧布尔回调无法执行，取出即消费，避免留在锁屏时阻塞下一次凭据回调。定位改为 Android 15 `LocationManager.setLocationEnabledForUser`，写入提交凭据的用户，成功后走原提示。补丁及联合 DEX 通过，见 `runs/20261118-r1-locked-location/`。飞行模式与移动数据的底层操作待适配，R1 未更改真实设置。

- 新版候选飞行模式、定位、移动数据在安全锁屏时延续原接收器交接，移除厂商验证 ABI。三条广播都定向到独立锁屏包。发送方为系统 UI UID、接收方为系统 UID，故以签名权限 `CONTROL_KEYGUARD` 保护三个动态接收过滤器。两工作树和锁屏工作副本 DEX 验证通过，见 `runs/20261118-r1-locked-tile-routing/`。未操作真实开关，认证完成、取消及回显待配套镜像。原厂 R1 出厂无闹钟磁贴，长按页头时钟才是原版入口。振动开启的原厂效果 `VibMode` 仍缺 HAL 命名播放支持。

- 新版候选的时钟页头／设置齿轮首启在解锁态先调用原面板归零和窗口收起，再从原 `postAfterTraversal` 回调提交带原动画参数的启动。锁屏与窗口不可收起时保留旧认证／150ms 分支。正式／诊断补丁及联合 DEX 核对通过，见 `runs/20261118-r1-shade-launch-collapse/launch-collapse-bytecode.log`。没有上机，模糊消退和闹钟磁贴仍待验收。

- 新版候选页头时钟与设置齿轮已接前台判断。目标同包、同当前用户和显示、且设备不处于锁屏时走原版收起入口，跳过应用重启和动画。其他情况沿用原厂认证和启动顺序。正式／诊断工作树补丁及联合 DEX 通过，证据 `runs/20261118-r1-shade-foreground/foreground-early-return.log`。尚未打成新 APK 或热更，首次启动模糊、闹钟磁贴及实际收起仍待运行验证。

- 包级通知隐私写入默认值时不再为新应用创建空配置。保留真实变更保存／发送 ranking update 路径。生产 services 和 FrameworksUiServicesTests 构建、R1 独立定向回归通过，涵盖默认无记录、重复写入、XML 重载和 UID 隔离。见 `runs/20261118-r1-package-privacy-noop/device.log`。R1 系统服务未替换，Binder 实际生效与 SystemUI 刷新仍待配套镜像。

- 已在正式和诊断 SystemUI 候选工作树适配 `PhoneStatusBar.updatePublicMode`。原厂私有验证接口在 A15 不存在，按 OpenSOS 安全锁屏显示期间遮蔽内容的规则继续使用原 `isKeyguardLocked` 和 `isKeyguardSecure`，移除旧验证调用。补丁试应用及独立 DEX 通过，见 `runs/20261118-r1-lockscreen-notification-mode/public-mode-bytecode.log`。新包未重打或启动，真实锁屏／解锁和通知刷新待验。

- 崩溃弹窗透明正文复验：已从 R1 1794906928 实取 `services.jar`，确认 `AppErrorDialog` 在父类布局前传入列表。R1 SOS 7.2.0.3 原版在构造时提交正文和按钮，同属首次布局前。独立热装用系统实际弹窗主题和操作布局验证，修复顺序有 NinePatch 背景，旧顺序可复现底板缺失。见 `runs/20261118-r1-crash-dialog/device.log`。无实际崩溃或弹窗显示，画面及关闭／应用信息回调仍待验。

- M04 返回按钮优先解析当前 SystemUI 应用主题内的 `android:homeAsUpIndicator`，R1／R2 原版清单无应用级主题，沿现有 AppCompat 资源回退。共享运行时与两版 Compose Demo 构建通过。R1 已备份并热更共享库 JAR、odex、vdex，仅声明 `uses-library` 的消费者热更前无新接口，热更后验证现用 SystemUI 和替换主题改名资源，默认 View 使用新图标。首次因验收命令遗漏 `-r` 误触发回退，验证原库恢复后修正参数重试通过。退出 ADB root，UID 2000。系统版 Compose Demo 冷启动成功，但通知面板占据焦点，自动审批拒绝主动关闭锁屏遮罩及通知面板，画面待验。证据和回退文件在 `runs/20261118-ui-systemui-runtime-hotload/`。正式 SystemUI 未替换。

- 已直接从 20261117 OTA 的 A/B payload 解出 system.img。1794906928 包内两个启动组件均由现用 SystemUI 声明，独立锁屏 APK 和候选需要的厂商框架资源／JAR 不在该分区。新版候选缺少现有锁屏入口，和现用包一起放入会冲突。现有检查脚本新增 `--framework-apk`，可复用实际镜像配置检查下一份包。证据在 `runs/20261118-r1-systemui-deploy/` 的 `ota-boot-components.log` 和 `ota-framework-preflight.log`。本次未刷机或热更。

- 用户再次明确当前验收对象为新 SystemUI 候选。R1 当前 build 1794906928 的 WLAN 磁贴检查仅属旧包基线，停止继续以旧包磁贴或 Compose Demo 充作新包验收。新候选仍未完成正式安装、真实注册、首窗和通知／开关面板交互。下一道关是同一配套系统内完成真实注册和面板展开，两条 Binder 展开入口以及 collapse 签名已核对存在，不据此认定运行通过。

- 恢复工作先按实施计划推进第一个未过的新包验收项。当前是配套镜像的锁屏服务和凭据链路，之后才是 SystemUI 真实注册、首窗和面板操作。只有能解决当前缺项的探针才优先排入；其他验证沿模块顺序推进。汇报把新包状态放第一句，已有决定直接执行。

- 当前锁屏接入核查：OpenSOS c482886dd 的 KeyguardService 同样依赖完整 SystemUI，SosKeyguardHostSection 是现代进程内呈现层。R1 原版 PIN／图案走旧 LockPatternUtils boolean 查询，A15 锁屏必须保留用户、失败限流及认证结果三项契约。详见 LOCKSCREEN_REFERENCE.md。新候选仍未接管，设备配置未变更。

- PIN、密码和图案入口已在候选使用 `R1CredentialCheck.java` 与原后台队列，保留原错误提示与抖动。提交用户贯穿校验、结果、尝试报告和截止时间，暂停、重置与卸载使旧视图请求失效。`runs/20261118-r1-keyguard-binder/` 下的 `keyguard-pin-password.patch` 与 `keyguard-pattern.patch` 试应用、javac、smali 汇编和合并 DEX 检查通过。新增 `KeyguardLockPatternView.java` 连接旧布局类名与 A15 图案控件，独立热装测试在 R1 验过 XML 加载、3×3 点序、输入禁用和清除，证据 `widget-probe/device.log`。图案绘制采用平台控件。

- `keyguard-user-switch.patch` 让候选在服务权限检查后接收 A15 切换状态。提交、worker 与 UI 回调均检查同一用户会话，切回相同用户也废弃旧会话。补丁叠加、汇编及 `user-switch-dex/classes.dex` 核对通过。R1 独立测试通过，使用模拟切换事件，证据 `widget-probe/user-session-device.log`。

- `keyguard-attempt-accounting.patch` 在 UI 回调丢弃过期视图结果之前，按提交用户记录已完成的尝试及限流。R1 热装验证用替代策略接口通过，证据 `widget-probe/attempt-accounting-device.log`；汇编和合并后的 `attempt-accounting-dex/classes.dex` 已核对。

- `keyguard-done-user-check.patch` 与 `keyguard-credential-dismiss-session.patch` 已把凭据提交时的会话从两个原版入口，经宿主退场和完成回调传到第 9 号消息。Handler 处理前拒绝缺失或失效会话，延时快捷启动入口也检查。试叠加、汇编及 `credential-dismiss-dex/classes.dex` 检查通过。切换时宿主重建、实际退出锁屏和快捷启动待真机验收，整套锁屏尚未部署。

- `keyguard-system-key-binder.patch` 补两个 A15 仅检查权限的入口，`keyguard-service-manifest.patch` 补首窗 `STATUS_BAR_SERVICE` 与绑定保护 `CONTROL_KEYGUARD`。`keyguard-dismiss-callback.patch` 接入 A15 `dismiss(callback, message)`，在完成路径隐藏后报告成功，休眠或切换取消，非空自定义文案目前返回错误。叠加、XML、联合 DEX 和 R1 独立回调测试通过，证据 `widget-probe/dismiss-callback-device.log`。清单尚未应用到 APK，实际窗口回调待验收。

- `keyguard-show-dismissible.patch` 补齐 25／25 AIDL 签名。实机仅有 `DEFAULT` 姿态，折叠入口按 R1 分支检查权限并返回。Direct Boot 清单及上下文补丁声明服务可在解锁前绑定，并让 Mediator 使用设备保护存储。联合 `direct-boot-dex/classes.dex` 和 XML 核对通过。

- `keyguard-optional-telemetry.patch`、`keyguard-optional-boost.patch` 去除启动中缺失的厂商统计和旧 BoostFramework 硬依赖。R1 独立热装测试确认 Agent 不可加载时统计入口仍可调用，见 `widget-probe/telemetry-startup-device.log`。联合 `optional-startup-dex/classes.dex` 核对通过。真实服务初始化、冷启首窗及唤醒动画表现待验，整套候选尚未部署。

- `Features.java` 按 R1 7.2.0.3 资源表和反编译补齐原锁屏实际用到的七个厂商配置入口。真实 R1 独立热装通过，见 `widget-probe/r1-features-device.log`。`keyguard-private-alarms.patch` 将两条内部延时广播限定为本包并采用不可变 PendingIntent。合并 `mediator-init-dex/classes.dex` 已核对。首次仅删构造分支的 `keyguard-r1-carrier-feature.patch` 已被完整配置适配取代，勿叠加。完整服务启动和延时广播实际触发待验。

- `MultiSimAdapter.java` 和 `keyguard-initial-sim-state.patch` 将原 SIM 启动读取接到 A15，保留原卡槽语义并先填充两槽状态。R1 独立热装读到两个卡槽，通过 PIN／PUK／无卡／未知映射及新旧广播槽位字段检查，见 `widget-probe/sim-startup-device.log`。试应用和联合 `sim-startup-dex/classes.dex` 通过。

- `keyguard-sim-credential.patch` 与 `R1SimCredential.java` 已接原 4 种 PIN／PUK worker 到 A15 订阅接口，保留结果码、剩余次数、旧订阅和旧用户回调拒绝。试应用、联合 `sim-credential-dex/classes.dex` 和独立热装的合成结果检查通过，未消耗真实 SIM 尝试次数。见 `widget-probe/sim-credential-device.log`。

- `keyguard-sim-state-events.patch` 适配 A15 的 SIM 状态槽位字段、锁定原因和 Direct Boot 重播处理，保留原监视器 Handler。合成事件热装、补丁试应用与 `sim-events-dex/classes.dex` 核对通过，见 `widget-probe/sim-events-device.log`。真实首窗和系统广播更新待验，整套候选未部署。

- `keyguard-optional-pinned-stack.patch` 将原 Mediator 首窗前无条件创建的厂商固定应用栈改为当前不可用状态，保留原公开签名。A15 不具备其任务栈 Binder；试应用、接口对照及 `optional-stack-dex/classes.dex` 核对通过。固定应用栈未迁移，实际普通锁屏服务启动与首窗仍待验。

- `keyguard-window-context.patch` 与 `R1KeyguardWindowContext.java` 将独立锁屏宿主、布局资源和 WindowManager 绑定到默认屏的 TYPE_NOTIFICATION_SHADE 上下文，销毁先移除宿主再释放上下文。`window-context-dex/classes.dex` 核对通过。R1 热装实测默认屏 token 和设备保护存储，原体验机开关判定为 0，见 `widget-probe/window-context-device.log`。未添加窗口或替换现用锁屏，整套候选首窗和焦点仍待验证。

- `keyguard-window-insets.patch` 在原宿主添加前接 A15 全屏系统栏／刘海参数，宿主尺寸和 IME 标志保留。试应用、`window-insets-dex/classes.dex` 和 R1 独立 `WindowLayout` 验证通过，使用真实屏幕边界和合成系统栏，见 `widget-probe/window-insets-device.log`。完整宿主窗口未添加，实际内容避让与焦点仍待首窗验收。

- `keyguard-fingerprint-startup.patch` 移除原指纹构造的厂商反馈回调和旧注册签名，候选暂禁旧认证、手动锁定重置及厂商休眠提示。R1 仍有指纹硬件，见 `biometric-device-features.log`。试应用和 `fingerprint-startup-dex/classes.dex` 核对通过。候选需要 A15 强认证、用户及传感器校验后才能启用指纹，尚未上机。

- `keyguard-atms-visibility.patch` 将原 Mediator 后台可见状态上报接到 A15 ActivityTaskManager，AOD 参数为 false。补丁试应用、联合 `atms-visibility-dex/classes.dex` 及调用指令核对通过。设备锁屏状态未写入。现有新 SystemUI APK 无 A15 锁屏服务，独立锁屏只有候选清单和联合 DEX，没有已集成的锁屏 APK。正式接管需同时解决配套打包、系统组件配置及真实退出转场，当前产物不能单独热更到现用 SystemUI 路径。

- `keyguard-legacy-phone-mode.patch` 处理宿主首窗加载等八处已不存在的厂商功能机模式查询，沿用旧普通模式分支。补丁反向试应用和联合 `legacy-phone-mode-dex/classes.dex` 通过，最终 DEX 无旧查询。厂商功能机模式与实际首窗仍待验收，R1 未部署该改动。

- R1 独立锁屏工作副本已补 A15 亮屏与显示状态上报 ABI，保留原亮屏权限检查，初次注册及后续状态上报带当前用户 ID。两个类通过汇编，补丁 `runs/20261118-r1-keyguard-binder/keyguard-boot-callbacks.patch`。未打包或绑定，窗口生命周期、凭据和其余 Binder 仍待接入。

- 独立锁屏首窗和凭据窗口保护候选已做静态验证。首窗改用 TYPE_NOTIFICATION_SHADE，旧 0x4 映射为 A15 的 INPUT_FEATURE_DISABLE_USER_ACTIVITY 0x2。宿主绘制前按设备及 SIM 凭据视图的实际可见性更新 FLAG_SECURE 与 INPUT_FEATURE_SENSITIVE_FOR_PRIVACY。补丁位于 `runs/20261118-r1-keyguard-binder/` 的 `keyguard-window-role.patch` 和 `keyguard-window-privacy.patch`，汇编、DEX 和试应用通过。尚未打包或创建窗口。后续补受信清单所需 STATUS_BAR_SERVICE 和现代凭据接口，并验收焦点、首帧保护及收起时的合成顺序。

- 默认屏导航栏查询已适配：正式底座与诊断工作树的三处旧无参调用改为 `R1WindowManagerCompat` 查询默认屏。独立探针直接编入该 smali，在 R1 实测真实 WMS 返回 true，与现代默认屏入口一致，现用 SystemUI PID 5623。CPU 0-1,4-15，证据 `runs/20261118-r1-navigation-query/navigation-query-device.log`。改动在工作树，尚未纳入整包，未执行真实注册和首窗创建。

- 候选七处旧 StatusBarIcon 构造调用已适配，正式与诊断工作树同步。通知/Ticker 使用 NotifSmallIcon，状态栏/演示/外部磁贴使用 SystemIcon，保持原六项输入及原调用顺序。五个调用类与桥接可汇编，R1 独立实测四个构造入口的类型与字段以及 Parcel，见 `runs/20261118-r1-statusbar-icon/device.log`。未打入整包。原通知监听注册入口在 A15 同签名；点击、展开、清除的服务签名仍待核对。

- 通知点击和展开已在正式及诊断工作树迁到 A15 Binder，四处调用共用 R1NotificationActions。排除 CPU 2/3 汇编通过。R1 已解锁，真实服务接受展开，点击只自动取消目标探针通知；同包对照保留，临时通知已清理。日志 `runs/20261118-r1-notification-actions/device.log`。候选尚未重打整包。后续清除适配见下条。

- 面板行、横幅及推广通知的清除已改传原 key，两个候选工作树同步。NMS 拒绝失效或包／用户不符的 key，并在异步执行按 key 查找。R1 上现行服务验证有效 key 目标取消、ID 0 保留，已清理探针通知。生产服务构建退出 0，提交 frameworks/base `4ffe8536004d`，不含并行修改的通知隐私。测试夹具已修复并提交 `831753e768e9`；R1 独立进程使用测试 APK 内新版服务，失效 key、正常清除来源和反馈分类共三条回归通过。构建与证据在 `runs/20261118-r1-notification-clear/`。当前未更新设备服务或打入整包。

- 天气定位独立复现：R1 1794906928 原厂高德绑定、粗略／精确／后台权限均正常。设备解锁后用独立精确定位请求 network、GPS，两路激活后均回调空值，未记录坐标。JADX 已定位原厂 v3 Binder 与引擎结果上报。后续 strace 确认该请求窗口没有新 IP connect；系统扫到 12 条 WLAN，无 SIM，高德扫描 app-op 有使用。原版样本不足会在联网前回空，尚未确认本机是否命中。ADB 经 USB 重枚举后已恢复常用连接与 shell UID 2000；故障仍在坐标取得前。证据 `runs/20261118-r1-network-location/`。独立实机运行原 `Core` 确认 APK 内 arm64 `libapssdk.so` 可成功加载，不需要补装外置库；R2 原厂包同为 4.0.04_a100。证据 `runs/20261118-r1-amap-native-load/device.log`。未改天气或设备定位配置。

- M05 回弹统一已验配套 Framework 原始 DEX。R1 独立进程中，手动松手和自然触边在同样越界 59px 时均用 621ms，轨迹采样一致且最终停在边界。正式源码及现有用例期望提交 `7a86c50688d0`；证据 `runs/20261118-r1-scroll-edge/device.log`。测试未替换系统 Framework，真实容器及手感待配套部署。

- 候选回顶任务保留原入口、通话守卫及广播，已将 ITelephony.isIdle 与无参 WMS 改走现代电话查询和默认屏。两棵候选工作树同步；三个类可汇编。R1 解锁后独立探针使用候选窗口桥经真实 WMS 让前台 ScrollView 从 500px 回到 0，日志 `runs/20261118-r1-statusbar-scroll/device.log`。未部署候选整包或执行实际状态栏点击。

- 原版迁移底座为 `runs/20261117-r1-stock-systemui/apktool/`，累计候选 `SmartisanSystemUI-a15-bluetooth-profile-ids-unsigned.apk`。已恢复原 APK、DEX 与资源并补部分现代接口，原版完整系统启动仍待验。
- 原厂包级隐私已迁入 Framework 的 INotificationManager、Ranking、NotificationManagerService、PreferencesHelper，含持久化、包／UID 隔离、原厂权限及旧 Parcel 兼容。正式模块构建在 `runs/20261118-r1-package-privacy-platform/` 退出 0，Framework 与 services 安装产物已生成。
- 构建会话 4886、20932、8544、11889 均已终止，不再轮询。CoreTests 被已有图案锁调用编译错误阻塞；早期通知测试构建阻塞见 `runs/20261118-r1-package-privacy-tests/build.log`，已在通知清除回归修复基类／未定义变量，本条保留作历史。当前无正在执行的构建。
- R1 独立进程已验证新 Framework Ranking 的四种值、复制和 Parcel 兼容；原版 NotificationData 与新 RankingMap 的组合也分别读出了包级和渠道隐私。证据 `runs/20261118-r1-package-privacy/framework-ranking-device.log`、`package-bridge-device.log`。R1 独立 PreferencesHelperTest 已验包／UID 隔离及 XML 保存重读；记录 `runs/20261118-r1-package-privacy/preferences-regression-device.log`。Framework 迁移提交 `285034cc2670`，测试 XML 语法修复独立提交 `1efd712aa447`。真实服务权限、系统配置落盘与完整锁屏通知仍待部署验收。
- 包级隐私实时更新已改为实际变化时保存并调度 ranking update，以免仅请求排序时监听端漏收。新版 services 和通知测试 APK 构建退出 0，仍排除 CPU 2/3。两条定向用例因实机 Framework 缺旧接口在断言前失败；配套 Framework DEX 已查到两条新 Binder 方法和 Ranking 的字段入口。证据 `runs/20261118-r1-package-privacy-live/`。改动留在工作树，实际权限与变化推送待配套部署后复跑。
- `runs/20261118-r1-stock-app-init/` 为正常应用进程诊断工程，已安装包 `com.smartisan.migration.systemui`。原版 Application.onCreate、NotificationChannels、CommandQueueStart 均通过。原厂 API 依赖组已迁入正式底座并通过原先失败点；TextViewSmt 的隐藏菜单入口已适配，原版入口隐藏／复位、回调保留、浮动菜单位置实测通过。PhoneStatusBar.start 已达系统注册前断点，见 `statusbar-start-text-menu-callback2.log`。诊断进程已 force-stop，当前 SystemUI PID 实测 5623。
- 诊断工程保留 `BaseStatusBar.registerStatusBarCompat` 的注册前断点，正式底座无该断点。诊断入口仅用于定位启动错误，后续修改须核对真实调用范围，不能把诊断断点写入正式候选。
- 当前窗口契约小项：已按 R1 PhoneWindowManagerSMT 原指令迁入 isEatHomeKey、smPrivateFlags 的字段／复制／Parcel，及 Home 发 eathomekey、最近任务先 recentapps 后 300ms 的原行为。WMS 按显示屏实时取焦点并限内部系统窗口权限。smPrivateFlags 0x400 属胶囊，不映射 Android privateFlags。配套 Framework／services 构建会话 29937 已退出 0，目录 runs/20261118-r1-window-contract/，CPU 0-1,4-15。R1 实际 Framework 产物的字段复制／清空、嵌套旋转参数 Parcel 及独立标志均通过，见 window-contract-device.log。先前加载失败是探针父子类隔离不完整，修正探针后通过；未经重新拼装的实际 framework-window-candidate.jar 为验证输入。完整面板行为与权限需系统部署后验收，当前无构建进程。
- 本项源码已独立提交到 frameworks/base：087f8f35abfd（Restore R1 window flags and panel-aware Home handling），仅含上述四个文件。实施计划与本接续已更新；project 中既有累计文档改动未混入源码提交。
- 原 StatusBarWindowManager 的旧位冲突已适配：强制状态栏接 forciblyShownTypes/statusBars，移除原 keyguard 私有位操作，保留壁纸条件及现代 privateFlags。构造器服务入口与 doze／旋转两处资源 ID 已按 A15 同名项修正。正式候选与 R1SystemUiWindowFlags.apk 均已构建；R1 正常应用进程实测构造、强制开关／导航位保留及四种锁屏／背景组合通过，见 runs/20261118-r1-stock-app-init/statusbar-window-flags.log。未创建或注册系统窗口，现用 SystemUI PID 5623。KeyguardSmartisan 独立负责全局锁屏上报，未用通知控制器代替。下一步检查实际窗口 Insets／类型和原包启动剩余依赖。
- 合并窗口 Insets 适配已构建并在 R1 验证原 applyHeight：展开保持顶部避让为状态栏高度，展开期间更新高度能触发 copyFrom 更新，三个来源 ID 固定，保留刘海安全触摸区域。新增 compat-src/R1StatusBarInsets.java，原 add 与 applyHeight 各接一处，类型仍为原 TYPE_STATUS_BAR。诊断 R1SystemUiWindowInsets.apk 和正式 window-insets 候选同源，证据 runs/20261118-r1-stock-app-init/statusbar-window-insets.log。完整窗口／应用避让画面尚未验；下一项明确为 A15 DisplayPolicy 对原合并窗口通知角色的识别，避免单纯 TYPE_STATUS_BAR 丢失 mNotificationShade 策略。
- 合并窗口角色调查入口已缩小：DisplayPolicy.addWindowLw/removeWindowLw 维护独立 mStatusBar/mNotificationShade，InsetsPolicy 的控制目标依赖后者；此外 PhoneWindowManager、WindowState、DisplayContent、RootWindowContainer 还有按 TYPE_NOTIFICATION_SHADE 判定的锁屏宿主、绘制等待及系统窗口规则。不可只给 mNotificationShade 赋同一个窗口就宣称兼容完成；需结合独立 KeyguardSmartisan 实际窗口类型逐处分辨通知角色与锁屏角色。本轮只完成 Insets 参数适配，未改这些策略。
- 当前窗口角色实现已写入 DisplayPolicy／InsetsPolicy／RootWindowContainer：不把 R1 通知窗占用为现代锁屏宿主，只给合法内部窗口的 TYPE_STATUS_BAR+isEatHomeKey 接通知控制、底层 fake control 和应用启动收起。原 KeyguardViewManager 确认另建 TYPE_KEYGUARD(2004)，证据 keyguard-window-original/。现有 InsetsPolicyTest 加两项直接行为／权限测试，首轮 services+WmTests 会话 25771 已退出 1，WmTests 有既有重复定义／过时接口错误（build.log），不继续修改无关测试。补齐 DisplayContent 的排除区域规则和 AsyncRotationController 的展开窗口同步旋转后，正式 services 单独构建会话 89494 已退出 0，日志 build-platform.log，目录 runs/20261118-r1-panel-role/。源码仅本项六文件已提交 ea1353eac9f7，DisplayPolicy 的既有彩色状态栏修改保留未混入。本项尚未运行，旧沙箱会话 67624、49992 均已终止；其他窗口类型检查保持锁屏专属或既有两类型共同规则，不做全局替换。
- 窗口契约／角色已完成源码与构建，完整窗口尚未部署验收；当前无构建进程。下一步收敛原包首次创建窗口前的其余启动依赖，已有 ART 日志的蓝牙旧 UUID 字段等明确缺项可定向处理。不要把上述参数探针或 services 构建结果提升为原版 SystemUI 整体可运行。
- 原蓝牙管理器初始化已在 R1 通过。HID 接 BluetoothHidHost，PBAP 接通用 Profile 代理与 ServiceListener。R1 原高通 DUN 编号 20 在 A15 属 OPP，已移除启动请求与对应广播注册。诊断 PID 7924 的 HID／PBAP 就绪，16 个 UUID 及 8 个 Profile 回归通过，日志未再报 Unknown profile 20，原包启动到达注册前检查点。证据 runs/20261118-r1-stock-app-init/bluetooth-profile-ids-device.log，构建脚本 build-bluetooth-profile-ids.sh。外设连接和 QS 交互待验，诊断已停止。
- R1 替换前置检查已核实：设备 build 1794906928 的实际 Framework DEX 缺少窗口字段 isEatHomeKey 与 smPrivateFlags，配套输出含两字段。正式候选启动资源文件及原 smartisanos.jar 在设备上不存在，诊断包通过独立资源路径及合入 DEX 避开这些依赖。平台证书与现用 APK 签名匹配，但正式候选仍未签名且版本码低于现用包。不能只热换 APK 做真实注册。证据 runs/20261118-r1-stock-app-init/systemui-replacement-window-fields.log，集成前置条件已更新到实施计划。
- 整包部署新增已确认的锁屏服务前置项。实机 SDK 35／build 1794906928 的默认状态栏启动组件在候选内，默认锁屏组件在候选内缺失。A15 绑定失败分支标记设备无 Keyguard。原 R1 独立 KeyguardSmartisan 的 dismiss 与 onStartedWakingUp 签名与 A15 不同，不能仅切换配置。先补齐可绑定且保留凭据校验的服务，再安排配套镜像验证。证据 `runs/20261118-r1-systemui-deploy/device-boot-components.log`，细节见 01 锁屏专题。
- 现用 KeyguardService 启动整套 SystemUI；CentralSurfacesImpl 接入通知窗、通知列表及生物识别控制器。仅复制该服务不够，且两个宿主注册会覆盖同一个全局回调。新增项目脚本 check-systemui-services.py，实测现用 APK 通过，候选缺现用 Keyguard，两个同包名 APK 被拒绝。配套包尚未具备安全启动条件。
- 下一步继续原版 SystemUI 的完整启动依赖和系统接入。Framework／services 部署需用户刷入配套系统。当前设备仍运行既有 SystemUI，可以独立热载的部分按既有授权验证。
- Compose 和系统公共组件的新约束已确认。以更换后的 SystemUI 实际组件和资源为准，沿实际调用与资源依赖迁入，相关 Framework 依赖一起适配。当前 `SmartisanUiRuntime` 仍绑定 `org.opensmartisanos.ui`，尚未实现对新 SystemUI 的直接接入，不得写成已生效。
- 公共组件 M04 资源更新小项：smartisanui 提交 0bcc621。按安装路径与 PackageInfo.lastUpdateTime 缓存资源 ID 检查，已构建并在 R1 独立进程用设备资源 APK 验证，日志 runs/20261118-ui-resource-update/device.log。该探针模拟更新时间变化，未更换系统共享库或资源包。新 SystemUI 的真实组件和资源接入仍待实现。
- M04 已接入第一个实际 SystemUI 资源消费者：系统 Compose 标题栏返回图标按名读取 com.android.systemui:drawable/ic_arrow_back，缺失回退共享图标。smartisanui 提交 4ff2f59；R1 应用进程实际读到 VectorDrawable，资源缺项探针通过，两个 Compose Demo 构建通过。证据 runs/20261118-ui-systemui-back-indicator/。设备未替换共享库和 SystemUI，未做真机画面对照。
- M04 原生标题栏与 Compose 已共用实际 SystemUI 返回图标解析（smartisanui 48f1bda）。共享运行时及两版 Compose Demo 构建通过，R1 原生标题栏的 SystemUI 图标与自带状态图分支均通过。见 runs/20261118-ui-native-back-indicator/device.log。实际 SystemUI 换包、画面及其他组件尚待验收。
- M04 候选资源查找修复已提交 smartisanui `07caeab`。现用包使用 `ic_arrow_back`，R1 候选与 R2 SOS 8 手机包实查提供 `abc_ic_ab_back_material`。R1 以独立诊断身份读取候选资源，现用包、候选包、默认 View 和自带回退皆通过。共享运行时及两版 Compose Demo 构建退出 0，证据 `runs/20261118-ui-systemui-resource-names/`。系统实际换包、Compose 页面和其他组件仍待验。
- M04 Compose 快删输入已接两版 Demo，修正虚拟快删节点不可见的问题。smartisanui b3342d1，运行时和两版 Demo 构建通过。R1 独立版输入／快删／再次输入／外部清空通过。系统版到触屏快删后被系统权限弹窗中断。证据 runs/20261118-compose-quick-delete/。与 SOS 8 原代码对照已确认默认间距和显示条件，输入底线／字体／颜色由当前主题决定，外观未验收。
- M04 输入样式用现有 SimpleEditor 容器／编辑样式替换 Compose 直接创建原生输入框的路径。smartisanui 893b426，两版构建通过。R1 预览看到公共编辑底板，A15 底线已消失。修复 Demo 的 IME 避让后两版完整输入／快删／再输入／页面清空通过。截图和日志 runs/20261118-compose-editor-style/。实际换 SystemUI 后的资源验证仍待做。
- M04 Compose 确认弹窗已接现有公共 SmartisanAlertDialog，smartisanui 9d790a0。R1 热装系统／独立两版均通过取消、系统返回、重开、确认仅一次；构建及设备证据 runs/20261118-compose-confirm-dialog/。旋转恢复、带输入弹窗及更换 SystemUI 后的资源仍待验。
- M04 Compose 输入弹窗已接确认窗口和共享快删编辑器，smartisanui 94fb90e。R1 两版热装均通过输入、取消不提交、保存、重开回显。构建与设备证据 runs/20261118-compose-input-dialog/。R1 两版追加通过 0° → 90° → 0° 草稿恢复及保存，原旋转设置 lock 0 已复原，见同目录两份 rotation-device.log。实际 SystemUI 换包资源仍待验。
- 预览用于每项迁移后的实际检查。R1 上进入预览、操作和截图前先确认解锁。用户要求保持迁移重点，预览按当前验收需要完善。完整返工与验证边界以 `project/docs/tech/01-foundation-ui/IMPLEMENTATION_PLAN.md` 为准。

## 目标与已确认边界

- 目标为完整 01 系统框架与 UI，官方优先、OpenSOS 选择借鉴，每小项立即对照官方。最新用户要求先完成测试 App 多彩任务栏预览，接着 M09.2 通知中心与 M09.3 QS。锁屏外观和消息弹窗研究留到 M08。01 含原版基础体验、SOS 桌面及现代化 App，新增调整归 02。顶部新通知横幅、通知中心与 QS 均采用 R1 SOS 7.2.0.3。整个 01 及完整 SystemUI 仍未完成。
- 用户要求通知及通知中心 UI 完整后再交付新 ROM，可安全独立更新时直接热更新 SystemUI、相关共享库或自有测试 App，非必要不刷机。 需要交付 ROM 时单独核对实际 OTA 产物、刷入启动和关键场景，用户要求保证交付刷机包确实可用。当前有已归档阶段 OTA，新批次继续构建。用户已自行刷入 15 日阶段包并启动，之前 LOS 15 基线也已验证能启动且基本功能正常。
- 不使用子代理或 push。CPU 2/3 排除，CPU 集合 0-1,4-15，Soong4／Ninja8，共享 `.repo/baseline-build.lock`。编译期间冻结源码与测试。
- 自身测试 App 安装／启动／运行和只读 ADB 已授权。用户明确允许临时 `adb root`、备份热更新 SystemUI／配套共享库、重载状态栏。用户又明确允许给 Probe 授予 DUMP／WRITE_SECURE_SETTINGS，已授予。实际设备刷写、重启未获本轮授权。

## 当前步骤与下一步

- 设置首页原版条目 0x1b「声音和振动」在屏幕和字体之后，`display-candidate/smartisan-sound-entry.patch` 迁入原版图标、英文／简繁标题及居中标题栏，资源编译和叠在应用显示区域之后的补丁预检均通过。振动组候选 `smartisan-sound-vibration.patch` 迁入来电和虚拟按键 SOS 开关，接已有 Android 15 控制器、生效和状态观察，资源与补丁预检通过。候选已补「所有其他振动」及原版说明，复用现有全局振动服务策略，待 Settings 构建。Home 键和上划选项继续按硬件条件核对。 音量卡片候选为 `smartisan-sound-volume.patch`，以振动候选为前置，资源与补丁预检已过。状态栏样式与声音振动已编译通过（status-style-exit-code、sound-exit-code 均为 0）。音量行候选已经应用，R1 音频映射证据见 r1-audio-service.dexdump.txt，trident overlay 已启用通知→铃声流映射，Settings 根据实际映射合并显示。宿主会话 47652 构建 framework-res、services 和 Settings，日志 sound-volume-build.log。 随后的 `smartisan-sound-ringtones.patch` 接入电话铃声和通知提示音共享卡片及原版标题，资源编译与补丁预检通过。 双卡来电消费者已定位，定向反编译见同目录 r1-telecom-ringtone.dexdump.txt。R1 以物理卡槽索引 1 选择卡 2 URI，联系人铃声优先；短信额外独立存储。 框架与 Telecom 候选为 smartisan-second-slot-ringtone-framework.patch 和 smartisan-second-slot-ringtone-telecom.patch，补丁预检通过，尚未应用。R1 的 0 跟随、1 独立由 r1-slot-ringtone-framework-2.dexdump.txt 和 r1-slot-ringtone-picker.dexdump.txt 交叉确认。Settings 和 SoundPicker 候选已接卡 2 可见条件、选择器与英中繁跟随文案。宿主会话 54761 等待铃声卡片批结束后构建 framework、SoundPicker、Telecom 和 Settings，日志 second-slot-ringtone-build.log。 提示音候选 sound-effects 系列复用拨号音控制器，并把低电量开关连到 SystemUI 告警，补丁与文案资源已预检。 原版低电量音频由 R1 SettingsProvider 明确指向 smartisan_low_battery.ogg。trident 音频复制候选已安排会话 41762，在提示音成功后构建并核对现有频道默认路径实际产物。 音量键默认控制候选 smartisan-volume-key-{framework,settings}.patch 已参照 R1 AudioService 和设置页面完成并预检，宿主会话 79114 等待提示音批次成功后构建。音量联动联合构建已通过，产物 Settings-sound-volume.apk。下一项为 R1 首页 0x1c 导航方式。DeviceType 与分支证据见 r1-navigation-device-type.dexdump.txt、r1-navigation-device-condition.dexdump.txt，确定 trident 走 NavbarModeFragment，其首组是虚拟按键／上划手势，NavbarSwipeFragment 是 OSCAR 专属。消费者见 r1-navigation-framework-consumers.txt 和 r1-navigation-trigger-consumers.txt。 依据 02 已确认的现代手势方向，候选 smartisan-home-navigation-entry.patch 和 smartisan-navigation-modes.patch 已接原版首页入口、标题及单选行，复用导航 overlay，已将手势和按键高级入口合入同批候选，宿主会话 35367 等待构建和实机。随后 navigation-button-order 候选接两种虚拟按键排列、R1 默认序和 SystemUI 即时重排，资源与补丁预检通过。 横屏防误触的原版说明限定屏外按键，目前只确认 Settings 键，后移至外屏输入消费者验证。后续首页的强迫症选项已接首项，候选 smartisan-refined-battery.patch 已并入实时网速，保留既有网速位置并让新配置默认靠右。补丁和资源预检通过，在三键排列后构建。隐藏桌面图标名称已并入 Settings 候选，并通过 smartisan-refined-launcher-labels.patch 接入 Trebuchet，宿主会话 87405 等待 Settings 构建成功后继续。标签和角标已合并到同一组候选，角标复用 R1 设置键及 Trebuchet 绘制入口，应用和资源预检通过。 横扫设置与实际调用已定位到 launcher/data/g.cT、smengine/ac.aBQ、launcher/view/aK.VH、launcher/view/y.JH，证据见 r1-launcher-badge-swipe-{binding,input,trigger,view}.dexdump.txt。需继续核对识别和角标恢复规则。 电量百分比复核已改接 SmartisanBatteryStateController 的 R1 原键 status_bar_battery，预检通过。充电剩余时间已补 Settings、SystemUI 和 trident overlay 候选，宿主会话 15207 等待桌面批次后联合构建。大电池开关已并入同批，直接控制现有锁屏大电池视图的原版键，资源和补丁预检通过。 通知中心设置入口候选 smartisan-notification-settings-entry.patch 已过资源与补丁预检，已并入页首通知读取权限及应用通知列表入口，资源及补丁预检通过，在锁屏充电开关批次后构建。显示通知原版运行端见 r1-notification-global-gate.dexdump.txt，服务保存受抑制通知并豁免系统与电话等五个包；总开关已补 Settings 及通知服务候选 smartisan-notification-master-{framework,settings}.patch，复用 per-user 字符串键、监听分发和现有记录；保留原版五包及现代来电、闹钟、FGS／UIJ、紧急广播兼容。资源与补丁预检通过，宿主会话 51891 等待截图批次构建成功。关闭、更新／撤回、恢复及关键提示待真机验证。 内嵌应用列表候选 smartisan-notification-inline-settings.patch 已改同页应用行，采用 R1 list_content_item_text 对应 SOS 组件、应用图标和开启／关闭副标题，应用详情保留当前各资料的系统入口；总开关关闭时禁用列表。宿主会话 35963 等待通知总开关批次。原版总开关确认流程和截图详情路由已复刻到同批，证据见 r1-notification-row-actions.dexdump.txt、r1-notification-details.dexdump.txt；资源与依赖叠加补丁检查通过。通知设置入口补丁已基于导航和强迫症选项叠加状态修正标题栏导入冲突。已补原版静态应用筛选（framework-res 0x0107006d，证据 r1-notification-center-package-filter.txt）、系统应用桌面入口和拨号／短信／输入法例外；普通应用名称排序、截屏后置。增量资源及补丁预检通过，短信／联系人专有摘要和应用锁筛选仍待核对现代能力。 已补标题栏应用搜索，复用与原版一致的设置首页图标、SOS 搜索栏及同一应用列表，空态用 R1 放大镜。候选仍在 35963 队列，证据 r1-notification-search*.dexdump.txt。 热点配置表单已补 SOS 编辑器、原版字段顺序与右上保存，复用系统 SoftAP 写入和重启。候选 smartisan-hotspot-form-settings.patch 已过资源和叠加补丁检查，宿主会话 53194 等通知设置候选，原版见 r1-hotspot-setup.dexdump.txt。导航按键次序 Settings／SystemUI 联合构建成功。 同一热点批次补已连接设备页，SoftAP 确认在线、TetheringManager 补 DHCP 名称，显示汇总和本页期间断连接的历史。原版证据 r1-hotspot-client-{fragment,row}.dexdump.txt。配置历史、用量和时长仍待接。资源与叠加补丁通过。 同批加入热点首页分享二维码。原版 WifiApSettingFragment.bzU 仅在热点已开启时生成，候选接共享 SOS 卡片、原版说明、系统二维码和已有锁屏身份验证，热点变化时清除旧码。 热点首页分组、10 分钟空闲说明和已连接设备关闭禁用已按 R1 补至同批，已过资源和叠加补丁预检。桌面标签／角标批次构建成功。 单手设置入口与左右手选项已接原版图标、标题和 one_hand_mode，联动已构建的三键返回位置。证据 r1-one-hand-settings.dexdump.txt，候选 smartisan-one-hand-settings.patch，宿主会话 19754 等热点批次。桌面／拨号拨键布局、拇指缩放和触发区仍待接。 读权子页固定标题已并入并预检。原版应用列表额外的截屏项见 r1-notification-settings.dexdump.txt，截图成功受独立开关和总开关控制。成功通知候选已接 Settings 和 SystemUI，宿主会话 59584 等待通知设置入口构建。原版成功通知图标、点击查看文案已补到同批 SystemUI 候选，资源与应用预检通过。 缩略图也已补到同批，后台读所属用户的已保存图片。低电量原声音频复制已通过，目标路径产物与原版素材一致。提示音联合构建成功。单手优化已定位原版左右配置和拇指触发范围，待逐段接。卡 2 铃声联合构建通过。铃声卡片 Settings 构建已通过。

- 状态栏风格的多彩图标依赖已准备 `display-candidate/status-bar-color-window.patch`。沿用 R1 原版窗口主题属性与旧 View 旗标 64，经 Android 15 ViewRoot 和 DisplayPolicy 传入分区外观。资源编译及 Framework 补丁预检通过。SystemUI 候选 `status-bar-color-systemui.patch` 已接按用户的原版设置键与默认值、透明显色区域和三类正式图标，重新布局与用户切换时刷新，共享深浅色派发路径保持。补丁预检通过。Settings 正式开关与 SOS 子页面窗口请求已加入 `status-bar-color-settings.patch`，按原版文案和默认 1 读写同一设置。会话 65290 等待显示批次成功后，统一构建 Framework、services、SystemUI 和 Settings，排除 CPU 2/3。此前卡片、熄屏、色温、护眼和字体合并版已编译成功，产物 `display-candidate/Settings-display-combined.apk`。多彩图标联合构建已启动。两份 `status-bar-notch-*.patch` 已准备原版预览、黑底 NinePatch 和隐藏时浅色单色图标，补丁预检及资源编译通过。高度候选 `status-bar-notch-height.patch` 已将原版 107px 同步到视图、状态栏窗口与应用顶部 inset，底部留白为相对现有 82px 的差值。组合候选会话 5701 在同一输出锁等多彩图标联合构建，再用 CPU 0-1,4-15 编译。通知面板层级及真机仍待核对。应用沉浸已追到 R1 客户端 DecorView 内容采样、ViewRootImpl 窗口标志和 CoreSettingsObserver/ActivityThread 选项分发，同时受刘海隐藏与兼容应用限制。在接 Settings 经典/自适应选项前，先迁客户端实际配色与应用级判定。取色器候选 `status-bar-adaptive-sampler.patch` 已按原版 82px 主行、36px 回退、第二和倒数第二像素四通道均值、77 alpha 和 ARGB 色差 30 实现，Android 35 javac 及补丁预检通过。DecorView 着色及策略候选为 `status-bar-adaptive-decor.patch` 与设备树 `status-bar-adaptive-trident.patch`，按用户第三方设置和系统应用例外响应，关闭/明确指定颜色恢复当前 Android 样式；浮窗、全屏及强制边到边仍走现代入口。资源和补丁预检通过。Settings 补丁 `status-bar-adaptive-settings.patch` 已接经典 0／自适应 1，并逐项核对 R1 的六个系统应用包名及顺序，安装且为系统应用才出现。显示刘海时展示原版模式与多彩设置。原会话 5701 的等待任务已由 93996 替代，统一构建刘海、DecorView 和 Settings。原版应用显示区域的列表和详情 DEX 已提取，映射确认竖屏安全位 1、横屏安全位 4。Framework 候选 `status-bar-app-display-area-framework.patch` 接入 ViewRoot 的按包名和方向布局调整，内部工具类 Java 编译及补丁预检通过，Settings 候选 `status-bar-app-display-area-settings.patch` 已接可搜索应用列表、应用名标题、四张 R1 原图和独立横竖屏选择，用户确认后保存并关闭目标应用以重新布局。资源与补丁预检通过，47565 替代 93996 等待上一阶段成功后统一构建。原版字母索引、运行态确认条件、全屏与状态栏隐藏联动及实机仍待比对。

- 用户最新顺序为先完成 M11.1 系统设置，再回 M05 滚动、惯性与回弹，优先对照自然触边与手动拉拽的回程。屏幕和字体首组分组候选为 `screen-and-font-timeout-layout.patch`，对照 R1 原版，自动旋转独立；亮度滑杆顶部和自动亮度底部同组，熄屏时间独立。该补丁同时补上熄屏时间 Java 路由与绑定，之前合入的补丁仅含资源与清单。会话 99385 以原 ccache 环境恢复 Settings 构建，93906 排队。下一项 `screen-and-font-temperature.patch` 已准备手动色温候选，资源编译和补丁逆检通过，待在卡片分组之后合入。原版调色及护眼字节码证据已提取到同一目录。护眼页独立候选 `screen-and-font-eye-protection.patch` 已对照原文案和布局首组，复用已有 06:00 系统定时、Twilight 和自定义时间；资源与补丁逆检通过。色温与护眼入口已合并为 `screen-and-font-color-eye.patch`，两项都可用时按原版同卡上／下排列，单项可用时显示独立卡片。合并补丁逆检和资源编译通过。 独立字体五档候选 `screen-and-font-font-scale.patch` 已按 R1 实际启动的 FontScaleSettingsActivity 加字号行、精确选中及点击即保存返回，并通过独立资源编译及叠在色温、护眼之后的补丁预检。原等待会话 93906 已结束，改由 85967 在共享锁中一次构建卡片、熄屏、色温、护眼和字体。同一字体补丁已补原版入口当前档位副标题，返回页面重读系统值，使用现有 ccache 并排除 CPU 2/3。

- 最新交付 OTA 为 `runs/20261117-r1-current-ota/lineage-22.2-20261117-UNOFFICIAL-trident.zip`，构建号 1794906928，Settings 已重编成功并纳入包，整包与 A/B payload 签名通过。包内有最近任务和通知中心共享开关，以及 Wi‑Fi、蓝牙、移动网络、流量管理与双卡设置候选。实机尚未刷入。
- OTA 归档后已启动宿主会话 99327，合入「更多网络设置」固定标题、四项入口、分组样式、VPN 告警兼容与 USB 网络共享候选，并独立编译 Settings。该轮不属于构建号 1794906928。原版 USB 四态提示已另存 `usb-tether-feedback.patch`，使用共享库资源上下文并通过资源编译、补丁预检。宿主会话 56598 等待前一轮 Settings 成功后应用并编译。 个人热点原版直达路由已合并到会话 56598 消费的补丁，并接入设备 Wi‑Fi 热点可用性判断。合并补丁通过资源编译和应用预检，和 USB 提示同一轮构建。日志位于 `runs/20261117-smartisan-settings-homepage/more-network-candidate/build.log`。

- OTA 交付优先。阶段包 `runs/20261117-r1-integrated-ota/lineage-22.2-20261117-UNOFFICIAL-trident.zip` 已通过整包和 A/B 载荷验签，构建号 1794885156，包含共享最近任务／通知中心开关，早于最新 Settings 候选。最新版首次 Settings 失败由 Wi‑Fi 资源包名错误引起，工作树和候选补丁已同步修正，宿主会话 78046 依次重试 Settings 与最新版 OTA。编译排除 CPU 2/3，实机未刷入。更多网络设置在最新 OTA 快照之后单独接续。
- 「更多网络设置」固定标题候选已以独立补丁预检通过，位于 `runs/20261117-smartisan-settings-homepage/more-network-candidate/`，未应用到当前 OTA 工作树。原版首组四个入口已进入独立资源候选，热点、NFC、小区广播已接 SOS 行，VPN 普通态已接 SOS，告警态保留系统警告行。原版首组边框与 USB 网络共享开关已接入候选，完整构建及 USB 实机待验证。
- 更多网络设置首轮 Settings 已构建成功，热点、USB 提示合并版正在会话 56598 构建。NFC 固定标题、总开关、默认 NFC 支付服务行的 `nfc-title-switch.patch` 已通过资源及补丁预检。宿主会话 26694 等待热点及 USB 构建成功后合入并编译。 同一补丁已加原版个人热点固定标题和页内 SOS 总开关，复用现有热点控制器。热点／USB 合并版已编译成功，NFC／热点总开关编译进行中。独立 `personal-hotspot-clients.patch` 已补原版实时连接数和子页，宿主会话 43643 待 NFC 构建成功后合入编译，同一补丁已加入独立「设置个人热点」子页及原版标题。只读 ADB 确认实机仍运行构建 1794846484，最新已验签 OTA 1794906928 的新功能未实测。
- 屏幕和字体入口候选位于 `runs/20261117-smartisan-settings-homepage/display-candidate/`，比对原厂条目 0x1a、标题与图标，首组已加自动旋转、共享 SliderWithIcons（R1 原版两端图标）、自动亮度，复用 Android 15 控制器与显示服务。资源及补丁预检通过，热点连接页与设置子页编译成功，归档为 `more-network-candidate/Settings-hotspot-clients.apk`。宿主会话 32939 已合入屏幕和字体首组并开始编译，排除 CPU 2/3。已准备「屏幕熄灭时间」SOS 勾选子页，九档选项和值与原版对照一致，保留 Android 15 管理限制与验证。会话 22309 在同一输出锁等首组构建后应用并编译，同时显式声明亮度服务的签名权限。首组分组背景和其余条目仍待迁移。
- 经用户确认清理 210 个旧 run，历史段引用的已清理产物仅为记录。保留当前两个 OTA 目录、Settings 候选、联合 APK 及上一回退包／验签证书。

- Wi‑Fi 和蓝牙独立子页候选在 `runs/20261117-smartisan-settings-homepage/wifi-title-candidate/`。对照原厂 `wifi_setting_layout.xml` 与 `bluetooth_setting_layout.xml`，两页共用固定居中标题与受策略约束的 SOS 开关。Wi‑Fi 网络行、蓝牙已配对设备行、同页扫描与结果、两个分区标题和不常用设备子页已纳入候选，待 Settings 整体构建和实机验证。资源、共享开关类编译及完整补丁预检通过。会话 23348 等待 OTA 验签标记，再读取更新后的补丁并构建 Settings，复用同一 ccache 环境和 CPU 0-1,4-15。

- 首页「蜂窝移动数据」按 R1 0x0a 实际跳转路由从流量统计改到移动网络设置，候选已加原版标题，补丁纳入同一 Settings 队列。移动数据／漫游／流量使用情况已移至首组，移动数据已套共享 SOS 开关，流量使用已套共享 SOS 文字箭头行，漫游普通状态已接共享 SOS 开关，受管行走原生说明。流量用量子页已比对原厂从移动网络传卡槽的路由，候选使用「流量管理」固定标题及当前 SIM 统计参数，已加入今日、本账期、距结算日总览，已接独立流量排行入口，已接今日／本周／本月周期及应用统计，独立排行行样式已迁入候选，单应用详情已接三段蜂窝用量汇总，详情标题、移动数据与后台联网开关已接 SOS 样式，总览已接有效运营商套餐快照的余量，流量提醒已接当前 SIM 的原生账期与限额界面，原厂查询校准依赖腾讯服务，专用套餐与校准后端待补。Kotlin 整体编译与实机待验。

- 「双卡设置」对照原版首页 0x0e 路由和 XML，已接固定居中标题与首页文案。卡槽行已迁入，复用订阅状态并为未插卡槽显示禁用占位，默认通话／短信行已接入当前 SIM 控制器，独立 SOS 勾选页已纳入候选，实机写入与返回刷新待核对。

- 社区音乐候选会话 15879 已用原依赖构建成功，产物 `runs/20261117-smartisan-music-candidate/SmartisanMusic-Revived-debug.apk`。包内确认 minSdk 27、arm64、APP_MUSIC 与 MediaLibraryService。未预装。已在 R1 旧版独立安装调试 APK，APP_MUSIC 冷启动到 Android 音频权限申请页，未授予权限，播放和唱盘待验证。SystemUI 联合版也已通过 Kotlin/Java，正在打包。

- 联合产物通过后，宿主会话 98082 已开始整包，日志目录 `runs/20261117-r1-integrated-ota/`。成功条件包括三模块 APK、实际新生成的 trident A/B OTA 及当前 recovery 公共证书验签。编译排除 CPU 2/3。整包及实机启动尚未验证。新版最近任务媒体冒烟复用 `runs/20261117-smartisan-qs-system-disturb-ota/media-check/MediaCheck.apk` 的临时媒体会话，可先检查曲名与两处显示，播放控制动作另核对。

- M11.2 音乐候选完成原版 8.1.0 唱盘、唱针与活动入口静态对照。两份离线构建均缺 AGP 对应插件标记。社区版原生 wrapper 会话 15030 成功获取 Gradle 9.5.0，依赖解析阶段超时。两个 AGP 标记的 Google Maven 地址均返回 HTTP 200。续跑会话 20791 启用依赖日志和网络超时，依赖未改，CPU 2/3 排除。日志 `runs/20261117-smartisan-music-candidate/community-wrapper.log`。音乐候选暂未加入 ROM。

- SOS 桌面 TrebuchetQuickStep 已构建成功，任务保护版与桌面版 APK 分别归档在 recents-protection-draft 和 home-profile-draft。桌面包内原版 2160×1080 布局及 dock 资源检查通过。首次 Settings 被默认沙箱的 Soong 本地套接字拦截；共用开关与媒体补丁已合入，首次编译被默认沙箱的 systemd 总线拦截。接续会话 53169 已以宿主权限合入 Settings 连接组并开始联合构建 SystemUI、TrebuchetQuickStep、Settings，排除 CPU 2/3，日志 `runs/20261117-r1-shared-qs-layout/resume-build.log`。原标题栏和连接组各自的旧队列由该会话统一接续。联合构建会话 53169 已退出 0，三个 APK 均归档到 `runs/20261117-r1-shared-qs-layout/`。Settings APK 已核对共享库声明及首页标题栏、连接行、Wi-Fi 专页资源。

- R1 媒体字节码复核：`ReadyPlayButton.ready`（0x2036fc）用原版两层 PNG、360°、2000ms 线性循环，候选接入连接／缓冲状态，已通过媒体资源链接和 javac。原版两组 RepeatingImageButton 业务回调（0x2037e8／0x203838）均无媒体动作，无需迁入快进快退。收藏仅在原厂音乐包上显示并发送厂商媒体键（0x20278c／0x20401c），待该应用接入时单独验证。更新已纳入队列会话 13668 使用的补丁。

- Settings 连接组候选已整理为 `runs/20261117-smartisan-settings-homepage/settings-connection-group.patch`，应用预检及 AAPT 编译通过。会话 28646 排队，要求标题栏版 Settings 编过后在共享锁内合入，排除 CPU 2/3。下一步验收 Wi-Fi 专页、飞行模式 ECM／卫星提示、定位权限、连接组顺序和圆角。

- R1 最近任务媒体接线已并入等待会话 13668 的候选补丁。绑定用户的 SystemUI MediaSessionManager 按系统优先级转交当前媒体会话，离开最近任务时一并解除磁贴和媒体监听。原版 60dp 媒体栏、空闲封面及控制图已纳入，AIDL、桥接 javac、两视图 javac、资源编译和两仓应用预检通过。实机仍待核对空闲、播放、暂停、换曲、点击封面及多应用会话切换。收藏依赖原厂音乐应用。

- 最近任务任务保护版 Trebuchet 首次模块构建退出 0，已归档 APK。SOS 桌面补丁已应用，桌面构建接续。R1 媒体栏隔离候选在 `runs/20261117-r1-shared-qs-layout/media-candidate/`，按原版 60dp、36dp 封面、15sp 两行文字及默认空闲封面还原，使用原版底板和上首／播放／暂停／下首按压素材。AAPT 编译链接及 Android 35 Java 编译通过。候选可通过 MediaSession.Token 接入媒体会话，待由 SystemUI 选择当前媒体并通过 Quickstep 传递。收藏依赖原厂音乐应用。

- R1 共用开关构建会话 13668 已排队，使用共享锁，编译排除 CPU 2/3。候选补丁 `recents-qs-trebuchet.patch` 接收同一 SystemUI QSHost 的磁贴，按原版 296dp 面板、4×5、53dp 行高和 24dp 图标，顶部为原版 60dp 媒体区域占位；最近任务收起断开订阅。应用检查、AAPT 和独立视图类 javac 通过。合入和完整 SystemUI+Trebuchet Android 构建由 `runs/20261117-r1-shared-qs-layout/build-shared-qs.sh` 在锁内执行。出包后实际检查进出面板、磁贴选中同步、横滑分页、任务卡避让及两处原版布局。原版最近任务媒体播放器仍是后续项。

- R1 最近任务共用通知中心开关：`runs/20261117-r1-shared-qs-layout/recents-qs-systemui.patch` 准备了 SystemUI 桥接和 Quickstep 初始化 Binder。读取现有 QSHost 的当前实例，只将状态、图标和顺序送给已绑定桌面，同一实例处理动作，隐藏或断线时解除监听。AIDL 与桥接源码使用实际产物通过独立 javac，整个 SystemUI 构建尚未开始。下一步为 Trebuchet 接收端、原厂 53dp 紧凑网格和随进出最近任务订阅，再统一构建。

- 用户优先要求 R1 最近任务复用通知中心开关，两处按 R1 默认布局。默认顺序已与 R1 SettingsProvider 20 项一致，继续保留用户已有排列。通知中心原厂刘海格高 297px（当前通用 96.3dp），隔离补丁 `runs/20261117-r1-shared-qs-layout/trident-qs-tile-height.patch` 经应用预检和 AAPT 编译。最近任务用同一个原厂 QSTileHost，53dp 行高、4×5、296dp 面板，单独样式，无亮度条。下一项是在 SystemUI / Quickstep 间共用当前活动磁贴实例的顺序、状态和动作，再挂接最近任务网格。设置连接组已完成隔离的导航、开关和 Wi-Fi 专页候选，资源通过编译，待合入及模块构建。

- M11.1 连接组：`runs/20261117-smartisan-settings-homepage/connection-candidate/` 里的 `SmartisanConnectionPreference` 已用实际 SmartisanUiRuntime、AndroidX Preference 及 RecyclerView 编译，隔离资源已编译并链接。候选按可见首尾套用公共设置行的四种背景，文本项和开关项共用 AndroidX 绑定；还未合入 Settings，以免改动已排队的标题栏构建。下一步接首页连接入口、保留飞行模式 ECM／卫星拦截、定位限制与系统状态同步，并处理首页 AndroidX 外层分组背景。LOS 的 WIFI_SETTINGS 当前打开混合 Internet 页，Wi‑Fi 专页需另显式适配。

- M11.1 手机设置首页已参照 R1 7.2.0.3 的 `MainSettingsFragment.onCreateView` 和 `settings_layout.xml` 接入共享标题栏与原版右侧三态搜索图标，两套手机布局保留现有搜索入口。资源单独通过 aapt2 compile，Settings 仓库 diff --check 通过。模块构建会话 33123 使用同一 trident 输出锁，已排队，构建脚本排除 CPU 2/3。待 Settings APK 构建完成，核对中文、搜索返回、搜索不可用和双栏入口，再推进首页列表。

- PIN／图案 trident A/B OTA 1794863336 已成功构建并通过整包和 payload 签名，归档在 `runs/20261117-smartisan-keyguard-pattern-ota/`。原队列 74160 因宿主 Python 缺失 `imp` 退出，改用 Android 构建自带签名检查器后，17274 已合入字符密码、锁屏通知空列表拖动、有线充电大电池及底栏、滑条松手规则并继续整包。日志在 `runs/20261117-smartisan-keyguard-interaction-ota/`，整包 1794867247 已构建，整包和 A/B payload 签名均已通过。
- 锁屏媒体与快捷工具会话 28221 曾通过 SystemUI 的 Kotlin、Java 和资源编译，06:40 后会话失效且整包无退出记录。源码反向应用预检确认两个补丁均已合入。09:45 会话 90538 从现有源码重新执行整包，见 `runs/20261117-smartisan-keyguard-media-quicktools-resume/`。恢复整包 1794879979 成功，归档名 `lineage-22.2-20261117-UNOFFICIAL-trident.zip`。临时证书丢失导致原验签流程退出，从此前已验签 trident 包恢复公开证书后复验通过，续接会话 96648 已开始 Trebuchet。两轮均排除 CPU 2/3。整包启动、媒体隐私、重按边角、底栏长按与保存待上机。
- M10 最近任务第一项是 R1 的任务保护和固定清空。已合并为 `runs/20261117-smartisan-recents-protection-draft/recents-protection-card.patch` 并通过应用检查。原会话 44371 已失效，续接会话 96648 已合入并构建 TrebuchetQuickStep，排除 CPU 2/3。单卡长按、保护按钮翻转、分屏保护菜单和固定清空已接候选。预期保留有保护成员的分屏卡、只清未保护任务，待实机验证。

- M10 SOS 桌面候选排队会话 68520，目录 `runs/20261117-smartisan-home-profile-draft/`。等待任务保护单模块编译成功后合入桌面 Kotlin、启动与回桌面图标边界、R1 默认 4×5／可选 3×4，以及两套布局和纹理资产。模块构建排除 CPU 2/3，完成后检查 APK 的 R1 global.xml 和 Dock 纹理。先验冷启动首次加载、普通 4×5、已有数据、打开文件夹、拖拽后恢复、顶部和最近任务切换。
- R1 时钟 OTA 1794859869 已归档于 `runs/20261117-smartisan-keyguard-clock-ota/`，整包与 A/B payload 签名通过，实机最近查询仍为 1794846484。PIN 数字键和三列无缝几何各自构建通过，归档 `runs/20261117-smartisan-keyguard-pin-draft/SystemUI.apk` 与 `SystemUI-geometry.apk`。删除键与末行模块构建均通过，归档 `SystemUI-delete.apk` 与 `SystemUI-action-row.apk`。竖屏末行恢复紧急呼叫／0／删除，确认移到键盘下方并沿用自动确认状态。原版图案底板、路径和节点已接入框架与 SystemUI，包含 PIN 的整包构建会话 28072，目录 `runs/20261117-smartisan-keyguard-pattern-ota/`，排除 CPU 2/3。验证短按删除、长按清空、手动确认、自动确认失败降级、紧急呼叫或返回通话、横竖屏恢复和数字乱序。无需电话呼出即可确认紧急拨号入口。
- R1 底部锁屏时钟单模块构建 37939 已退出 0，APK／两份配套资源覆盖包已归档于 `runs/20261117-smartisan-keyguard-clock-draft/`。已确认 APK 内含 `smartisan_keyguard_clock`。集成 OTA 会话 53503 已启动，目录 `runs/20261117-smartisan-keyguard-clock-ota/`，排除 CPU 2/3。计划同一份 OTA 实机验收通知分组、亮屏锁屏时钟位置及 AOD／认证转场。
- M08 第一项是 R1 普通竖屏锁屏底部时钟。`runs/20261117-smartisan-keyguard-clock-draft/keyguard-clock-blueprint.patch` 已应用到 frameworks/base，diff --check 通过；模块编译会话 37939，日志 `systemui-build.log`，CPU 0-1,4-15。布局保留原版居中时间组、右侧星期和日期。候选只在普通 LOCKSCREEN 状态接管时钟，离开交回 A15 时钟；初始底边偏移 132px（1080 宽度基准）为原版资源推导候选，需对照实机画面。AOD、解锁和 PIN/Profile 仍需独立检查。此改动晚于已归档的通知 OTA 1794857666。
- 静音分组版 1794857666 已排除 CPU 2/3 构建成功，会话 2093 退出 0。OTA、SystemUI 和元数据归档于 `runs/20261117-smartisan-silent-section-ota/`，已用 R1 现有公开证书通过整包及 A/B payload 签名验证（`ota-signature.log`），已核对目标 trident。设备仍为 1794846484，未替用户刷写。冷启动后优先检查静音分组、媒体右侧图标、展开箭头、QS 运行应用入口和网络定位。
- 阶段构建 38331 已退出 0，trident A/B OTA 1794855057 已归档在 `runs/20261117-smartisan-notification-parity-ota/`，确认 payload 和设备标识。此包隐藏标题，作为阶段归档。
- 用户确认保留静音分组并按 SOS 设计规范呈现。`smartisan-silent-section.patch` 已由串行队列 2093 应用，源码反向预检和 diff --check 通过。补丁恢复 Silent／Minimized 分组节点，使用 13.5sp 次级文字、12dp 对齐、最低 24dp 的透明标题行及底部统一清除，保留去除多余分段间距的改动。新构建正在 `runs/20261117-smartisan-silent-section-ota/` 运行，CPU 为 0-1,4-15。出包后优先验收新分组，实机对照旧版跨区边界 226px，检查紧凑标题、9dp 区内间距、浅深色和普通通知排序。
- 02:50 CST，网络定位／页头集成包完成，脚本 result.json exit_code=0，归档到 `runs/20261117-smartisan-location-header-clock-ota/`，post-timestamp 1794853534，已检查 trident、A/B 与 payload。该包待设备启动后验证高德网络定位。
- 用户澄清「禁音和其他通知」的间隔。原厂普通通知行间隔 9dp。当前 SOS 的 9dp 通用行间隔已在移植，但静音标题和 A15 分段额外间距仍同时插入。新补丁去掉 SOS 静音标题，并将解锁下拉的额外分段间距清零。共用 StackScrollAlgorithm 分段计算，覆盖行坐标与有效内容高度，保留原排序和锁屏自身分隔值。连同 R1 箭头、媒体右上图标和运行中应用入口已合入源码，两仓 diff --check 通过。当前构建会话 38331，目录 `runs/20261117-smartisan-notification-parity-ota/`，排除 CPU 2/3。新版应对照基线复测相邻普通／静音卡片间隔，随后检查媒体、运行应用和锁屏前的通知边界。
- R1 当前系统上已用临时通知样本同屏复现普通、静音和媒体三种布局，记录在 `runs/20261117-smartisan-qs-system-disturb-ota/media-check/shade-all-types-baseline.{png,xml}`。普通通知保留图标、标题、时间、正文及展开入口；展开媒体的右上角可见第二图标与箭头重叠；静音标题占 132px 高，随后仍显示正常的静音通知卡片。临时样本退出后已撤下其通知。原版对照以 R1 7.2.0.3 和 R2 8.5.3 ROM 为准。网上补查的 R1 6.0.0.2 评测配图已失效，R2 8.0 实拍覆盖通知页，尚无两台迁移目标版本的完整开关页照片。

- 用户相册最新两图 `runs/20261117-smartisan-location-header-clock-ota/gallery-pair.png`：左图 A15 静音分组标题额外占位，右图 A15 前台服务入口黑色底。用户明确要求静音布局、运行应用入口新设计，以及完整核对媒体/普通通知和原厂两机控制中心图片。隔离补丁 `shade-silent-and-services.patch` 只更改 SOS 分组标题节点和运行应用入口的薄边浅色行，沿用 FGS 列表的点击行为。闹钟按用户澄清停止调整。
- 档案 R1 普通通知及媒体通知原厂展开箭头 `ic_expand_notification`／`ic_collapse_notification` 为 14dp，路径与 R2 22dp 不同。现源码 smartisan_ 箭头采用的是 R2 路径。R1 原厂两向 SVG 路径位于 `r1-chevron-overlay/` 待装入 trident framework-res overlay 的 drawable/，另有 `notification-chevron-sizing.patch` 把图标由 fitCenter 改 centerInside，保留 22dp 槽位和原大小点击区。与 `media-header-parity.patch`、`shade-silent-and-services.patch` 同属本轮 OTA 完成后合入。网页候选：R1 官方适配 82px、R2 8.0 评测有通知折叠描述，未核实对应 SOS 7.2/8.5 的完整控制中心原机图，避免用 MIUI 和 OPPO 搜索误匹配。下一步进行普通通知、静音通知及媒体收起/展开实机核对。

- 用户已澄清「不用动闹钟」。停止闹钟相关改动和真机操作，ROM 迁移继续。已验证解锁响铃只显示 SOS 卡片，测试铃声已结束。活跃集成 OTA 会话 58841（`runs/20261117-smartisan-location-header-clock-ota/`）；媒体头部补丁同目录 `media-header-parity.patch`，等本轮结束后合入。


- 02:22 CST，QS 勿扰 OTA 25720 退出 0，归档 `runs/20261117-smartisan-qs-system-disturb-ota/lineage-22.2-20261116-UNOFFICIAL-trident.zip`，post-timestamp 1794849262，已检查 trident、A/B、payload。旧包没有后续页头、搜索共享库、Scroll 回弹、网络定位和两款新版应用。上述补丁及原厂高德 App 已合入对应工作树，天气已导入动态页脚包，时钟预装输入目前为原版标签样式初版。下一轮等时钟 `15482` 成功后，用对应签名的构建更新 `device/smartisan/trident/clock/SmartisanClockRevived.apk`，再运行 `build-baseline.sh`（CPU 0-1,4-15）。
- 用户要求对照闹钟弹窗：原版 R1 `AddAlarm.onCreateDialog` 通过 `add_alarm_edit.xml` 用 96dp 自定义内容和普通 EditText 的 `smartisanos:style/DialogPatternEditText`，18dp 左右边距、10dp 水平内距，无清空图标。已改用共享布局，实机输入框截图 `app-hot-update/clock-label-pattern.png`。初版无自动键盘，下一版加入原厂等效的 softInputMode 和 100ms 窗口延迟。标签确认和取消不创建／更改闹钟。闹钟列表绿色点经 R1 原版 `SwitchEx` 指定 `switch_ex_bottom_green` 确认。
- 倒计时原版 `TimeUp` 用系统 AlertDialog，当前 Activity 和悬浮窗口均改共享 SmartisanAlertDialog，已编译。相册用户截图 `app-hot-update/gallery-screenshot-022104.png` 顶部重复横幅来自 SOS 时钟的 Android 通知，底部为其 SOS 悬浮响铃卡片。拟定路径已在时钟源码实现：解锁且允许悬浮时用安静的前台通知频道，只有悬浮失败再改发高优先通知；锁屏保留全屏 PendingIntent。合并构建编号 15482，`alarm-note-heads-up-build.log`。需热更新验收两状态。用户提到状态栏闹钟图标间距，已确认普通 400dpi 使用原版 26×32 图，指定 2142x1080 variant 是 37×45，仍需核对布局间距及实机选中资源，当前没有修改。
- R1 天气 4 秒实录分析，刷新图标开始变动后紧接着温度开始动，观测到更新时间字段未变化。已授精确位置后，从添加城市点击定位的当前构建实际发起 fused 请求并回退到 GPS，R1 当前无 network，GPS 返回及坐标反查仍须验证。天气当前页脚真机北京显示后端元数据，包括小米天气、彩云天气、北京气象局、中国环境监测总站。


- 用户已确认直接迁移原版锤子网络定位。R1 7.2.0.3 与 R2 8.5.3 framework-res 都把 `network` 指到 `com.qualcomm.location`，`vendor/etc/izat.conf` 设置默认 GMS、区域 AMap；R1 QTI `NpProxy.updateServiceBinding` 在区域条件或缺 GMS 时直接绑定 `com.amap.android.location`。原版 AMap 4.0.04_a100 没有 shared UID，使用 AOSP `com.android.location.provider` 共享兼容库并声明 v3 action。当前 lib 仍有其调用的构造器、onEnable、getLocationRequests、reportLocation 等 API，并对外返回现代 Binder。因此首轮移植直接复用原厂 AMap 引擎和 Android 15 现有兼容库，省掉旧高通区域代理。候选 `runs/20261117-smartisan-qs-system-disturb-ota/stock-location/` 包含 `location/` 预装模块和 `stock-location-device.patch`。APK 保留 V1 原签，仅将 DEX 改以 uncompressed ZIP entry 储存，已通过 apksigner、zipalign 与实际产品参数的 Soong 预装检查。预装默认位置及电话权限，特权名单授予 INSTALL_LOCATION_PROVIDER，原 APK 的 WRITE_SECURE_SETTINGS 请求明确不授予；BIND 由 system_server 满足该服务对调用者的保护。未复制进 device，待 25720 释放输出树后先完成 notification/QS 主线集成，随后编入定位候选。实测检查 network provider 注册、系统位置开关、应用大致位置、室内 Wi-Fi 取得坐标并解析城市，日志不留坐标。原版解析素材 `sources/references/analysis/trident-7.2.0.3/location-provider/`。


- 天气最新进度：R1 添加城市使用共享 SearchBar 时 root 被撑到屏幕底。App 固定承载区 48dp 已热更新并实查 y=118–178 搜索输入、y=214 起热门城市；共享库默认测量补丁 `search-wrap-content.patch` 等 OTA 25720 后合入。刷新原版点按先转图标、结束时才有温度动画，依用户最新要求改点击即轻动、实际变温再滚动。R1 位置服务启用、已有 coarse、无 network provider，给 GPS 留到总超时 35s，并在只有 GPS/fused 的设备允许走系统精确授权，选择大致位置仍可尝试；真实 GPS 定位及小米坐标反查未闭环。刷新/定位候选已经热更新。原版 7.2.0.3 forecast 底部页脚来自 `item_viewpager_content.xml`，相关气象数据来自、分隔线、21dp 留白、气象在线链接；恢复页脚，以现版小米响应经缓存带下来的品牌/来源及 HTTPS 署名链接为准。R1 6.1.0 与 7.2.0.3 APK 和 WeatherProvider 都只命中 Smartisan API 域名，7.2.0.3 原版合作页是 e.weatherol.com.cn，没有找到 ByteDance 直接域名，服务端上游未证实。动态页脚构建 53269，`weather-attribution-runtime-build.log`。
- 用户要求手拽松手和自然惯性触边一致。确认 SOS Touch springBack 和 BALLISTIC 后的 CUBIC 回程同为四次曲线，但后者额外 500ms；隔离补丁 `scroll-edge-return.patch` 已检查可应用，标准 Android 路径保持原参数，SOS 路径复用同一返回时长。测试时钟 advance 为绝对偏移，658ms 回程在 659ms 断言完成。R1 媒体宿主实测使用临时合成会话，媒体只在通知列表，控制页磁贴和亮度条正常，设备 overlay 已是 false，无额外改动。


- 2026-11-17 01:32 CST。R1 1794846484 复现日期被物理刘海遮挡（日期 x342–550/y56–100，刘海 x488–592/y0–82），点搜索已触发 SOS 风格 SettingsIntelligence 搜索但进程报 `Smartisan UI system resources are unavailable`，资源 APK 在设备上。补丁 `runs/20261117-smartisan-qs-system-disturb-ota/{header-notch,search-resource-visibility}.patch` 已检查可应用，分别在 frameworks/base 和 SettingsIntelligence 应用，等活跃 OTA 25720 结束再动输入。QS 播放器问题已查 R1 7.2.0.3 原版控制页不包括播放器，媒体控件在通知模板、最近任务另有独立音乐卡，详见 NOTIFICATION_SHADE_RESEARCH.md。
- 时钟已新增秒表纸带 View，素材和动画逻辑参考 R1 `ClockSmartisan` 的 `StopwatchListView`，证据目录 `sources/references/analysis/trident-7.2.0.3/clock-stopwatch/`。共享菜单完成闹钟与世界时钟删除、秒表复制/分享，名称输入、重复弹窗和闹钟权限已改共享控件。天气位置权限、城市删除、首次须知已改共享窗。最新时钟编译 `10680`（`shared-ui-menus-build.log`），天气 `21535`（`shared-ui-current-build.log`）。前一版两 App Kotlin 和 R8 均走过，Lint K2 分析异常，天气本轮仅绕过崩溃的 lintVital 任务；时钟若重复同一异常则复用该命令选项。APK 尚未进入 OTA。先补查计时器样式弹窗、两 App 搜索/标题/选项行，按系统组件实际 API 迁移并验证，再改 device 预装的 uses_libs、签包并实机对照，勿动当前 25720 构建输入。时钟构建均排除 CPU 2/3。

- 转场 OTA `1794847697` 和对应 SystemUI 已归档于 `runs/20261117-smartisan-dialog-and-clock/`。此版本含时钟收起后启动、前台只收起，以及 WLAN／蓝牙白色或深灰中间层。透明转场、飞行模式原色、两枚磁贴单击切换／长按菜单、搜索避让和统一系统防打扰已在归档后合入。新构建 `runs/20261117-smartisan-qs-system-disturb-ota/`，会话 `25720`，排除 CPU 2/3。R1 最近核对仍为 `1794846484`。

- SOS 替换系统勿扰的状态／过滤阶段在 `runs/20261117-smartisan-system-disturb-draft/system-disturb.patch`，应用检查通过。涉及 `SmartisanDisturbMode` 的下一次时段边界、`ZenModeHelper` 的 SOS 状态投影及手动写入、`AudioService` 避免再次切流；Telecom 的原 Zen 查询让位给现有 SOS 来电筛选。当前构建结束后继续做 Settings 入口及应用规则 API，再联合编译。

- 用户要求用 SOS 防打扰替换 Android 系统勿扰，见通知／QS 专题。合入前先完成单状态入口和限制行为映射。当前转场 OTA 会话 `75738`，归档 `60522`；后续飞行模式颜色、WLAN／蓝牙点击与搜索位置补丁等待归档后由会话 `54673` 合入。

- 用户要求先完成 WLAN／蓝牙黑框和时钟转场，再把预装时钟、天气的弹窗、选项及设置行迁到项目共享组件库，组件直接使用默认 SOS 外观。转场 OTA 会话 `75738`，目录 `runs/20261117-smartisan-dialog-and-clock/`。时钟预装源码 `runs/20261116-smartisan-clock/OpenSOSClock/`，优先核对闹钟编辑、能力授权提示及计时器弹窗。天气预装源码 `runs/20261116-smartisan-weather-provider/OpenSOSWeather/`，优先核对首页选项、城市删除及首次启动须知。参考共享库 `shared/README.md` 与现有预装消费者，保持时钟路由和天气 Provider 契约，先验证一个弹窗与一个选项，再覆盖同类调用。

- 2026-11-17 R1 已自刷 `1794804758`。实机 WindowManager 显示启用模糊，通知面板提交一个模糊区域，但 SurfaceFlinger 对属性用 `atoi()`，将 `true` 解析为 0。设备 `system.prop` 已改为 `1`。修复包目录 `runs/20261117-smartisan-blur-property-ota/`，构建与归档会话均已退出 0，修复包版本为 `1794846484`。确认打包系统属性为 `1`，待用新包核对实际模糊。

- 磁贴同槽或落空回位已合入 `SmartisanTileEditorActivity.java`，见 `runs/20261116-smartisan-editor-return-draft/editor-return.patch`。复用原版 300ms 参数，Java 检查通过。SystemUI 单独构建 `32517` 已退出 0，APK 和日志已归档在同目录，CPU `0-1,4-15`。改动晚于 OTA `1794804758`，待部署后验收。

- 通知／QS 最新 A/B OTA `1794804758` 已出包并归档于 `runs/20261116-smartisan-notification-qs-next-ota/lineage-22.2-20261116-UNOFFICIAL-trident.zip`，同目录保存 SystemUI APK 和 OTA 元数据。会话 `71897`／`80011` 均退出 0，构建排除 CPU 2/3。设备只读 ADB 确认仍为 `1794720026`。 使用该机信任库中的公开 OTA 证书运行 AOSP `check_ota_package_signature`，整包与 A/B payload 签名均通过。最新构建含先前模糊、勿扰／VPN 和七项后续改动，按本构建验证启动与通知／QS 回归。

- 勿扰／VPN OTA `1794800736` 已成功出包，归档于 `runs/20261116-smartisan-dnd-vpn-ota/lineage-22.2-20261116-UNOFFICIAL-trident.zip`，同目录有 `SystemUI.apk`。确认 trident、SDK 35、A/B payload 及 OTA 证书条目；R1 安装和启动未验。归档后，会话 `93594` 已应用 `runs/20261116-smartisan-notification-qs-next-draft/` 的两份补丁，覆盖下一批七项通知／QS 改动，两仓 `git diff --check` 通过。七项补丁的构建目录为 `runs/20261116-smartisan-notification-qs-next-ota/`，会话 `71897`，CPU `0-1,4-15`。候选分项补丁仅供对照，已应用，勿重复执行。

- 页头天气收起边界补丁 `runs/20261116-smartisan-weather-close-draft/weather-close.patch` 在 `frameworks/base` 应用。对照 R1 的收起状态和 20 分钟阈值，补丁应用和 Java 编译通过，已合入，待实机联调。

- 固定全部清除按钮的无动画收起补丁 `runs/20261116-smartisan-clear-all-draft/clear-all-empty-collapse.patch` 在 `frameworks/base` 应用。原版与候选的逐行速度和间隔一致，已合入，待实机复核。

- 通知底部叠层候选 `runs/20261116-smartisan-bottom-stack-draft/bottom-stack.patch` 在 `frameworks/base` 应用。已合入，待验收长短列表、展开分组、回复、快速反向拖动和底部实际露出。普通下拉与置顶、锁屏路径需要分别核对。

- 媒体位置候选 `runs/20261116-smartisan-media-placement-draft/media-placement.patch` 在 `device/smartisan/trident` 用 `git apply`，应用预检和 aapt2 编译已过。已在 `8086` 归档后合入。原版通知宿主与锁屏、播放恢复影响见通知／QS 专题。

- 编辑、亮度和页头间距的三个补丁已合入 `frameworks/base`。编辑和亮度补丁路径带工作区前缀，用 `git apply -p5`。页头间距用 `git apply`，补丁在 `runs/20261116-smartisan-shade-status-spacing-draft/shade-status-spacing.patch`。三份应用预检通过，页头对 SystemUI 类库的 Kotlin 编译通过。真机复测以通知／QS 专题的「R1 回归顺序」为准。

- 亮度端点候选 `runs/20261116-smartisan-brightness-endpoints-draft/brightness-endpoints.patch` 对照 R1 在手指按下时即设最小／最大，保留无障碍点击。应用和 Java 编译通过，已合入，待 R1 验证端点、轨道按住及取消。
- 快捷开关编辑动效候选 `runs/20261116-smartisan-qs-editor-motion-draft/editor-hover.patch` 已对照 R1 的目标图标上抬和复位（11.6dp、200ms），并补成功松手后的双图标落位（300ms、拖动图标缩小及淡出）。保存只发生在有效松手时。应用及 Java 预检通过，已合入。取消拖动的原版自定义回位、跨区落位和实机待验。
- R1 已通过只读 ADB 核实在线，运行 `1794720026`，锁屏显示中，`ro.surface_flinger.supports_background_blur` 未设置。`1794799836` 包含需要重启生效的模糊属性与配套服务。已请求对这一归档包的保留数据更新及重启授权，未写入设备。
- 快捷设置 A/B OTA `1794799836` 已成功出包，归档于 `runs/20261116-smartisan-qs-parity-ota-resume/`，同目录有实际 SystemUI APK。已核对 trident、SDK 35、payload 和 OTA 证书；设备尚未刷入，双页与磁贴实机验收待完成。
- VPN／勿扰／短信批次已应用 `runs/20261116-smartisan-dnd-vpn-integration-draft/dnd-vpn-integration.patch` 并复制四份原版勿扰图标。四个源码仓的 `diff --check` 通过。本轮 `SystemUI-res/package-res.apk` 已核对有勿扰开关图标、简中标题「防打扰模式」及 VPN 两帧各 200ms 循环 XML。Messaging javac 产物确认来信动作调用拦截入口，通知构建调用 `isSmartisanMessageQuiet`；Framework 服务 combined jar 确认提示路径调用 `shouldMuteForSmartisanDisturbMode`；TelecomLib javac 产物确认 `CallsManager` 实际创建 `SmartisanDndCallFilter`。联合 OTA `runs/20261116-smartisan-dnd-vpn-ota/`，会话 `8086`，CPU `0-1,4-15`。以下分项补丁只供追溯。短信拦截分流默认关闭，等待恢复重试及实机验收。
- 首轮 QS OTA 在 `CellularTile.java` 缺 `android.os.UserManager` 导入处退出 1。隔离副本及本批其余磁贴、`QSIconViewImpl` 已使用当前系统资源符号和类库联合编译通过。已应用 `runs/20261116-smartisan-qs-parity-ota/cellular-import-fix.patch`，增量恢复目录 `runs/20261116-smartisan-qs-parity-ota-resume/`，会话 `35392`，CPU `0-1,4-15`。出包后归档，再合入下一批勿扰／VPN。
- 当前 QS OTA 的 SystemUI `package-res.apk` 已链接。核对候选二进制 XML，WLAN 和热点都与 R1 原版一致，开启／关闭两帧各 200ms 循环。飞行模式和无 SIM 提示已进资源表。构建会话 `90897` 仍运行，SystemUI APK 安装与 OTA 打包尚未确认，实际动画起停和提示触发待实机。
- 当前 QS OTA 结束并归档后，下一批统一应用 `runs/20261116-smartisan-dnd-vpn-integration-draft/dnd-vpn-integration.patch`（Framework、SystemUI、R1 配置、Telecom、Messaging 共 34 个文本文件），再从 `runs/20261116-smartisan-disturb-tile-draft/isolated-tree/` 复制四份 `smartisan_qs_undisturb_*.png`。补丁已在隔离目录实应用并检查当前源码，四个图标的目标路径无冲突。以下分项补丁仅用于追溯，合入时不重复执行。短信分流仍默认关闭；VPN 和勿扰需要联合 Soong 构建和真机验证。
- 勿扰预检修正了设置页三处共享标题栏的参数类型。时段类、Telecom 两个新增类及 CallsManager 接入、SystemUI 勿扰磁贴和设置页均对现有类库通过隔离 Java 编译。临时资源符号仅用于这一检查，Dagger 图、最终资源与通知服务仍以 Soong 为准。通知服务的独立 Java 检查缺原构建的生成 flags 类，待联合构建。
- Messaging 后续合入只应用 `runs/20261116-smartisan-disturb-messaging-draft/messaging-combined.patch`。分项补丁都修改了 `ReceiveSmsMessageAction`，已在隔离目录顺序合并，核对入口同时保留拦截分流与收件 SIM。合并涉及的 Java 文件已使用当前 Messaging 类库、SDK 与隔离资源符号编译成功，仍待正式 APK 打包与运行验证。
- `runs/20261116-smartisan-sms-filter-draft/blocked-sms-ui.patch` 补拦截历史、单条恢复、关键词编辑、「不再拦截」和例外号码管理。收件规则对照原版豁免通讯录联系人，号码黑名单优先。复用现有 Messaging 组件，原版外观和批量操作待接。应用检查、菜单文案资源及规则／恢复动作类库编译通过。分流仍默认关闭。
- 短信恢复候选 `runs/20261116-smartisan-sms-filter-draft/blocked-sms-restore.patch` 与 `blocked-sms-store.patch` 已补中断重试：排除写入前已有的相同短信，复用唯一新匹配，遇多条保留拦截记录。已通过应用、类库编译和 SQLite 查询检查。待实机验证提供程序的写回、重试和同步，再启用分流。
- 短信收件分流候选 `runs/20261116-smartisan-sms-filter-draft/sms-filter-routing.patch` 复用现有号码黑名单、关键词和排除名单，拦截存储失败回退普通收件。联合应用检查通过，分流默认关闭，待恢复写回和管理页可用后开放。
- 独立拦截短信存储候选 `runs/20261116-smartisan-sms-filter-draft/blocked-sms-store.patch` 已增加私有 SQLite 收件箱，保留原因和 Messaging 收件／恢复所需字段。对当前 Android SDK 类库编译和应用检查通过。待接收件分流、恢复写回和管理页。
- 原版常驻短信过滤将命中记录和拦截原因存入独立收件箱，并可恢复。关键词隔离候选 `runs/20261116-smartisan-sms-filter-draft/sms-keyword-matcher.patch` 已还原大小写敏感字面匹配并通过 6 个用例。待接独立拦截存储、正常收件分流与恢复。
- 短信／MMS 按卡静音候选 `runs/20261116-smartisan-disturb-messaging-draft/disturb-messaging.patch` 对照原版提示音和通知频道路径，传实际收件订阅 ID 至通知服务，并覆盖会话内直接提示音。与更新后的通知服务补丁联合应用检查通过。待整包、真机双卡和短信常驻过滤接入。
- 勿扰设置合并候选现在包括双卡选择、允许来电五档、指定联系人多选和重复来电开关；与 Telecom 使用同一组 Secure Settings。单卡或旧订阅失效时回到不限卡。应用检查、英语与简体中文资源编译通过；待联合编译和真机验证。
- Telecom 来电策略与接入见 `runs/20261116-smartisan-disturb-calls-draft/disturb-calls-policy.patch` 和 `disturb-telecom-filter.patch`。候选已接正常来电筛选图，使用实际联系人、订阅、时段、亮屏和重复来电，保留紧急回拨、运营商及黑名单路径，并按原版请求拒接日志与未接通知。规则宿主编译、13 项规则测试和两份补丁应用检查通过。设置控件、联合编译和实机验收待完成，当前 OTA 未包含此补丁。
- SOS 勿扰通知静音候选见 `runs/20261116-smartisan-disturb-alerts-draft/disturb-notification-alerts.patch`。按原版包名例外和 `NoDisturbNotifyWhenScreenOn` 接 Android 15 声音／振动路径，R1 配置启用；同批设置磁贴候选包含「仅在屏幕熄灭时生效」。三份补丁应用检查、时段规则类与文字资源编译通过。待完成独立的电话、短信规则及联合运行验证。
- 勿扰设置与磁贴的合并候选见 `runs/20261116-smartisan-disturb-settings-draft/disturb-settings-and-tile.patch`，取代单独的磁贴补丁。图标仍从 `runs/20261116-smartisan-disturb-tile-draft/isolated-tree/` 复制。`dnd` 槽位点按切当前用户总开关，长按进入同包的 SOS 设置页；页面已有总开关、当天起止摘要、全天／限时以及开始／结束时间。应用检查、图标及文案资源编译通过。继续补实际勿扰、来电和短信消费路径，当前 OTA 未带入该候选。
- 勿扰时段规则已放入 `runs/20261116-smartisan-disturb-schedule-draft/disturb-schedule.patch`，沿用原版 Secure Settings 和默认 22:00–08:00，并保留起止相同时框架／短信全天、电话空时段的原版差异。对当前 Framework 类库编译和 9 个时间边界用例已通过。接着将总开关、时段设置和对应消费者一起接入。
- VPN 连接中动画补丁 `runs/20261116-smartisan-vpn-transition-draft/vpn-transition.patch` 已完成隔离应用、动画资源编译，以及 VpnManager、Vpn 服务、SecurityController 和磁贴 Java 检查。磁贴独立编译时使用现有资源 ID 检查 Java，正式 ID 由 Soong 链接。对照 R1 服务状态分支、200ms 两帧和成功后连接名称。等当前 OTA 完成后合入并构建，实机需验证从设置发起、连接失败和连接成功。第三方 VPN 继续使用已有网络回调。
- R1 阅读模式和快捷开关编辑页已随 A/B OTA `1794792273` 出包。归档见 `runs/20261116-smartisan-reading-ota/`。构建退出 0，核对了 trident 设备号、SDK 35、OTA 证书和 payload，以及最终 SystemUI 的阅读图标和编辑页入口。该包待实机刷入、启动和交互验收。
- 下一批磁贴已合入 Framework 源码和 70 份图标资源。合入前补上移动数据不可用时的原版提示触发，并解除 SOS 网格对 WLAN／热点帧动画的拦截，磁贴本体仍随面板一起移动。以下分项补丁记录用于追溯。新整包构建见 `runs/20261116-smartisan-qs-parity-ota/`，会话 `90897`，CPU `0-1,4-15`。本批尚未验证真机显示、飞行／无卡提示和双卡切换。

- 下一批合入以 `runs/20261116-smartisan-qs-next-draft/qs-next.patch` 为准。九份单项补丁有共享字符串位置重叠，已在隔离目录合并为一份，随后补入 WLAN 原版名称、稳态图和两帧 200ms 动画，由实际 Wi-Fi 过渡状态触发，保留独立菜单。蓝牙也补入原版稳态及十档 HFP 电量图标，A15 蓝牙栈将原始 0–9 档映为 10%–100%，候选按实际电量逆映射。移动数据补单卡直切、双卡「关闭／SIM 1／SIM 2」和默认数据卡切换，保留原版图标、飞行／无卡提示及安全锁屏认证。切换默认卡后先读取确认再启用数据，失败尝试恢复上一张默认卡并提示。合计中英文各 24 条文案和 70 个 drawable，资源预编译与合并补丁应用检查通过。待真机查耳机档位恢复、默认数据卡切换及锁屏流程。WLAN／热点帧动画已补可见性回调，需验切换中收起再展开、切换失败和动画禁用状态。当前阅读模式 OTA 结束后应用该补丁，并从同目录 `isolated-tree/sources/lineage-22.2/frameworks/base/packages/SystemUI/res/drawable*` 复制新增资源，再构建。

- M09 VPN 待合入 `runs/20261116-smartisan-vpn-draft/vpn.patch`，同目录 `isolated-tree` 含原版两态图标。区分联网开关关／未连接提示，已联网且无配置时打开 VPN 设置，现有连接处理继续走 A15。连接中原版动画需实际状态源。应用检查、资源预编译通过。

- M09 热点待合入 `runs/20261116-smartisan-hotspot-draft/hotspot.patch`，同目录 `isolated-tree` 含原版两态 PNG 与每帧 200ms 循环动画 XML。飞行模式点按和长按提示不可用，正常开关、长按设置、数据节省和企业限制沿用 A15。补丁应用检查和资源预编译通过，待联合编译及运行验证动画停止。

- M09 飞行模式待合入 `runs/20261116-smartisan-airplane-draft/airplane.patch`。R1 原版安全锁屏需确认并收起面板，长按进设置首页。候选沿用 A15 飞行模式、紧急通话回拨及卫星检查，使用原版两态图标。资源编译和七份补丁联合应用检查通过。

- M09 定位磁贴待合入 `runs/20261116-smartisan-location-draft/location.patch`，素材同目录 `isolated-tree`。对照 R1 还原名称、两态图标和安全锁屏收起动作，复用现有定位权限与确认入口。资源编译及六份补丁联合应用检查通过。

- M09 录屏磁贴待合入补丁 `runs/20261116-smartisan-record-draft/record.patch`。对照 R1 首次解锁检查、原版长按提示和两态图标，保留 A15 MediaProjection 授权和确认后收起。素材位于同目录 `isolated-tree`，应用检查和资源预编译通过。

- M09 手电筒待合入补丁 `runs/20261116-smartisan-flashlight-draft/flashlight.patch`。对照 R1 仅在 0–1% 时拦截开灯、长按只显示提示、复用原版两态素材。相机占用由 A15 FlashlightController 处理。用户已明确将无限屏及其专用提示移出迁移范围。资源预编译和与护眼、省电、旋转联合应用检查通过。

- M09 自动旋转磁贴待合入补丁 `runs/20261116-smartisan-rotation-draft/rotation.patch`。R1 原版名称与开关图标已核对，切换继续复用旋转控制器，长按暂接显示设置。素材在同目录 `isolated-tree`。资源预编译与护眼、省电补丁联合应用检查通过。

- M09 低电量模式待合入补丁见 `runs/20261116-smartisan-battery-draft/battery-saver.patch`，原厂两态图标在同目录 `isolated-tree`。常规省电每次进入前确认，确认接系统电源服务，开启时点击直接退出。两份待合入补丁联合应用检查和省电资源预编译通过。超低电量受限 Home 和恢复链属于独立后端，见 M09 研究。

- M09 夜间护眼模式待合入补丁见 `runs/20261116-smartisan-eye-draft/eye-protection.patch`，原版两态 PNG 在同目录的 `isolated-tree`。已对照 R1 磁贴文案、两态图标、默认下一次本地 06:00 的精确唤醒闹钟。补丁应用检查和磁贴资源预编译通过。等阅读模式 OTA 完成后应用源码补丁并复制两种密度素材，随后编译；当前 OTA 输入未改动。

- M09 快捷开关编辑页源码已接入。R1 原版区内和跨区都交换槽位，候选独立页复用共享标题栏、确认弹窗、A15 磁贴清单和持久化，使用原版底板。入口放在「设置 → 通知」。SystemUI 和 Settings 联合构建通过（13:43），归档于 `runs/20261116-smartisan-qs-editor/`，CPU `0-1,4-15`。已核对 Activity 清单权限与原版底板，拖动动效与真机交互待验收。
- R1 阅读模式已接入：原版设置键、暖灰矩阵（16 值核对）、两态素材、护眼变换优先级。源码跨 `frameworks/base` 与 trident overlay。联合包含快捷开关编辑的新 OTA session `4127`，目录 `runs/20261116-smartisan-reading-ota/`，CPU `0-1,4-15`。待构建产物、显示效果、护眼切换与重启验证。

- 2026-11-16 当前接续。通知中心与 QS 当作一个双页面板，统一逆向与验收见 `project/docs/tech/01-foundation-ui/NOTIFICATION_SHADE_RESEARCH.md`。Wi‑Fi 与蓝牙单击采用独立的 SOS 风格居中菜单，随后才做锁屏和密码 UI。
- 首次下拉选页已在 SystemUI 真实触摸路径接入。R1 构建成功 10:21，CPU 0–1、4–15。热更新及两份 idmap 更新成功，SystemUI PID 18693、ADB uid 2000，底包 1794720026。R1 自顶栏左侧进行有测试通知的单指下拉，选中通知页并显示测试卡片，测试通知已单独清理。当前仍有系统通知，空态及多指未实测。证据见 `runs/20261116-smartisan-initial-page/`。
- 局部模糊的整窗抑制已经在 `QuickSettingsControllerImpl` 中接线，重复改动已撤回。实时合成仍需要支持跨窗口模糊的整包启动验收。
- 共用页头时钟已按 SOS 7／8 的长按交互接入。原厂时钟优先，当前 R1 回退到内置 DeskClock。编译成功 10:12，CPU 0–1、4–15。已热更新 SystemUI 和重建 idmap，PID 19609，ADB uid 2000，长按实测进入 `com.android.deskclock/.DeskClock`。本次沿用旧版设备 RRO，R1 原版尺寸仍待配套整包启动验证。记录在 `runs/20261116-smartisan-clock/`。
- R1 共用页头 83dp／36sp，R2 默认 80dp／40sp，均为原版资源值。SystemUI 和 R1 vendor RRO 构建成功 12:40，排除 CPU 2、3。生成的 RRO 值和重新生成的 idmap 映射已确认。热更新时系统服务仍用旧的资源表解析 dimen，脚本已回滚 SystemUI、vendor RRO 和两份 idmap，SystemUI 稳定重启。ADB 已恢复 uid 2000。恢复 vendor 只读两次均报 busy，`/vendor` 当前仍为 rw。页头尺寸留到包含两份产物的整包启动后验证。记录见 `runs/20261116-smartisan-header-r1/`。
- 通知栈滚动和遮挡修正已热更新 R1，SystemUI PID 20792、ADB uid 2000。展开的长分组样本中最大布局高度／内容高度／滚动偏移为 1794／2686／958px，符合原版上限公式，键盘回复未测。遮挡修正以原版行裁切及面板高度动画为依据，现代列表裁切限制在页头下、底部动作区上，SOS 展开禁用 A15 额外过冲。三条折叠组样本下拉录屏监测到首卡到位后稳定，满开首卡 y253、时间底边 y176、清除按钮顶边 y1836。证据见 `runs/20261116-smartisan-notification-scroll/` 和 `runs/20261116-smartisan-notification-chrome/`。
- SOS 蓝牙磁贴单击居中菜单的入口已编译热更新，R1 SystemUI PID 21149、ADB uid 2000。实查标题水平居中，开关位于菜单内，打开／取消前后的蓝牙状态同为开启。原厂常规单击直接切换，居中菜单是用户确认的迁移交互。设备列表当前走 A15 已配对与连接设备逻辑，附近未配对设备和 SOS 外观待接入。证据见 `runs/20261116-smartisan-bluetooth-menu/`。
- 亮度轻点及蓝牙转场修复已热更新 R1，SystemUI PID 22705、ADB uid 2000。轻点和拖动松手后刻度恢复默认高度，测试前亮度已回写。蓝牙录屏分帧确认从磁贴展开并落在屏幕中央。证据见 `runs/20261116-smartisan-brightness-tap/` 的 `brightness-comparison.png` 与 `bluetooth-transition-frames.png`。锁屏状态目前仍走 Android 15 样式与展开流程，锁屏下拉外观与认证限制随 M08 原厂对照验收。
- 最新候选包含亮度按住反馈、旧磁贴列表拆分 WLAN／移动数据、WLAN 弹窗主线程修复、网格随动和中断收起保页。R1 SystemUI 构建成功 10:13，排除 CPU 2、3。产物与日志见 `runs/20261116-smartisan-qs-follow-interrupt/`。自动审批将此前「先逆向整理再执行」判定为当前部署授权已撤回，拒绝执行 ADB root 热更新。该候选未部署，需用户重新明确授权该次热更新后再上机验收。
- 更新的本地候选另补自动亮度磁贴，已编译 12:54，排除 CPU 2、3。已检查生成的 tile 类／注入工厂，以及最终 APK 的可编辑清单、开关图标和标签。原厂长按进单独亮度设置，现代候选暂进显示设置。原厂默认顺序尚未接入，仍未部署。最新产物见 `runs/20261116-smartisan-auto-brightness/`。
- 截屏磁贴本地构建成功 13:02，排除 CPU 2、3。点击经面板收起回调后调用 Android 15 系统截屏，锁屏／重复请求拦截、长按提示和原厂单图标已接入，原厂 Recents 忙碌检查仍待补。最终 APK 可编辑条目、图标、提示、类和注入工厂已核对，尚未部署。最新产物见 `runs/20261116-smartisan-screenshot-tile/`。
- 一键锁屏磁贴本地构建成功 12:39，排除 CPU 2、3。按两版原厂交互接入点按锁屏、长按提示。原版的熄屏原因码 8 在 A15 含义为强制挂起，当前复用 A15 一键锁屏的无障碍熄屏原因并调用窗口锁定。已核对 APK 的类、注入工厂、磁贴注册、原厂图标和文案。仍待实机验证熄屏和再次唤醒后的锁定状态。更新的累积产物见 `runs/20261116-smartisan-lock-tile/`。
- trident vendor RRO 已构建 34 秒，核对 `quick_settings_tiles_default` 包含按 R1 相对顺序排列的 17 项。静音、振动和保持亮屏待补，已逆向保持亮屏的 `stay_on_alltime` 与原厂电源服务、锁屏和关闭通知路径。覆盖包未部署，日志 `/tmp/sos-default-tiles-r1-20261116.log`。
- 屏幕常亮已接入 `PowerManagerService`、SystemUI 磁贴与常驻通知，含关闭提示和原厂图标。`services`、SystemUI、trident vendor RRO 构建通过，APK 的注入工厂、图标、字符串及默认清单已核对。产物归 `runs/20261116-smartisan-keep-screen-on/`。需用包含电源服务的完整 ROM 验证未插电常亮、锁屏、通知关闭。尚未部署。
- 振动的 `services`、SystemUI、trident vendor RRO 同次构建通过（14:24），CPU `0-1,4-15`。APK 已核对注入工厂、图标、文案，`services.jar` 含全局开关键，默认顺序含 `screenshot,vibrate,keep_screen_on,lock_screen`。产物见 `runs/20261116-smartisan-vibrate/`。开启专用触感仍待映射，电源与振动待整包真机验收。
- 静音源码已应用到 `frameworks/base`、`frameworks/av` 和 trident 设备仓库。原厂流掩码、相机强制声条件、媒体音量调节退出静音及通知播放过滤接入；AudioFlinger 使用单扬声器路由的快速／普通混音、Direct／Offload、MMAP 增益入口，不更改保存的媒体音量。同一逻辑输出同时连扬声器和耳机仍需对照。已启动正式 `bacon` 构建，exec session `31698`，目录 `runs/20261116-smartisan-mute-ota/`，避开 CPU 2、3。尚未部署。
- 整包编译期间已通过 `javap` 从新 `services.core.unboosted.jar` 确认 `AudioService.updateSmartisanSpeakerMute()` 及通知声音过滤字节码。`AudioFlinger.cpp` 和 `Threads.cpp` 已生成新的 arm64 对象文件；音频库链接、最终签名 OTA 和整包启动尚待验证。
- WLAN 独立菜单的 SOS 标题栏与开关替换已准备成 `runs/20261116-smartisan-wlan-controls-draft/solo-wifi-controls.diff`，应用检查通过，整包编译期间待应用。只在 WLAN 独立入口改组件并固定居中。`SmartisanSwitch` 点按回调先于 checked 变化，补丁用 checked 回调接入真实开关，并避免底层回写或卫星警告撤销触发重复请求。列表、菜单背景和蓝牙同样式仍需继续。
- 蓝牙附近设备补丁草稿 `runs/20261116-smartisan-bluetooth-discovery-draft/nearby-bluetooth.diff` 通过应用检查。复用 Settings 的经典发现流程和 SettingsLib 缓存，仅 SOS 入口打开且蓝牙已启用时启动，退出时只取消本菜单启动且仍运行的扫描。附近设备用独立条目，解锁后点按发起系统配对，无设置齿轮。需编译并实测反复开关菜单、扫描结束、PIN 确认与失败返回。尚未应用，等待整包编译结束。
- 蓝牙菜单 SOS 标题栏／主开关补丁已准备成 `runs/20261116-smartisan-bluetooth-controls-draft/bluetooth-sos-controls.diff`，通过 `git apply --check`。保持原切入动效和列表约束，真实蓝牙状态回写不会被当作再次点击。整包构建完成后和附近设备补丁一起应用，仍需实测布局、动作及失败回落。
- WLAN 与蓝牙三份菜单补丁已在同一源码副本依次应用核对。其后应用 `runs/20261116-smartisan-connectivity-fallback-draft/connectivity-request-fallback.diff`，处理系统同步拒绝请求时的控件回退，WLAN 重新读取真实状态，蓝牙恢复可操作态。异步接受后失败仍需实测。整包 `31698` 活跃。
- 快捷菜单表面补丁 `runs/20261116-smartisan-connectivity-surface-draft/connectivity-sos-surface.diff` 在前四份的源码副本上通过应用检查。两枚磁贴复用带夜间资产的 SOS 对话框背景，浅色普通项用原厂菜单行 selector，夜间与蓝牙高亮行继续使用已有资源。系统网络和设备信息、列表动作与转场沿用既有链路。整合后编译并核对暗色对比、宽度及行距。
- 静音版 OTA 正式 `bacon` 成功（57:19），`runs/20261116-smartisan-mute-ota/lineage-22.2-20261115-UNOFFICIAL-trident.zip` 保存本轮签名包。构建脚本沿用日期前缀，按内部 incremental `1794777787` 区别旧包 `1794720026`。已核对 `pre-device=trident`、`ota-type=AB`、SDK 35、payload 与证书条目，target-files 中有 AudioFlinger 所在 `audioserver`、`services.jar`、SystemUI 及背景模糊启动属性。尚未刷机。
- 五份 WLAN／蓝牙补丁已按顺序应用到真实工作树，范围 `packages/SystemUI` 和 `CachedBluetoothDevice.java`，`git diff --check` 通过。SystemUI 构建成功 11:04，CPU `0-1,4-15`。新 JAR 的 WLAN／蓝牙组件安装方法和附近设备扫描方法已用 `javap` 确认，APK 与完整日志保存在 `runs/20261116-smartisan-connectivity-menu/`。静音版 OTA 不含这批菜单改动。需真机验收居中、切入转场、暗色、列表、拒绝恢复、扫描与配对。
- 共用天气页头读取原厂 Provider，12sp、2dp、隐藏空行，监听 URI／单位键并按面板可见与有效结果计时。SystemUI 构建成功 10:32、CPU `0-1,4-15`，确认 APK 天气控件和权限，产物和日志归天气目录。后续已应用兼容 `temperatureUnit` 可选列的源码改动，待随 Provider 集成构建，旧原厂 Provider 回退至系统设置键。
- 天气供给端在 `runs/20261116-smartisan-weather-provider/OpenSOSWeather/` 的独立 OpenSOS `45bc5d5` checkout 中实现。沿用原厂 URI 与列、签名权限、现有城市默认规则、同意须知和纯缓存返回，20 分钟后台刷新及缓存／设置变动通知。Gradle 9.6.1 下载完成，首次 debug 因本地六分钟超时中断，未报代码错误。release 构建 session `80156`，日志 `gradle-release-build.log`，CPU `0-1,4-15`，正在补依赖。最终需用 Soong 平台签名集成，使 Provider 与 SystemUI 共用签名权限。
- 天气 release 构建已完成（4:50）。`aapt2` 核对 OpenSOS 原 app ID、Provider authority 和签名读取权限。trident `device.mk` 已登记 `weather/Android.bp` 的 `SmartisanWeatherRevived`，release 导入 ROM `system_ext` 并用平台签名。SystemUI 与预装模块构建 exec session `30928`，日志 `/tmp/sos-weather-integration-r1.log`，CPU `0-1,4-15`。完成后核对两个 APK 签名及最终预装路径。
- 天气 APK 已进入构建输出的 `system_ext/app/SmartisanWeatherRevived/`，实查签名证书与现有 SystemUI 一致；同次 SystemUI 仍编译。
- OpenSOS 时钟 `f821959` 候选在 `runs/20261116-smartisan-clock/OpenSOSClock/`，release 构建成功 4:56，避开 CPU 2、3。`ClockActivity.onCreate` 对 `ACTION_SHOW_ALARMS` 明确进入 `ClockTab.ALARM`，对应原厂页头长按 `show_tab_at=0`，APK Manifest 核对 `SHOW_ALARMS` 和精确闹钟权限。已准备 `shade-clock-official-intent.diff` 并通过应用检查，保留当前原厂优先和 Android 通用回退。待天气构建结束后接入时钟模块和跳转。
- 天气联合构建结束（16:01，退出 0）。预装天气和本轮 SystemUI 签名一致，验证 `temperatureUnit` 已进入 SystemUI 字节码。留档 `SystemUI-weather-integration.apk`、`SmartisanWeatherRevived-platform.apk`、`systemui-weather-integration.log`。时钟跳转补丁已应用，设备树 `clock/Android.bp` 和 `device.mk` 预装 `SmartisanClockRevived`，保留 DeskClock。合入天气、时钟、静音与连接菜单的 OTA 构建已启动，exec session `48407`，独立目录 `runs/20261116-smartisan-weather-clock-ota/`，避开 CPU 2、3。尚未刷机。
- 页头搜索取证和入口草稿位于 `runs/20261116-smartisan-quicksearch-research/`。R2 `SearchActivity.onCreate` 0x1d5088 在布局前直接调用 A15 无同名 API 的 `android.app.SmtPCUtils`，首屏 XML 使用原厂 `smartisan.widget.SearchBar`。本地 AOSP QuickSearchBox 的 `SearchActivity.onCreate` 只接 Google Source，缺原厂本地结果。草稿 `shade-search-entry.diff` 与 `assets/` 复制 R1 搜索外观、保留原厂 Activity 契约和防误触，仅可解析时显示。尚未合入，须继续做实际结果提供方。
- 同一搜索目录中新增 `SmartisanSearchActivity.java` 和通过 `git apply --check` 的 `settings-unified-search.diff`。新入口在现有 SettingsIntelligence 内复用 `SearchFeatureProvider` 的应用与设置索引，使用 `SmartisanSearchBar`，对 SystemUI 采用既有 `STATUS_BAR_SERVICE` 访问权限。OTA 期间尚未应用。需把页头草稿加上 SettingsIntelligence 兼容目标后，编译并对照真实结果、原厂行样式、分类与更多搜索范围。
- 上一轮天气／时钟 OTA 在中途结束，旧 exec `48407` 已不存在，旧构建目录无结束记录且锁可取得。时钟 APK 已进过构建输出。搜索入口和结果页补丁已应用到 `frameworks/base` 与 `packages/apps/SettingsIntelligence`，`git diff --check` 通过。页头优先原厂 Activity，再尝试现有系统搜索索引入口；首版范围为应用和设置结果，行尺寸按 R2 60dp、图标 30dp、16／13sp。搜索整包首轮发现结果行 XML 为空，已补齐并通过 aapt2。第二轮发现共享库声明不一致，已改为设备提供的 `org.opensmartisanos.ui`。整包构建退出 0，耗时 18:23，CPU `0-1,4-15`。签名 OTA 归档于 `runs/20261116-smartisan-search-ota-rebuild/lineage-22.2-20261116-UNOFFICIAL-trident.zip`，内部版本 `1794790019`，目标 `trident`、AB、SDK 35。构建输入已核对新版 SystemUI、本地搜索、时钟和天气。新版未刷入，仍待整包启动、搜索行为和原厂分类等余项。
- 用户复现：无通知时下拉到开关，上滑收起途中快速再次下拉会回到通知。原版 R1/R2 在窗口仍可见时不重选页，已有本地候选让开关页保持到面板高度归零。待在 R1 上验动作打断及完全关闭后的默认页。原版判断和复验步骤见 `NOTIFICATION_SHADE_RESEARCH.md`。
- 页头补丁现含 `com.android.settings.intelligence.search.SmartisanSearchActivity` 回退，原厂组件仍优先。`smartisan_search_result.xml` 及 Activity 已用 R2 `suggestion.xml` 的 60dp 行、30dp 图标、16sp 主标题／13sp 副标题对齐普通结果。保留 Android 主题配色与默认按压反馈；原厂分类、联系人／本地内容和网络搜索仍待迁移。合入时将行布局放入 SettingsIntelligence `res/layout/`，并验证 Manifest 和运行时库可见性。

1. 用户排序已确认：继续通知中心、结束后做 QS，再做锁屏与密码 UI。锁屏样式及独立消息弹窗留到 M08。普通组三条下拉已由用户重验确认不再出现双叉；base `c84ae6552200`、文档 `7d8c75f`，21 项 R1 回归通过。锁屏／弹窗的 SOS7、SOS8 差异记录在研究 23.25。
2. 固定清除按钮 `adf6db9b7a80` 已构建并部署，待实际清除与横屏画面对照。普通空态、旧管理行和通知外层裁切 `9c02d1156095` 构建 10:20 通过，构建候选在 `20261115-notification-empty-bounds`，随新 SystemUI 已部署，通知区画面待验。R1 `20261115-titlebar-caller-text/shade-current.png` 确认固定 83dp 清除按钮可见、面板上沿没有大圆角，仍有现有 QQS 四个快捷开关与底色。底部「通知／开关」`1b558eab5205` 已经过官方规格和 R1 双向点按对照。原 87dp 手柄、15dp 下探、30dp 页签，A15 短列表内部高度导致首版位置过高，改按展开比例映射屏高后两页按钮均在 y=2079–2162。最终构建 10:19，热更新 PID 6070，证据 `20261115-page-switch-bottom`。QS 原版设置齿轮 `01e63e5b8df0` 已对照 60dp／底距 83dp，R1 无重叠、仅开关页显示、实际打开系统设置。修复 LaunchableView 启动契约后构建 4:46，热更新 PID 7608，见 `20261115-qs-settings-footer-launchable`。下一小项为原版 80dp 顶部栏与 QQS 区替换；内栏 71dp，官方 `status_bar_expanded_header.xml`、`header_panel.xml` 与 OpenSOS `shade_header.xml` 已定位。A15 的实际测量锚点为 QuickStatusBarHeader.updateResources／QSImpl.getQsMinExpansionHeight，需一起处理旧 QQS 可见性、格子顶边和通知插入位置。随后处理背景。原 QS 4 列 × 5 行证据在官方 SystemUI `values/integers.xml`，OpenSOS 可复用定位见实施计划 M09.3。原实时模糊依赖 R1 尚未开启的系统能力。通知内容、A15 真实动作和通知权限依既有契约。
3. 多彩预览 `5b195ce1e465`／UI SDK `975a042`，单色初始及区域 tint 修复 `80e691816c5c`。配套最新 SystemUI 已部署 PID 4489，R1 验证 Wi-Fi、移动、电池三类彩色，立即切回深色单色，以及恢复真实。正式彩色主题窗口桥待后续。
4. 默认标题栏按钮 `8e8b6d3`。SDK 提供左右单参数 CharSequence API，测试 App 解析文案后传值，红／蓝显式变种保留。首个整数资源版实机显示资源路径，已修成外观和文本均通过。最终 `SmartisanUiRuntime`／Probe 增量构建 36 秒，CPU 0–1、4–15；共享库及配套预编译文件、最终 App 均已热更新。证据 `20261115-titlebar-caller-text` 的 `probe-color-test.log` 和三个顶部截图。ADB uid2000、vendor ro，根分区还在 rw（恢复 ro 返回 busy），实测 system_server 和 SystemUI 映射着已替换旧文件，未重启。部署前根分区为 ro。
5. 用户已明确授权 R1 可直接走系统解锁入口，`KEYCODE_WAKEUP`／`wm dismiss-keyguard` 已用正常入口成功并经 window policy 确认 showing=false。设备实际发版或重启仍无本轮代理授权。ADB 切换 root／unroot 后若未枚举，等待结束后在新 exec 中重启宿主 ADB 服务再验证同一序列号。最新热更新确认 uid2000，根分区恢复只读仍报 busy，vendor ro。

6. SOS 共用顶部栏 `433a185e7338` 已编译（12:25，CPU 0–1、4–15）并热更新 R1 PID 7997、ADB uid2000。通知→开关→通知点按通过，两页共用 220px 栏高（80dp）、71dp 内栏，时间与日期位置一致，旧 QQS 不占位，亮度始于 y=330px。R1 还保留 A15 侧边 44px、深色底、开关页运营商／信号分行。下一小项处理全宽背景和状态行，保留天气／搜索待接入，再做原版 4 列 × 5 行磁贴。证据目录 `20261115-shade-header`、研究 23.26。更新后根分区尝试恢复 ro 仍报 busy，vendor 为 ro。


7. 用户确认直接改成 SOS 通知／开关面板层级，复用 OpenSOS／原版，实时模糊须接入。旧 scrim 补丁候选 `20261115-shade-surface` 已终止（退出 143，未部署）。独立共用页头与裁切 glass／BackgroundBlurDrawable 已在 base `7532f30393d2`，R1 启动属性在 device `2f79be7`。SystemUI 编译 12:52、CPU 0–1、4–15，热更新 PID 8413，ADB uid2000、vendor ro，根分区 ro 尝试仍报 busy。实机两页往返通过，页头 x=0～1080、y=0～220，四段左右边缘像素在三张切页图完全一致，收起后页头消失。当前固件仍为 1794720026，模糊启动属性尚未实刷。证据 `20261115-shade-root-blur`，研究 23.27。下一小项按官方默认 20 枚及 OpenSOS 移植 4×5 网格、官方图标和亮度顺序，随后并入专用状态行、天气、搜索及连接详情。


8. R1 用户指出下拉远快于手指，旧空通知页最大高度实测 385px，乘屏高后 168/308/488px 分别揭开 977/1793/至少2181px。按原 SOS 的像素边缘统一页头、模糊／玻璃、页签和设置入口，热更新后边缘实测 168/308/488px，源码 `a471ba1285ca`。同期 `19ead1f017c8` 将开关页改为 4×5 原版格子，R1 用临时 20 枚实测五行，间距 265px，亮度下移，手电筒开关动作与恢复实测，测试顺序已还原。当前 SystemUI PID 10347、ADB uid2000、根分区仍 rw／vendor ro，原顺序下页签切到开关和齿轮启动设置均通过。构建 10:03、CPU 0–1、4–15，证据 `20261115-smartisan-qs-grid`、研究 23.28。下一项直接复用 OpenSOS 的紧凑亮度和分页，解决 20 枚装满时旧 A15 亮度条遮挡设置齿轮，然后接默认顺序及原版图标、连接详情。短距下拉页签掠过页头，按原版页头入场继续核对。

9. 用户反馈仍是 A15 上下切换，要求直接复刻。官方 `PanelView.notiWidegtSwitch` 在展开完成后，横向超过 70px 锁定方向、松手越过 150px 切页；经 `NotificationWidgetSwitchGroup` 进入 `ExpandedStatusBarSwitch`，延迟 50ms、300ms cubic ease-out，页头固定。已部署 `0ed2a3762867`，PID 10903、ADB uid2000，根分区仍 rw，恢复只读仍 busy。R1 短扫不切、170px 按住不切／松手切、右滑及双页签通过；下拉三个位置仍精确至 1px，设置齿轮通过。实测目录 `20261115-smartisan-shade-swipe`、研究 23.29。原版还有空通知直接进开关的默认页逻辑，下一批接入并继续紧凑亮度／分页和原 20 枚默认磁贴。

10. 用户反馈从通知条往下拖会进入开关，并授权录制。R1 录屏与触摸坐标显示有三条通知仍误切；旧版同路径持住 QS 220→324.7px，第二次约 110ms 快拖后切开关、2242px。排除 SOS 模式的通知顶部回弹／松手进入垂直 QS，提交 `f373fb20d5b0`。编译 09:59、CPU 0–1、4–15。热更新 PID 12266、ADB uid2000，根分区恢复只读报 busy。持住及三次快拖均稳定在通知、QS 220px。附带有通知且列表空白处左扫未通过，随后 ADB 无设备，待连线时核对该起点和页头。实测 `20261115-smartisan-default-page` 与研究 23.30。原版空通知默认页另有 `makeExpandedVisible → resetNotiWidegtSwitchTab` 原指令，尚未接入。紧凑亮度／分页仍是下一主项。

## 仓库、提交与未提交文件

- 2026-11-16 接续。UI SDK `aed89ef` 将独立设置开关整行外观设为组件默认，Probe 调用无样式覆盖；项目约定 `8276da0`。共享 JAR、双架构预编译文件和 Probe 已热更新，R1 截图 `runs/20261115-smartisan-switch-row-default/default-switch-row.png` 确认标题、底板、阴影、开关。CPU 0–1、4–15。
- 亮度／分页与裁剪候选构建 10:23、CPU 0–1、4–15，R1 热更新后实机绘制 4×5 磁贴、两枚分页点和 127px 亮度条。亮度条点按实测 0.0208→0.1541，五行模式下亮度条与齿轮相隔 50px，手电筒验收通过。临时开关顺序、亮度设置已恢复。仍有磁贴内横扫未进入第二页，以及 y=277～316px 的信号图标压第一行。证据 `runs/20261116-smartisan-qs-clip`，研究 23.33。系统仍是构建 1794720026。
- 有通知时列表空白处同点纯横滑可切，向上偏移 20px 则收起。分段采样证实水平模式起步的 4px 竖向偏移已把面板从 2242px 降到 2238px，下一 MOVE 无法进入 SOS 方向锁。现已改为按下锁定资格，横向主导保持面板高度，保留 70px／150px 原门槛；独立候选正在 `runs/20261116-smartisan-shade-axis` 编译，验收脚本已准备。研究 23.31–32。
- 崩溃弹窗候选将原生操作布局提前传给 AlertController，`services` 编译通过（`runs/20261115-smartisan-crash-actions`）；待 OTA 启动后对照原版，并复验 TunerActivity 的热更新资源 ID 异常。通知列表下拉同步仍待移植，原版每帧用面板高度减可见把手高度驱动列表的高度、裁剪与位移。页头横滑可复现切页，通知空白区长横滑存在收起样本，已收集日志继续定位。

- Framework／SystemUI `sources/lineage-22.2/frameworks/base`，HEAD `6247353d3cef`，新增开关页裁剪修复和分段亮度。下拉像素行程、4×5 开关、独立 SOS 面板与模糊、共用顶部栏、QS 设置入口、底部页签、空态与单色 tint 修复已提交。未提交文件为 `NotificationPanelViewController.java` 横滑修复及 `AppErrorDialog.java` 弹窗修复。`24c33f929d9b` 修复异步分组头部工厂，`734a428f1138` 接入 SOS 演示状态。`db5157feda14` 为 Framework 通知 XML／错误弹窗修复，`2a9c0261946b` 为运营商／通知兼容／SIM 快照，`75b95192f1f6` 为 02 对称紧凑留白。
- UI SDK `sources/lineage-22.2/frameworks/libs/smartisanui`，HEAD `aed89ef`，整行默认外观、标题栏／Probe 已构建、交付并真机验证。此前 `1b666ef` 固定 Compose 标题并加入通知测试页，`2df8f9a` 默认黑色状态栏图标。
- Docs `project`，HEAD `0411546`，补齐横滑、原版列表随动和亮度实机证据。原有 untracked `.gitignore`、manifests 和 scripts 保留。设备树 HEAD `2f79be7`，启用 SurfaceFlinger 背景模糊，待 OTA 验收。

R1 分页补测（`runs/20261116-smartisan-qs-pager-diagnostic`）：同一 21 项配置下，从磁贴卡片内起手仍在第 1 页，从行间空隙横扫进入第 2 页，显示麦克风权限磁贴。无根权限已恢复。原版 R2 `PagedTileLayout.onInterceptTouchEvent`、`onTouchEvent`（`0x1a76c4`、`0x1a76d8`）均直接返回 false，原版面板左右切换走 `PhoneStatusBar.notiWidegtSwitchTab`。原版页内额外分页交互尚无对照证据，OpenSOS 沿用 ViewPager。本轮横滑构建结束会自动热更新并运行手势脚本，构建会话 32951，部署验收会话 31623。先核对这两个会话和实际设备状态，再处理开关区图标重叠与通知列表随动。

横滑首版编译 10:26，热更新 R1 PID 15678。左移 760px／上偏 20px 已从通知切到开关，左移 130px 保持通知，原三次快拖回归通过。右移 760px／上偏 20px 在网格内起手失败，网格外起手返回通知。前者 ShadeLog 在两次 MOVE 后不再收到拦截事件，后者有选页状态改变。证据 `runs/20261116-smartisan-shade-axis/` 的 `right-1250-shade.log`、`right-1650-shade.log`。已按原版外层负责横切、多个磁贴页保留翻页的方向准备后续修改。

通知随动候选需要按 SOS 公式计算列表有效高度、列表位移及可见区，普通开锁单栏按手柄实际可见高度 198px，悬浮通知继续沿 A15 专用路径。当前在 `runs/20261116-smartisan-stack-reveal` 构建（会话 91035），编译完成后自动热更新和采样（会话 96314）。旧版四个持住高度 148／308／488／678px 的列表起点为 14.5／30.2／47.9／66.5px，未设置列表矩形裁剪。下拉证据和脚本都在该运行目录。

随动候选已通过编译和 R1 几何检查，PID 16515。四个位置有效高度 0／110／290／480px，位移 −396／−301.7／−147.4／0px，满开仍可见通知行。但半开截图依然无卡片，`held-render-state.log` 中通知容器 alpha=1 而首行 ViewState mAlpha=0。继续从 `StackScrollAlgorithm.updateAlphaState` 的 A15 内容出现函数接原版，几何通过不等于随动画面验收通过。

最新用户截图（`runs/20261116-smartisan-pager-axis/user-latest.png`）证实 Wi-Fi／电池压住首行。已在 `ShadeHeaderController.kt` 让 SOS 模式停用 A15 的页头展开位置动画，图标使用共用紧凑位置；原版独立运营商行的布局仍需补齐。外层统一横滑及页头修复在 `runs/20261116-smartisan-pager-axis` 构建会话 90105，部署验收会话 74813。用户澄清只需要知道测试页说明是否使用了组件。该段是普通 `TextView`，测试页已恢复原样，排队的文字改版构建已取消。
- 工作区根与 Android checkout 根未纳入 Git。无 push。

## 验证结果与证据入口

### 上轮热更新与模拟

主 run 为 `sources/build-state/trident/runs/20261115-statusbar-simulations/`，精简结论见 result.json。

- SystemUI／SystemUITests／SmartisanUiRuntimeProbe 首轮构建退出 0，用时19:46。测试参数修正后仅 SystemUITests 补充构建退出0，用时13:16。源码／测试在构建时冻结，锁及 CPU 正确。
- R1 序列号3420d378，SDK35、incremental1794720026。真实 runner `com.android.systemui.tests/android.testing.TestableInstrumentation`。81项全部通过，12.405秒，含Carrier3／MobileFactory6／通知兼容3／Insets26／Surface7／Geometry5／Header2／DemoRepository3及既有Wifi／Operator控制器测试。完整日志 device-tests.log。首轮78／81的3失败由新测试Java Mockito any返回null触发Kotlin非空检查，已用项目Kotlin matcher修正。失败记录initial-device-tests.log保留，断言未放宽。
- 通知工厂遗漏已修复，异步头部工厂现在与实际创建开关 AsyncGroupHeaderViewInflation 一致。两个生产绑定实现均修正，NotificationTestHelper使用真实工厂。此前三项 Surface 加载超时现在通过。原失败及定位在 notification-test-host-factory/device-tests.log、logcat.log。
- 模拟复用 AOSP DemoModeController，虚拟订阅1001/1002，SOS逻辑槽位／READY／6级信号与演示网络策略，运营商监听network/carriers。App提供无卡／单双卡、三家运营商、0～5信号、九类制式、漫游、Wi-Fi四档、验证状态，固定标题栏“恢复真实”，离页恢复，SharedPreferences保存原allowed开关及所有权便于失败重试。DUMP／WRITE_SECURE_SETTINGS已获明确批准并grant，probe-package-permissions.log确认granted=true。
- SystemUI已通过备份、签名核对、原子替换、重建vendor／product idmap后重载，PID11552。deployment-result.json记录native=true、compact8.0dip。手机未重启。实际dump信号visible=true、radio.available=true，单卡slot0；Wi-Fi在用时ratNONE符合原规则。DemoModeController的真实监听清单含共享演示策略和运营商控制器，isInDemoMode=false、isDemoModeAllowed=false，设备尚未进入模拟。App冷启动Status ok、241ms，当轮画面与实际选择待解锁，已由后续测试接续。

### 已有阶段修复与限制

- `runs/20261115-carrier-notification-symbol-fix/` 构建0、27:38，35项通过，并已部署前轮运营商、通知兼容、SIM快照与对称留白。Core三处View→ImageView及错误弹窗首次绘制前背景重选已编译，Framework尚未部署。当前旧Framework由SystemUI的三份可信XML来源受限兼容入口支持通知。不能把APK内回归当成Clock实际到期或完整画面已通过。
- 手机当前原阶段OTA仍为 `sources/lineage-22.2/out/target/product/trident/lineage-22.2-20261115-UNOFFICIAL-trident.zip`，1,074,255,884字节，incremental1794720026，早于本轮热修复。最终阶段整包run为20261115-systemui-stage-rom-header-fix，构建0、20:00、当时14项通过。用户已刷入启动，后续问题见研究23.22。
- 20261113旧产物清理已经完成，释放11,321,171,968字节，证据20261115-cleanup-20261113/result.json，不重复清理。
- Compose固定标题的系统／独立APK已编译安装，运行入口成功，真实滚动仍待亮屏。原组背景／尾部／点击和逐帧方案依据见研究23.19～23.21及group-surfaces run。播放器旧targetSdk<21小图标灰度特殊着色仍待接入，播放器位置随QS。

### 后续 SystemUI 更新的资源配套

- target为 `/system/system_ext/priv-app/SystemUI/SystemUI.apk`。最新candidate及before-SystemUI.apk、before-vendor.idmap、before-product.idmap均在group-motion run，前版在statusbar-simulations run。
- vendor overlay `/vendor/overlay/SystemUI__lineage_trident__auto_generated_rro_vendor.apk`，cache `/data/resource-cache/vendor@overlay@SystemUI__lineage_trident__auto_generated_rro_vendor.apk@idmap`，public|vendor，enforce overlayable1。
- product overlay `/system/product/overlay/SystemUI__lineage_trident__auto_generated_rro_product.apk`，cache `/data/resource-cache/system@product@overlay@SystemUI__lineage_trident__auto_generated_rro_product.apk@idmap`，public|product，enforce1。cache权限644／uid1000／gid1000。
- 资源ID曾因compact dimen移动，不能只推APK。复用本run deploy-systemui.py到新run，更新RUN并保存新candidate／签名，备份当前版本、原子替换APK、按原策略重建两份idmap并检查，再kill -TERM SystemUI。脚本有异常恢复。当前已unroot且vendor ro，新的授权内部署需先adb root及核对挂载。root/unroot切换后电脑ADB曾不重新枚举，kill-server/start-server可恢复，无需用户重插或重启手机。

## 阻塞、恢复条件与需要用户决策的事项

- 正常 ADB 解锁已获用户明确授权并成功，真实通知／Clock 及画面验收可继续。新增权限初次grant也被自动审批拒绝，用户明确批准后已经授予，该权限阻塞已解除。
- 根分区只读恢复仍报busy，需继续定位占用，不能擅自重启。ADB uid2000、vendor ro已恢复。
- 彩色模式无新决策阻塞，继续官方窗口契约研究与适配。SOS7完整证据为私有windowColorStatusBar（Window styleable55）→PhoneWindow.generateLayout→View.SYSTEM_UI_FLAG_COLOR_STATUS_BAR=64→PhoneStatusBar mIconColor，与Settings.System.adapter_color_status_bar默认1合并，Settings主题显式按窗口true/false。原指令／独立元数据／ASC见 `sources/references/analysis/trident-7.2.0.3/statusbar-window-20261115/`，主题在sos-ui-screenshot-20261113/trident-7.2.0.3/decoded-settings/res/values/styles.xml。SOS8当前核对全局观察器与分发入口，现代窗口桥仍未完成证据链。
- A15后续定位为PhoneWindow约2672的主题请求，ViewRootImpl约3161的旧标志到appearance映射，DisplayPolicy约1605/1646目前只保留LIGHT_STATUS位到区域，LightBarControllerImpl约194接收区域。需要同时补窗口请求、现代appearance及区域掩码与分发。独立SDK／Compose要保留标准SDK消费能力，不能直接引入私有android XML属性导致其编译失败。以上相关源码尚未改动。


## 当前分组运动与下一项的证据

- 本run为runs/20261115-group-motion，result.json和official-comparison.json为精简结论，最终build.log/device-tests.log通过，pre-rounding-*保留首轮同19项通过的记录。两次构建均17:16，第二次把三个native尺寸改为官方getDimensionPixelSize，补精确分母断言，最终19项8.398秒。源码／测试均在构建期间冻结。
- 原NCC getState实时height+expanded组合、updateChildStateForExpandedGroup裁切/上移、setActualHeight前2/5项、ContentView empty4、translation listener已有ASC和原classes10独立DEX。常量4dp/9dp/60dp，9dp在440dpi为25px。Tail通过row setTranslation/resetTranslation和状态/增删/裁切入口同步，取消尾部旧X动画。原删除后100ms的Y归位继续查StackStateAnimator外部true调用。
- 固定清除与空态定向原始证据在notification-content-20261114/original-dismiss-control、original-notification-stack-actions、original-smartisan-empty-shade、original-panel-empty-actions，原PhoneStatusBar已有statusbar-ui-20261114/original-phone-status-bar及independent/PhoneStatusBar.dexdump.txt。SOS8空态三个方法全return-void已独立DEX核对，SOS7 ASC也为stub，空态要追实际创建与显示链。资源存在不足以认定页面已启用。OpenSOS当前绑定revived天气Provider，原HeaderPanel含小钟/日期/天气/搜索。
- 根分区busy重试依然失败，writer检查超时无结论，未重启或终止任何系统进程。当轮 PID 15206 稳定，root 已退出，/vendor ro、根分区 rw。最终根分区状态见当前步骤。

## 最新手势定位补充

- 录屏gesture-live.h264，快照gesture-state-00..14.log，结束截图after-gesture.png显示松手展开正常但A15底板/QS/Footer仍存在。原录屏未解码，宿主ffmpeg/av/cv2均不可用，当前依据三张用户截图、结束截图与实际状态取证。用户回复现在可以操作，已完成配合捕获；不重复请求。
- 原NCV FakeNotificationView在onMeasure未measure，高度0原路径已核对；不能把它断言成测量遗漏。原完整方法在旧系统可能与上下文配合，本次适配明确修现代普通组集成。
- 初步曾怀疑卡片radius在尺寸重载恢复A15，后查ENR.onDensityOrFontScaleChanged会再initBackground，已向用户纠正。大底板来自外层面板呈现，确切触发继续查，不把outlineRect.height当radius。

- 最新用户追加截图192149已拉取查看，指第二/三条右上角收起箭头交叉重叠，并非底部全部清除按钮；最远拖动保持按住才出现，松手恢复。已回应并纳入回归。勿继续误称关闭入口/清除按钮。当前用户已配合捕获，真实画面可用。
- 大底板路径已定位QSController.applyClippingImmediately -> ScrimController.setNotificationsBounds/setScrimCornerRadius + NSSL.setRoundedClippingBounds。SOS透明面板按展开高度调用RealtimeBlurController(setBlurAmount2/alpha/bounds)，R1 ro.surface_flinger.supports_background_blur读取为空，BlurUtils/CrossWindowBlurListeners当前能力需核对后适配。不要只清一个圆角就称完整面板。
- 原AnimationEvent独立DEX已提取到original-stack-animation-events/AnimationEvent.dexdump.txt，0x016a animateScaleX、0x0176 const13、0x0178 aput已证实原组事件含scale。


- blur-capability.log定向实机dump确认supportsBlursOnWindows=false/CROSS_WINDOW_BLUR_SUPPORTED=false/isHighEndGfx=true。原SOS透明实时模糊面板需要系统/设备配置配套，不能只移贴图或宣称APK热更新已验证模糊。
