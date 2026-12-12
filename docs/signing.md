# 签名

APK 的签名身份决定新版能否直接覆盖旧版：签名一致时 `adb install -r` 就能升级，应用数据（登录状态、歌单、收藏、设置）保留；签名不同则 Android 会拒绝覆盖，必须先卸载，数据全部清空。

因此签名密钥必须长期保持不变，而且**不放进仓库**——仓库是公开的，keystore 一旦泄露，别人就能签出设备会认作「同一应用的更新」的包。

## 构建脚本怎么取密钥

`app/build.gradle.kts` 按下面的顺序找 keystore：

1. 环境变量 `SMR_KEYSTORE`（绝对路径，或相对仓库根目录的路径）；
2. 缺省路径：仓库根目录同级的 `../key/smartisan-music-debug.keystore`。

找到就把它用于 `debug` 和 `release` 两个构建类型；找不到则退回 Gradle 默认行为（debug 用 `~/.android/debug.keystore`，release 不签名）。

配套的可选环境变量：

| 变量 | 缺省 | 说明 |
|:--|:--|:--|
| `SMR_KEYSTORE` | `../key/smartisan-music-debug.keystore` | keystore 路径 |
| `SMR_STORE_PASSWORD` | `android` | keystore 口令 |
| `SMR_KEY_ALIAS` | `androiddebugkey` | 密钥别名 |
| `SMR_KEY_PASSWORD` | `android` | 密钥口令 |

```bash
SMR_KEYSTORE=/path/to/smartisan-music-debug.keystore ./gradlew assembleDebug
```

## 当前使用的密钥

| 项 | 值 |
|:--|:--|
| 证书 | `CN=Android Debug, O=Android, C=US` |
| 别名 | `androiddebugkey` |
| 证书 SHA-256 | `DF:E8:4C:E9:4B:67:DE:3D:9A:59:C9:C1:83:2E:CA:87:14:BE:2B:EA:B2:E3:6C:AF:59:3A:82:40:CB:0C:D8:02` |
| keystore SHA-256 | `D42321AF…E2E25248` |

核对方式：

```bash
apksigner verify --print-certs app/build/outputs/apk/debug/app-debug.apk
```

`CN=Android Debug` 是 AGP 首次构建时自动生成的调试密钥，口令是 Android 公开约定的值；它的用途是保持身份一致，不是保密。0.3.1 起的各个版本都由它签名，所以这些版本之间可以互相覆盖安装。

## 换机器、重装系统

把上面那把 keystore 放到 `../key/smartisan-music-debug.keystore`（或用 `SMR_KEYSTORE` 指过去）再构建，签名与现有版本完全一致，老版本可以直接升级。

如果 keystore 丢了，Gradle 会重新生成一把，签名随之改变：所有已安装的旧版都必须卸载后才能装新版，应用数据全部丢失。这也是它需要备份的原因。

## 首次安装为什么要卸载

如果手机上原本装的是**另一个签名**的同包名应用（例如上游作者自己发布的包），第一次迁移必须卸载，之后同一把密钥签出的版本之间不再需要卸载。

## 异地托管

密钥不进本仓库，但也不只留在构建机上：私有仓库 [strange2000/android-keys](https://github.com/strange2000/android-keys) 存有同一份 keystore（含别名、密码、证书指纹与还原脚本）。

构建机全丢之后的重建流程：

```powershell
gh repo clone strange2000/android-keys D:\android-build\key-repo
D:\android-build\key-repo\restore.ps1 -Project smartisan-music
```

还原后核对 SHA-256 与 docs/signing.md 里的指纹，签名身份不变，已安装的应用仍可覆盖升级。