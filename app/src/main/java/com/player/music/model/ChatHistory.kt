package com.player.music.model

import com.google.gson.annotations.SerializedName

/**
 * 一条聊天历史（/service/chat/getChatHistory）
 */
data class ChatHistoryItem(
    @SerializedName("id") val id: Long = 0,
    @SerializedName("chatId") val chatId: String = "",
    @SerializedName("modelName") val modelName: String? = null,
    @SerializedName("prompt") val prompt: String? = null,
    @SerializedName("thinkContent") val thinkContent: String? = null,
    @SerializedName("responseContent") val responseContent: String? = null,
    @SerializedName("createTime") val createTime: String? = null
)

/**
 * 聊天历史分页结果（旧接口，已不再使用，保留类型兼容）
 */
data class ChatHistoryResult(
    val list: List<ChatHistoryItem> = emptyList(),
    val total: Int = 0
)

/**
 * 会话列表条目（GET /service/agent/getChatSessionList，每个 chatId 一条）
 */
data class ChatSessionItem(
    /** 会话 id：点击会话后用它拉会话详情，也作为后续对话的 chatId */
    @SerializedName("chatId") val chatId: String = "",
    /** 会话标题 = 首条提问（超 20 字截断），无提问时为「新会话」 */
    @SerializedName("title") val title: String? = null,
    /** 最后一轮提问 */
    @SerializedName("lastPrompt") val lastPrompt: String? = null,
    /** 最后对话时间 yyyy-MM-dd HH:mm:ss */
    @SerializedName("lastTime") val lastTime: String? = null,
    /** 轮次数 */
    @SerializedName("turnCount") val turnCount: Int = 0
)

/**
 * 会话列表分页结果
 */
data class ChatSessionListResult(
    val list: List<ChatSessionItem> = emptyList(),
    /** 会话数（COUNT(DISTINCT chat_id)） */
    val total: Int = 0
)

/**
 * 会话详情条目（GET /service/agent/getChatHistoryDetail，按时间正序）
 */
data class ChatHistoryDetailItem(
    @SerializedName("id") val id: Long = 0,
    @SerializedName("userId") val userId: String? = null,
    @SerializedName("files") val files: String? = null,
    @SerializedName("chatId") val chatId: String = "",
    /** 该轮提问 */
    @SerializedName("prompt") val prompt: String? = null,
    /** 该轮回复（可能含 <think> 与 <music> 标签） */
    @SerializedName("content") val content: String? = null,
    @SerializedName("modelId") val modelId: String? = null,
    @SerializedName("createTime") val createTime: String? = null
)

/**
 * 会话详情分页结果
 */
data class ChatHistoryDetailResult(
    val list: List<ChatHistoryDetailItem> = emptyList(),
    val total: Int = 0
)

/**
 * 会话记录按「时间分组 → 会话」两级结构（对应 uni-app 端 ChatStructure）
 */
data class ChatSession(
    val chatId: String,
    /** 会话标题：取会话第一条提问 */
    val title: String,
    val timeAgo: String,
    val items: List<ChatHistoryItem>
)

data class ChatHistoryGroup(
    val timeAgo: String,
    val sessions: List<ChatSession>
)
