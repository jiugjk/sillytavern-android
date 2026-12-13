# GitHub Actions 构建与发布

[PR 检查](../.github/workflows/pr-checks.yml)会在创建或更新 PR 时自动运行，覆盖独立 Kotlin 核心模块、上游固定版本、图标、Python 和 Node 宿主测试，包括固定版本的真实 ST 服务。独立 Android 源码检查会编译两个应用、资源和测试源码，不打包 APK；该任务不需要预先交叉编译 Node。完整 APK 工作流继续使用真实运行时和安装资源执行打包、链接及内容校验。PR 检查只使用只读权限，运行时无需签名密钥。

完整 APK 构建耗时较长，[`.github/workflows/android-build.yml`](../.github/workflows/android-build.yml) 仍然手动触发
（Actions → **Android APK** → Run workflow）。它复刻 README 里的本机流程，不改变任何既有校验门禁。

## 1. 手动触发参数

| 参数 | 默认 | 说明 |
| --- | --- | --- |
| `build_type` | `both` | 构建 `release`、`debug` 或两者 |
| `version_bump` | `patch` | 推进 `android-app/version.properties`；`none` 表示不动版本号 |
| `version_name` | 空 | 指定确切 `versionName`（形如 `1.0.0`），填了就覆盖 `version_bump` |
| `publish_release` | `true` | 把 APK 发布到 GitHub Releases |
| `sign_release` | `true` | 使用仓库签名密钥。关闭后可验证未签名 Release 包，不能发布该包 |
| `prerelease` | `true` | Release 标记为预发布 |
| `run_checks` | `true` | 运行核心、启动器与探测器单元测试和 Android lint，编译两套设备测试 APK 并校验探测器 APK |
| `run_live_test` | `false` | 在独立 Linux runner 上验证当前 ST 和三款扩展的在线安装、离线复用与修复 |
| `runtime_runner` | `ubuntu-latest` | 跑 Node 交叉编译的 runner 标签 |

验证 PR 分支的完整构建时可使用以下命令。它不会更新版本、读取发布密钥或创建 Release。

```bash
gh workflow run android-build.yml --ref "$(git branch --show-current)" \
  -f build_type=both -f version_bump=none -f publish_release=false \
  -f sign_release=false -f run_checks=true -f run_live_test=true
```

## 2. 签名密钥（Actions secrets）

`release` 构建从这四个仓库 secrets 取签名材料；缺任意一个时 release APK 会保持未签名，
此时若还要求发布 Release，工作流会主动失败而不是发出装不上的包。

| Secret | 内容 |
| --- | --- |
| `ANDROID_KEYSTORE_BASE64` | keystore 文件的 base64（单行，无换行） |
| `ANDROID_KEYSTORE_PASSWORD` | keystore 口令 |
| `ANDROID_KEY_ALIAS` | 密钥别名 |
| `ANDROID_KEY_PASSWORD` | 密钥口令（未单独设置时与 keystore 口令相同） |

在**本机**生成并上传（脚本不会把任何密钥写进仓库）：

```bash
bash tools/ci/make_signing_key.sh
gh secret set ANDROID_KEYSTORE_BASE64 < sillytavern-android-release.jks.base64
gh secret set ANDROID_KEYSTORE_PASSWORD
gh secret set ANDROID_KEY_ALIAS
gh secret set ANDROID_KEY_PASSWORD
```

上传后离线备份 `*.jks` 与口令，并删除 `*.jks.base64`。注意：

- 签名密钥是私钥材料，不要提交、不要贴进 issue/PR/聊天；`.gitignore` 已忽略 `*.jks`/`*.keystore`。
- 换密钥重签的包无法覆盖安装，用户必须先卸载；丢失密钥等于再也无法发布可升级的版本。
- `debug` 包仍用 Android 默认 debug 签名，带 `debuggable` 标记，只用于排查。

## 3. 版本号

`android-app/version.properties` 是唯一版本来源：`app/build.gradle.kts` 读它，
`tools/app/app_inputs.py` 把它计入 APK 内的 app contract，因此改版本号会改变 `appIdentity`。

- `tools/ci/bump_version.py --bump patch|minor|major|none`（也支持 `--version-name`、`--dry-run`）。
- 版本变化时工作流把 `version.properties` 提交回触发时所在分支，提交者是 `github-actions[bot]`。
- Release tag 为 `v<versionName>`；已存在则退化为 `v<versionName>-build<versionCode>`。

## 4. 缓存

| 缓存 | key 依据 | 说明 |
| --- | --- | --- |
| `build/runtime` | `upstream.lock.json`、`patches/node-runtime/*`、`tools/build_node.py`、`tools/runtime_common.py` | 交叉编译出的 `libnode.so` 等产物 |
| `build/installer` | `config/first-install.json`、mobile policy、`tools/app/*.py`、payload ZIP工具、`runtime/mobile/*.mjs` | 仅安装工具，不含 ST/插件；设备首次启动下载源码 |
| Gradle | `gradle/actions/setup-gradle` 托管 | 依赖与 build cache（`--build-cache`） |

首次运行（或改动 Node 锁/补丁）要完整交叉编译 Node 26，通常 2–4 小时，
runtime job 因此设了 350 分钟上限（GitHub 托管 runner 硬上限 6 小时）并预先清理 runner 磁盘；
标准 4 核 runner 有超时风险，必要时用 `runtime_runner` 指向更大的或自托管 runner。
命中缓存后整条流水线通常十几到几十分钟。
Node 源码树（`build/node-source`，数十 GB）不入缓存，只缓存 strip 后的产物。

## 5. 校验范围

- Debug/Release 都执行 `tools/app/verify.py --variant debug|release`，执行相同的权限、资源、归档、原生库与身份校验；仅 debuggable 预期不同。发布时必须使用 `--require-signature`。
- Release 的压缩资源路径从 aapt2 资源表解析，不依赖 Debug 路径。APK 固定安装器身份，不固定远端 ST 版本；实际下载提交见设备诊断中的 installation。
- 构建前提交版本并冻结 SHA；发布前验证 HEAD 仍等于该 SHA，禁止构建后 rebase。
- 首次安装行为与网络/许可证边界见 [首次安装说明](first-run-install.md)。
- 模块边界与依赖方向见 [工程架构说明](architecture.md)。
- 工作流**不**做设备验收：会编译 instrumentation 测试包，未在设备上执行。发布产物仍是非官方实验包。
