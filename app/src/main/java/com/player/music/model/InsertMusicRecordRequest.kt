package com.player.music.model

import com.google.gson.annotations.SerializedName

/**
 * 插入播放记录请求
 */
data class InsertMusicRecordRequest(
    @SerializedName("musicId") val musicId: Long,
    /** 分类 ID：从分类歌曲列表点进来播放时才有，其他来源（搜索/歌手等）为 null，Gson 不会序列化 null 字段 */
    @SerializedName("categoryId") val categoryId: Int? = null,
    @SerializedName("platform") val platform: String,
    @SerializedName("version") val version: String,
    @SerializedName("device") val device: String
)
