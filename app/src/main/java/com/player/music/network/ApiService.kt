package com.player.music.network

import com.player.music.model.AccountLoginRequest
import com.player.music.model.AiModel
import com.player.music.model.ApiResponse
import com.player.music.model.ChatHistoryItem
import com.player.music.model.ChatHistoryDetailItem
import com.player.music.model.ChatSessionItem
import com.player.music.model.Circle
import com.player.music.model.CircleLike
import com.player.music.model.Comment
import com.player.music.model.CreateFavoriteDirectoryRequest
import com.player.music.model.FavoriteDirectory
import com.player.music.model.EmailLoginRequest
import com.player.music.model.InsertCommentRequest
import com.player.music.model.InsertCircleRequest
import com.player.music.model.InsertMusicRecordRequest
import com.player.music.model.Music
import com.player.music.model.PlayDurationResult
import com.player.music.model.UpdateMusicRecordDurationRequest
import com.player.music.model.MusicRecord
import com.player.music.model.UserVipInfo
import com.player.music.model.MusicOrder
import com.player.music.model.VipOrder
import com.player.music.model.VipPackage
import com.player.music.model.MusicAuthor
import com.player.music.model.MusicAuthorCategory
import com.player.music.model.MusicCategory
import com.player.music.model.ResetPasswordRequest
import com.player.music.model.SaveLikeRequest
import com.player.music.model.SendEmailRequest
import com.player.music.model.UpdatePasswordRequest
import com.player.music.model.User
import com.player.music.model.VerifyUserRequest
import okhttp3.MultipartBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * 所有后端接口统一放在此文件中
 * 用户模块接口前缀：/service/user
 */
interface ApiService {

    /** 账号密码登录 */
    @POST("/service/user/login")
    suspend fun loginByUserAccount(@Body request: AccountLoginRequest): Response<ApiResponse<User>>

    /** 获取用户信息（同时验证 token，并返回新 token） */
    @GET("/service/user/getUserData")
    suspend fun getUserData(): Response<ApiResponse<User>>

    /** 邮箱验证码登录 */
    @POST("/service/user/loginByEmail")
    suspend fun loginByEmail(@Body request: EmailLoginRequest): Response<ApiResponse<User>>

    /** 发送邮箱验证码 */
    @POST("/service/user/sendEmailVertifyCode")
    suspend fun sendEmailVerifyCode(@Body request: SendEmailRequest): Response<ApiResponse<Int>>

    /** 用户注册 */
    @POST("/service/user/register")
    suspend fun register(@Body user: User): Response<ApiResponse<User>>

    /** 校验用户是否存在（账号或邮箱） */
    @POST("/service/user/vertifyUser")
    suspend fun verifyUser(@Body request: VerifyUserRequest): Response<ApiResponse<Int>>

    /** 重置密码（邮箱验证码） */
    @POST("/service/user/resetPassword")
    suspend fun resetPassword(@Body request: ResetPasswordRequest): Response<ApiResponse<User>>

    /** 修改密码 */
    @PUT("/service/user/updatePassword")
    suspend fun updatePassword(@Body request: UpdatePasswordRequest): Response<ApiResponse<Int>>

    /** 更新用户信息 */
    @PUT("/service/user/updateUser")
    suspend fun updateUser(@Body user: User): Response<ApiResponse<Any>>

    /** 更新用户头像 */
    @POST("/service/user/updateAvater")
    @Multipart
    suspend fun updateAvatar(@Part file: MultipartBody.Part): Response<ApiResponse<String>>

    // ==================== 音乐模块 /service/music ====================

    /**
     * 搜索框推荐音乐（热门歌曲，含当前用户点赞状态）
     */
    @GET("/service/music/getKeywordMusic")
    suspend fun getKeywordMusic(): Response<ApiResponse<Music>>

    /**
     * 音乐分类（全部榜单分类）
     */
    @GET("/service/music/getMusicCategory")
    suspend fun getMusicCategory(): Response<ApiResponse<List<MusicCategory>>>

    /**
     * 搜索音乐（歌名 / 歌手 / 专辑 模糊匹配）
     * 注意：keyword 由 Retrofit 自动 URL 编码，CJK 关键词直接传原字符串
     * @param keyword 搜索关键词
     * @param pageNum 页码
     * @param pageSize 每页数量
     * @param searchMode 搜索模式：normal=普通搜索（默认），smart=智能搜索
     * @param modelId 智能搜索必传，模型 ID（getModelList 返回的 id），普通搜索传 null 不会出现在请求里
     */
    @GET("/service/music/searchMusic")
    suspend fun searchMusic(
        @Query("keyword") keyword: String,
        @Query("pageNum") pageNum: Int = 1,
        @Query("pageSize") pageSize: Int = 20,
        @Query("searchMode") searchMode: String = "normal",
        @Query("modelId") modelId: String? = null
    ): Response<ApiResponse<List<Music>>>

