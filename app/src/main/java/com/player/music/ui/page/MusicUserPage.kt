package com.player.music.ui.page

import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SwipeToDismiss
import androidx.compose.material3.DismissValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDismissState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import com.player.music.R
import com.player.music.model.FavoriteDirectory
import com.player.music.model.Music
import com.player.music.model.MusicAuthor
import com.player.music.model.User
import com.player.music.model.UserVipInfo
import com.player.music.model.VipOrder
import com.player.music.model.VipPackage
import com.player.music.navigation.Screens
import com.player.music.ui.components.Avatar
import com.player.music.ui.components.AvatarSize
import com.player.music.ui.components.CustomAlertDialog
import com.player.music.ui.components.CustomAlertDialog
import com.player.music.ui.components.InputDialog
import com.player.music.ui.components.MusicCover
import com.player.music.ui.theme.Color
import com.player.music.ui.theme.Dimens
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch
import kotlin.math.ceil
import com.player.music.viewmodel.MusicUserViewModel

/**
 * 我的（我的 Tab）
 * 对应 Flutter 端 lib/pages/MusicUserPage.dart：
 * 用户信息、我的收藏夹、我喜欢的歌曲、我关注的歌手、我最近播放的歌曲
 * 每个模块可折叠、可刷新，列表项支持左滑删除
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicUserPage(
    navController: NavHostController,
    currentUser: User?,
    listState: LazyListState,
    viewModel: MusicUserViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    // 会员信息（头部 VIP 标签 / 剩余天数 / 过期天数）
    val vipInfo by viewModel.vipInfo.collectAsState()
    val directories by viewModel.directories.collectAsState()
    val likedSongs by viewModel.likedSongs.collectAsState()
    val likedTotal by viewModel.likedTotal.collectAsState()
    val authors by viewModel.authors.collectAsState()
    val authorTotal by viewModel.authorTotal.collectAsState()
    val records by viewModel.records.collectAsState()
    val recordTotal by viewModel.recordTotal.collectAsState()

    val foldDirectory by viewModel.foldDirectory.collectAsState()
    val foldLiked by viewModel.foldLiked.collectAsState()
    val foldAuthor by viewModel.foldAuthor.collectAsState()
    val foldRecord by viewModel.foldRecord.collectAsState()

    val isInitialLoading by viewModel.isInitialLoading.collectAsState()
    val toastMessage by viewModel.toastMessage.collectAsState()

    var showCreateDirectory by remember { mutableStateOf(false) }
    // 会员购买相关状态
    var showVipPackages by remember { mutableStateOf(false) }
    val vipPackages by viewModel.vipPackages.collectAsState()
    val vipPackagesLoading by viewModel.vipPackagesLoading.collectAsState()
    val selectedVipPackageId by viewModel.selectedVipPackageId.collectAsState()
    val vipOrder by viewModel.vipOrder.collectAsState()
    val vipOrdering by viewModel.vipOrdering.collectAsState()
    val vipPaying by viewModel.vipPaying.collectAsState()
    val pendingVipOrder by viewModel.pendingVipOrder.collectAsState()
    val pendingVipBusy by viewModel.pendingVipBusy.collectAsState()
    var pendingDelete by remember { mutableStateOf<PendingDelete?>(null) }
    var pendingVipAction by remember { mutableStateOf<PendingVipAction?>(null) }

    LaunchedEffect(toastMessage) {
        toastMessage?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            viewModel.clearToast()
        }
    }

    fun comingSoon(feature: String) {
        Toast.makeText(context, "${feature}功能开发中，敬请期待", Toast.LENGTH_SHORT).show()
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .background(Color.PageBackground),
        contentPadding = PaddingValues(
            start = Dimens.middleGap,
            end = Dimens.middleGap,
            top = Dimens.middleGap,
            // 底部预留迷你播放器高度，避免被悬浮按钮遮挡
            bottom = Dimens.miniPlayerSize + Dimens.middleGap
        ),
        verticalArrangement = Arrangement.spacedBy(Dimens.middleGap)
    ) {
        // 用户信息
        item(key = "user_info") {
            UserInfoCard(
                user = currentUser,
                vipInfo = vipInfo,
                onEditClick = { navController.navigate(Screens.User.route) },
                onShopClick = {
                    // 先查有没有待支付的会员订单：有就弹订单信息，没有才打开套餐购买弹层
                    viewModel.checkPendingVipOrder {
                        showVipPackages = true
                        viewModel.loadVipPackages()
                    }
                }
            )
        }

        // 我的收藏夹
        item(key = "favorite_directory") {
            SectionCard {
                SectionHeader(
                    title = "我的收藏夹",
                    folded = foldDirectory,
                    onFoldClick = { viewModel.toggleFoldDirectory() }
                ) {
                    Image(
                        painter = painterResource(R.drawable.icon_add),
                        contentDescription = "新建收藏夹",
                        colorFilter = ColorFilter.tint(Color.Secondary),
                        modifier = Modifier
                            .size(Dimens.listIconSize)
                            .clickable { showCreateDirectory = true }
                    )
                    Spacer(modifier = Modifier.width(Dimens.middleGap))
                    Image(
                        painter = painterResource(R.drawable.icon_refresh),
                        contentDescription = "刷新",
                        colorFilter = ColorFilter.tint(Color.Secondary),
                        modifier = Modifier
                            .size(Dimens.listIconSize)
                            .clickable { viewModel.refreshDirectories() }
                    )
                }

                if (!foldDirectory) {
                    if (isInitialLoading && directories.isEmpty()) {
                        SectionLoading()
                    } else if (directories.isEmpty()) {
                        SectionEmpty()
                    } else {
                        directories.forEachIndexed { index, directory ->
                            SwipeDeleteRow(
                                onDelete = { pendingDelete = PendingDelete.Directory(directory) }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            navController.navigate(
                                                Screens.MusicFavoriteList.createRoute(
                                                    directoryId = directory.id,
                                                    directoryName = directory.name,
                                                    cover = directory.cover,
                                                    total = directory.total
                                                )
                                            )
                                        }
                                        .padding(vertical = Dimens.middleGap),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    MusicCover(
                                        coverUrl = directory.cover,
                                        size = Dimens.middleAvatar,
                                        name = directory.name.take(1)
                                    )
                                    Spacer(modifier = Modifier.width(Dimens.middleGap))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = directory.name,
                                            color = Color.Black,
                                            fontSize = Dimens.normalFontSize,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(Dimens.smallGap))
                                        Text(
                                            text = "${directory.total}首",
                                            color = Color.Secondary,
                                            fontSize = Dimens.normalFontSize
                                        )
                                    }
                                    Image(
                                        painter = painterResource(R.drawable.icon_music_play),
                                        contentDescription = "播放",
                                        modifier = Modifier
                                            .size(Dimens.listIconSize)
                                            .clickable {
                                                // 与 Flutter 端一致：收藏夹行的播放图标也是进入收藏夹详情页
                                                navController.navigate(
                                                    Screens.MusicFavoriteList.createRoute(
                                                        directoryId = directory.id,
                                                        directoryName = directory.name,
                                                        cover = directory.cover,
                                                        total = directory.total
                                                    )
                                                )
                                            }
                                    )
                                    Spacer(modifier = Modifier.width(Dimens.middleGap * 2))
                                    Image(
                                        painter = painterResource(R.drawable.icon_music_menu),
                                        contentDescription = "更多操作",
                                        modifier = Modifier.size(Dimens.listIconSize)
                                    )
                                }
                            }
                            if (index < directories.size - 1) {
                                Divider(
                                    color = Color.Gray.copy(alpha = 0.4f),
                                    thickness = Dimens.borderSize
                                )
                            }
                        }
                    }
                }
            }
        }

        // 我喜欢的歌曲
        item(key = "liked_music") {
            SectionCard {
                SectionHeader(
                    title = "我喜欢的歌曲",
                    folded = foldLiked,
                    onFoldClick = { viewModel.toggleFoldLiked() }
                ) {
                    Image(
                        painter = painterResource(R.drawable.icon_refresh),
                        contentDescription = "刷新",
                        colorFilter = ColorFilter.tint(Color.Secondary),
                        modifier = Modifier
                            .size(Dimens.listIconSize)
                            .clickable { viewModel.refreshLiked() }
                    )
                    if (likedTotal > LIKE_MORE_THRESHOLD) {
                        Spacer(modifier = Modifier.width(Dimens.middleGap))
                        MoreText { comingSoon("喜欢的歌曲列表") }
                    }
                }

                if (!foldLiked) {
                    if (isInitialLoading && likedSongs.isEmpty()) {
                        SectionLoading()
                    } else if (likedSongs.isEmpty()) {
                        SectionEmpty()
                    } else {
                        likedSongs.forEachIndexed { index, music ->
                            SwipeDeleteRow(
                                onDelete = { pendingDelete = PendingDelete.LikedSong(music) }
                            ) {
                                MusicRowContent(
                                    coverUrl = music.cover,
                                    title = music.songName,
                                    subtitle = music.authorName ?: "",
                                    onPlayClick = {
                                        viewModel.playLikedMusic(index)
                                        navController.navigate(Screens.MusicPlayer.route)
                                    }
                                )
                            }
                            if (index < likedSongs.size - 1) {
                                Divider(
                                    color = Color.Gray.copy(alpha = 0.4f),
                                    thickness = Dimens.borderSize
                                )
                            }
                        }
                    }
                }
            }
        }

        // 我关注的歌手
        item(key = "favorite_author") {
            SectionCard {
                SectionHeader(
                    title = "我关注的歌手",
                    folded = foldAuthor,
                    onFoldClick = { viewModel.toggleFoldAuthor() }
                ) {
                    Image(
                        painter = painterResource(R.drawable.icon_refresh),
                        contentDescription = "刷新",
                        colorFilter = ColorFilter.tint(Color.Secondary),
                        modifier = Modifier
                            .size(Dimens.listIconSize)
                            .clickable { viewModel.refreshAuthors() }
                    )
                    if (authorTotal > AUTHOR_MORE_THRESHOLD) {
                        Spacer(modifier = Modifier.width(Dimens.middleGap))
                        MoreText { comingSoon("关注的歌手列表") }
                    }
                }

                if (!foldAuthor) {
                    if (isInitialLoading && authors.isEmpty()) {
                        SectionLoading()
                    } else if (authors.isEmpty()) {
                        SectionEmpty()
                    } else {
                        authors.forEachIndexed { index, author ->
                            SwipeDeleteRow(
                                onDelete = { pendingDelete = PendingDelete.Author(author) }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = Dimens.middleGap),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    MusicCover(
                                        coverUrl = author.avatar,
                                        size = Dimens.middleAvatar,
                                        name = author.authorName?.take(1) ?: ""
                                    )
                                    Spacer(modifier = Modifier.width(Dimens.middleGap))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = author.authorName ?: "",
                                            color = Color.Black,
                                            fontSize = Dimens.normalFontSize,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        // 关注的歌手接口不带歌曲数时（total=0）不展示"0首"
                                        if (author.total > 0) {
                                            Spacer(modifier = Modifier.height(Dimens.smallGap))
                                            Text(
                                                text = "${author.total}首",
                                                color = Color.Secondary,
                                                fontSize = Dimens.normalFontSize
                                            )
                                        }
                                    }
                                    Image(
                                        painter = painterResource(R.drawable.icon_music_play),
                                        contentDescription = "播放",
                                        modifier = Modifier
                                            .size(Dimens.listIconSize)
                                            .clickable { comingSoon("歌手歌曲播放") }
                                    )
                                    Spacer(modifier = Modifier.width(Dimens.middleGap * 2))
                                    Image(
                                        painter = painterResource(R.drawable.icon_music_menu),
                                        contentDescription = "更多操作",
                                        modifier = Modifier.size(Dimens.listIconSize)
                                    )
                                }
                            }
                            if (index < authors.size - 1) {
                                Divider(
                                    color = Color.Gray.copy(alpha = 0.4f),
                                    thickness = Dimens.borderSize
                                )
                            }
                        }
                    }
                }
            }
        }

        // 最近播放的歌曲
        item(key = "play_record") {
            SectionCard {
                SectionHeader(
                    title = "我最近播放的歌曲",
                    folded = foldRecord,
                    onFoldClick = { viewModel.toggleFoldRecord() }
                ) {
                    Image(
                        painter = painterResource(R.drawable.icon_refresh),
                        contentDescription = "刷新",
                        colorFilter = ColorFilter.tint(Color.Secondary),
                        modifier = Modifier
                            .size(Dimens.listIconSize)
                            .clickable { viewModel.refreshRecords() }
                    )
                    if (recordTotal > RECORD_MORE_THRESHOLD) {
                        Spacer(modifier = Modifier.width(Dimens.middleGap))
                        MoreText { navController.navigate(Screens.MusicRecord.route) }
                    }
                }

                if (!foldRecord) {
                    if (isInitialLoading && records.isEmpty()) {
                        SectionLoading()
                    } else if (records.isEmpty()) {
                        SectionEmpty()
                    } else {
                        records.forEachIndexed { index, music ->
                            if (index > 0) {
                                Divider(
                                    color = Color.Gray.copy(alpha = 0.4f),
                                    thickness = Dimens.borderSize
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = Dimens.middleGap),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                MusicCover(
                                    coverUrl = music.cover,
                                    size = Dimens.middleAvatar
                                )
                                Spacer(modifier = Modifier.width(Dimens.middleGap))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = music.songName ?: "",
                                        color = Color.Black,
                                        fontSize = Dimens.normalFontSize,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(Dimens.smallGap))
                                    Text(
                                        text = "听过${music.times}次",
                                        color = Color.Secondary,
                                        fontSize = Dimens.normalFontSize
                                    )
                                }
                                Image(
                                    painter = painterResource(R.drawable.icon_music_play),
                                    contentDescription = "播放",
                                    modifier = Modifier
                                        .size(Dimens.listIconSize)
                                        .clickable {
                                            viewModel.playRecord(index)
                                            navController.navigate(Screens.MusicPlayer.route)
                                        }
                                )
                                Spacer(modifier = Modifier.width(Dimens.middleGap * 2))
                                Image(
                                    painter = painterResource(R.drawable.icon_delete),
                                    contentDescription = "删除记录",
                                    modifier = Modifier
                                        .size(Dimens.listIconSize)
                                        .clickable { comingSoon("删除播放记录") }
                                )
                                Spacer(modifier = Modifier.width(Dimens.middleGap * 2))
                                Image(
                                    painter = painterResource(R.drawable.icon_music_menu),
                                    contentDescription = "更多操作",
                                    modifier = Modifier.size(Dimens.listIconSize)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // 会员套餐购买弹层（ModalBottomSheet：3 列套餐网格 + 底部「购买」按钮）
    if (showVipPackages) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val scope = rememberCoroutineScope()
        // 收起弹层后再把状态置为 false，避免出现「弹层已经消失但状态还在」的跳变
        val hideSheet: () -> Unit = {
            scope.launch { sheetState.hide() }.invokeOnCompletion {
                if (!sheetState.isVisible) showVipPackages = false
            }
        }
        ModalBottomSheet(
            onDismissRequest = { showVipPackages = false },
            sheetState = sheetState,
            containerColor = Color.White,
            // 去掉默认拖拽条：它的上下内边距会让标题栏变高、标题显得偏下
            dragHandle = null
        ) {
            VipPackageSheet(
                packages = vipPackages,
                loading = vipPackagesLoading,
                selectedId = selectedVipPackageId,
                ordering = vipOrdering,
                onSelect = { viewModel.selectVipPackage(it) },
                onPurchase = {
                    // 先收起弹层再下单；下单成功由 vipOrder 驱动「确认支付」弹窗
                    hideSheet()
                    viewModel.createVipOrder()
                }
            )
        }
    }

    // 待支付会员订单弹窗（点购物车图标时查到有未支付订单）
    pendingVipOrder?.let { order ->
        PendingVipOrderDialog(
            order = order,
            busy = pendingVipBusy || vipPaying,
            onPayClick = { pendingVipAction = PendingVipAction.PAY },
            onCancelClick = { pendingVipAction = PendingVipAction.CANCEL },
            onDismiss = { viewModel.dismissPendingVipOrder() }
        )
    }

    // 待支付订单的操作确认提示框：点「确定」后才真正支付 / 取消
    pendingVipAction?.let { action ->
        val isPay = action == PendingVipAction.PAY
        CustomAlertDialog(
            title = "提示",
            onDismiss = { pendingVipAction = null },
            onConfirm = {
                pendingVipAction = null
                if (isPay) {
                    viewModel.payPendingVipOrder()
                } else {
                    // 取消支付成功后重新加载套餐内容并打开购买弹层
                    viewModel.cancelPendingVipOrder {
                        showVipPackages = true
                        viewModel.loadVipPackages()
                    }
                }
            },
            confirmText = if (isPay) (if (vipPaying) "支付中..." else "确定") else "确定"
        ) {
            Text(
                text = if (isPay) "确定支付该订单吗？" else "确定取消这笔待支付订单吗？",
                color = Color.Black,
                fontSize = Dimens.normalFontSize
            )
        }
    }

    // 确认支付弹窗（下单成功后弹出，展示套餐名称 + 价格）
    vipOrder?.let { order ->
        CustomAlertDialog(
            title = "确认支付",
            onDismiss = { viewModel.cancelVipOrder() },
            onConfirm = { viewModel.payVipOrder() },
            confirmText = if (vipPaying) "支付中..." else "确认支付",
            content = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = order.packageName ?: "",
                        color = Color.Black,
                        fontSize = Dimens.normalFontSize,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(Dimens.middleGap))
                    Text(
                        text = order.priceText,
                        color = Color.Primary,
                        fontSize = Dimens.bigFontSize,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        )
    }

    // 新建收藏夹
    if (showCreateDirectory) {
        InputDialog(
            title = "新建收藏夹",
            initialValue = "",
            hint = "请输入收藏夹名称",
            isRequired = true,
            onConfirm = { name ->
                viewModel.createDirectory(name)
                showCreateDirectory = false
            },
            onDismiss = { showCreateDirectory = false }
        )
    }

    // 删除确认
    pendingDelete?.let { target ->
        val message = when (target) {
            is PendingDelete.Directory -> "确定删除收藏夹「${target.directory.name}」？"
            is PendingDelete.LikedSong -> "确定删除《${target.music.songName ?: ""}》？"
            is PendingDelete.Author -> "确定取消关注「${target.author.authorName ?: ""}」？"
        }
        CustomAlertDialog(
            title = "提示",
            onConfirm = {
                when (target) {
                    is PendingDelete.Directory -> viewModel.deleteDirectory(target.directory)
                    is PendingDelete.LikedSong -> viewModel.deleteLikedSong(target.music)
                    is PendingDelete.Author -> viewModel.deleteAuthor(target.author)
                }
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null }
        ) {
            Text(
                text = message,
                color = Color.Black,
                fontSize = Dimens.normalFontSize
            )
        }
    }
}

/** 各模块"更多"阈值（与 Flutter 端一致） */
private const val LIKE_MORE_THRESHOLD = 5
private const val AUTHOR_MORE_THRESHOLD = 5
private const val RECORD_MORE_THRESHOLD = 10

