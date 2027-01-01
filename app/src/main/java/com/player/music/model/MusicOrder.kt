package com.player.music.model

import com.google.gson.annotations.SerializedName

/**
 * 单曲订单（/service/pay 模块）
 * 三个接口共用同一结构：
 * - GET  /service/pay/getPendingMusicOrder?musicId=  查待支付订单（多一个 hasPendingOrder）
 * - POST /service/pay/createMusicOrder?musicId=      下单（待支付）
 * - POST /service/pay/payMusicOrder?orderNo=         支付（mock，支付成功后永久拥有该单曲）
 */
data class MusicOrder(
    /** 是否有待支付订单（仅 getPendingMusicOrder 返回） */
    @SerializedName("hasPendingOrder") val hasPendingOrder: Boolean = false,
    /** 订单号：支付时传给 payMusicOrder */
    @SerializedName("orderNo") val orderNo: String? = null,
    /** 支付状态：0=待支付 1=已支付 2=已取消 */
    @SerializedName("payStatus") val payStatus: Int? = null,
    @SerializedName("payType") val payType: String? = null,
    @SerializedName("payTime") val payTime: String? = null,
    /** 订单金额快照（元） */
    @SerializedName("price") val price: Double? = null,
    @SerializedName("musicId") val musicId: Long = 0,
    @SerializedName("songName") val songName: String? = null,
    @SerializedName("authorName") val authorName: String? = null,
    @SerializedName("cover") val cover: String? = null,
    @SerializedName("createTime") val createTime: String? = null,
    /** 是否已拥有该单曲 */
    @SerializedName("isPurchased") val isPurchased: Boolean? = null
)

/**
 * 播放页单曲购买弹窗阶段
 */
enum class VipPurchaseStage {
    /** 有待支付订单：展示订单信息 + 「立即付款」 */
    ORDER_EXISTS,
    /** 没有待支付订单：展示「购买该歌曲 + 价格 + 歌曲名」+「确定」 */
    NEW_ORDER,
    /** 已下单，等待支付：展示订单信息 + 「立即付款」 */
    PAY_READY
}

/**
 * 播放页单曲购买弹窗状态
 */
data class VipPurchaseState(
    val visible: Boolean = false,
    val stage: VipPurchaseStage = VipPurchaseStage.NEW_ORDER,
    /** 待支付 / 刚创建的订单 */
    val order: MusicOrder? = null,
    /** 当前歌曲（展示歌名与价格） */
    val music: Music? = null,
    /** 请求中（按钮显示「处理中…」并防止重复点击） */
    val loading: Boolean = false
)