    /**
     * 猜你喜欢 / 推荐音乐（按播放热度分页：music_play_stat.play_count 降序）
     * @param pageNum 页码（从 1 开始）
     * @param pageSize 每页数量（默认 10，上限 500）
     */
    @GET("/service/music/getRecommendMusic")
    suspend fun getRecommendMusic(
        @Query("pageNum") pageNum: Int = 1,
        @Query("pageSize") pageSize: Int = 10
    ): Response<ApiResponse<List<Music>>>

    /**
     * 按分类取音乐列表
     * @param categoryId 分类ID
     * @param pageNum 页码
     * @param pageSize 每页数量
     */
    @GET("/service/music/getMusicListByCategoryId")
    suspend fun getMusicListByCategoryId(
        @Query("categoryId") categoryId: Int,
        @Query("pageNum") pageNum: Int = 1,
        @Query("pageSize") pageSize: Int = 10
    ): Response<ApiResponse<List<Music>>>

    /**
     * 按分类取歌手列表
     * @param categoryId 分类ID（0 表示推荐歌手）
     */
    @GET("/service/music/getMusicAuthorListByCategoryId")
    suspend fun getMusicAuthorListByCategoryId(
        @Query("categoryId") categoryId: Int,
        @Query("pageNum") pageNum: Int = 1,
        @Query("pageSize") pageSize: Int = 5
    ): Response<ApiResponse<List<MusicAuthor>>>

    /**
     * 歌手分类（华语 / 欧美 / 韩国 / 日本 ...）
     */
    @GET("/service/music/getMusicAuthorCategory")
    suspend fun getMusicAuthorCategory(): Response<ApiResponse<List<MusicAuthorCategory>>>

    /**
     * 点赞音乐
     * @param id 音乐ID
     */
    @POST("/service/music/insertMusicLike/{id}")
    suspend fun insertMusicLike(@Path("id") id: Long): Response<ApiResponse<Int>>

    /**
     * 按歌手取音乐（歌手详情页）
     * @param authorId 歌手 authorId（注意不是主键 id）
     */
    @GET("/service/music/getMusicListByAuthorId")
    suspend fun getMusicListByAuthorId(
        @Query("authorId") authorId: Long,
        @Query("pageNum") pageNum: Int = 1,
        @Query("pageSize") pageSize: Int = 20
    ): Response<ApiResponse<List<Music>>>

    /**
     * 关注歌手
     * @param authorId 歌手 authorId
     */
    @POST("/service/music/insertFavoriteAuthor/{authorId}")
    suspend fun insertFavoriteAuthor(@Path("authorId") authorId: Long): Response<ApiResponse<Int>>

    /**
     * 取消点赞音乐
     * @param id 音乐ID
     */
    @DELETE("/service/music/deleteMusicLike/{id}")
    suspend fun deleteMusicLike(@Path("id") id: Long): Response<ApiResponse<Int>>

    /**
     * 我喜欢的歌曲（分页）
     */
    @GET("/service/music/getMusicLike")
    suspend fun getMusicLike(
        @Query("pageNum") pageNum: Int = 1,
        @Query("pageSize") pageSize: Int = 20
    ): Response<ApiResponse<List<Music>>>

    /**
     * 歌曲详情（播放页用）
     * 列表接口不返回播放地址，播放前用它取 localPlayUrl（会员为完整地址，非会员会员歌曲为试听地址）
     * 以及总时长 duration（秒），duration 为空表示这首不可播放
     * @param musicId 歌曲ID
     */
    @GET("/service/music/getMusicDetail")
    suspend fun getMusicDetail(
        @Query("musicId") musicId: Long
    ): Response<ApiResponse<Music>>

    /**
     * 当前登录用户的会员情况（我的页展示 VIP 标签 / 到期天数）
     * 没有会员记录时 expireTime 为 null
     */
    @GET("/service/pay/getUserVipInfo")
    suspend fun getUserVipInfo(): Response<ApiResponse<UserVipInfo>>

    /**
     * 会员套餐列表（只返回上架套餐，按 sort 升序）
     */
    @GET("/service/pay/getVipPackageList")
    suspend fun getVipPackageList(): Response<ApiResponse<List<VipPackage>>>