/**
 * 待删除目标
 */
private sealed class PendingDelete {
    data class Directory(val directory: FavoriteDirectory) : PendingDelete()
    data class LikedSong(val music: Music) : PendingDelete()
    data class Author(val author: MusicAuthor) : PendingDelete()
}

/**
 * 用户信息卡片：头像 + 昵称 + 个性签名 + 编辑入口
 */
@Composable
private fun UserInfoCard(
    user: User?,
    vipInfo: UserVipInfo?,
    onEditClick: () -> Unit,
    onShopClick: () -> Unit
) {
    // expireTime 为空 = 没有会员记录；早于当前时间 = 已过期（过期天数由前端算）
    val expireMs = parseVipTimeMillis(vipInfo?.expireTime)
    val nowMs = System.currentTimeMillis()
    val hasVipRecord = expireMs > 0L
    val isExpired = hasVipRecord && expireMs < nowMs
    val expiredDays = if (isExpired) ceil((nowMs - expireMs) / VIP_DAY_MS.toDouble()).toInt() else 0
    val remainingDays = if (hasVipRecord && !isExpired) {
        ceil((expireMs - nowMs) / VIP_DAY_MS.toDouble()).toInt()
    } else 0

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(Dimens.moduleBorderRadius),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Dimens.middleGap),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Avatar(avatarUrl = user?.avatar, size = AvatarSize.BIG)

            Spacer(modifier = Modifier.width(Dimens.middleGap))

            Column(modifier = Modifier.weight(1f)) {
                // 用户名 + VIP 标签（激活态主色，已过期灰色）
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = user?.username ?: user?.userAccount ?: "未登录",
                        color = Color.Black,
                        fontSize = Dimens.bigFontSize,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (hasVipRecord) {
                        VipTag(text = "VIP", active = !isExpired)
                        VipTag(
                            text = if (isExpired) "已过期${expiredDays}天" else "剩余${remainingDays}天",
                            active = !isExpired
                        )
                    }
                }
                Spacer(modifier = Modifier.height(Dimens.smallGap))
                Text(
                    text = user?.sign ?: "",
                    color = Color.Secondary,
                    fontSize = Dimens.normalFontSize,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // 购买图标（购物车）：在编辑图标左边，点击先查待支付会员订单，没有则弹会员套餐购买弹窗
            Image(
                painter = painterResource(R.drawable.icon_shop),
                contentDescription = "购买会员",
                modifier = Modifier
                    .size(Dimens.middleIconSize)
                    .clickable { onShopClick() }
            )

            Spacer(modifier = Modifier.width(Dimens.smallGap))

            Image(
                painter = painterResource(R.drawable.icon_edit),
                contentDescription = "编辑资料",
                modifier = Modifier
                    .size(Dimens.middleIconSize)
                    .clickable { onEditClick() }
            )
        }
    }
}

