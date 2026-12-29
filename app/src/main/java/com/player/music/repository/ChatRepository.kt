package com.player.music.repository

import com.player.music.config.ChatConfig
import com.player.music.config.Config
import com.player.music.model.AiModel
import com.player.music.model.ChatHistoryDetailResult
import com.player.music.model.ChatSessionListResult
import com.player.music.network.ApiService
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit
import javax.inject.Inject

/**
 * AI 聊天仓库：模型列表、聊天历史、智能体 HTTP 流式对话
 */
class ChatRepository @Inject constructor(
    private val apiService: ApiService,
    private val okHttpClient: OkHttpClient
) {

    /** 可用模型列表 */
    suspend fun getModelList(): Result<List<AiModel>> {
        return try {
            val response = apiService.getAiModelList(ChatConfig.COMPANY_ID)
            val body = response.body()
            if (response.isSuccessful && body?.status == "SUCCESS") {
                Result.success(body.data ?: emptyList())
            } else {
                Result.failure(Exception(body?.msg ?: "获取模型列表失败"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * 智能体会话列表（每个 chatId 一条，分页；total 为会话数）
     */
    suspend fun getChatSessionList(
        pageNum: Int,
        pageSize: Int = ChatConfig.PAGE_SIZE
    ): Result<ChatSessionListResult> {
        return try {
            val response = apiService.getChatSessionList(pageNum, pageSize)
            val body = response.body()
            if (response.isSuccessful && body?.status == "SUCCESS") {
                Result.success(
                    ChatSessionListResult(
                        list = body.data ?: emptyList(),
                        total = body.total ?: 0
                    )
                )
            } else {
                Result.failure(Exception(body?.msg ?: "获取会话列表失败"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * 某个会话的多轮对话详情（按时间正序分页）
     * @param chatId 会话 id
     */
    suspend fun getChatHistoryDetail(
        chatId: String,
        pageNum: Int = 1,
        pageSize: Int = ChatConfig.DETAIL_PAGE_SIZE
    ): Result<ChatHistoryDetailResult> {
        return try {
            val response = apiService.getChatHistoryDetail(chatId, pageNum, pageSize)
            val body = response.body()
            if (response.isSuccessful && body?.status == "SUCCESS") {
                Result.success(
                    ChatHistoryDetailResult(
                        list = body.data ?: emptyList(),
                        total = body.total ?: 0
                    )
                )
            } else {
                Result.failure(Exception(body?.msg ?: "获取会话详情失败"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * 智能体 HTTP 流式对话（POST /service/agent/chat）
     *
     * 入参与原 WebSocket 接口一致：prompt / chatId / modelId / showThink / tenant_id；
     * 响应是 text/plain 流式文本，各段文本通过 [onChunk] 依次回调，结尾带 [completed] 结束标记
     * （标记可能被拆到多个 chunk 里，由调用方拼好后判断），流结束回调 [onCompleted]。
     *
     * @return Call，可用于取消本次请求
     */
    fun chatStream(
        token: String,
        prompt: String,
        chatId: String,
        modelId: String,
        showThink: Boolean,
        onChunk: (String) -> Unit,
        onCompleted: () -> Unit,
        onError: (String) -> Unit
    ): Call {
        val payload = JSONObject().apply {
            put("prompt", prompt)
            put("chatId", chatId)
            put("modelId", modelId)
            put("showThink", showThink)
            put("tenant_id", ChatConfig.TENANT_ID)
        }
        val request = Request.Builder()
            .url("${Config.BASE_URL}${ChatConfig.AGENT_CHAT_PATH}")
            // 网关按 Authorization 解析用户身份并注入 X-User-Id
            .header("Authorization", "Bearer $token")
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        // 流式响应随时可能停顿较久（大模型思考），单独放宽读超时，其它配置沿用全局 client
        val client = okHttpClient.newBuilder()
            .readTimeout(STREAM_READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .build()

        val call = client.newCall(request)
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (!call.isCanceled()) onError(e.message ?: "网络异常")
            }

            override fun onResponse(call: Call, response: Response) {
                response.use { resp ->
                    if (!resp.isSuccessful) {
                        onError("请求失败（HTTP ${resp.code}）")
                        return
                    }
                    val body = resp.body
                    if (body == null) {
                        onError("响应内容为空")
                        return
                    }
                    try {
                        // charStream 按字符读取，天然处理跨 chunk 的 UTF-8 多字节字符
                        body.charStream().use { reader ->
                            val buffer = CharArray(1024)
                            while (true) {
                                val read = reader.read(buffer)
                                if (read <= 0) break
                                onChunk(String(buffer, 0, read))
                            }
                        }
                        onCompleted()
                    } catch (e: Exception) {
                        if (!call.isCanceled()) onError(e.message ?: "读取响应失败")
                    }
                }
            }
        })
        return call
    }

    companion object {
        /** 流式响应读取超时（秒） */
        private const val STREAM_READ_TIMEOUT_SECONDS = 300L

        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
