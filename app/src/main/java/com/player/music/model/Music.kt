package com.player.music.model

import com.google.gson.annotations.SerializedName

/**
 * 音乐（歌曲）数据模型
 * 只声明界面需要的字段，其余字段 Gson 自动忽略
 */
data class Music(
    @SerializedName("id") val id: Long = 0,
    @SerializedName("songName") val songName: String? = null,
    @SerializedName("authorId") val authorId: String? = null,
    @SerializedName("authorName") val authorName: String? = null,
    @SerializedName("albumName") val albumName: String? = null,
    @SerializedName("cover") val cover: String? = null,
    @SerializedName("playUrl") val playUrl: String? = null,
    @SerializedName("localPlayUrl") val localPlayUrl: String? = null,
    @SerializedName("label") val label: String? = null,
    @SerializedName("isHot") val isHot: Int? = null,
    @SerializedName("isLike") val isLike: Int = 0,
    /** 播放次数，仅播放记录接口返回 */
    @SerializedName("times") val times: Int = 0,
    /** 歌词（LRC 格式文本） */
    @SerializedName("lyrics") val lyrics: String? = null,
    /** 歌曲总时长（秒）：由 getMusicDetail 返回，播放页据此显示总时长 */
    @SerializedName("duration") val duration: Int? = null,
    /** 是否需要 VIP 会员（1 是 / 0 否）：getMusicDetail 返回 */
    @SerializedName("needVip") val needVip: Int? = null,
    /** 试听地址（会员歌曲对非会员下发） */
    @SerializedName("localPreviewUrl") val localPreviewUrl: String? = null,
    /** 本次返回的 localPlayUrl 是否为试听地址（试听只有整首的一半长度） */
    @SerializedName("isPreview") val isPreview: Boolean? = null,
    /** 单曲价格（元，0=不单卖）：getMusicDetail 返回 */
    @SerializedName("price") val price: Double? = null,
    /** 当前用户是否有效会员：仅 getMusicDetail 返回 */
    @SerializedName("isVip") val isVip: Boolean? = null,
    /** 当前用户是否已购该单曲（永久有效）：仅 getMusicDetail 返回 */
    @SerializedName("isPurchased") val isPurchased: Boolean? = null,
    /**
     * 歌曲所属分类 ID：只有 getMusicListByCategoryId（分类歌曲列表）会返回，
     * 搜索 / 按歌手查询等接口返回的音乐没有这个字段；播放时回传给 insertMusicRecord
     */
    @SerializedName("categoryId") val categoryId: Int? = null
)
