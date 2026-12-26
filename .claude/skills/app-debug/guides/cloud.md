# 云端指令

## 云服务器

云服务器指令用来快速准备云端服务器测试数据，支持 `FTP`、`WEBDAV`、`SMB`。

| method | arg | 作用 |
|---|---|---|
| `cloud.server.add` | 空 | 添加云服务器，`protocol` 填 `FTP`/`WEBDAV`/`SMB`，`host` 必填，`name`/`port`/`path`/`username`/`password`/`proxy_enabled`/`proxy_host`/`proxy_port` 可选 |
| `cloud.server.update` | id | 更新云服务器，也可用 `id` extra，其余参数同 `add` |
| `cloud.server.delete` | id | 删除云服务器，也可用 `id` extra |
| `cloud.server.clear` | 空 | 清空所有云服务器 |
| `cloud.server.list` | 空 | 列出当前云服务器 |

## 云端媒体

`server_id` 或 `id` 必填。

- `cloud.media.list` 的 `path` extra 只表示目录路径，默认使用服务器根路径；目录上下文一律通过 `path` 传递。
- `cloud.media.list` 默认只返回视频；传入 `include_directories:b:true` 同时返回目录，顺序与云端列表一致。
- 返回的 `size` 为字节数，`last_modified_ms` 为 Unix 毫秒时间戳，未知值写作 `unknown`；`is_directory` 标识目录。
- `cloud.media.open` 的 `path` 只表示文件路径，会自动用父目录建立播放列表。
- 按 `index`、`name`、`arg` 或 `value` 打开时，用 `directory_path` 指定目录上下文；省略时使用服务器根路径。

| method | arg | 作用 |
|---|---|---|
| `cloud.media.list` | 空 | 按有效目录设置列出可播放视频；`path` 指定目录，`include_directories` 可附带目录；返回 name、path、size、last_modified_ms、is_directory |
| `cloud.media.open` | 文件 path/name/index | 打开云端视频；`path` 为文件路径，`directory_path` 为目录上下文 |

日期取自 WebDAV `getlastmodified`、FTP 列表时间戳或 SMB `lastWriteTime`；日期比较只用已提供且可解析的日期。

云端快捷设置与排序规则见 [快捷设置指令](quick_settings.md)。

```bash
python <skill_dir>/scripts/run.py cloud.quick_settings.set sort_by --value DATE --extra server_id:s:SERVER_ID --device SERIAL
python <skill_dir>/scripts/run.py cloud.quick_settings.set sort_order --value DESCENDING --extra server_id:s:SERVER_ID --device SERIAL
python <skill_dir>/scripts/run.py cloud.media.list --extra server_id:s:SERVER_ID --extra path:s:/Movies --extra include_directories:b:true --device SERIAL
```
