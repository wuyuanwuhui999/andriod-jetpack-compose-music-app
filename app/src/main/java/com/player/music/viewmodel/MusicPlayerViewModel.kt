package com.player.music.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.player.music.model.Comment
import com.player.music.model.FavoriteDirectory
import com.player.music.model.LoopMode
import com.player.music.model.Music
import com.player.music.model.MusicOrder
import com.player.music.model.VipPurchaseStage
import com.player.music.model.VipPurchaseState
import com.player.music.player.MusicPlayerManager
import com.player.music.repository.MusicRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 音乐播放页 ViewModel
 * 对应 Flutter 端 lib/pages/MusicPlayerPage.dart + PlayerMusicProvider
 */
@HiltViewModel
class MusicPlayerViewModel @Inject constructor(
    private val musicRepository: MusicRepository,
    val player: MusicPlayerManager
) : ViewModel() {

    /** 当前歌曲 */
    val currentMusic: StateFlow<Music?> = player.currentMusic
    val isPlaying: StateFlow<Boolean> = player.isPlaying
    val positionMs: StateFlow<Int> = player.positionMs
    val durationMs: StateFlow<Int> = player.durationMs
    val loopMode: StateFlow<LoopMode> = player.loopMode
    val playlist: StateFlow<List<Music>> = player.playlist

    /** 是否已加入收藏夹（isMusicFavorite 接口） */
    private val _isFavorite = MutableStateFlow(false)
    val isFavorite: StateFlow<Boolean> = _isFavorite.asStateFlow()

    /** 评论 */
    private val _comments = MutableStateFlow<List<Comment>>(emptyList())
    val comments: StateFlow<List<Comment>> = _comments.asStateFlow()

    private val _commentTotal = MutableStateFlow(0)
    val commentTotal: StateFlow<Int> = _commentTotal.asStateFlow()

    /** 收藏夹列表（收藏弹层用） */
    private val _favoriteDirectories = MutableStateFlow<List<FavoriteDirectory>>(emptyList())
    val favoriteDirectories: StateFlow<List<FavoriteDirectory>> = _favoriteDirectories.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    /** 单曲购买弹窗状态（点播放页 VIP 图标后出现） */
    private val _vipPurchase = MutableStateFlow(VipPurchaseState())
    val vipPurchase: StateFlow<VipPurchaseState> = _vipPurchase.asStateFlow()

    /** 当前歌曲 id，用于去重 */
    val currentMusicId: StateFlow<Long?> = player.currentMusic
        .map { it?.id }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    init {
        // 切歌时刷新收藏状态
        // 播放记录 + 播放时长上报都在 MusicPlayerManager 里统一做（它是全局单例，
        // 退出 App 时也能上报；本 ViewModel 只在播放页存活，不适合做这件事）
        viewModelScope.launch {
            player.currentMusic
                .filterNotNull()
                .distinctUntilChangedBy { it.id }
                .collect { music ->
                    refreshFavoriteStatus(music.id)
                }
        }
        // 播放器错误提示
        viewModelScope.launch {
            player.messages.collect { _toastMessage.value = it }
        }
    }

    // ============ 播放控制 ============
    fun togglePlay() = player.togglePlay()

    fun next() = player.next()

    fun prev() = player.prev()

    fun seekTo(positionMs: Int) = player.seekTo(positionMs)

    fun setLoopMode(mode: LoopMode) = player.setLoopMode(mode)

    /** 播放列表点击某首切歌 */
    fun playAt(index: Int) = player.playAt(index)

    /** 从播放列表移除某首 */
    fun removeFromPlaylist(index: Int) = player.removeAt(index)

    /** 清空播放列表 */
    fun clearPlaylist() = player.clearPlaylist()

    // ============ 喜欢（红心） ============
    /**
     * 收藏红心：isLike == 0 时点赞，否则取消
     */
    fun toggleLike() {
        val music = currentMusic.value ?: return
        viewModelScope.launch {
            val result = if (music.isLike == 0) {
                musicRepository.likeMusic(music.id)
            } else {
                musicRepository.unlikeMusic(music.id)
            }
            if (result.isSuccess) {
                val newValue = if (music.isLike == 0) 1 else 0
                player.updateLike(music.id, newValue)
                _toastMessage.value = if (newValue == 1) "已添加到喜欢的歌曲" else "已取消喜欢"
            } else {
                _toastMessage.value = result.exceptionOrNull()?.message ?: "操作失败"
            }
        }
    }

    // ============ 收藏夹 ============
    /**
     * 查询当前歌曲是否已收藏到收藏夹
     */
    fun refreshFavoriteStatus(musicId: Long) {
        viewModelScope.launch {
            val result = musicRepository.isMusicFavorite(musicId)
            _isFavorite.value = (result.getOrNull() ?: 0) > 0
        }
    }

    /**
     * 加载收藏夹列表（带 checked 状态）
     */
    fun loadFavoriteDirectories() {
        val musicId = currentMusic.value?.id ?: return
        viewModelScope.launch {
            val result = musicRepository.getFavoriteDirectories(musicId)
            if (result.isSuccess) {
                _favoriteDirectories.value = result.getOrNull() ?: emptyList()
            } else {
                _toastMessage.value = result.exceptionOrNull()?.message ?: "获取收藏夹失败"
            }
        }
    }

    /**
     * 新建收藏夹，成功后重新加载列表
     */
    fun createFavoriteDirectory(name: String) {
        if (name.isBlank()) {
            _toastMessage.value = "收藏夹名称不能为空"
            return
        }
        viewModelScope.launch {
            val result = musicRepository.createFavoriteDirectory(name.trim())
            if (result.isSuccess) {
                _toastMessage.value = "创建成功"
                loadFavoriteDirectories()
            } else {
                _toastMessage.value = result.exceptionOrNull()?.message ?: "创建收藏夹失败"
            }
        }
    }

    /**
     * 保存收藏夹勾选结果
     */
    fun saveFavoriteDirectories(favoriteIds: List<Long>, onSuccess: () -> Unit) {
        val musicId = currentMusic.value?.id ?: return
        viewModelScope.launch {
            val result = musicRepository.saveMusicFavorite(musicId, favoriteIds)
            if (result.isSuccess) {
                _isFavorite.value = favoriteIds.isNotEmpty()
                _toastMessage.value = "收藏成功"
                onSuccess()
            } else {
                _toastMessage.value = result.exceptionOrNull()?.message ?: "收藏失败"
            }
        }
    }

    // ============ 评论 ============
    fun loadComments() {
        val musicId = currentMusic.value?.id ?: return
        viewModelScope.launch {
            val result = musicRepository.getTopComments(musicId, pageNum = 1, pageSize = 20)
            if (result.isSuccess) {
                val page = result.getOrNull()
                _comments.value = page?.list ?: emptyList()
                _commentTotal.value = page?.total ?: 0
            } else {
                _toastMessage.value = result.exceptionOrNull()?.message ?: "获取评论失败"
            }
        }
    }

    fun sendComment(content: String) {
        if (content.isBlank()) {
            _toastMessage.value = "评论内容不能为空"
            return
        }
        val musicId = currentMusic.value?.id ?: return
        viewModelScope.launch {
            val result = musicRepository.insertMusicComment(musicId, content.trim())
            if (result.isSuccess) {
                _toastMessage.value = "评论成功"
                loadComments()
            } else {
                _toastMessage.value = result.exceptionOrNull()?.message ?: "评论失败"
            }
        }
    }

    // ============ 单曲购买（播放页 VIP 图标） ============

    /**
     * 点击播放页 VIP 图标：
     * 先查有没有待支付订单 → 有就直接展示订单信息（「立即付款」）；没有就展示「购买该歌曲 + 价格 + 歌曲名」（「确定」）
     */
    fun onVipIconClick() {
        val music = player.currentMusic.value ?: return
        // 只有 needVip=1 且当前既不是有效会员也不是已购单曲时才可点
        if ((music.needVip ?: 0) != 1) return
        if (music.isVip == true || music.isPurchased == true) return
        if (_vipPurchase.value.loading) return

        viewModelScope.launch {
            _vipPurchase.value = VipPurchaseState(
                visible = true,
                stage = VipPurchaseStage.NEW_ORDER,
                music = music,
                loading = true
            )
            val result = musicRepository.getPendingMusicOrder(music.id)
            if (result.isFailure) {
                _vipPurchase.value = VipPurchaseState()
                _toastMessage.value = result.exceptionOrNull()?.message ?: "查询待支付订单失败"
                return@launch
            }
            val order = result.getOrNull()
            _vipPurchase.value = if (order?.hasPendingOrder == true) {
                VipPurchaseState(
                    visible = true,
                    stage = VipPurchaseStage.ORDER_EXISTS,
                    order = order,
                    music = music
                )
            } else {
                VipPurchaseState(
                    visible = true,
                    stage = VipPurchaseStage.NEW_ORDER,
                    music = music
                )
            }
        }
    }

    /**
     * 弹窗「确定 / 立即付款」按钮：
     * 新订单阶段 → createMusicOrder 下单，成功后按钮变「立即付款」；
     * 有待支付订单 / 已下单阶段 → payMusicOrder 支付
     */
    fun onVipDialogConfirm() {
        val state = _vipPurchase.value
        if (state.loading) return
        when (state.stage) {
            VipPurchaseStage.NEW_ORDER -> createMusicOrder()
            VipPurchaseStage.ORDER_EXISTS, VipPurchaseStage.PAY_READY -> payMusicOrder()
        }
    }

    /** 下单（createMusicOrder）*/
    private fun createMusicOrder() {
        val music = _vipPurchase.value.music ?: return
        viewModelScope.launch {
            _vipPurchase.value = _vipPurchase.value.copy(loading = true)
            val result = musicRepository.createMusicOrder(music.id)
            if (result.isSuccess) {
                _vipPurchase.value = _vipPurchase.value.copy(
                    stage = VipPurchaseStage.PAY_READY,
                    order = result.getOrNull(),
                    loading = false
                )
            } else {
                _vipPurchase.value = _vipPurchase.value.copy(loading = false)
                _toastMessage.value = result.exceptionOrNull()?.message ?: "创建订单失败"
            }
        }
    }

    /** 支付（payMusicOrder，mock）：成功后再拉一次详情 → 图标变已购、播放完整版 */
    private fun payMusicOrder() {
        val orderNo = _vipPurchase.value.order?.orderNo
        if (orderNo.isNullOrBlank()) {
            _toastMessage.value = "订单号为空，无法支付"
            return
        }
        viewModelScope.launch {
            _vipPurchase.value = _vipPurchase.value.copy(loading = true)
            val result = musicRepository.payMusicOrder(orderNo)
            if (result.isSuccess) {
                _vipPurchase.value = VipPurchaseState()
                _toastMessage.value = result.getOrNull()?.let { "支付成功，已购买该单曲" } ?: "支付成功"
                // 重新拉详情：isPurchased 变 true、localPlayUrl 下发完整地址 → 图标变 icon_vip_active 并播放完整歌曲
                player.reloadCurrentDetail()
            } else {
                _vipPurchase.value = _vipPurchase.value.copy(loading = false)
                _toastMessage.value = result.exceptionOrNull()?.message ?: "支付失败"
            }
        }
    }

    /** 关闭单曲购买弹窗 */
    fun dismissVipDialog() {
        _vipPurchase.value = VipPurchaseState()
    }

    fun clearToast() {
        _toastMessage.value = null
    }
}
