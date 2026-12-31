# Ukiyo 浮世

原图跨机互传，24 小时后不留痕迹。

发送方在 App 里注册登录后，可以把照片和视频一起上传，生成一个链接并限制查看次数（1、3、5 次或不限）。接收方免登录下载原文件，照片和视频不压缩、不转码，保留 EXIF 与动态照片内嵌视频。24 小时后或次数用完后链接失效、文件删除。

每批文件默认合计最多 512 MB（1 MB 按 1024 × 1024 字节计算）。选完文件后，App 会查询服务器上限，超限时提示重新选择并禁用上传。若查询失败，App 按 512 MB 预检，实际限制以服务器为准。

## 目录

- `server/` Go 后端，单个静态二进制（纯 Go SQLite，无需 cgo），另需一个 Redis
- `app/` Kotlin 原生安卓客户端（Jetpack Compose，minSdk 29）

## 本地运行

```sh
docker run -d --name ukiyo-redis -p 6379:6379 redis:7
cd server
cp config.example.json config.json   # 填写 jwt_secret
go run .                              # 默认读取 ./config.json，可以用 -config 指定路径
go test ./...                         # 测试用 miniredis，不需要真 Redis
```

App 默认连接 `https://zolarly.site`。上传结果和「我发出的」都使用当前服务器地址和分享令牌生成链接，例如 `https://zolarly.site/s/<token>`。旧版保存的官方 IP 地址以及粘贴的旧 IP、www 链接会自动切到主域名，保留登录状态和分享令牌。

本地打包和 GitHub 发布都从 `app/gradle.properties` 的 `ukiyo.publicOrigin` 读取默认地址和 App Links 域名。旧的 `ukiyo.server` 和 GitHub 环境变量 `UKIYO_SERVER` 不再生效。自建服务打包时可传入 `-Pukiyo.publicOrigin=https://share.example.com`。在 App 内也可以通过「我的 → 更换服务器」连接其他 HTTPS 站点。局域网 HTTP 联调请使用调试版。

| 配置项 | 默认 | 说明 |
|---|---|---|
| `jwt_secret` | 必填 | 签发登录令牌的密钥，至少 32 个字符 |
| `addr` | `:8080` | 监听地址 |
| `data_dir` | `data` | 文件和 `ukiyo.db`（SQLite）存放目录 |
| `ttl` | `24h` | 保留时长 |
| `max_upload_mb` | `512` | 单次上传所有文件的合计大小上限，另为 multipart 表单预留 1 MB |
| `max_total_mb` | `20000` | data 目录总量上限，超过后拒绝上传（507） |
| `daily_upload_mb` | `2048` | 每个账号每天的上传额度，超过后拒绝上传（429） |
| `max_views_options` | `[0, 1, 3, 5]` | 上传时允许的查看次数，`0` 表示不限 |
| `redis_addr` | `127.0.0.1:6379` | Redis 地址，启动时连不上直接退出 |
| `android_package` | 空 | App 包名，用于 App Links |
| `android_cert_sha256` | 空 | App 签名证书的 SHA-256 指纹，用于 App Links |

升级已有部署时，请将实际使用的 `config.json` 中的 `max_upload_mb` 改为 `512`，保留原来的密钥和其他配置。同步更新后端和反向代理，代理的请求体上限至少应为文件额度加 1 MiB。只更新 App 无法提高服务器上限。

## Android App Links

安装通过域名验证的正式版后，点击 `https://zolarly.site/s/<22 位分享码>` 会打开接收页。官网首页、APK 和原文件下载地址仍交给浏览器处理。没有安装 App 时，分享页可直接在网页中使用。

