package com.player.music.model

import com.google.gson.annotations.SerializedName

/**
 * 用户会员信息（GET /service/music/getUserVipInfo）
 *
 * 没有会员记录时：isVip=false、isExpired=false，其余字段为 null（expireTime 为空即非会员）
 */
data class UserVipInfo(
    /** 是否为有效会员（isForever=1 或 expireTime > 当前时间） */
    @SerializedName("isVip") val isVip: Boolean = false,
    /** 是否已过期（有会员记录但 expireTime 已过） */
    @SerializedName("isExpired") val isExpired: Boolean = false,
    /** 是否永久会员：1=是 0=否 */
    @SerializedName("isForever") val isForever: Int = 0,
    /** 会员等级 */
    @SerializedName("vipLevel") val vipLevel: Int? = null,
    /** 本段会员起始时间 */
    @SerializedName("startTime") val startTime: String? = null,
    /** 会员到期时间（没有会员记录时为 null） */
    @SerializedName("expireTime") val expireTime: String? = null,
    /** 最近一次购买的套餐 ID */
    @SerializedName("packageId") val packageId: Int? = null,
    /** 最近一次购买的套餐名称 */
    @SerializedName("packageName") val packageName: String? = null,
    /** 最近一次订单号 */
    @SerializedName("lastOrderNo") val lastOrderNo: String? = null
)