/** 会员天数计算用的一天的毫秒数 */
private const val VIP_DAY_MS = 24 * 60 * 60 * 1000L

/**
 * 解析会员到期时间（兼容 "2026-12-14T22:19:58" 与 "2026-12-14 22:19:58" 两种格式）
 * @return 毫秒时间戳；为空或解析失败返回 0
 */
private fun parseVipTimeMillis(time: String?): Long {
    if (time.isNullOrBlank()) return 0L
    val patterns = listOf("yyyy-MM-dd'T'HH:mm:ss", "yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd")
    for (pattern in patterns) {
        try {
            val parser = SimpleDateFormat(pattern, Locale.getDefault())
            parser.isLenient = false
            val parsed = parser.parse(time.trim()) ?: continue
            return Date(parsed.time).time
        } catch (_: Exception) {
            // 换下一种格式
        }
    }
    return 0L
}

/**
 * VIP 标签：圆角边框 + 同色文字；激活态用 primary，已过期用 gray
 */
@Composable
private fun VipTag(text: String, active: Boolean) {
    val color = if (active) Color.Primary else Color.Gray
    Text(
        text = text,
        color = color,
        fontSize = Dimens.vipTagFontSize,
        maxLines = 1,
        modifier = Modifier
            .padding(start = Dimens.smallGap)
            .border(
                width = Dimens.borderSize,
                color = color,
                shape = RoundedCornerShape(Dimens.btnBorderRadius)
            )
            .padding(horizontal = Dimens.vipTagPaddingH, vertical = Dimens.vipTagPaddingV)
    )
}

