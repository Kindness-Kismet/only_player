# 应用更新指令

更新验证使用实际 GitHub 检查、DownloadManager、APK 校验与系统安装入口。先用 `page.open settings.about` 置前台，再观察业务状态或操作更新控件。

| 命令 | 参数与结果 |
|---|---|
| `update.check` | 默认使用已安装版本和所选通道；可用 `--extra version:s:2.0.9` 临时覆盖比较版本。返回版本、URL、SHA-256、字节数和 ABI。 |
| `update.state` | 复核实际下载、文件与已安装版本；返回 status、version、download_id、downloaded_bytes、installation_version_code、should_request_installation 和 failure。 |
| `update.download` | 默认下载实际发现的更新；下载或已有可安装包时不重复创建任务，返回 started=false。 |
| `update.cancel` | 取消当前更新任务并清理生成的更新包；不清除应用数据。 |
| `update.install` | 打开 MainActivity 并发起已校验包的安装请求；返回受理成功，安装结果通过实际版本复核。 |

```bash
python .codex/skills/app-debug/scripts/run.py page.open settings.about --device SERIAL + update.check
python .codex/skills/app-debug/scripts/run.py update.state --device SERIAL
python .codex/skills/app-debug/scripts/run.py update.download --device SERIAL
python .codex/skills/app-debug/scripts/run.py update.install --device SERIAL
python .codex/skills/app-debug/scripts/run.py update.cancel --device SERIAL
```

## Debug 本机更新包

Debug 包名与正式版不同，官方 APK 不能覆盖 Debug 包。验证成功安装时使用同包名、同签名、较新版本的 Debug APK，并提前备份当前 APK、记录临时版本及恢复要求。

统一入口对测试 URL 编码，避免系统 `content` 命令将 URL 中的冒号误识别为字段分隔符。

`update.download` 的测试资产只通过 Debug Provider 传入，调用者仍须通过 UID 校验。测试 URL 仅接受 `http://127.0.0.1`，可通过 `adb -s SERIAL reverse tcp:PORT tcp:PORT` 访问本机测试服务；生产下载要求 HTTPS。SHA-256、大小、实际包名、版本、ABI 与签名校验不绕过。

```bash
python .codex/skills/app-debug/scripts/run.py update.download --device SERIAL \
  --extra download_url:s:http://127.0.0.1:8765/update.apk \
  --extra version:s:2.0.10 --extra sha256:s:APK_SHA256 \
  --extra size_bytes:l:APK_BYTES --extra abi:s:x86_64
```

可分别用错误摘要、HTTP 404、截断响应与缓慢传输核对失败清理和重复点击。测试结束取消未完成任务，恢复版本/设置并移除本次 reverse 规则。

## 控件与验收

- 关于页检查入口：`item_settings_about_check_updates`；更新弹窗：`dialog_app_update`。
- 主按钮：`btn_update_confirm`；暂不：`btn_update_not_now`；右上角菜单：`btn_update_more`。
- 忽略本次：`menu_update_ignore`；跳转更新页：`menu_update_release_page`；状态：`update_download_status`。
- 点击更新立即关闭弹窗；下载/校验时主按钮禁用；已有校验完成的包时显示安装。
- 忽略版本抑制启动自动弹窗，用户手动检查仍可查看；下载中忽略还会取消自动安装请求，保留下载结果供手动安装。
- 首次从弹窗开始下载时申请更新通知权限；权限结果不阻断下载。原始暂存文件不作为可安装包。
- 下载失败清理残留；取消系统安装保留校验包，重新打开弹窗或重启应用后仍可安装。
- 即使 APK 默认打开方式为第三方应用，更新入口仍明确选择系统安装器。
- 覆盖安装后由 MY_PACKAGE_REPLACED 或再次进入应用复核版本并清理任务与文件。
- 下载接收器允许系统下载器的独立 UID 投递，并用 `SEND_DOWNLOAD_COMPLETED_INTENTS` 签名权限限制发送者。
