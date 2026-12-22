package one.only.player.core.model

// 远程播放历史条目的来源信息；serverName 为 null 表示服务器已被删除
data class RemoteVideoInfo(
    val serverId: Long,
    val serverName: String?,
    val protocol: ServerProtocol,
    val filePath: String,
    val serverHost: String? = null,
    val serverPort: Int? = null,
) {
    // 展示在列表中的服务器标识：优先服务器名称，未命名时回退到主机地址
    val displayServerName: String?
        get() = serverName?.takeIf { it.isNotBlank() } ?: serverHost?.takeIf { it.isNotBlank() }

    // 区分同名服务器的主机与端口摘要
    val serverAddress: String?
        get() = serverHost?.takeIf { it.isNotBlank() }?.let { host ->
            if (serverPort != null) "$host:$serverPort" else host
        }
}
