package com.player.music.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.player.music.model.AiModel
import com.player.music.model.ChatHistoryDetailItem
import com.player.music.model.ChatHistoryGroup
import com.player.music.model.ChatSessionItem
import com.player.music.model.ChatHistoryResult
import com.player.music.model.ChatMessage
import com.player.music.model.ChatRole
import com.player.music.model.ChatSession
import com.player.music.model.ChatSessionListResult
import com.player.music.model.Music
import com.player.music.player.MusicPlayerManager
import com.player.music.config.ChatConfig
import com.player.music.repository.ChatRepository
import com.player.music.local.DataStoreManager
import com.player.music.utils.ChatContentParser
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import okhttp3.Call
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import javax.inject.Inject

/**
 * AI 聊天页 ViewModel
 * 对应 Flutter 端 lib/pages/ChatPage.dart + uni-app 端 pages/ChatPage.vue：
 * 智能体 HTTP 流式对话（POST /service/agent/chat，深度思考 <think> 分流）、切换模型、切换语言、新建会话、
 * 会话记录（按时间分组、分页、点击进入）、AI 回复里的 <music> 歌单卡片播放
 */
@HiltViewModel
class ChatViewModel @Inject constructor(
    private val chatRepository: ChatRepository,
    private val dataStoreManager: DataStoreManager,
    val player: MusicPlayerManager
) : ViewModel() {

    companion object {
        const val GREETING = "你好，我是智能音乐助手小吴同学，请问有什么可以帮助您？"

        /** 会话详情最多翻多少页（防止 total 异常时死循环） */
        private const val MAX_DETAIL_PAGES = 20
    }

    // ============ 对话 ============

    private val _messages = MutableStateFlow(
        listOf(ChatMessage(role = ChatRole.AI, responseContent = GREETING))
    )
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    private val _input = MutableStateFlow("")
    val input: StateFlow<String> = _input.asStateFlow()

    /** 正在等待/接收回复（输入框右侧显示"发送中"，且禁止重复发送） */
    private val _thinking = MutableStateFlow(false)
    val thinking: StateFlow<Boolean> = _thinking.asStateFlow()

    /** 深度思考开关 */
    private val _showThink = MutableStateFlow(false)
    val showThink: StateFlow<Boolean> = _showThink.asStateFlow()

    /** 回复语言：zh / en */
    private val _language = MutableStateFlow("zh")
    val language: StateFlow<String> = _language.asStateFlow()

    // ============ 模型 ============

    private val _models = MutableStateFlow<List<AiModel>>(emptyList())
    val models: StateFlow<List<AiModel>> = _models.asStateFlow()

    private val _activeModelIndex = MutableStateFlow(0)
    val activeModelIndex: StateFlow<Int> = _activeModelIndex.asStateFlow()

    private val _userAvatar = MutableStateFlow<String?>(null)
    val userAvatar: StateFlow<String?> = _userAvatar.asStateFlow()

    // ============ 会话记录 ============

    private val _historyGroups = MutableStateFlow<List<ChatHistoryGroup>>(emptyList())
    val historyGroups: StateFlow<List<ChatHistoryGroup>> = _historyGroups.asStateFlow()

    private val _showHistory = MutableStateFlow(false)
    val showHistory: StateFlow<Boolean> = _showHistory.asStateFlow()

    private val _historyLoading = MutableStateFlow(false)
    val historyLoading: StateFlow<Boolean> = _historyLoading.asStateFlow()

    /** 正在加载某个会话的详情（点会话记录条目后） */
    private val _sessionLoading = MutableStateFlow(false)
    val sessionLoading: StateFlow<Boolean> = _sessionLoading.asStateFlow()

    private val _historyHasMore = MutableStateFlow(false)
    val historyHasMore: StateFlow<Boolean> = _historyHasMore.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    // ============ 内部状态 ============

    private var chatCall: Call? = null
    private val streamBuffer = StringBuilder()
    private var pendingPrompt: String = ""
    private var chatId: String = ""
    private var historyPage = 1
    private var historyTotal = 0

    /** 已累积的会话列表（分页合并后重新分组） */
    private val historySessions = mutableListOf<ChatSessionItem>()

    init {
        loadModels()
        loadUserAvatar()
    }

    private fun loadModels() {
        viewModelScope.launch {
            val result = chatRepository.getModelList()
            if (result.isSuccess) {
                _models.value = result.getOrNull() ?: emptyList()
                _activeModelIndex.value = 0
            } else {
                _toastMessage.value = result.exceptionOrNull()?.message ?: "获取模型列表失败"
            }
        }
    }

    private fun loadUserAvatar() {
        viewModelScope.launch {
            _userAvatar.value = dataStoreManager.getUser().firstOrNull()?.avatar
        }
    }

    // ============ 输入 / 开关 ============

    fun onInputChange(value: String) {
        _input.value = value
    }

    fun clearInput() {
        _input.value = ""
    }

    fun toggleThink() {
        _showThink.value = !_showThink.value
    }

    fun toggleLanguage() {
        _language.value = if (_language.value == "zh") "en" else "zh"
    }

    fun selectModel(index: Int) {
        if (index in _models.value.indices) _activeModelIndex.value = index
    }

    /** 新建会话：清空对话、换新的 chatId */
    fun newChat() {
        closeConnection()
        chatId = ""
        streamBuffer.setLength(0)
        _thinking.value = false
        _input.value = ""
        _messages.value = listOf(ChatMessage(role = ChatRole.AI, responseContent = GREETING))
    }

    // ============ 发送 ============

    fun send() {
        val prompt = _input.value.trim()
        if (prompt.isEmpty()) {
            _toastMessage.value = "请输入聊天内容"
            return
        }
        if (_thinking.value) return
        val model = _models.value.getOrNull(_activeModelIndex.value)
        if (model == null) {
            _toastMessage.value = "模型列表加载中，请稍候"
            return
        }
        if (chatId.isBlank()) chatId = UUID.randomUUID().toString().replace("-", "")

        pendingPrompt = prompt
        streamBuffer.setLength(0)
        _messages.value = _messages.value +
            ChatMessage(role = ChatRole.USER, text = prompt) +
            ChatMessage(role = ChatRole.AI, streaming = true)
        _input.value = ""
        _thinking.value = true

        viewModelScope.launch {
            val token = dataStoreManager.getToken().firstOrNull()
            if (token.isNullOrBlank()) {
                _thinking.value = false
                _toastMessage.value = "登录状态已失效，请重新登录"
                return@launch
            }
            // 每次提问发起一次 HTTP 流式请求（POST /service/agent/chat）
            closeConnection()
            val modelId = _models.value.getOrNull(_activeModelIndex.value)?.id ?: ""
            chatCall = chatRepository.chatStream(
                token = token,
                prompt = pendingPrompt,
                chatId = chatId,
                modelId = modelId,
                showThink = _showThink.value,
                onChunk = { chunk -> onStreamChunk(chunk) },
                onCompleted = { finishStream() },
                onError = { message -> onStreamError(message) }
            )
        }
    }

    /**
     * 收到一段流式文本：拼进缓冲后判断是否出现了结束标记 [completed]
     * （标记可能被拆到多个 chunk 里，所以要按整体缓冲判断），并分流 <think> 内容
     */
    private fun onStreamChunk(chunk: String) {
        if (chunk.isEmpty()) return
        streamBuffer.append(chunk)
        val text = streamBuffer.toString()
        val completedIndex = text.indexOf(ChatConfig.COMPLETED_MARKER)
        if (completedIndex >= 0) {
            // 找到结束标记：去掉标记与后面的内容，落最后一段并结束
            val content = text.substring(0, completedIndex)
            streamBuffer.setLength(0)
            streamBuffer.append(content)
            val (think, response) = ChatContentParser.splitThink(content)
            updateLastAiMessage(thinkContent = think, responseContent = response)
            finishStream()
            return
        }
        val (think, response) = ChatContentParser.splitThink(text)
        updateLastAiMessage(thinkContent = think, responseContent = response)
        _thinking.value = false
    }

    private fun onStreamError(message: String) {
        _thinking.value = false
        updateLastAiMessage(streaming = false)
        _toastMessage.value = "连接错误：$message"
    }

    private fun updateLastAiMessage(
        thinkContent: String? = null,
        responseContent: String? = null,
        streaming: Boolean? = null
    ) {
        val list = _messages.value
        val index = list.indexOfLast { it.role == ChatRole.AI }
        if (index < 0) return
        val old = list[index]
        val updated = old.copy(
            thinkContent = thinkContent ?: old.thinkContent,
            responseContent = responseContent ?: old.responseContent,
            streaming = streaming ?: old.streaming
        )
        _messages.value = list.toMutableList().also { it[index] = updated }
    }

    private fun finishStream() {
        _thinking.value = false
        updateLastAiMessage(streaming = false)
        closeConnection()
    }

    private fun closeConnection() {
        runCatching { chatCall?.cancel() }
        chatCall = null
    }

    // ============ 会话记录 ============

    fun openHistory() {
        _showHistory.value = true
        historyPage = 1
        loadHistory(reset = true)
    }

    fun closeHistory() {
        _showHistory.value = false
    }

    /** 会话记录上拉加载下一页 */
    fun loadMoreHistory() {
        if (_historyLoading.value || !_historyHasMore.value) return
        loadHistory(reset = false)
    }

    private fun loadHistory(reset: Boolean) {
        if (reset) {
            historySessions.clear()
            historyPage = 1
            _historyGroups.value = emptyList()
        }
        _historyLoading.value = true
        viewModelScope.launch {
            val result = chatRepository.getChatSessionList(historyPage, ChatConfig.PAGE_SIZE)
            if (result.isSuccess) {
                val page = result.getOrNull() ?: ChatSessionListResult()
                historyTotal = page.total
                val existIds = historySessions.map { it.chatId }.toSet()
                // 按 chatId 去重后合并（后端已按最后对话时间倒序返回）
                historySessions.addAll(page.list.filterNot { it.chatId in existIds })
                _historyGroups.value = groupSessions(historySessions)
                _historyHasMore.value = historySessions.size < historyTotal
                historyPage += 1
            } else {
                _toastMessage.value = result.exceptionOrNull()?.message ?: "获取会话列表失败"
            }
            _historyLoading.value = false
        }
    }

    /**
     * 会话列表 → 按时间分组（时间文案取该会话最后对话时间）
     */
    private fun groupSessions(sessions: List<ChatSessionItem>): List<ChatHistoryGroup> {
        val groups = LinkedHashMap<String, MutableList<ChatSession>>()
        sessions.forEach { item ->
            val timeAgo = formatTimeAgo(item.lastTime)
            val title = item.title?.takeIf { it.isNotBlank() } ?: "(无标题会话)"
            groups.getOrPut(timeAgo) { mutableListOf() }
                .add(ChatSession(chatId = item.chatId, title = title, timeAgo = timeAgo, items = emptyList()))
        }
        return groups.map { (timeAgo, list) -> ChatHistoryGroup(timeAgo, list) }
    }

    /**
     * 打开某个历史会话：调 getChatHistoryDetail 拉该会话的多轮对话并填到聊天框
     * 先拉第一页立刻展示（与 Swift 端一致），剩余页再依次补齐，避免会话很长时一直空白
     */
    fun openSession(session: ChatSession) {
        closeConnection()
        chatId = session.chatId
        streamBuffer.setLength(0)
        _thinking.value = false
        _showHistory.value = false
        _sessionLoading.value = true
        viewModelScope.launch {
            val firstResult = chatRepository.getChatHistoryDetail(
                chatId = session.chatId,
                pageNum = 1,
                pageSize = ChatConfig.DETAIL_PAGE_SIZE
            )
            if (firstResult.isFailure) {
                _sessionLoading.value = false
                _toastMessage.value = firstResult.exceptionOrNull()?.message ?: "获取会话详情失败"
                return@launch
            }
            val firstPage = firstResult.getOrNull()
            val detailItems = mutableListOf<ChatHistoryDetailItem>()
            firstPage?.list?.let { detailItems.addAll(it) }
            var total = firstPage?.total ?: 0
            _messages.value = buildSessionMessages(detailItems)
            _sessionLoading.value = false
            if (detailItems.isEmpty()) {
                _toastMessage.value = "该会话暂无聊天记录"
                return@launch
            }

            // 按时间正序分页，把剩下的页补齐（带页数上限保护）
            var page = 2
            while (detailItems.size < total && page <= MAX_DETAIL_PAGES) {
                val result = chatRepository.getChatHistoryDetail(
                    chatId = session.chatId,
                    pageNum = page,
                    pageSize = ChatConfig.DETAIL_PAGE_SIZE
                )
                val detail = result.getOrNull() ?: break
                if (detail.list.isEmpty()) break
                detailItems.addAll(detail.list)
                total = detail.total
                _messages.value = buildSessionMessages(detailItems)
                page += 1
            }
        }
    }

    /**
     * 会话详情的多轮记录 → 聊天气泡（用户提问 + AI 回复）
     * 详情里的 content 可能带 <think> 与 <music> 标签，拆出思考部分后正文交给气泡渲染
     */
    private fun buildSessionMessages(items: List<ChatHistoryDetailItem>): List<ChatMessage> {
        val list = mutableListOf<ChatMessage>()
        items.forEach { item ->
            if (!item.prompt.isNullOrBlank()) {
                list.add(ChatMessage(role = ChatRole.USER, text = item.prompt ?: ""))
            }
            val (think, content) = ChatContentParser.splitThink(item.content ?: "")
            list.add(
                ChatMessage(
                    role = ChatRole.AI,
                    thinkContent = think,
                    responseContent = content
                )
            )
        }
        return if (list.isEmpty()) {
            listOf(ChatMessage(role = ChatRole.AI, responseContent = GREETING))
        } else {
            list
        }
    }

    // ============ 播放 AI 推荐的歌曲 ============

    fun playMusic(list: List<Music>, index: Int) {
        if (list.isEmpty()) return
        player.playList(list, index.coerceIn(0, list.lastIndex))
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    /** 相对时间：刚刚 / x分钟前 / x小时前 / x天前 / x个月前 / x年前 */
    private fun formatTimeAgo(createTime: String?): String {
        if (createTime.isNullOrBlank()) return "较早"
        val format = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.CHINA)
        val time = runCatching { format.parse(createTime)?.time }.getOrNull() ?: return "较早"
        val diff = System.currentTimeMillis() - time
        if (diff < 0) return "刚刚"
        val minutes = diff / 60_000
        val hours = minutes / 60
        val days = hours / 24
        return when {
            minutes < 1 -> "刚刚"
            minutes < 60 -> "${minutes}分钟前"
            hours < 24 -> "${hours}小时前"
            days < 30 -> "${days}天前"
            days < 365 -> "${days / 30}个月前"
            else -> "${days / 365}年前"
        }
    }

    override fun onCleared() {
        super.onCleared()
        closeConnection()
    }
}
