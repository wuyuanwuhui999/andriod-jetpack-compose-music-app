package com.player.music.model

import com.google.gson.annotations.SerializedName

/**
 * 播放记录（POST /service/music/insertMusicRecord 返回的 data）
 *
 * 关键字段是 [id]：播放结束 / 切歌 / 退出 App 时要用它作为 recordId
 * 调 updateMusicRecordPlayDuration 上报本次播放时长（同一首歌多次播放是不同的记录）。
 */
data class MusicRecord(
    /** 播放记录 ID（上报播放时长用） */
    @SerializedName("id") val id: Long = 0,
    @SerializedName("musicId") val musicId: Long? = null,
    @SerializedName("categoryId") val categoryId: Int? = null,
    /** 本次播放时长（秒） */
    @SerializedName("playDuration") val playDuration: Int? = null,
    @SerializedName("userId") val userId: String? = null,
    @SerializedName("platform") val platform: String? = null,
    @SerializedName("version") val version: String? = null,
    @SerializedName("device") val device: String? = null,
    @SerializedName("createTime") val createTime: String? = null,
    @SerializedName("updateTime") val updateTime: String? = null
)

/**
 * 上报播放时长请求（POST /service/music/updateMusicRecordPlayDuration）
 */
data class UpdateMusicRecordDurationRequest(
    /** 播放记录 ID（insertMusicRecord 返回的 data.id） */
    @SerializedName("recordId") val recordId: Long,
    /** 本次实际播放时长（秒，不含暂停；服务端按 max(旧,新) 覆盖并截断到歌曲总时长） */
    @SerializedName("playDuration") val playDuration: Int
)

/**
 * 上报播放时长返回（data）
 */
data class PlayDurationResult(
    @SerializedName("recordId") val recordId: Long? = null,
    @SerializedName("playDuration") val playDuration: Int? = null,
    /** 本次新增的时长（秒），重复上报同值时为 0 */
    @SerializedName("addedDuration") val addedDuration: Int? = null
)
