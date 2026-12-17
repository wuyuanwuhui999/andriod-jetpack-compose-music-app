package com.player.music.model

import com.google.gson.annotations.SerializedName

/**
 * 会员套餐（GET /service/music/getVipPackageList）
 * 只返回上架的套餐，按 sort 升序、id 升序
 */
data class VipPackage(
    /** 套餐 ID */
    @SerializedName("id") val id: Int = 0,
    /** 套餐名称（月度套餐 / 季度套餐 / 年度套餐…） */
    @SerializedName("name") val name: String? = null,
    /** duration=时长套餐，forever=永久 */
    @SerializedName("packageType") val packageType: String? = null,
    /** 现价（元） */
    @SerializedName("price") val price: Double? = null,
    /** 原价（划线价） */
    @SerializedName("originalPrice") val originalPrice: Double? = null,
    /** 有效天数（永久套餐为 0） */
    @SerializedName("durationDays") val durationDays: Int? = null,
    /** 套餐说明（一句话卖点） */
    @SerializedName("description") val description: String? = null,
    /** 权益说明 */
    @SerializedName("benefit") val benefit: List<String>? = null,
    /** 是否推荐：1=推荐 0=否 */
    @SerializedName("isRecommend") val isRecommend: Int = 0,
    /** 排序，越小越靠前 */
    @SerializedName("sort") val sort: Int? = null,
    /** 1=上架 0=下架 */
    @SerializedName("status") val status: Int? = null
) {
    /** 价格展示文案：整数不带小数，其余保留两位 */
    val priceText: String
        get() {
            val value = price ?: return ""
            return if (value % 1.0 == 0.0) "¥${value.toInt()}" else "¥$value"
        }
}