/**
 * 模块卡片容器
 */
@Composable
private fun SectionCard(content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(Dimens.moduleBorderRadius),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Dimens.middleGap),
            content = content
        )
    }
}

/**
 * 模块标题：折叠箭头 + 标题 + 右侧操作区
 */
@Composable
private fun SectionHeader(
    title: String,
    folded: Boolean,
    onFoldClick: () -> Unit,
    actions: @Composable RowScope.() -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(
            painter = painterResource(R.drawable.icon_down),
            contentDescription = if (folded) "展开" else "折叠",
            colorFilter = ColorFilter.tint(Color.Secondary),
            modifier = Modifier
                .size(Dimens.smallIconSize)
                .rotate(if (folded) -90f else 0f)
                .clickable { onFoldClick() }
        )
        Spacer(modifier = Modifier.width(Dimens.smallGap))
        Text(
            text = title,
            color = Color.Black,
            fontSize = Dimens.normalFontSize
        )
        Spacer(modifier = Modifier.weight(1f))
        actions()
    }
}

/**
 * "更多"文字
 */
@Composable
private fun MoreText(onClick: () -> Unit) {
    Text(
        text = "更多",
        color = Color.Secondary,
        fontSize = Dimens.normalFontSize,
        modifier = Modifier.clickable { onClick() }
    )
}

