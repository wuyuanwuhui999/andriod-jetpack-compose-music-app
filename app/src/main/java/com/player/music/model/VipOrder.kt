package com.player.music.model

import com.google.gson.annotations.SerializedName

/**
 * 会员订单（POST /service/pay/createVipOrder、POST /service/pay/payVipOrder 的返回）
 *
 * 下单接口只创建待支付订单（payStatus=0），调用 payVipOrder 后 payStatus=1 并开通/续费会员。
 */
data class VipOrder(
    /** 是否有待支付订单（仅 GET /service/pay/getPendingVipOrder 返回） */
    @SerializedName("hasPendingOrder") val hasPendingOrder: Boolean = false,
    /** 订单号 */
    @SerializedName("orderNo") val orderNo: String? = null,
    /** 支付状态：0=待支付 1=已支付 2=已取消 */
    @SerializedName("payStatus") val payStatus: Int? = null,
    /** 支付方式（mock 支付返回 mock） */
    @SerializedName("payType") val payType: String? = null,
    /** 支付时间 */
    @SerializedName("payTime") val payTime: String? = null,
    /** 下单时间（getPendingVipOrder 返回） */
    @SerializedName("createTime") val createTime: String? = null,
    /** 订单金额（元） */
    @SerializedName("price") val price: Double? = null,
    /** 套餐 ID */
    @SerializedName("packageId") val packageId: Int? = null,
    /** 套餐名称快照 */
    @SerializedName("packageName") val packageName: String? = null,
    /** 有效天数快照 */
    @SerializedName("durationDays") val durationDays: Int? = null,
    /** 本单会员生效起点 */
    @SerializedName("vipStartTime") val vipStartTime: String? = null,
    /** 本单会员到期时间 */
    @SerializedName("vipExpireTime") val vipExpireTime: String? = null,
    /** 支付后是否为有效会员 */
    @SerializedName("isVip") val isVip: Boolean = false,
    @SerializedName("isExpired") val isExpired: Boolean = false,
    @SerializedName("isForever") val isForever: Int = 0,
    @SerializedName("vipLevel") val vipLevel: Int? = null,
    /** 当前会员起始时间 */
    @SerializedName("startTime") val startTime: String? = null,
    /** 当前会员到期时间 */
    @SerializedName("expireTime") val expireTime: String? = null,
    /** 最近一次订单号 */
    @SerializedName("lastOrderNo") val lastOrderNo: String? = null
) {
    /** 价格展示文案：整数不带小数 */
    val priceText: String
        get() {
            val value = price ?: return ""
            return if (value % 1.0 == 0.0) "¥${value.toInt()}" else "¥$value"
        }
}
