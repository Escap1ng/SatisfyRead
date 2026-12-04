# 构建手册

SatisfyRead 使用一套隔离的便携工具链构建，不修改系统 PATH / JAVA_HOME。以下命令均在 Git Bash 中执行。

## 本机工具链

| 组件 | 版本 | 位置 |
| --- | --- | --- |
| JDK | Temurin 17.0.21.1+2 | `C:\Users\ycq\.satisfyread-toolchain\jdk\jdk-17.0.21.1+2` |
| Gradle | 8.11.1 | `C:\Users\ycq\.satisfyread-toolchain\gradle\gradle-8.11.1` |
| Android SDK | platform-35 / build-tools 35.0.0 / platform-tools 37.0.3 | `C:\Users\ycq\.satisfyread-toolchain\sdk` |

`local.properties` 已指向该 SDK，此文件不入库。

## 日常构建

自 v0.2 起分 `lite` / `full` 两个 flavor（同一 applicationId、同一签名，可直接覆盖安装升级）：

- `lite`：不含在线视频组件（无 Python/FFmpeg 原生载荷），实测约 22MB；本地阅读与本地视频完整可用；设置页提供「安装在线视频组件」入口，下载 `full` 包交系统安装器覆盖安装。
- `full`：含 youtubedl-android 在线抓取，实测约 67MB。

```bash
cd "/d/000GH more/地毯"
export JAVA_HOME="$HOME/.satisfyread-toolchain/jdk/jdk-17.0.21.1+2"
export PATH="$JAVA_HOME/bin:$PATH"
./gradlew :app:assembleLiteDebug :app:assembleFullDebug
./gradlew :app:testLiteDebugUnitTest :app:testFullDebugUnitTest
```

`gradle.properties` 的 `org.gradle.jvmargs` 不要加 `-Dfile.encoding=UTF-8`：中文项目路径 + Windows GBK 环境下会导致单测 worker 读 classpath 失败（ClassNotFoundException），详细原因已写在 `gradle.properties` 注里。

产物：`app/build/outputs/apk/{lite,full}/debug/app-{lite,full}-debug.apk`。

自 v0.1.0 起 `defaultConfig` 只保留 `arm64-v8a`（16KB 对齐与体积考虑），debug 与 release 均为 arm64 单 ABI；32 位与 x86 设备不再支持。

首次用 Wrapper 构建时，Wrapper 会自行下载 Gradle 8.11.1 到 `~/.gradle`。国内网络慢时有两种替代：

1. 直接用已装好的 Gradle：`"$HOME/.satisfyread-toolchain/gradle/gradle-8.11.1/bin/gradle" :app:assembleDebug`
2. 把 `gradle/wrapper/gradle-wrapper.properties` 里的 `distributionUrl` 换成腾讯镜像：
   `https://mirrors.cloud.tencent.com/gradle/gradle-8.11.1-bin.zip`

## Release 签名与发布

签名材料全部在仓库外，**keystore 丢失后无法再发布覆盖更新，务必备份**：

| 文件 | 位置 | 说明 |
| --- | --- | --- |
| keystore | `C:\Users\ycq\.satisfyread-toolchain\satisfyread-release.keystore` | RSA 2048，alias `satisfyread`，有效期 10000 天 |
| 凭据 | 仓库根 `keystore.properties`（已 gitignore） | 四行：`storeFile` / `storePassword` / `keyAlias` / `keyPassword` |

`app/build.gradle.kts` 检测到 `keystore.properties` 才启用 release 签名；文件缺失时 release 仍可构建但未签名。换机器时按上表重建这两个文件即可。

```bash
export JAVA_HOME="$HOME/.satisfyread-toolchain/jdk/jdk-17.0.21.1+2"
GRADLE="$HOME/.satisfyread-toolchain/gradle/gradle-8.11.1/bin/gradle"
"$GRADLE" :app:assembleLiteRelease :app:assembleFullRelease

# 验签 + 确认仅 arm64
"$HOME/.satisfyread-toolchain/sdk/build-tools/35.0.0/apksigner.bat" verify --print-certs \
  app/build/outputs/apk/lite/release/app-lite-release.apk \
  app/build/outputs/apk/full/release/app-full-release.apk
```