/**
 * 歌曲行（封面 + 歌名 + 副标题 + 播放/菜单）
 */
@Composable
private fun MusicRowContent(
    coverUrl: String?,
    title: String?,
    subtitle: String,
    onPlayClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = Dimens.middleGap),
        verticalAlignment = Alignment.CenterVertically
    ) {
        MusicCover(coverUrl = coverUrl, size = Dimens.middleAvatar)
        Spacer(modifier = Modifier.width(Dimens.middleGap))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title ?: "",
                color = Color.Black,
                fontSize = Dimens.normalFontSize,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(Dimens.smallGap))
            Text(
                text = subtitle,
                color = Color.Secondary,
                fontSize = Dimens.normalFontSize,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Image(
            painter = painterResource(R.drawable.icon_music_play),
            contentDescription = "播放",
            modifier = Modifier
                .size(Dimens.listIconSize)
                .clickable { onPlayClick() }
        )
        Spacer(modifier = Modifier.width(Dimens.middleGap * 2))
        Image(
            painter = painterResource(R.drawable.icon_music_menu),
            contentDescription = "更多操作",
            modifier = Modifier.size(Dimens.listIconSize)
        )
    }
}

/**
 * 左滑删除容器：滑动到左侧触发删除回调（再弹确认框）
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeDeleteRow(
    onDelete: () -> Unit,
    content: @Composable RowScope.() -> Unit
) {
    val dismissState = rememberDismissState()

    // 滑动到左侧后弹确认框，并把列表项复位（删除动作在确认框里执行）
    LaunchedEffect(dismissState.currentValue) {
        if (dismissState.currentValue == DismissValue.DismissedToStart) {
            onDelete()
            dismissState.reset()
        }
    }

    SwipeToDismiss(
        state = dismissState,
        background = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Red, RoundedCornerShape(Dimens.btnBorderRadius)),
                contentAlignment = Alignment.CenterEnd
            ) {
                Row(
                    modifier = Modifier.padding(end = Dimens.middleGap),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        painter = painterResource(R.drawable.icon_delete),
                        contentDescription = "删除",
                        colorFilter = ColorFilter.tint(Color.White),
                        modifier = Modifier.size(Dimens.listIconSize)
                    )
                    Spacer(modifier = Modifier.width(Dimens.smallGap))
                    Text(
                        text = "删除",
                        color = Color.White,
                        fontSize = Dimens.normalFontSize
                    )
                }
            }
        },
        // 内容区给白底，滑动时才露出下面的红色删除背景
        dismissContent = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.White),
                content = content
            )
        }
    )
}

/**
 * 模块加载中
 */
