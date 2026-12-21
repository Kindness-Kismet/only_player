package one.only.player.core.model

// 远程播放历史条目的来源信息；serverName 为 null 表示服务器已被删除
data class RemoteVideoInfo(
    val serverId: Long,
    val serverName: String?,
    val protocol: ServerProtocol,
    val filePath: String,
)