1. 从最终发布的 APK 读取签名证书指纹。使用 `apksigner verify --print-certs Ukiyo.apk` 输出中的 `Signer #1 certificate SHA-256 digest`，每两位用冒号分隔，字母大写。APK 文件本身的哈希只用于检查下载完整性。
2. 在服务器现有的 `config.json` 中设置 `android_package` 为 `io.github.zolarly.ukiyo`，`android_cert_sha256` 为上述指纹。保留其他配置，重启后端。使用 Compose 时，在部署目录运行 `docker compose up -d --force-recreate --no-deps --wait server`。密钥库和密码应留在签名环境中。
3. 检查 [域名验证文件](https://zolarly.site/.well-known/assetlinks.json)。请求应直接返回 HTTP 200 和 `application/json`，包名、指纹应与 APK 一致。Nginx 需将该路径转发到 Go 后端。沿用同一域名、包名和签名时，后续发版无需修改这份配置。

安装正式版后可通过 ADB 重新触发验证，等待设备联网完成检查后再执行第二行。预期看到 `zolarly.site: verified`。最后从短信等应用点开真实的分享链接，确认进入接收页。

```sh
adb shell pm verify-app-links --re-verify io.github.zolarly.ukiyo
adb shell pm get-app-links io.github.zolarly.ukiyo
```

## 安卓 App 自动更新

首次上线时，旧版用户需要手动安装一次 [Ukiyo.apk](https://github.com/zolarly/Ukiyo/releases/latest/download/Ukiyo.apk)。从旧调试签名切换到新的正式签名时，先将需要保留的文件保存到相册，确认能重新登录，再卸载调试版并安装正式版。卸载会清除应用本地数据。后续更新沿用同一正式签名和包名 `io.github.zolarly.ukiyo`，即可覆盖安装。

之后打开 App 会自动检查更新，检查成功后 24 小时内不再自动检查。也可以在「我的 → 检查更新」随时检查，无需登录。用户点「下载更新」后，App 会校验大小、SHA-256、包名、版本号和签名。首次安装可能需要在系统设置中允许 Ukiyo 安装应用，返回后在系统安装器中确认更新。覆盖安装会保留本地设置和登录数据，请先保存需要的接收文件。

更新来自公开的 [GitHub Releases](https://github.com/zolarly/Ukiyo/releases)，与「更换服务器」无关。手机需要能访问 GitHub 和它的下载服务。检查失败不影响文件传输。只更新安卓代码时无需重新部署 Go 服务，涉及后端改动时仍需另行部署。

### 首次配置发布

在 GitHub 仓库的 Settings → Environments 中建立 `android-release` 环境，限制为受信任的发布标签，并设置以下内容。请离线备份密钥库和密码，不要提交到仓库。

| 类型 | 名称 | 值 |
|---|---|---|
| Secret | `ANDROID_KEYSTORE_BASE64` | 原发布密钥库文件的 Base64 内容 |
| Secret | `ANDROID_KEYSTORE_PASSWORD` | 密钥库密码，未设置时兼容原名称 `ANDROID_STORE_PASSWORD` |
| Secret | `ANDROID_KEY_ALIAS` | 签名密钥别名 |
| Secret | `ANDROID_KEY_PASSWORD` | 签名密钥密码，与库密码相同时也要填 |

Windows 上可以用 PowerShell 将密钥库编码后复制到剪贴板，粘贴到对应 Secret 后清空剪贴板。

```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("D:\keys\ukiyo.jks")) | Set-Clipboard
```

如果不确定之前用了哪把密钥，可以在发版前分别查看旧 APK 和密钥库的证书。将下面的路径和别名换成实际值，比较两边的 SHA-256 指纹（忽略大小写和冒号）。指纹不一致时先找回原密钥，不要让用户卸载。

```powershell
& "D:\Android\Sdk\build-tools\36.0.0\apksigner.bat" verify --print-certs .\old.apk
keytool -list -v -keystore "D:\keys\ukiyo.jks" -alias ukiyo
```

### 发布新版本

先把待发布的代码和 [工作流](.github/workflows/android-release.yml) 提交到仓库，在对应提交上打一个递增的版本标签并推送。

```sh
git tag v1.1.0
git push origin v1.1.0
```

在仓库 Actions → Android Release 查看结果。流水线会跑单元测试、构建正式包、签名并校验，再将 `Ukiyo.apk` 和 `ukiyo.json` 一起发布为最新正式版。首次发布后确认上述下载链接可用，再让用户安装。下一次使用 `v1.1.1` 等更高的标签，无需手改 Gradle。标签格式为 `v主版本.次版本.修订号`，主版本为 1 至 99999，后两段各为 0 至 99，均不补零。安卓版本码按 `主版本 × 10000 + 次版本 × 100 + 修订号` 生成。

## 部署（Docker Compose + Nginx）

在项目根目录构建并导出 Linux 镜像。`--platform` 要与服务器架构一致。

```sh
docker build --platform linux/amd64 -t ukiyo-server:latest server
docker pull --platform linux/amd64 redis:7.4-alpine
docker save -o ukiyo-images.tar ukiyo-server:latest redis:7.4-alpine
```

把镜像归档和 `deploy/` 下的 `compose.yaml`、`config.example.json` 传到服务器上的同一目录。
首次部署时，将样例复制为 `config.json`，用 `openssl rand -hex 32` 生成 `jwt_secret` 并填入，给容器用户所在的 `65532` 组读权限。
更新时沿用这份配置，保留登录令牌使用的密钥。使用 App Links 时，`android_cert_sha256` 填写实际发布版签名证书的 SHA-256 指纹。

```sh
# 首次部署，填好 config.json 后执行
sudo chown root:65532 config.json
sudo chmod 640 config.json

# 首次部署和更新都执行
sudo docker load -i ukiyo-images.tar
sudo docker compose up -d --wait
```

可以先运行 `sudo docker compose up -d --wait redis`，单独启动 Redis。Compose 使用两个命名卷保存 Redis、SQLite 和上传文件。
Go 后端只监听宿主机的 `127.0.0.1:8080`，Redis 仅在 Compose 网络内可访问。
要调整宿主机端口，可在部署目录的 `.env` 设置 `UKIYO_PORT`，并同步修改 Nginx 的代理端口。
如果构建时使用了其他镜像标签，在 `.env` 中把 `UKIYO_IMAGE` 设为导入的镜像名和标签。

在域名的 HTTPS 站点中配置以下 Nginx 指令。`X-Forwarded-For` 使用 Nginx 看到的客户端地址，后端据此做 IP 限流。
关闭上传请求缓冲后，文件可以直接流到后端，Nginx 无需先把整份上传暂存一遍。

```nginx
client_max_body_size 513m;

location / {
    proxy_pass http://127.0.0.1:8080;
    proxy_http_version 1.1;
    proxy_set_header Host $host;
    proxy_set_header X-Forwarded-Proto $scheme;
    proxy_set_header X-Forwarded-For $remote_addr;
    proxy_request_buffering off;
}
```

运行 `sudo nginx -t && sudo systemctl reload nginx` 使配置生效。后端根据代理传入的 `Host` 和 `X-Forwarded-Proto` 生成下载地址，部署时应保留外部域名和 HTTPS 协议。

### 官网首页和 Android 安装包

官网使用 `web/` 下的静态页面。生产环境由 Nginx 单独提供首页和安装包，分享页、App Links 和 API 继续转发给 Go。二维码指向 `https://zolarly.site/#download`，自建站点请同时更换二维码、规范网址和备案信息。

从同一次 [GitHub 正式发布](https://github.com/zolarly/Ukiyo/releases/latest) 获取 `Ukiyo.apk` 和 `ukiyo.json`，用 Android SDK 的 `apksigner verify --print-certs` 核对签名证书和域名验证文件中的指纹。随后从项目根目录运行以下命令，三个文件路径按实际位置填写。

```sh
python deploy/build_site.py /tmp/Ukiyo.apk /tmp/ukiyo.json /tmp/index.html
```

脚本校验版本码、包大小和 SHA-256，从清单生成版本号和下载大小，并把图片、样式和交互一起写入单个 HTML 文件。官网的两个 Nginx 入口由下方的定时任务一起更新。不要直接覆盖链接指向的文件。

```nginx
root /var/www/zolarly.site;
location = / {
    try_files /index.html =404;
    add_header Cache-Control "no-cache";
}
location = /index.html {
    try_files $uri =404;
    add_header Cache-Control "no-cache";
}
location = /ukiyo.apk {
    alias /var/www/ukiyo-download/ukiyo.apk;
    default_type application/vnd.android.package-archive;
    add_header Content-Disposition 'attachment; filename="ukiyo.apk"';
}
```

#### 官网每周同步

生产服务器的 `ukiyo-site.timer` 每周一北京时间 04:00 检查 GitHub 最新正式版。关机错过的检查会在启动后补跑。App 内更新仍然直接读 GitHub，官网可能晚一周显示新版。手动检查会走相同的校验流程。

```sh
sudo systemctl start ukiyo-site.service
systemctl list-timers ukiyo-site.timer
journalctl -u ukiyo-site.service -n 30 --no-pager
```

同步任务以独立的 `ukiyo-site` 用户运行，无需 GitHub 令牌、SSH 凭据或签名私钥。先从最新清单获取版本号，再按固定标签下载，核验大小、SHA-256、签名证书、包名和包内版本。拒绝降级和同版本换包。文件没有变化时不重复下载 APK。网络故障会在本次运行内有限重试，失败时继续提供原版本。

首次配置或迁移服务器时注意以下目录和权限。

1. 安装 Python 3、curl、aapt、apksigner、Java 和系统 CA 证书。将 `deploy/build_site.py`、`deploy/sync_site.py` 与 `web/` 按仓库结构放在 `/opt/ukiyo-site/`，脚本和素材由 root 管理。只更新官网设计时，同步这些源文件并手动运行一次服务即可。
2. 创建禁用交互登录的系统用户及同名组 `ukiyo-site`。让它独占写入 `/var/lib/ukiyo-site/`，目录权限为 0755。用核验过的正式版初始化其子目录 `release-seed/`，放入 `ukiyo.apk`、`ukiyo.json` 和上面生成的 `index.html`，文件权限为 0644。将同级的 `current` 软链接指向 `release-seed`。
3. 将 `/var/www/zolarly.site/index.html` 和 `/var/www/ukiyo-download/ukiyo.apk` 分别软链接到 `/var/lib/ukiyo-site/current/` 下的同名文件。保留上面的精确路由，确认本机能通过 127.0.0.1 的 HTTPS 端口用域名 `zolarly.site` 访问两个入口。
4. 将 `deploy/ukiyo-site.service` 和 `deploy/ukiyo-site.timer` 放到 `/etc/systemd/system/`，执行 `sudo systemctl daemon-reload`、`sudo systemctl enable --now ukiyo-site.timer`，再手动检查一次。

任务会在同一文件系统准备好完整版本，切换 `current` 后通过本机 Nginx 校验页面和 APK。校验失败会恢复旧指向。成功后只保留当前版本，旧的 `release-*` 目录会自动删除。不要在该目录存放其他文件。Linux 下在仓库根目录执行 `python3 -B -m unittest discover -s deploy` 可以测试更新、回滚和清理。

## 部署（Linux + systemd + Caddy）

```sh
# 本机交叉编译
cd server && CGO_ENABLED=0 GOOS=linux GOARCH=amd64 go build -trimpath -ldflags="-s -w" -o ukiyo .
scp ukiyo root@服务器:/opt/ukiyo/
```

`/etc/systemd/system/ukiyo.service`：

```ini
[Unit]
Description=Ukiyo
After=network.target redis-server.service

[Service]
WorkingDirectory=/opt/ukiyo
ExecStart=/opt/ukiyo/ukiyo -config /etc/ukiyo/config.json
Restart=always
DynamicUser=yes
StateDirectory=ukiyo

[Install]
WantedBy=multi-user.target
```

先装好 Redis（`apt install redis-server`，默认只监听本机）。`/etc/ukiyo/config.json` 中把 `addr` 设为 `127.0.0.1:8080`，`data_dir` 设为 `/var/lib/ukiyo`；文件属主设为 `root`、权限设为 `644`，因为 `DynamicUser` 每次启动都是随机用户，需要能读取（文件里有 `jwt_secret`，服务器上不要有其他不可信用户）。

限流按 `X-Forwarded-For` 的最后一段识别 IP，所以后端必须在 Caddy 后面，不能直接暴露。

`/etc/caddy/Caddyfile`（自动 HTTPS，域名需已备案）：

```
你的域名 {
	request_body {
		max_size 537919488
	}
	reverse_proxy 127.0.0.1:8080
}
```

```sh
systemctl enable --now ukiyo && systemctl reload caddy
```

## API

标「登录」的接口要带 `Authorization: Bearer <access_token>`，令牌无效或过期返回 401。

| 方法 | 路径 | 说明 |
|---|---|---|
| `POST` | `/api/auth/register` | `{username, password}` → `{access_token, refresh_token, username}`。用户名 3–20 位字母、数字、下划线（不区分大小写），密码至少 8 位，不合格 400；已存在 409；同 IP 每小时超过 5 个 429 |
| `POST` | `/api/auth/login` | 同上返回；用户名或密码错误 401；同 IP 15 分钟内失败 10 次后 429 |
| `POST` | `/api/auth/refresh` | `{refresh_token}` → 新的一对令牌，旧的立即作废；无效 401 |
| `POST` | `/api/auth/logout` | `{refresh_token}` → 204 |
| `GET` | `/api/upload-limit` | 返回 `{"max_upload_mb":512}`，数值取自当前服务器配置 |
| `POST` | `/api/shares` | 登录。multipart：`max_views`（可选，默认 `0` 不限）+ `file`（可多个）→ `{token, url, expires_at, max_views}`。依次检查：401 → 507 总量 → 429 每日额度 → 413 单次大小；`max_views` 不在可选项里 400 |
| `GET` | `/api/shares/{token}` | `{files: [{name, type, size}], expires_at, max_views, views_left}`，不消耗次数，不含下载地址；不限次数时 `views_left` 为 `null`；不存在 404，次数用完 410 |
| `POST` | `/api/shares/{token}/open` | 消耗一次 → `{ticket, files: [{name, type, size, url}]}`，`url` 带 `?ticket=`，3 小时有效；次数用完 410 |
| `GET` | `/api/me/shares` | 登录。自己未过期的分享 `[{token, url, count, expires_at, max_views, views_used}]`，新的在前 |
| `DELETE` | `/api/shares/{token}` | 登录。本人 204；别人的 403；不存在 404 |
| `GET` | `/s/{token}` | 网页：文件列表和「查看」按钮，不消耗次数 |
| `POST` | `/s/{token}/open` | 网页「查看」：消耗一次，跳转到 `/s/{token}?ticket=…` 显示预览和下载（刷新不再消耗） |
| `GET` | `/s/{token}/{i}?ticket=…` | 原文件，支持 Range 断点续传；`&inline` 在页面内预览；票据无效 403 |
| `GET` | `/.well-known/assetlinks.json` | App Links 验证（配置了 `android_*` 才有） |

用掉最后一次查看后，分享最多再保留 3 小时（票据有效期），供这次下载和续传，之后删除。