@Composable
private fun SectionLoading() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = Dimens.middleGap),
        contentAlignment = Alignment.Center
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(Dimens.middleIconSize),
            color = Color.Primary,
            strokeWidth = 2.dp
        )
    }
}

/**
 * 模块空数据
 */
@Composable
private fun SectionEmpty() {
    Text(
        text = "暂无数据",
        color = Color.Secondary,
        fontSize = Dimens.normalFontSize,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = Dimens.middleGap)
    )
}

/** 会员套餐网格列数（目前三个套餐，后续可增加） */
private const val VIP_PACKAGE_COLUMNS = 3

/**
 * 会员套餐网格：每行 3 列，最后一行不足时用空位补齐保持列宽一致
 */
@Composable
private fun VipPackageContent(
    packages: List<VipPackage>,
    loading: Boolean,
    selectedId: Int?,
    onSelect: (Int) -> Unit
) {
    when {
        loading && packages.isEmpty() -> Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(Dimens.emptyTipHeight),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = Color.Primary)
        }

        packages.isEmpty() -> Text(
            text = "暂无可用套餐",
            color = Color.Secondary,
            fontSize = Dimens.normalFontSize
        )

        else -> Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(Dimens.middleGap)
        ) {
            packages.chunked(VIP_PACKAGE_COLUMNS).forEach { rowPackages ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.middleGap)
                ) {
                    rowPackages.forEach { pkg ->
                        VipPackageItem(
                            pkg = pkg,
                            selected = pkg.id == selectedId,
                            modifier = Modifier.weight(1f),
                            onClick = { onSelect(pkg.id) }
                        )
                    }
                    // 不够一行时补空位，保证每一列宽度一致
                    repeat(VIP_PACKAGE_COLUMNS - rowPackages.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

/**
 * 单个套餐卡片：primary 圆角边框 + 套餐名（上）+ 价格（中，primary）+ 套餐描述（下）
 */
@Composable
private fun VipPackageItem(
    pkg: VipPackage,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            // 固定高度：描述长短不一也不会让三张卡片高度不同
            .height(Dimens.vipPackageItemHeight)
            .clip(RoundedCornerShape(Dimens.moduleBorderRadius))
            .border(
                width = if (selected) Dimens.strokeWidth else Dimens.borderSize,
                color = Color.Primary,
                shape = RoundedCornerShape(Dimens.moduleBorderRadius)
            )
            .background(if (selected) Color.Primary.copy(alpha = 0.1f) else Color.White)
            .clickable { onClick() }
            .padding(Dimens.smallGap),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(Dimens.smallGap))
        Text(
            text = pkg.name ?: "",
            color = Color.Black,
            fontSize = Dimens.normalFontSize,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(Dimens.middleGap))
        Text(
            text = pkg.priceText,
            color = Color.Primary,
            fontSize = Dimens.bigFontSize,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(Dimens.middleGap))
        // 描述区占满剩余高度，文字少也不会把卡片撑矮、文字多也不会把卡片撑高
        Text(
            text = pkg.description ?: "",
            color = Color.Secondary,
            fontSize = Dimens.vipTagFontSize,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        )
    }
}

