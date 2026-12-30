package com.player.music.ui.theme

import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object Dimens {
    // Gaps & Spaces
    val smallGap = 5.dp
    val middleGap = 10.dp
    val bigGap = 40.dp

    // Sizes
    val borderSize = 1.dp
    val strokeWidth = 2.dp

    // Corner Radius
    val btnBorderRadius = 5.dp
    val moduleBorderRadius = 10.dp
    val bigBorderRadius = 30.dp

    // Avatar Sizes
    val smallAvatar = 30.dp
    val middleAvatar = 40.dp
    val bigAvatar = 60.dp

    // Icon Sizes
    val smallIconSize = 15.dp
    val middleIconSize = 25.dp
    val bigIconSize = 80.dp

    // Component Heights
    val inputHeight = 40.dp
    val btnHeight = 50.dp
    val barHeight = 60.dp
    val textareaHeight = 200.dp
    val bottomBarHeight = 70.dp

    // 小按钮（如顶部「保存」）宽度与圆角
    val btnWidth = 72.dp
    val minBtnRadius = 5.dp

    // 首页列表图标 / 迷你播放器
    val listIconSize = 20.dp
    val miniPlayerSize = 76.dp

    // 模块标题左侧竖线（对应 Flutter 端 TitleComponent 的 3px 左边框）
    val titleBarWidth = 3.dp
    val titleBarHeight = 16.dp

    // 歌词页每行高度（用于估算一屏歌词行数，做居中滚动）
    val lyricLineHeight = 56.dp

    // 空状态提示区块高度
    val emptyTipHeight = 60.dp

    // Font Sizes
    // 会员套餐弹层高度、套餐卡片固定高度（三张卡片等高）
    val vipSheetHeight = 340.dp
    val vipPackageItemHeight = 160.dp

    // Markdown 正文（AI 回复）字号
    val mdH1 = 19.sp
    val mdH2 = 17.sp
    val mdH3 = 15.sp
    val mdCodeFontSize = 13.sp

    // VIP 标签字号与内边距
    val vipTagFontSize = 10.sp
    val vipTagPaddingH = 4.dp
    val vipTagPaddingV = 1.dp
    val normalFontSize = 14.sp
    val bigFontSize = 20.sp
}