    /**
     * 创建会员订单（待支付）
     * @param packageId 套餐 ID
     * @return 订单信息（含 orderNo），此时会员状态不变
     */
    @POST("/service/pay/createVipOrder")
    suspend fun createVipOrder(
        @Query("packageId") packageId: Int
    ): Response<ApiResponse<VipOrder>>

    /**
     * 查询当前用户待支付的会员订单（点「我的」页购物车图标时先查）
     * 没有待支付订单时 hasPendingOrder=false，其余订单字段为 null
     */
    @GET("/service/pay/getPendingVipOrder")
    suspend fun getPendingVipOrder(): Response<ApiResponse<VipOrder>>

    /**
     * 取消待支付的会员订单（待支付 -> 已取消；已支付不能取消）
     * @param orderNo 订单号
     */
    @POST("/service/pay/cancelVipOrder")
    suspend fun cancelVipOrder(
        @Query("orderNo") orderNo: String
    ): Response<ApiResponse<VipOrder>>

    /**
     * 支付会员订单（mock 支付，调用即成功并开通/续费会员）
     * @param orderNo 订单号
     */
    @POST("/service/pay/payVipOrder")
    suspend fun payVipOrder(
        @Query("orderNo") orderNo: String
    ): Response<ApiResponse<VipOrder>>

    /**
     * 查询当前用户某首歌的待支付单曲订单（点播放页 VIP 图标时先查）
     * 没有待支付订单时 hasPendingOrder=false，其余订单字段为 null
     */
    @GET("/service/pay/getPendingMusicOrder")
    suspend fun getPendingMusicOrder(
        @Query("musicId") musicId: Long
    ): Response<ApiResponse<MusicOrder>>

    /**
     * 创建单曲订单（待支付）
     * @param musicId 歌曲 ID
     * @return 订单信息（含 orderNo）
     */
    @POST("/service/pay/createMusicOrder")
    suspend fun createMusicOrder(
        @Query("musicId") musicId: Long
    ): Response<ApiResponse<MusicOrder>>

    /**
     * 支付单曲订单（mock 支付，调用即成功并写入已购权益，永久有效）
     * @param orderNo 订单号
     */
    @POST("/service/pay/payMusicOrder")
    suspend fun payMusicOrder(
        @Query("orderNo") orderNo: String
    ): Response<ApiResponse<MusicOrder>>

    /**
     * 播放记录（分页，含播放次数 times）
     */
    @GET("/service/music/getMusicRecord")
    suspend fun getMusicRecord(
        @Query("pageNum") pageNum: Int = 1,
        @Query("pageSize") pageSize: Int = 10
    ): Response<ApiResponse<List<Music>>>

    /**
     * 我关注的歌手（不分页）
     */
    @GET("/service/music/getFavoriteAuthor")
    suspend fun getFavoriteAuthor(): Response<ApiResponse<List<MusicAuthor>>>

    /**
     * 取消关注歌手
     */
    @DELETE("/service/music/deleteFavoriteAuthor/{authorId}")
    suspend fun deleteFavoriteAuthor(@Path("authorId") authorId: Long): Response<ApiResponse<Int>>

    /**
     * 收藏夹列表
     * @param musicId 音乐ID（后端要求 > 0，用于标记 checked）
     */
    @GET("/service/music/getFavoriteDirectory")
    suspend fun getFavoriteDirectory(
        @Query("musicId") musicId: Long
    ): Response<ApiResponse<List<FavoriteDirectory>>>

    /**
     * 创建收藏夹
     */
    @POST("/service/music/insertFavoriteDirectory")
    suspend fun insertFavoriteDirectory(
        @Body request: CreateFavoriteDirectoryRequest
    ): Response<ApiResponse<FavoriteDirectory>>

    /**
     * 一级评论列表（音乐评论）
     */
    @GET("/service/social/getTopCommentList")
    suspend fun getTopCommentList(
        @Query("relationId") relationId: Long,
        @Query("type") type: String,
        @Query("pageNum") pageNum: Int = 1,
        @Query("pageSize") pageSize: Int = 20
    ): Response<ApiResponse<List<Comment>>>

    /**
     * 是否已收藏到收藏夹（data > 0 表示已收藏）
     */
    @GET("/service/music/isMusicFavorite/{musicId}")
    suspend fun isMusicFavorite(@Path("musicId") musicId: Long): Response<ApiResponse<Int>>