/**
 * 会员套餐购买弹层内容：标题 + 3 列套餐网格 + 底部「购买」按钮
 */
@Composable
private fun VipPackageSheet(
    packages: List<VipPackage>,
    loading: Boolean,
    selectedId: Int?,
    ordering: Boolean,
    onSelect: (Int) -> Unit,
    onPurchase: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            // 固定弹层高度，避免套餐少时弹层太矮
            .height(Dimens.vipSheetHeight)
            .background(Color.PageBackground)
    ) {
        // 标题栏：白色背景，高度统一用 Dimens.barHeight（与其他对话框标题栏一致），文字垂直居中
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(Dimens.barHeight)
                .background(Color.White),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "购买会员",
                color = Color.Black,
                fontSize = Dimens.bigFontSize,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
        }

        // 内容区：灰色背景，套餐之间间隔 middleGap
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(Color.PageBackground)
                .padding(Dimens.middleGap)
        ) {
            VipPackageContent(
                packages = packages,
                loading = loading,
                selectedId = selectedId,
                onSelect = onSelect
            )
        }

        // 底部按钮区：白色背景（含导航栏内边距）
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.White)
                .navigationBarsPadding()
                .padding(Dimens.middleGap)
        ) {
            Button(
                onClick = onPurchase,
                enabled = !ordering && packages.isNotEmpty(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(Dimens.btnHeight),
                // 购买按钮圆角 = 高度的一半（胶囊形）
                shape = RoundedCornerShape(Dimens.btnHeight / 2),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.Primary,
                    contentColor = Color.White
                )
            ) {
                Text(
                    text = if (ordering) "下单中..." else "购买",
                    fontSize = Dimens.normalFontSize
                )
            }
        }
    }
}