产物：`app/build/outputs/apk/{lite,full}/release/app-{lite,full}-release.apk`。

发布到 GitHub Release（标题与说明用中文）。**每个版本必须同时上传两个资产**（lite 内「安装在线视频组件」按版本号拼 full 资产名下载，缺一即 404）：

```bash
git tag v0.3.0 && git push origin v0.3.0
gh release create v0.3.0 \
  app/build/outputs/apk/lite/release/app-lite-release.apk#SatisfyRead-v0.3.0-arm64-lite.apk \
  app/build/outputs/apk/full/release/app-full-release.apk#SatisfyRead-v0.3.0-arm64-full.apk \
  --title "v0.3.0" --notes "…"
```

注意：release 签名与 debug 不同，手机上从 debug 换装 release 必须先卸载旧版（应用数据会清空）。lite 与 full 同签名同 versionCode，互相覆盖安装不丢数据。

## 从零重建工具链

```bash
TC="$HOME/.satisfyread-toolchain"
mkdir -p "$TC/downloads" "$TC/sdk/licenses" "$TC/jdk" "$TC/gradle"
cd "$TC"

curl -L --fail -o downloads/jdk17.zip \
  https://mirrors.tuna.tsinghua.edu.cn/Adoptium/17/jdk/x64/windows/OpenJDK17U-jdk_x64_windows_hotspot_17.0.21.1_2.zip
unzip -q -o downloads/jdk17.zip -d jdk

curl -L --fail -o downloads/gradle.zip \
  https://mirrors.cloud.tencent.com/gradle/gradle-8.11.1-bin.zip
unzip -q -o downloads/gradle.zip -d gradle

curl -L --fail -o downloads/cmdline-tools.zip \
  https://dl.google.com/android/repository/commandlinetools-win-11076708_latest.zip
rm -rf sdk/tmp-cmdline && mkdir -p sdk/tmp-cmdline sdk/cmdline-tools
unzip -q -o downloads/cmdline-tools.zip -d sdk/tmp-cmdline
mv sdk/tmp-cmdline/cmdline-tools sdk/cmdline-tools/latest

export JAVA_HOME=$(ls -d "$TC"/jdk/jdk-17* | head -1)
yes | cmd //c "$(cygpath -w "$TC/sdk/cmdline-tools/latest/bin/sdkmanager.bat")" \
  --sdk_root="$(cygpath -w "$TC/sdk")" \
  "platform-tools" "platforms;android-35" "build-tools;35.0.0"
```

## 依赖版本

| 依赖 | 版本 |
| --- | --- |
| AGP | 8.7.3 |
| Kotlin / KSP | 2.0.21 / 2.0.21-1.0.28 |
| Compose BOM | 2024.12.01 |
| Media3 | 1.5.1 |
| Room | 2.6.1 |
| DataStore | 1.1.1 |
| WorkManager | 2.10.0 |
| youtubedl-android | 0.18.1 |
| compileSdk / targetSdk / minSdk | 35 / 35 / 26 |

版本统一收口在 `gradle/libs.versions.toml`。

## 许可证

本项目按 GNU General Public License v3.0 发布（全文见 `LICENSE`）。分发 APK 时须同时提供对应源码。

主要第三方组件及许可：

| 组件 | 许可 | 所在包型 |
| --- | --- | --- |
| AndroidX（Compose、Media3、Room、WorkManager、DataStore 等） | Apache-2.0 | 两者 |
| Kotlin / kotlinx.coroutines | Apache-2.0 | 两者 |
| haze | Apache-2.0 | 两者 |
| youtubedl-android 0.18.1（含捆绑的 Python、QuickJS、yt-dlp、FFmpeg） | GPL-3.0（捆绑组件以各自上游许可为准） | 仅 full |