    /**
     * 收藏夹里的歌曲列表（分页）
     * @param favoriteId 收藏夹ID
     */
    @GET("/service/music/getMusicListByFavoriteId")
    suspend fun getMusicListByFavoriteId(
        @Query("favoriteId") favoriteId: Long,
        @Query("pageNum") pageNum: Int = 1,
        @Query("pageSize") pageSize: Int = 20
    ): Response<ApiResponse<List<Music>>> // getMusicListByFavoriteId

    /**
     * 添加到收藏夹（先清空该音乐的所有收藏，再按 favoriteIds 批量插入）
     */
    @POST("/service/music/insertMusicFavorite/{musicId}")
    suspend fun insertMusicFavorite(
        @Path("musicId") musicId: Long,
        @Body favoriteIds: List<Long>
    ): Response<ApiResponse<Int>>

    /**
     * 插入播放记录
     * @return data 为插入的播放记录对象，其中 id 用于后续上报播放时长
     */
    @POST("/service/music/insertMusicRecord")
    suspend fun insertMusicRecord(
        @Body request: InsertMusicRecordRequest
    ): Response<ApiResponse<MusicRecord>>

    /**
     * 上报本次播放时长（播完 / 切歌 / 退出 App 时调用，服务端按 max(旧,新) 覆盖式累加）
     */
    @POST("/service/music/updateMusicRecordPlayDuration")
    suspend fun updateMusicRecordPlayDuration(
        @Body request: UpdateMusicRecordDurationRequest
    ): Response<ApiResponse<PlayDurationResult>>

    /**
     * 删除收藏夹
     */
    @DELETE("/service/music/deleteFavoriteDirectory/{directoryId}")
    suspend fun deleteFavoriteDirectory(
        @Path("directoryId") directoryId: Long
    ): Response<ApiResponse<Int>>

    // ==================== 朋友圈 /service/circle ====================

    /**
     * 分页查询朋友圈列表
     * @param type 类型：MUSIC / MOVIE
     */
    @GET("/service/circle/getCircleListByType")
    suspend fun getCircleListByType(
        @Query("type") type: String,
        @Query("pageNum") pageNum: Int = 1,
        @Query("pageSize") pageSize: Int = 10
    ): Response<ApiResponse<List<Circle>>>

    /**
     * 发布朋友圈（分享歌曲到音乐圈）
     */
    @POST("/service/circle/insertCircle")
    suspend fun insertCircle(@Body request: InsertCircleRequest): Response<ApiResponse<Long>>

    // ==================== 社交（评论/点赞） /service/social ====================

    /**
     * 新增评论 / 回复
     * @param request content、parentId、topId、relationId、type
     */
    @POST("/service/social/insertComment")
    suspend fun insertComment(@Body request: InsertCommentRequest): Response<ApiResponse<Comment>>

    /**
     * 点赞（朋友圈 type = MUSIC_CIRCLE）
     */
    @POST("/service/social/saveLike")
    suspend fun saveLike(@Body request: SaveLikeRequest): Response<ApiResponse<CircleLike>>

    /**
     * 取消点赞
     * @param relationId 关联ID（朋友圈ID）
     * @param type 资源类型（MUSIC_CIRCLE）
     */
    @DELETE("/service/social/deleteLike")
    suspend fun deleteLike(
        @Query("relationId") relationId: Long,
        @Query("type") type: String
    ): Response<ApiResponse<Int>>

    // ==================== AI 聊天 /service/chat ====================

    /**
     * 可用模型列表
     * @param companyId 企业ID（后端必传）
     */
    @GET("/service/chat/getModelList")
    suspend fun getAiModelList(
        @Query("companyId") companyId: String
    ): Response<ApiResponse<List<AiModel>>>

    /**
     * 智能体会话列表（GET /service/agent/getChatSessionList，每个 chatId 一条，按最后对话时间倒序分页）
     */
    @GET("/service/agent/getChatSessionList")
    suspend fun getChatSessionList(
        @Query("pageNum") pageNum: Int = 1,
        @Query("pageSize") pageSize: Int = 10
    ): Response<ApiResponse<List<ChatSessionItem>>>

    /**
     * 智能体会话详情（GET /service/agent/getChatHistoryDetail，按时间正序分页）
     * @param chatId 会话 id（会话列表里的 chatId）
     */
    @GET("/service/agent/getChatHistoryDetail")
    suspend fun getChatHistoryDetail(
        @Query("chatId") chatId: String,
        @Query("pageNum") pageNum: Int = 1,
        @Query("pageSize") pageSize: Int = 20
    ): Response<ApiResponse<List<ChatHistoryDetailItem>>>
}
