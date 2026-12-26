# Android 聊天帧耗时专项（本地 QA）

不改系统设置，不安装代理，不采集消息、日志、截图，也不上传结果。用已授权的测试机，打开同一份长群聊测试数据。在基线版和候选版上保持相同主题、动效开关、屏幕刷新率、测试数据与窗口大小。尽量采用 release/preview 对 release/preview；不要将 Debug 或模拟器结果当成真机结果。

用系统 ADB 和 Node.js，先进入相应页面，再启动命令。多设备使用 ADB 自带的 ANDROID_SERIAL 选定实验机。正式签名包使用 installed，预览包使用 preview。

```shell
node tools/perf/chat-frames.cjs --self-test
node tools/perf/chat-frames.cjs chat-fling 12 installed
node tools/perf/chat-frames.cjs chat-ime 12 installed
node tools/perf/chat-frames.cjs landscape-split 12 installed
node tools/perf/chat-frames.cjs tablet-split 12 installed
```

- chat-fling：在长群聊中连续上滑、下滑；长按和引用跳转后确认原有动效及定位仍在。
- chat-ime：停在最新一条，反复展开输入法、打字、切换表情、再收起；另做一遍阅读旧消息时的操作，确认不会被拽到底部。
- landscape-split：手机横屏，切换会话，随后输入并收起键盘。
- tablet-split：平板双栏，在长会话中拖分隔线，切换左侧会话。优先使用合成测试内容，勿发送真实消息。

输出只含 UI 窗口帧耗时分位值和实际平台帧截止时间的超时数。只采这段时间内完整、非特殊的帧，去除滚动窗口重复行；没有平台期限时不擅用 16.67ms 推算。不包含独立进程的系统键盘和网络延迟。部分厂商系统可能不提供帧数据；断连、进程更换或没有样本时此次无结论。不要把多窗口帧数当作 FPS。比较时用同一设备、同一脚本，各场景至少三轮，看中位轮次与 P95/P99 而非单次最高数。