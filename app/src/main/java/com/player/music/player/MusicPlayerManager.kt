package com.player.music.player

import android.media.MediaPlayer
import android.os.SystemClock
import com.player.music.model.LoopMode
import com.player.music.model.Music
import com.player.music.repository.MusicRepository
import com.player.music.utils.CommonUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.random.Random

/**
 * 全局音乐播放管理器（对应 Flutter 端 PlayerMusicProvider）
 *
 * 使用系统 MediaPlayer，不引入额外依赖；通过 StateFlow 把播放状态暴露给
 * 播放页和首页的迷你播放器。
 */
@Singleton
class MusicPlayerManager @Inject constructor(
    private val musicRepository: MusicRepository
) {

    companion object {
        /** ticker 单次累计时长的最大间隔（毫秒），防止卡顿/休眠后一次性累加过多 */
        private const val MAX_TICK_GAP_MS = 2000L

        /** 单曲循环回绕判定：上一帧位于最后 1.5 秒、当前帧位于最前 1.5 秒，视为开始新的一轮 */
        private const val LOOP_END_THRESHOLD_MS = 1500
        private const val LOOP_START_THRESHOLD_MS = 1500
    }

    private var mediaPlayer: MediaPlayer? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var tickerJob: Job? = null

    private val _currentMusic = MutableStateFlow<Music?>(null)
    /** 当前播放的歌曲 */
    val currentMusic: StateFlow<Music?> = _currentMusic.asStateFlow()

    private val _playlist = MutableStateFlow<List<Music>>(emptyList())
    /** 当前播放列表 */
    val playlist: StateFlow<List<Music>> = _playlist.asStateFlow()

    private val _playIndex = MutableStateFlow(0)
    val playIndex: StateFlow<Int> = _playIndex.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _positionMs = MutableStateFlow(0)
    /** 当前播放进度（毫秒） */
    val positionMs: StateFlow<Int> = _positionMs.asStateFlow()

    private val _durationMs = MutableStateFlow(0)
    /** 总时长（毫秒） */
    val durationMs: StateFlow<Int> = _durationMs.asStateFlow()

    private val _loopMode = MutableStateFlow(LoopMode.ORDER)
    val loopMode: StateFlow<LoopMode> = _loopMode.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    /** 错误提示（页面收集后 Toast） */
    val messages = _messages.asSharedFlow()

    // ============ 播放记录 / 播放时长上报 ============
    /** 本次播放对应的 music_record.id（insertMusicRecord 返回的 data.id） */
    private var currentRecordId: Long? = null
    /** 本次已累计的实际播放时长（毫秒，只累计真正在播的时间，不含暂停） */
    private var playedMs = 0L
    /** 上一次上报的秒数，避免重复上报同一个值 */
    private var lastReportedSeconds = 0
    /** ticker 上一次累计播放时长的时间点 */
    private var lastTickAtMs = 0L
    /** 播放序号：快速切歌时用来丢弃过期的异步结果 */
    private var playToken = 0

    /** ticker 上一次采样到的播放位置（毫秒），用于识别单曲循环的回绕 */
    private var lastTickerPositionMs = 0

    /** 正在请求歌曲详情（避免详情回来前重复触发播放/暂停） */
    private var isLoadingDetail = false

    /** 取详情/播放的协程，切歌时取消上一个 */
    private var playJob: Job? = null

    /** 连续跳过（无时长）的歌曲数量，全部跳过时停止，避免死循环 */
    private var skipCount = 0

    /**
     * 播放一批歌曲（列表页点击某一首时调用）
     * @param list 播放列表
     * @param index 点击的歌曲在列表中的下标
     */
    fun playList(list: List<Music>, index: Int) {
        if (list.isEmpty()) return
        _playlist.value = list
        playAt(index.coerceIn(0, list.size - 1))
    }

    /**
     * 播放列表中的第 index 首
     *
     * 列表接口不返回播放地址（localPlayUrl / playUrl 为空），所以播放前先调 getMusicDetail：
     * - 用详情返回的 localPlayUrl 作为播放地址（会员歌曲对非会员下发的是试听地址，带 isPreview = true）
     * - 用详情返回的 duration（秒）作为总时长，不再从音频文件读时长
     * - duration 为空（<= 0）的歌曲直接跳过，播放下一首
     */
    fun playAt(index: Int, autoPlay: Boolean = true) {
        val list = _playlist.value
        if (index !in list.indices) return

        // 切歌：先把上一首的播放时长上报掉
        finishRecord()

        val music = list[index]
        _playIndex.value = index
        _currentMusic.value = music
        _positionMs.value = 0
        _durationMs.value = 0
        lastTickerPositionMs = 0
        isLoadingDetail = true

        // 切歌时取消上一次还没回来的详情请求
        playJob?.cancel()
        val token = ++playToken
        playJob = scope.launch {
            val detail = musicRepository.getMusicDetail(music.id).getOrNull()
            if (detail == null) {
                isLoadingDetail = false
                _isPlaying.value = false
                _messages.tryEmit("获取歌曲详情失败，无法播放")
                return@launch
            }

            val durationSec = detail.duration ?: 0
            if (durationSec <= 0) {
                // 没有时长信息 → 跳过这首
                isLoadingDetail = false
                skipToNext(index)
                return@launch
            }

            // 播放地址优先级：
            // 1) localPlayUrl：完整地址（免费歌，或会员听会员歌）
            // 2) localPreviewUrl：试听地址 —— localPlayUrl 为空说明这首要会员、当前用户不是会员
            // 3) playUrl：兜底
            val fullUrl = CommonUtils.formatImageUrl(detail.localPlayUrl)
            val previewUrl = CommonUtils.formatImageUrl(detail.localPreviewUrl)
            val usePreviewUrl = fullUrl.isNullOrBlank() && !previewUrl.isNullOrBlank()
            val url = when {
                !fullUrl.isNullOrBlank() -> fullUrl
                !previewUrl.isNullOrBlank() -> previewUrl
                else -> CommonUtils.formatImageUrl(detail.playUrl)
            }
            if (url.isNullOrBlank()) {
                isLoadingDetail = false
                _isPlaying.value = false
                _messages.tryEmit("该歌曲没有可播放的地址")
                return@launch
            }
            // 试听标记：接口给了 isPreview 就用接口的；localPlayUrl 为空自动降级到 localPreviewUrl 的也算试听
            val isPreviewSong = detail.isPreview == true || usePreviewUrl

            // 把详情信息合并进当前歌曲：界面（封面/歌名/歌词/点赞）与时长都用详情的
            val merged = music.copy(
                localPlayUrl = detail.localPlayUrl,
                localPreviewUrl = detail.localPreviewUrl,
                playUrl = detail.playUrl,
                duration = durationSec,
                needVip = detail.needVip,
                // 单曲购买相关：价格 / 是否会员 / 是否已购（播放页 VIP 图标与购买流程用）
                price = detail.price,
                isVip = detail.isVip,
                isPurchased = detail.isPurchased,
                isPreview = isPreviewSong,
                lyrics = detail.lyrics ?: music.lyrics,
                isLike = detail.isLike
            )
            // 期间又切歌了：这次详情结果作废
            if (token != playToken) return@launch
            _currentMusic.value = merged
            // 总时长取详情返回的 duration，不从音频文件里读
            _durationMs.value = durationSec * 1000
            skipCount = 0
            isLoadingDetail = false
            // 插入播放记录，拿到 record.id 供后面上报播放时长
            startRecordFor(merged, token)
            startPlayer(url = url, isPreview = isPreviewSong, autoPlay = autoPlay)
        }
    }

    /**
     * 跳过长歌曲（duration 为空）：顺移到下一首；若整张列表都没有可用时长则停止并提示
     */
    private fun skipToNext(fromIndex: Int) {
        val total = _playlist.value.size
        skipCount += 1
        if (total <= 1 || skipCount >= total) {
            skipCount = 0
            _isPlaying.value = false
            stopTicker()
            _messages.tryEmit("播放列表里的歌曲都没有时长信息，无法播放")
            return
        }
        val nextIndex = if (fromIndex < total - 1) fromIndex + 1 else 0
        playAt(nextIndex)
    }

    /**
     * 真正创建 MediaPlayer 并播放
     * @param url 详情接口下发的播放地址（试听时为试听地址）
     * @param isPreview 是否试听：试听只有总时长的一半，播完直接切下一首，不做单曲循环
     */
    private fun startPlayer(url: String, isPreview: Boolean, autoPlay: Boolean) {
        releasePlayer()
        try {
            val player = MediaPlayer().apply {
                setDataSource(url)
                setOnPreparedListener {
                    // 试听歌曲不开启内部循环：播完要走 onCompletion → 下一首
                    it.isLooping = !isPreview && _loopMode.value == LoopMode.REPEAT
                    if (autoPlay) {
                        it.start()
                        _isPlaying.value = true
                        startTicker()
                    }
                }
                setOnCompletionListener {
                    val music = _currentMusic.value
                    val preview = music?.isPreview == true
                    // 播完：先上报本次播放时长
                    finishRecord()
                    if (!preview && _loopMode.value == LoopMode.REPEAT) {
                        // MediaPlayer 的 isLooping 已处理，这里兜底重新播放（新一轮 → 新记录）
                        music?.let { startRecordFor(it, playToken) }
                        it.start()
                    } else {
                        // 顺序/随机：下一首；试听歌曲：直接下一首
                        next(auto = true)
                    }
                }
                setOnErrorListener { _, what, extra ->
                    _messages.tryEmit("播放失败（$what/$extra）")
                    _isPlaying.value = false
                    stopTicker()
                    true
                }
            }
            mediaPlayer = player
            player.prepareAsync()
        } catch (e: Exception) {
            _messages.tryEmit("播放失败：${e.message}")
        }
    }

    /**
     * 从播放列表中移除第 index 首
     * - 删除的是当前歌曲：自动播放新列表中同位置（越界则最后一首）的歌曲
     * - 删除的是当前之前的歌曲：当前下标前移一位
     * - 删空后停止播放并清空当前歌曲
     */
    /**
     * 重新拉一次当前歌曲的详情并重新播放（单曲购买/会员变化后调用）：
     * 详情里的 isVip / isPurchased / localPlayUrl 会刷新，会员歌付款后即可播放完整版
     */
    fun reloadCurrentDetail(autoPlay: Boolean = true) {
        val index = _playIndex.value
        if (index !in _playlist.value.indices) return
        playAt(index, autoPlay = autoPlay)
    }

    fun removeAt(index: Int) {
        val list = _playlist.value
        if (index !in list.indices) return

        val newList = list.toMutableList().apply { removeAt(index) }
        _playlist.value = newList

        if (newList.isEmpty()) {
            finishRecord()
            releasePlayer()
            _currentMusic.value = null
            _playIndex.value = 0
            _positionMs.value = 0
            _durationMs.value = 0
            return
        }

        when {
            index < _playIndex.value -> _playIndex.value -= 1
            index == _playIndex.value ->
                playAt(index.coerceAtMost(newList.size - 1))
        }
    }

    /**
     * 清空播放列表并停止播放
     */
    fun clearPlaylist() {
        finishRecord()
        releasePlayer()
        _playlist.value = emptyList()
        _currentMusic.value = null
        _playIndex.value = 0
        _positionMs.value = 0
        _durationMs.value = 0
    }

    /**
     * 播放 / 暂停
     */
    fun togglePlay() {
        val player = mediaPlayer ?: run {
            // 详情还在请求中，等它回来即可，别重复发起播放
            if (isLoadingDetail) return
            // 还没开始播放时，从当前列表第一首开始
            if (_playlist.value.isNotEmpty()) playAt(_playIndex.value)
            return
        }
        try {
            if (player.isPlaying) {
                player.pause()
                _isPlaying.value = false
                stopTicker()
            } else {
                player.start()
                _isPlaying.value = true
                startTicker()
            }
        } catch (e: Exception) {
            _messages.tryEmit("操作失败：${e.message}")
        }
    }

    /**
     * 下一首
     * @param auto 是否由播放完成自动触发
     */
    fun next(auto: Boolean = false) {
        val list = _playlist.value
        if (list.isEmpty()) return

        val nextIndex = when (_loopMode.value) {
            LoopMode.RANDOM -> {
                if (list.size <= 1) 0 else {
                    var target = _playIndex.value
                    while (target == _playIndex.value) target = Random.nextInt(list.size)
                    target
                }
            }
            else -> if (_playIndex.value < list.size - 1) _playIndex.value + 1 else 0
        }
        playAt(nextIndex)
    }

    /**
     * 上一首
     */
    fun prev() {
        val list = _playlist.value
        if (list.isEmpty()) return

        val prevIndex = when (_loopMode.value) {
            LoopMode.RANDOM -> {
                if (list.size <= 1) 0 else Random.nextInt(list.size)
            }
            else -> if (_playIndex.value > 0) _playIndex.value - 1 else list.size - 1
        }
        playAt(prevIndex)
    }

    /**
     * 拖动进度条
     */
    fun seekTo(positionMs: Int) {
        val player = mediaPlayer ?: return
        val safe = positionMs.coerceIn(0, _durationMs.value.coerceAtLeast(0))
        try {
            player.seekTo(safe)
            _positionMs.value = safe
        } catch (e: Exception) {
            _messages.tryEmit("跳转失败：${e.message}")
        }
    }

    /**
     * 切换循环模式
     */
    fun setLoopMode(mode: LoopMode) {
        _loopMode.value = mode
        lastTickerPositionMs = 0
        mediaPlayer?.isLooping = mode == LoopMode.REPEAT
    }

    /**
     * 更新当前歌曲的喜欢状态（点赞 / 取消点赞后同步 UI）
     */
    fun updateLike(musicId: Long, isLike: Int) {
        _playlist.value = _playlist.value.map {
            if (it.id == musicId) it.copy(isLike = isLike) else it
        }
        if (_currentMusic.value?.id == musicId) {
            _currentMusic.value = _currentMusic.value?.copy(isLike = isLike)
        }
    }

    /**
     * 更新当前歌曲的封面等信息（详情接口返回后）
     */
    fun updateCurrentMusic(music: Music) {
        _currentMusic.value = music
        _playlist.value = _playlist.value.map { if (it.id == music.id) music else it }
    }

    private fun startTicker() {
        stopTicker()
        lastTickAtMs = 0L
        tickerJob = scope.launch {
            while (isActive) {
                mediaPlayer?.let { player ->
                    try {
                        if (player.isPlaying) {
                            // 累计实际播放时长（只算在播的时间，暂停时 ticker 已停止）
                            val now = SystemClock.uptimeMillis()
                            if (lastTickAtMs > 0L) {
                                playedMs += (now - lastTickAtMs).coerceAtMost(MAX_TICK_GAP_MS)
                            }
                            lastTickAtMs = now

                            val position = player.currentPosition
                            // 界面总时长用详情返回的 duration（_durationMs 已在 playAt 里设好），
                            // 这里只取音频真实长度用于判断单曲循环是否回绕
                            val audioMs = player.duration
                            // 单曲循环：位置从尾部跳回开头 = 又播完一遍
                            // → 上报这一轮的播放时长，并为新一轮插入新的播放记录
                            if (_loopMode.value == LoopMode.REPEAT &&
                                _currentMusic.value?.isPreview != true &&
                                audioMs > LOOP_END_THRESHOLD_MS + LOOP_START_THRESHOLD_MS &&
                                lastTickerPositionMs >= audioMs - LOOP_END_THRESHOLD_MS &&
                                position <= LOOP_START_THRESHOLD_MS
                            ) {
                                finishRecord()
                                _currentMusic.value?.let { startRecordFor(it, playToken) }
                            }
                            lastTickerPositionMs = position
                            _positionMs.value = position
                        }
                    } catch (_: Exception) {
                        // 播放器已释放，忽略
                    }
                }
                delay(300)
            }
        }
    }

    private fun stopTicker() {
        tickerJob?.cancel()
        tickerJob = null
        lastTickAtMs = 0L
    }

    /**
     * 为新的一轮播放插入播放记录，并记下返回的 record.id
     * 播放记录接口返回的 data 是记录对象，id 就是后面上报播放时长要用的 recordId
     */
    private fun startRecordFor(music: Music, token: Int) {
        currentRecordId = null
        playedMs = 0L
        lastReportedSeconds = 0
        lastTickAtMs = 0L
        scope.launch {
            val record = musicRepository.insertMusicRecord(music.id, music.categoryId).getOrNull()
            // 期间已经切歌：这条记录不再用于上报
            if (token == playToken) {
                currentRecordId = record?.id
            }
        }
    }

    /**
     * 结束本次播放记录：上报已播放时长，并清空记录状态（播完 / 切歌时调用）
     */
    private fun finishRecord() {
        reportPlayDuration()
        currentRecordId = null
        playedMs = 0L
        lastReportedSeconds = 0
        lastTickAtMs = 0L
    }

    /**
     * 上报当前这次的播放时长（秒）—— 播完 / 切歌由内部调用，
     * App 退到后台或退出时由 Application 调用（可重复调用，服务端按 max(旧,新) 覆盖式累计）
     */
    fun reportPlayDuration() {
        val recordId = currentRecordId ?: return
        val seconds = (playedMs / 1000).toInt()
        if (seconds <= 0 || seconds == lastReportedSeconds) return
        lastReportedSeconds = seconds
        scope.launch {
            musicRepository.updateMusicRecordPlayDuration(recordId, seconds)
        }
    }

    private fun releasePlayer() {
        stopTicker()
        mediaPlayer?.let {
            try {
                if (it.isPlaying) it.stop()
                it.release()
            } catch (_: Exception) {
                // ignore
            }
        }
        mediaPlayer = null
        _isPlaying.value = false
    }
}
