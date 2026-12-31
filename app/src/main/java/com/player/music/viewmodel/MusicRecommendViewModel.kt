package com.player.music.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.player.music.model.Music
import com.player.music.player.MusicPlayerManager
import com.player.music.repository.MusicRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 推荐页 ViewModel
 * 对应 Flutter 端 lib/pages/MusicRecommentPage.dart：
 * 调 getRecommendMusic（按播放热度分页）展示推荐歌曲，支持上拉分页、点赞/取消点赞
 */
@HiltViewModel
class MusicRecommendViewModel @Inject constructor(
    private val musicRepository: MusicRepository,
    val player: MusicPlayerManager
) : ViewModel() {

    companion object {
        /** 每页条数（首屏与上拉加载保持同一页大小，服务端按 pageNum/pageSize 分页） */
        private const val PAGE_SIZE = 20
    }

    // 推荐歌曲列表
    private val _musicList = MutableStateFlow<List<Music>>(emptyList())
    val musicList: StateFlow<List<Music>> = _musicList.asStateFlow()

    // 总条数
    private val _total = MutableStateFlow(0)
    val total: StateFlow<Int> = _total.asStateFlow()

    // 首屏加载中
    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    // 上拉加载中
    private val _isLoadingMore = MutableStateFlow(false)
    val isLoadingMore: StateFlow<Boolean> = _isLoadingMore.asStateFlow()

    // 是否已加载完全部数据
    private val _reachedEnd = MutableStateFlow(false)
    val reachedEnd: StateFlow<Boolean> = _reachedEnd.asStateFlow()

    // 统一 Toast 提示
    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    // 首屏加载失败原因（空态页面直接显示，方便定位问题）
    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    /** 当前已加载到第几页 */
    private var pageNum = 0

    init {
        loadInitialData()
    }

    /**
     * 首屏加载：拉取推荐音乐第一页
     */
    fun loadInitialData() {
        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            val result = musicRepository.getMusicPageByRecommend(
                pageNum = 1,
                pageSize = PAGE_SIZE
            )
            if (result.isSuccess) {
                val page = result.getOrNull()
                _musicList.value = page?.list ?: emptyList()
                _total.value = page?.total ?: 0
                pageNum = 1
                _reachedEnd.value = _total.value > 0 && _musicList.value.size >= _total.value
            } else {
                val message = result.exceptionOrNull()?.message ?: "获取推荐歌曲失败"
                _errorMessage.value = message
                _toastMessage.value = message
            }
            _isLoading.value = false
        }
    }

    /**
     * 上拉加载下一页
     */
    fun loadMore() {
        if (_isLoadingMore.value || _isLoading.value || _reachedEnd.value) return
        if (_total.value > 0 && _musicList.value.size >= _total.value) {
            _reachedEnd.value = true
            return
        }

        viewModelScope.launch {
            _isLoadingMore.value = true
            val nextPage = pageNum + 1
            val result = musicRepository.getMusicPageByRecommend(
                pageNum = nextPage,
                pageSize = PAGE_SIZE
            )
            if (result.isSuccess) {
                val page = result.getOrNull()
                val existIds = _musicList.value.map { it.id }.toSet()
                val newSongs = (page?.list ?: emptyList()).filterNot { existIds.contains(it.id) }
                if (newSongs.isEmpty()) {
                    _reachedEnd.value = true
                } else {
                    _musicList.value = _musicList.value + newSongs
                    pageNum = nextPage
                    val total = page?.total ?: 0
                    if (total > 0) _total.value = total
                    _reachedEnd.value = _total.value > 0 && _musicList.value.size >= _total.value
                }
            } else {
                _toastMessage.value = result.exceptionOrNull()?.message ?: "加载更多失败"
            }
            _isLoadingMore.value = false
        }
    }

    /**
     * 点赞 / 取消点赞：先本地切换保证交互即时，接口失败再回滚并提示
     * @param music 当前操作的歌曲
     */
    fun toggleLike(music: Music) {
        val targetLike = if (music.isLike == 1) 0 else 1
        updateLikeState(music.id, targetLike)

        viewModelScope.launch {
            val result = if (targetLike == 1) {
                musicRepository.likeMusic(music.id)
            } else {
                musicRepository.unlikeMusic(music.id)
            }
            val rows = result.getOrNull() ?: 0
            if (result.isFailure || rows <= 0) {
                updateLikeState(music.id, music.isLike)
                _toastMessage.value = result.exceptionOrNull()?.message
                    ?: if (targetLike == 1) "点赞失败" else "取消点赞失败"
            }
        }
    }

    /**
     * 更新列表中某首歌的点赞状态
     */
    private fun updateLikeState(musicId: Long, isLike: Int) {
        _musicList.value = _musicList.value.map { item ->
            if (item.id == musicId) item.copy(isLike = isLike) else item
        }
    }

    /**
     * 播放列表第 index 首（点击歌曲行时调用）
     */
    fun play(index: Int) {
        player.playList(_musicList.value, index)
    }

    fun clearToast() {
        _toastMessage.value = null
    }
}
