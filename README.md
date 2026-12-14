# 书童 TV 0.1.1 · 公开试读测试版

H1S 已验证覆盖升级、普通与 TV 启动 Intent、离线续读。在线能否取得内容取决于网页兼容性与网站验证。保留系统 WebView 的正常 Cookie 策略，页面结束及应用暂停时请求落盘，不延长会话有效期。诊断标签 ShuTongTV，仅记录状态和错误码。

非起点官方应用。包名 cn.shutong.tvreader，minSdk 21，仅 INTERNET。用 Android WebView 打开起点桌面网页，按用户提供的阅读书源思路适配当前 DOM，不执行导入脚本。无电脑服务、Root、无障碍、账号同步或付费解锁。仅本地保存书架、阅读位置、显示设置；书架移除不会清除位置。网页数据由系统 WebView 管理。不要在测试版输入账号密码。

## 验收
1. 启动 → 离线试读 → 开始试读。左右翻页、上下换章、OK 进目录/字号/单双栏/纸色，返回逐级退出。切换字号按当前页首字符重新定位。退出重开检查继续阅读。
2. 月票榜选择书籍，或搜索「诡秘之主」；也可直接输入 1010868264。打开目录，观察锁定标记，试读第一章并按下进入第二章。锁定章节只提示，不请求正文。
3. 识别到验证或超时会显示原页；有网页验证时由本人完成。应用限时检查原页，菜单键或 Page Down 只检查当前页，不重新请求网址，返回取消。旧 WebView 可能因证书、脚本或设备内存失败。仅离线样章无需联网，在线章节不提供离线缓存。
4. 桌面浏览器中验证了搜索、月票榜、目录、前两章文本。H1S 已实测目录请求触发滑块，尚未打通在线阅读。没有官方书架、登录、封面墙、听书或通用 Legado 引擎。

## 构建 / 测试
Windows JDK 21、Android SDK platform 34 / Build Tools 34.0.0。设置 JAVA_HOME、ANDROID_SDK_ROOT 后运行：
```
powershell -NoProfile -ExecutionPolicy Bypass -File .\build.ps1
javac -d out/test src/Pages.java test/PagesTest.java
java -cp out/test cn.shutong.tvreader.PagesTest
```
首次构建生成独立密钥，private 目录须单独保管，密码由当前 Windows 用户的 DPAPI 保护。不含原签名私钥的源码包重新构建时签名不同，不能覆盖安装已交付版本。请勿上传 private。卸载只选择书童 TV，会丢失本应用书架和进度。