/** 待支付会员订单弹窗里的两个操作 */
private enum class PendingVipAction { PAY, CANCEL }

/**
 * 待支付会员订单弹窗：展示订单信息，底部「确认支付」「取消支付」两个按钮上下排列
 * （点击后由页面弹确认提示框，点确定才真正调用接口）
 */
@Composable
private fun PendingVipOrderDialog(
    order: VipOrder,
    busy: Boolean,
    onPayClick: () -> Unit,
    onCancelClick: () -> Unit,
    onDismiss: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.5f))
            .clickable { onDismiss() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(fraction = 0.75f)
                .align(Alignment.Center)
                .clip(RoundedCornerShape(Dimens.moduleBorderRadius))
                .background(Color.White)
                .clickable(enabled = false) {}
                .padding(Dimens.middleGap),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "待支付订单",
                color = Color.Black,
                fontSize = Dimens.bigFontSize,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(Dimens.middleGap))

            // 订单信息
            order.packageName?.takeIf { it.isNotBlank() }?.let { name ->
                Text(
                    text = name,
                    color = Color.Black,
                    fontSize = Dimens.normalFontSize,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(Dimens.smallGap))
            }
            order.priceText.takeIf { it.isNotBlank() }?.let { price ->
                Text(
                    text = price,
                    color = Color.Primary,
                    fontSize = Dimens.bigFontSize,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(Dimens.smallGap))
            }
            order.orderNo?.takeIf { it.isNotBlank() }?.let {
                Text(
                    text = "订单号：$it",
                    color = Color.Secondary,
                    fontSize = Dimens.normalFontSize,
                    textAlign = TextAlign.Center
                )
            }
            order.createTime?.takeIf { it.isNotBlank() }?.let {
                Spacer(modifier = Modifier.height(Dimens.smallGap))
                Text(
                    text = "下单时间：$it",
                    color = Color.Secondary,
                    fontSize = Dimens.normalFontSize,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(Dimens.middleGap))

            // 确认支付按钮
            Button(
                onClick = onPayClick,
                enabled = !busy,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(Dimens.btnHeight),
                shape = RoundedCornerShape(Dimens.btnHeight / 2),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.Primary,
                    contentColor = Color.White
                )
            ) {
                Text(text = if (busy) "处理中..." else "确认支付", fontSize = Dimens.normalFontSize)
            }

            Spacer(modifier = Modifier.height(Dimens.middleGap))

            // 取消支付按钮（与确认支付上下排列）
            Button(
                onClick = onCancelClick,
                enabled = !busy,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(Dimens.btnHeight),
                shape = RoundedCornerShape(Dimens.btnHeight / 2),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.PageBackground,
                    contentColor = Color.Black
                )
            ) {
                Text(text = "取消支付", fontSize = Dimens.normalFontSize)
            }
        }
    }
}
