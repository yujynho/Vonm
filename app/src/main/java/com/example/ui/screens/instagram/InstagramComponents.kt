package com.example.ui.screens.instagram

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.decode.DataSource
import coil.request.ImageRequest
import com.example.R
import com.example.network.InstagramClient
import com.example.network.InstagramMediaCache
import com.example.network.InstagramMediaItem
import com.example.network.InstagramPost
import com.example.network.InstagramSession
import com.example.network.InstagramStoryReel
import androidx.compose.ui.platform.LocalDensity
import com.example.ui.components.AppMotion
import com.example.ui.components.GroupedCard
import com.example.ui.components.SettingsBottomSheetOptionRow
import com.example.ui.components.SettingsColors
import com.example.ui.components.SettingsDivider
import com.example.ui.components.SettingsModalBottomSheet
import com.example.ui.components.SettingsSectionHeader
import com.example.ui.components.sharedShimmerBackground
import com.example.ui.theme.LocalBetaTestPrivacy
import com.example.ui.theme.LocalVaultPalette
import com.example.ui.theme.icons.AppIconRole
import com.example.ui.theme.icons.appIcon
import com.example.ui.theme.privacyImageBlur
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.concurrent.TimeUnit

private val StoryRingGradient = Brush.linearGradient(
    colors = listOf(
        Color(0xFFF58529),
        Color(0xFFDD2A7B),
        Color(0xFF8134AF)
    )
)

@Composable
internal fun InstagramAvatarWithRing(
    imageUrl: String,
    fallbackText: String,
    size: Dp,
    hasActiveStory: Boolean,
    hasUnseenStory: Boolean,
    colors: SettingsColors,
    blurImages: Boolean,
    modifier: Modifier = Modifier
) {
    val outerModifier = when {
        hasActiveStory && hasUnseenStory -> modifier
            .size(size)
            .clip(CircleShape)
            .background(StoryRingGradient)
            .padding(2.5.dp)
        hasActiveStory -> modifier
            .size(size)
            .clip(CircleShape)
            .border(1.8.dp, colors.divider, CircleShape)
            .padding(2.5.dp)
        else -> modifier
            .size(size)
            .clip(CircleShape)
            .border(1.dp, colors.divider, CircleShape)
    }

    Box(
        modifier = outerModifier,
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(colors.buttonContainer)
                .border(
                    width = if (hasActiveStory) 1.5.dp else 0.dp,
                    color = if (hasActiveStory) colors.background else Color.Transparent,
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (imageUrl.isNotBlank()) {
                val ctx = LocalContext.current
                val avatarPx = with(LocalDensity.current) { size.roundToPx().coerceIn(96, 256) }
                AsyncImage(
                    model = remember(imageUrl, avatarPx) {
                        InstagramMediaCache.buildImageRequest(
                            context = ctx,
                            url = imageUrl,
                            sizePx = avatarPx,
                            crossfadeMs = 160
                        )
                    },
                    contentDescription = fallbackText,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .privacyImageBlur(enabled = blurImages)
                )
            } else {
                Text(
                    text = fallbackText.trim().take(1).uppercase(Locale.US).ifEmpty { "?" },
                    color = colors.textSecondary,
                    fontSize = (size.value * 0.34f).sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
internal fun InstagramStoryTrayItem(
    reel: InstagramStoryReel,
    colors: SettingsColors,
    blurImages: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.93f else 1f,
        animationSpec = AppMotion.DefaultFloatSpec,
        label = "story_tray_scale"
    )

    Column(
        modifier = modifier
            .width(74.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .animateContentSize(animationSpec = AppMotion.DefaultIntSizeSpec)
            .clip(RoundedCornerShape(14.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(vertical = 4.dp, horizontal = 2.dp)
            .testTag("instagram_story_${reel.user.username}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        InstagramAvatarWithRing(
            imageUrl = reel.user.profilePicUrl,
            fallbackText = reel.user.username,
            size = 62.dp,
            hasActiveStory = true,
            hasUnseenStory = reel.hasUnseen,
            colors = colors,
            blurImages = blurImages
        )
        Text(
            text = reel.user.username,
            color = if (reel.hasUnseen) colors.textPrimary else colors.textSecondary,
            fontSize = 11.5.sp,
            fontWeight = if (reel.hasUnseen) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * Shared tap-to-play Instagram video container with:
 * - No autoplay (shows thumbnail + play button until user taps)
 * - Tap to play / pause
 * - Thin progress bar pinned at the very bottom edge
 * - Accessible 48.dp bottom-edge horizontal drag/tap scrub gesture zone (no Slider)
 */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
internal fun InstagramTapToPlayVideoBox(
    postId: String,
    item: InstagramMediaItem,
    contentDescription: String,
    userAgent: String,
    isMuted: Boolean,
    shouldBlur: Boolean,
    allowPlayback: Boolean,
    colors: SettingsColors,
    accent: Color,
    onToggleMute: () -> Unit,
    onRequestUpgradeMedia: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val ctx = LocalContext.current
    var hasStartedPlaying by remember(postId, item.id) { mutableStateOf(false) }
    var isWaitingForDash by remember(postId, item.id) { mutableStateOf(false) }
    var dashGateCompleted by remember(postId, item.id) { mutableStateOf(item.dashManifest.isNotBlank()) }
    var isPaused by remember(postId, item.id) { mutableStateOf(false) }
    var videoPosMs by remember(postId, item.id) { mutableLongStateOf(0L) }
    var videoDurMs by remember(postId, item.id) { mutableLongStateOf(0L) }
    var seekRequestMs by remember(postId, item.id) { mutableStateOf<Long?>(null) }
    var isScrubbing by remember(postId, item.id) { mutableStateOf(false) }
    var scrubFraction by remember(postId, item.id) { mutableFloatStateOf(0f) }
    var containerWidthPx by remember { mutableFloatStateOf(1f) }
    var imageFailed by remember(item.imageUrl) { mutableStateOf(false) }

    val canPlay = allowPlayback && (item.videoUrl.isNotBlank() || item.dashManifest.isNotBlank())
    val showVideoSurface = hasStartedPlaying && canPlay && (dashGateCompleted || item.dashManifest.isNotBlank())

    // Wait briefly (max 900ms) for DASH upgrade before starting progressive MP4 so we don't download twice
    LaunchedEffect(hasStartedPlaying, item.dashManifest) {
        if (!hasStartedPlaying) return@LaunchedEffect
        if (item.dashManifest.isNotBlank()) {
            dashGateCompleted = true
            isWaitingForDash = false
            return@LaunchedEffect
        }
        if (!dashGateCompleted) {
            isWaitingForDash = true
            kotlinx.coroutines.delay(900L)
            dashGateCompleted = true
            isWaitingForDash = false
        }
    }

    LaunchedEffect(allowPlayback) {
        if (!allowPlayback && hasStartedPlaying) {
            isPaused = true
        }
    }

    val progressFraction = when {
        isScrubbing -> scrubFraction.coerceIn(0f, 1f)
        videoDurMs > 0L -> (videoPosMs.toFloat() / videoDurMs.toFloat()).coerceIn(0f, 1f)
        else -> 0f
    }
    val animatedProgressHeight by animateDpAsState(
        targetValue = if (isScrubbing) 4.dp else 2.5.dp,
        animationSpec = AppMotion.DefaultDpSpec,
        label = "ig_video_progress_height"
    )

    Box(
        modifier = modifier
            .onSizeChanged { containerWidthPx = it.width.toFloat().coerceAtLeast(1f) }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    if (!hasStartedPlaying) {
                        hasStartedPlaying = true
                        isPaused = false
                        onRequestUpgradeMedia()
                    } else {
                        isPaused = !isPaused
                    }
                }
            )
    ) {
        // Always show thumbnail behind / before playback
        if (item.imageUrl.isNotBlank() && !imageFailed) {
            AsyncImage(
                model = remember(item.imageUrl) {
                    InstagramMediaCache.buildImageRequest(
                        context = ctx,
                        url = item.imageUrl,
                        sizePx = null,
                        crossfadeMs = 160
                    )
                },
                onError = { imageFailed = true },
                contentDescription = contentDescription,
                contentScale = ContentScale.FillWidth,
                modifier = Modifier
                    .fillMaxSize()
                    .privacyImageBlur(enabled = shouldBlur)
            )
        } else if (!showVideoSurface) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.buttonContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = appIcon(AppIconRole.GALLERY),
                    contentDescription = null,
                    tint = colors.textSecondary,
                    modifier = Modifier.size(32.dp)
                )
            }
        }

        // Smooth video surface fade-in over thumbnail
        AnimatedVisibility(
            visible = showVideoSurface,
            enter = fadeIn(animationSpec = AppMotion.DefaultFloatSpec),
            exit = fadeOut(animationSpec = AppMotion.DefaultFloatSpec),
            modifier = Modifier.fillMaxSize()
        ) {
            InstagramExoVideoSurface(
                videoUrl = item.videoUrl,
                dashManifest = item.dashManifest,
                userAgent = userAgent,
                isMuted = isMuted,
                isPaused = isPaused,
                blur = shouldBlur,
                loopVideo = true,
                seekToRequestMs = seekRequestMs,
                onSeekApplied = { seekRequestMs = null },
                onPlaybackStateChanged = { _, _, _, posMs, durMs ->
                    if (!isScrubbing) {
                        videoPosMs = posMs
                        videoDurMs = durMs
                    }
                },
                resizeMode = androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIT,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Play / Preparing overlay shown before playback starts or when paused
        AnimatedVisibility(
            visible = !showVideoSurface || isPaused,
            enter = scaleIn(initialScale = 0.88f, animationSpec = AppMotion.DefaultFloatSpec) +
                fadeIn(animationSpec = AppMotion.DefaultFloatSpec),
            exit = scaleOut(targetScale = 0.88f, animationSpec = AppMotion.DefaultFloatSpec) +
                fadeOut(animationSpec = AppMotion.DefaultFloatSpec),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.56f)),
                contentAlignment = Alignment.Center
            ) {
                AnimatedContent(
                    targetState = isWaitingForDash && !showVideoSurface,
                    transitionSpec = {
                        fadeIn(AppMotion.DefaultFloatSpec) togetherWith fadeOut(AppMotion.DefaultFloatSpec)
                    },
                    label = "ig_video_center_state"
                ) { waiting ->
                    if (waiting) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.4.dp,
                            modifier = Modifier.size(24.dp)
                        )
                    } else {
                        Icon(
                            imageVector = appIcon(AppIconRole.PLAY),
                            contentDescription = stringResource(R.string.instagram_play_video_cd),
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
            }
        }

        // Mute toggle (only after playback starts)
        AnimatedVisibility(
            visible = showVideoSurface,
            enter = scaleIn(initialScale = 0.85f, animationSpec = AppMotion.DefaultFloatSpec) +
                fadeIn(animationSpec = AppMotion.DefaultFloatSpec),
            exit = scaleOut(targetScale = 0.85f, animationSpec = AppMotion.DefaultFloatSpec) +
                fadeOut(animationSpec = AppMotion.DefaultFloatSpec),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 6.dp, bottom = 10.dp)
        ) {
            IconButton(
                onClick = onToggleMute,
                modifier = Modifier.testTag("instagram_inline_mute_$postId")
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.6f)),
                    contentAlignment = Alignment.Center
                ) {
                    AnimatedContent(
                        targetState = isMuted,
                        transitionSpec = {
                            (scaleIn(initialScale = 0.8f, animationSpec = AppMotion.DefaultFloatSpec) +
                                fadeIn(AppMotion.DefaultFloatSpec)) togetherWith
                                (scaleOut(targetScale = 0.8f, animationSpec = AppMotion.DefaultFloatSpec) +
                                    fadeOut(AppMotion.DefaultFloatSpec))
                        },
                        label = "ig_inline_mute_icon"
                    ) { muted ->
                        Icon(
                            imageVector = appIcon(
                                if (muted) AppIconRole.VOLUME_MUTE else AppIconRole.VOLUME_UP
                            ),
                            contentDescription = stringResource(
                                if (muted) R.string.instagram_unmute_cd else R.string.instagram_mute_audio_cd
                            ),
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // Scrubbing timestamp pill
        AnimatedVisibility(
            visible = isScrubbing && videoDurMs > 0L,
            enter = fadeIn(animationSpec = AppMotion.DefaultFloatSpec),
            exit = fadeOut(animationSpec = AppMotion.DefaultFloatSpec),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 18.dp)
        ) {
            val previewMs = (scrubFraction * videoDurMs).toLong().coerceIn(0L, videoDurMs)
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.72f))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "${formatVideoClock(previewMs)} / ${formatVideoClock(videoDurMs)}",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // Bottom 48.dp scrub gesture zone (horizontal drag or tap along bottom of video)
        if (showVideoSurface && videoDurMs > 0L) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .align(Alignment.BottomCenter)
                    .pointerInput(postId, item.id, videoDurMs) {
                        detectTapGestures { offset ->
                            val frac = (offset.x / containerWidthPx).coerceIn(0f, 1f)
                            seekRequestMs = (frac * videoDurMs).toLong()
                            videoPosMs = (frac * videoDurMs).toLong()
                        }
                    }
                    .pointerInput(postId, item.id, videoDurMs) {
                        detectHorizontalDragGestures(
                            onDragStart = { offset ->
                                isScrubbing = true
                                scrubFraction = (offset.x / containerWidthPx).coerceIn(0f, 1f)
                            },
                            onDragEnd = {
                                val targetMs = (scrubFraction * videoDurMs).toLong().coerceIn(0L, videoDurMs)
                                seekRequestMs = targetMs
                                videoPosMs = targetMs
                                isScrubbing = false
                            },
                            onDragCancel = {
                                isScrubbing = false
                            },
                            onHorizontalDrag = { change, _ ->
                                change.consume()
                                scrubFraction = (change.position.x / containerWidthPx).coerceIn(0f, 1f)
                            }
                        )
                    }
            )
        }

        // Thin playback progress bar pinned to the very bottom edge
        if (showVideoSurface) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(animatedProgressHeight)
                    .align(Alignment.BottomCenter)
                    .background(Color.White.copy(alpha = 0.28f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progressFraction)
                        .fillMaxSize()
                        .background(if (isScrubbing) accent else Color.White.copy(alpha = 0.94f))
                )
            }
        }
    }
}

private fun formatVideoClock(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return String.format(Locale.US, "%d:%02d", mins, secs)
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
internal fun InstagramPostCard(
    post: InstagramPost,
    userAgent: String,
    colors: SettingsColors,
    accent: Color,
    blurCovers: Boolean,
    isTogglingBookmark: Boolean,
    isInlineVideoActive: Boolean,
    isMuted: Boolean,
    onToggleMute: () -> Unit,
    onOpenProfile: (String) -> Unit,
    onOpenMedia: (InstagramPost) -> Unit,
    onToggleBookmark: (InstagramPost) -> Unit,
    onUpgradeMedia: (InstagramPost) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isBetaPrivacy = LocalBetaTestPrivacy.current
    val shouldBlur = blurCovers || isBetaPrivacy
    val ctx = LocalContext.current
    val pagerState = rememberPagerState(pageCount = { post.mediaItems.size.coerceAtLeast(1) })
    val targetAspect = post.mediaItems.getOrNull(pagerState.currentPage)?.aspectRatio
        ?: post.mediaItems.firstOrNull()?.aspectRatio
        ?: 1f
    val activeAspect by animateFloatAsState(
        targetValue = targetAspect,
        animationSpec = AppMotion.DefaultFloatSpec,
        label = "post_aspect"
    )
    var captionExpanded by remember(post.id) { mutableStateOf(false) }
    var captionOverflowed by remember(post.id) { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.background)
            .testTag("instagram_post_card_${post.id}")
    ) {
        // Author header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clickable {
                    val target = post.owner.username.ifBlank { post.owner.id }
                    if (target.isNotBlank()) onOpenProfile(target)
                }
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            InstagramAvatarWithRing(
                imageUrl = post.owner.profilePicUrl,
                fallbackText = post.owner.username,
                size = 38.dp,
                hasActiveStory = post.owner.hasActiveStory,
                hasUnseenStory = post.owner.hasActiveStory,
                colors = colors,
                blurImages = shouldBlur
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = post.owner.username,
                        color = colors.textPrimary,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (post.owner.isVerified) {
                        Icon(
                            imageVector = appIcon(AppIconRole.VERIFIED),
                            contentDescription = stringResource(R.string.instagram_verified_cd),
                            tint = accent,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                val timeLabel = remember(post.takenAtSeconds) {
                    formatInstagramRelativeTime(post.takenAtSeconds)
                }
                if (timeLabel.isNotEmpty()) {
                    Text(
                        text = timeLabel,
                        color = colors.textSecondary,
                        fontSize = 11.5.sp
                    )
                }
            }
        }

        // Full-bleed edge-to-edge media pager (zero side gaps)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(activeAspect)
                .background(Color.Black)
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { pageIndex ->
                val item = post.mediaItems.getOrNull(pageIndex) ?: return@HorizontalPager
                if (item.isVideo) {
                    InstagramTapToPlayVideoBox(
                        postId = post.id,
                        item = item,
                        contentDescription = post.caption.take(80).ifBlank { post.owner.username },
                        userAgent = userAgent,
                        isMuted = isMuted,
                        shouldBlur = shouldBlur,
                        allowPlayback = isInlineVideoActive && pagerState.currentPage == pageIndex,
                        colors = colors,
                        accent = accent,
                        onToggleMute = onToggleMute,
                        onRequestUpgradeMedia = {
                            if (post.mediaItems.any { it.isVideo && it.dashManifest.isBlank() }) {
                                onUpgradeMedia(post)
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    var imageFailed by remember(item.imageUrl) { mutableStateOf(false) }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable { onOpenMedia(post) }
                    ) {
                        if (item.imageUrl.isNotBlank() && !imageFailed) {
                            AsyncImage(
                                model = remember(item.imageUrl) {
                                    InstagramMediaCache.buildImageRequest(
                                        context = ctx,
                                        url = item.imageUrl,
                                        sizePx = null,
                                        crossfadeMs = 180
                                    )
                                },
                                onError = { imageFailed = true },
                                contentDescription = post.caption.take(80).ifBlank { post.owner.username },
                                contentScale = ContentScale.FillWidth,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .privacyImageBlur(enabled = shouldBlur)
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(colors.buttonContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = appIcon(AppIconRole.GALLERY),
                                    contentDescription = null,
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (post.isCarousel) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.62f))
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "${pagerState.currentPage + 1}/${post.mediaItems.size}",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // Bottom engagement bar: Likes, Comments, Shares, and real Instagram Bookmark button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .clickable { onOpenMedia(post) }
                    .padding(horizontal = 4.dp, vertical = 8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = appIcon(AppIconRole.HEART, isActive = post.hasLiked),
                        contentDescription = stringResource(R.string.instagram_likes_cd),
                        tint = if (post.hasLiked) Color(0xFFFF3040) else colors.textPrimary,
                        modifier = Modifier.size(21.dp)
                    )
                    Text(
                        text = if (post.likeCountDisabled) {
                            stringResource(R.string.instagram_likes_hidden)
                        } else {
                            formatCompactCount(post.likeCount)
                        },
                        color = if (post.likeCountDisabled) colors.textSecondary else colors.textPrimary,
                        fontSize = 13.5.sp,
                        fontWeight = if (post.likeCountDisabled) FontWeight.Normal else FontWeight.SemiBold
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_comment),
                        contentDescription = stringResource(R.string.instagram_comments_cd),
                        tint = colors.textPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = formatCompactCount(post.commentCount),
                        color = colors.textPrimary,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_share),
                        contentDescription = stringResource(R.string.instagram_shares_cd),
                        tint = colors.textPrimary,
                        modifier = Modifier.size(19.dp)
                    )
                    Text(
                        text = formatCompactCount(post.shareCount),
                        color = colors.textPrimary,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            IconButton(
                onClick = { onToggleBookmark(post) },
                enabled = !isTogglingBookmark,
                modifier = Modifier.testTag("instagram_bookmark_${post.id}")
            ) {
                val bookmarkTint by animateColorAsState(
                    targetValue = if (post.hasSaved) accent else colors.textPrimary,
                    animationSpec = AppMotion.DefaultColorSpec,
                    label = "ig_bookmark_tint"
                )
                AnimatedContent(
                    targetState = when {
                        isTogglingBookmark -> 0
                        post.hasSaved -> 1
                        else -> 2
                    },
                    transitionSpec = {
                        (scaleIn(initialScale = 0.78f, animationSpec = AppMotion.DefaultFloatSpec) +
                            fadeIn(AppMotion.DefaultFloatSpec)) togetherWith
                            (scaleOut(targetScale = 0.78f, animationSpec = AppMotion.DefaultFloatSpec) +
                                fadeOut(AppMotion.DefaultFloatSpec))
                    },
                    label = "ig_bookmark_state"
                ) { state ->
                    if (state == 0) {
                        CircularProgressIndicator(
                            color = accent,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Icon(
                            imageVector = appIcon(AppIconRole.BOOKMARK, isActive = state == 1),
                            contentDescription = stringResource(R.string.instagram_bookmark_cd),
                            tint = bookmarkTint,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }

        if (post.caption.isNotBlank()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize(animationSpec = AppMotion.DefaultIntSizeSpec)
                    .clickable(enabled = captionOverflowed || captionExpanded) {
                        captionExpanded = !captionExpanded
                    }
                    .padding(start = 14.dp, end = 14.dp, bottom = 10.dp)
            ) {
                Text(
                    text = post.caption,
                    color = colors.textPrimary,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    maxLines = if (captionExpanded) Int.MAX_VALUE else 4,
                    overflow = TextOverflow.Ellipsis,
                    onTextLayout = { layout ->
                        if (!captionExpanded && layout.hasVisualOverflow) {
                            captionOverflowed = true
                        }
                    }
                )
                if (captionOverflowed) {
                    Text(
                        text = stringResource(
                            if (captionExpanded) R.string.instagram_caption_less else R.string.instagram_caption_more
                        ),
                        color = colors.textSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
        } else {
            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

/**
 * Grid tile matching Onlyhaven's CreatorDetailsScreen media grid UI language exactly:
 * 4:5 aspect ratio, 3.dp corner radius, cardBg base, shimmer fade-in reveal,
 * and shadowed top-end media badge icon with no circular background pill.
 */
@Composable
internal fun InstagramGridTile(
    post: InstagramPost,
    colors: SettingsColors,
    blurCovers: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalVaultPalette.current
    val isBetaPrivacy = LocalBetaTestPrivacy.current
    val ctx = LocalContext.current
    var isLoaded by remember(post.coverUrl) { mutableStateOf(false) }
    var tileFailed by remember(post.coverUrl) { mutableStateOf(false) }
    var wasMemoryCacheHit by remember(post.coverUrl) { mutableStateOf(false) }

    val imageAlpha by animateFloatAsState(
        targetValue = if (isLoaded && !tileFailed) 1f else 0f,
        animationSpec = if (wasMemoryCacheHit) {
            androidx.compose.animation.core.snap()
        } else {
            AppMotion.DefaultFloatSpec
        },
        label = "ig_grid_tile_alpha"
    )
    val showShimmer by remember(post.coverUrl) {
        derivedStateOf { imageAlpha < 0.99f }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(4f / 5f)
            .clip(RoundedCornerShape(3.dp))
            .background(palette.cardBg)
            .clickable(onClick = onClick)
            .testTag("instagram_grid_tile_${post.id}")
    ) {
        if (showShimmer && !tileFailed) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = 1f - imageAlpha }
                    .sharedShimmerBackground()
            )
        }

        val gridImageUrl = post.thumbUrl
        if (gridImageUrl.isNotBlank() && !tileFailed) {
            AsyncImage(
                model = remember(gridImageUrl) {
                    InstagramMediaCache.buildImageRequest(
                        context = ctx,
                        url = gridImageUrl,
                        sizePx = 480,
                        crossfadeMs = 160
                    )
                },
                onSuccess = { state ->
                    if (state.result.dataSource == DataSource.MEMORY_CACHE) {
                        wasMemoryCacheHit = true
                    }
                    isLoaded = true
                    tileFailed = false
                },
                onError = {
                    isLoaded = true
                    tileFailed = true
                },
                contentDescription = post.caption.take(60).ifBlank { post.owner.username },
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = imageAlpha }
                    .privacyImageBlur(enabled = blurCovers || isBetaPrivacy)
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.cardBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = appIcon(AppIconRole.ERROR),
                    contentDescription = null,
                    tint = palette.textSecondary.copy(alpha = 0.45f),
                    modifier = Modifier.size(24.dp)
                )
            }
        }

        if (post.isCarousel) {
            InstagramMediaBadgeIcon(
                imageVector = appIcon(AppIconRole.CAROUSEL, isActive = true),
                contentDescription = stringResource(R.string.instagram_carousel_tile_cd),
                modifier = Modifier.align(Alignment.TopEnd)
            )
        } else if (post.isReel || post.isVideo) {
            InstagramMediaBadgeIcon(
                imageVector = appIcon(AppIconRole.VIDEOCAM, isActive = true),
                contentDescription = stringResource(
                    if (post.isReel) R.string.instagram_reel_tile_cd else R.string.instagram_video_tile_cd
                ),
                modifier = Modifier.align(Alignment.TopEnd)
            )
        }
    }
}

@Composable
private fun InstagramMediaBadgeIcon(
    imageVector: ImageVector,
    contentDescription: String,
    modifier: Modifier = Modifier,
    padding: Dp = 6.dp
) {
    Box(
        modifier = modifier
            .padding(padding)
            .size(24.dp)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.45f),
                            Color.Black.copy(alpha = 0.16f),
                            Color.Transparent
                        ),
                        center = Offset(size.width / 2f, size.height / 2f + 1.5f),
                        radius = size.minDimension * 0.65f
                    )
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = imageVector,
            contentDescription = null,
            tint = Color.Black.copy(alpha = 0.55f),
            modifier = Modifier
                .offset(x = 0.5.dp, y = 1.25.dp)
                .size(20.dp)
        )
        Icon(
            imageVector = imageVector,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
internal fun InstagramNoticeCard(
    title: String,
    subtitle: String,
    actionLabel: String,
    onAction: () -> Unit,
    colors: SettingsColors,
    useInstagramIcon: Boolean = false,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    GroupedCard(
        modifier = modifier.fillMaxWidth(),
        colors = colors,
        contentPadding = PaddingValues(horizontal = 22.dp, vertical = 26.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(colors.buttonContainer),
                contentAlignment = Alignment.Center
            ) {
                if (useInstagramIcon) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_instagram),
                        contentDescription = null,
                        tint = colors.textPrimary,
                        modifier = Modifier.size(28.dp)
                    )
                } else {
                    Icon(
                        imageVector = appIcon(AppIconRole.WARNING),
                        contentDescription = null,
                        tint = colors.textPrimary,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
            Text(
                text = title,
                color = colors.textPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                color = colors.textSecondary,
                fontSize = 13.sp,
                lineHeight = 18.5.sp,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!secondaryActionLabel.isNullOrBlank() && onSecondaryAction != null) {
                    Button(
                        onClick = onSecondaryAction,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.buttonContainer,
                            contentColor = colors.textPrimary
                        ),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text(secondaryActionLabel, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
                    }
                }
                Button(
                    onClick = onAction,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primaryButtonBg,
                        contentColor = colors.primaryButtonText
                    ),
                    modifier = Modifier.height(48.dp).testTag("instagram_notice_primary_button")
                ) {
                    Text(actionLabel, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                }
            }
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun InstagramProfileLookupSheet(
    colors: SettingsColors,
    onOpenUsername: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var input by remember { mutableStateOf("") }
    val (cleanUsername, validationStatus) = remember(input) {
        InstagramClient.validateProfileInput(input)
    }
    val errorText = when (validationStatus) {
        InstagramClient.ProfileInputValidation.MEDIA_URL -> stringResource(R.string.instagram_lookup_invalid_media)
        InstagramClient.ProfileInputValidation.INVALID_CHARS -> stringResource(R.string.instagram_lookup_invalid_chars)
        else -> null
    }

    SettingsModalBottomSheet(
        title = stringResource(R.string.instagram_lookup_title),
        subtitle = stringResource(R.string.instagram_lookup_hint),
        onDismissRequest = onDismiss,
        colors = colors
    ) {
        OutlinedTextField(
            value = input,
            onValueChange = { input = it },
            singleLine = true,
            isError = errorText != null,
            supportingText = errorText?.let { msg ->
                { Text(text = msg, color = colors.danger, fontSize = 11.5.sp) }
            },
            placeholder = { Text(stringResource(R.string.instagram_lookup_placeholder), color = colors.textSecondary) },
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = colors.textPrimary,
                unfocusedTextColor = colors.textPrimary,
                focusedBorderColor = colors.textPrimary,
                unfocusedBorderColor = colors.divider,
                focusedContainerColor = colors.buttonContainer,
                unfocusedContainerColor = colors.buttonContainer
            ),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(
                onGo = {
                    if (cleanUsername.isNotBlank()) {
                        onOpenUsername(cleanUsername)
                        onDismiss()
                    }
                }
            ),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().testTag("instagram_profile_lookup_input")
        )
        Spacer(modifier = Modifier.height(14.dp))
        Button(
            onClick = {
                if (cleanUsername.isNotBlank()) {
                    onOpenUsername(cleanUsername)
                    onDismiss()
                }
            },
            enabled = cleanUsername.isNotBlank(),
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.primaryButtonBg,
                contentColor = colors.primaryButtonText
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("instagram_profile_lookup_go_button")
        ) {
            Text(
                text = if (cleanUsername.isNotBlank()) "Open @$cleanUsername" else stringResource(R.string.instagram_lookup_open),
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
    }
}

private enum class CloudSessionDialogMode {
    RESTORE_LEGACY_PASSPHRASE
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun InstagramAccountSheet(
    session: InstagramSession,
    colors: SettingsColors,
    onSignInWeb: () -> Unit,
    onOpenOwnProfile: (String) -> Unit,
    onSignOut: () -> Unit,
    onDismiss: () -> Unit,
    isSupabaseAuthenticated: Boolean = false,
    cloudSyncStatus: com.example.ui.MainViewModel.InstagramCloudSyncStatus =
        com.example.ui.MainViewModel.InstagramCloudSyncStatus(),
    onRetryAutoBackup: (() -> Unit)? = null,
    onAutoRestoreFromCloud: (suspend () -> Result<InstagramSession>)? = null,
    onRestoreFromCloud: (suspend (String) -> Result<InstagramSession>)? = null,
    onRemoveFromCloud: (suspend () -> Result<Unit>)? = null,
    onCloudSessionRestored: ((InstagramSession) -> Unit)? = null
) {
    val isBetaPrivacy = LocalBetaTestPrivacy.current
    val scope = rememberCoroutineScope()
    var showSignOutConfirm by remember { mutableStateOf(false) }
    var showRemoveCloudConfirm by remember { mutableStateOf(false) }
    var cloudDialogMode by remember { mutableStateOf<CloudSessionDialogMode?>(null) }
    var cloudPassphrase by remember { mutableStateOf("") }
    var cloudBusy by remember { mutableStateOf(false) }
    var cloudStatus by remember { mutableStateOf<String?>(null) }
    var cloudStatusIsError by remember { mutableStateOf(false) }
    var localHasCloudBackup by remember(cloudSyncStatus.hasCloudBackup) {
        mutableStateOf(cloudSyncStatus.hasCloudBackup)
    }
    var passphraseVisible by remember { mutableStateOf(false) }

    val savedAgeLabel = remember(session.savedAtMs) {
        if (session.savedAtMs > 0L) formatInstagramRelativeTime(session.savedAtMs / 1000L) else ""
    }

    SettingsModalBottomSheet(
        title = stringResource(R.string.instagram_account_title),
        subtitle = if (session.isLoggedIn) {
            if (session.username.isNotBlank()) "@${session.username}" else stringResource(R.string.instagram_session_active)
        } else {
            "Not signed in"
        },
        onDismissRequest = onDismiss,
        colors = colors
    ) {
        if (session.isLoggedIn) {
            GroupedCard(
                colors = colors,
                contentPadding = PaddingValues(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    InstagramAvatarWithRing(
                        imageUrl = session.profilePicUrl,
                        fallbackText = session.username.ifBlank { session.dsUserId },
                        size = 48.dp,
                        hasActiveStory = false,
                        hasUnseenStory = false,
                        colors = colors,
                        blurImages = isBetaPrivacy
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = session.fullName.ifBlank {
                                if (session.username.isNotBlank()) "@${session.username}" else stringResource(R.string.instagram_session_active)
                            },
                            color = colors.textPrimary,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = buildString {
                                if (session.username.isNotBlank()) append("@${session.username}")
                                if (savedAgeLabel.isNotBlank()) {
                                    if (isNotEmpty()) append(" • ")
                                    append(stringResource(R.string.instagram_session_saved_fmt, savedAgeLabel))
                                } else if (isEmpty()) {
                                    append(stringResource(R.string.instagram_session_active))
                                }
                            },
                            color = colors.textSecondary,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        SettingsSectionHeader(text = "Account")
        GroupedCard(colors = colors) {
            if (session.isLoggedIn) {
                val ownTarget = session.username.ifBlank { session.dsUserId.ifBlank { "me" } }
                SettingsBottomSheetOptionRow(
                    title = stringResource(R.string.instagram_view_my_profile),
                    subtitle = if (session.username.isNotBlank()) "@${session.username}" else "View your Instagram profile",
                    iconRole = AppIconRole.ACTOR,
                    onClick = {
                        onDismiss()
                        onOpenOwnProfile(ownTarget)
                    },
                    colors = colors
                )
                SettingsDivider(colors = colors)
            }
            SettingsBottomSheetOptionRow(
                title = if (session.isLoggedIn) stringResource(R.string.instagram_refresh_session) else stringResource(R.string.instagram_sign_in_web),
                subtitle = "Opens instagram.com in WebView to capture session cookies securely",
                iconRole = AppIconRole.LANGUAGE_WEB,
                onClick = {
                    onDismiss()
                    onSignInWeb()
                },
                colors = colors
            )
            if (session.isLoggedIn) {
                SettingsDivider(colors = colors)
                SettingsBottomSheetOptionRow(
                    title = stringResource(R.string.instagram_sign_out),
                    subtitle = "Removes encrypted cookies from this device only",
                    iconRole = AppIconRole.DELETE,
                    danger = true,
                    onClick = { showSignOutConfirm = true },
                    colors = colors
                )
            }
        }

        if (isSupabaseAuthenticated) {
            Spacer(modifier = Modifier.height(12.dp))
            SettingsSectionHeader(text = stringResource(R.string.instagram_cloud_sync_section))
            val lastSyncAge = remember(cloudSyncStatus.lastSyncedAtMs) {
                if (cloudSyncStatus.lastSyncedAtMs > 0L) {
                    formatInstagramRelativeTime(cloudSyncStatus.lastSyncedAtMs / 1000L)
                } else {
                    ""
                }
            }
            val autoSyncTitle = when {
                cloudSyncStatus.isSyncing -> stringResource(R.string.instagram_cloud_auto_sync_syncing)
                !cloudSyncStatus.errorMessage.isNullOrBlank() -> stringResource(R.string.instagram_cloud_auto_sync_failed)
                session.isLoggedIn -> stringResource(R.string.instagram_cloud_auto_sync_title)
                else -> stringResource(R.string.instagram_cloud_auto_sync_ready)
            }
            val autoSyncSubtitle = when {
                cloudSyncStatus.isSyncing -> stringResource(R.string.instagram_cloud_auto_sync_subtitle)
                !cloudSyncStatus.errorMessage.isNullOrBlank() -> cloudSyncStatus.errorMessage.orEmpty()
                session.isLoggedIn && lastSyncAge.isNotBlank() ->
                    stringResource(R.string.instagram_cloud_auto_sync_synced_fmt, lastSyncAge)
                session.isLoggedIn -> stringResource(R.string.instagram_cloud_auto_sync_subtitle)
                else -> stringResource(R.string.instagram_cloud_auto_sync_ready_subtitle)
            }
            GroupedCard(colors = colors) {
                SettingsBottomSheetOptionRow(
                    title = autoSyncTitle,
                    subtitle = autoSyncSubtitle,
                    showSubtitle = !cloudSyncStatus.errorMessage.isNullOrBlank() ||
                        (session.isLoggedIn && lastSyncAge.isNotBlank()),
                    iconRole = AppIconRole.CLOUD_SYNC,
                    danger = !cloudSyncStatus.errorMessage.isNullOrBlank() && !cloudSyncStatus.isSyncing,
                    onClick = {
                        if (session.isLoggedIn && !cloudSyncStatus.isSyncing) {
                            onRetryAutoBackup?.invoke()
                        }
                    },
                    colors = colors
                )
                if (onAutoRestoreFromCloud != null || onRestoreFromCloud != null) {
                    SettingsDivider(colors = colors)
                    SettingsBottomSheetOptionRow(
                        title = stringResource(R.string.instagram_cloud_restore_title),
                        subtitle = if (localHasCloudBackup) {
                            stringResource(R.string.instagram_cloud_restore_available)
                        } else {
                            stringResource(R.string.instagram_cloud_restore_check)
                        },
                        iconRole = AppIconRole.DOWNLOAD,
                        onClick = {
                            if (cloudBusy) return@SettingsBottomSheetOptionRow
                            scope.launch {
                                cloudBusy = true
                                cloudStatus = null
                                cloudStatusIsError = false
                                val autoRes = onAutoRestoreFromCloud?.invoke()
                                if (autoRes != null && autoRes.isSuccess) {
                                    val restored = autoRes.getOrThrow()
                                    localHasCloudBackup = true
                                    cloudStatus = "Instagram session restored from Supabase."
                                    cloudStatusIsError = false
                                    onCloudSessionRestored?.invoke(restored)
                                    onDismiss()
                                } else {
                                    val msg = autoRes?.exceptionOrNull()?.message.orEmpty()
                                    if (msg.contains("No Instagram cloud session", ignoreCase = true) ||
                                        msg.contains("Sign in to Supabase", ignoreCase = true) ||
                                        msg.contains("expired", ignoreCase = true)
                                    ) {
                                        cloudStatus = msg.ifBlank { "No cloud session found." }
                                        cloudStatusIsError = true
                                    } else if (onRestoreFromCloud != null) {
                                        // Fallback prompt only for legacy manually passphrase-encrypted backups
                                        cloudPassphrase = ""
                                        cloudDialogMode = CloudSessionDialogMode.RESTORE_LEGACY_PASSPHRASE
                                    } else {
                                        cloudStatus = msg.ifBlank { "Could not restore session." }
                                        cloudStatusIsError = true
                                    }
                                }
                                cloudBusy = false
                            }
                        },
                        colors = colors
                    )
                }
                if (localHasCloudBackup && onRemoveFromCloud != null) {
                    SettingsDivider(colors = colors)
                    SettingsBottomSheetOptionRow(
                        title = stringResource(R.string.instagram_cloud_remove_title),
                        subtitle = stringResource(R.string.instagram_cloud_remove_subtitle),
                        iconRole = AppIconRole.DELETE,
                        danger = true,
                        onClick = { showRemoveCloudConfirm = true },
                        colors = colors
                    )
                }
            }
            AnimatedContent(
                targetState = cloudStatus,
                transitionSpec = {
                    fadeIn(AppMotion.DefaultFloatSpec) togetherWith fadeOut(AppMotion.DefaultFloatSpec)
                },
                label = "ig_cloud_status"
            ) { statusText ->
                if (!statusText.isNullOrBlank()) {
                    Text(
                        text = statusText,
                        color = if (cloudStatusIsError) colors.danger else colors.textSecondary,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 6.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.instagram_account_local_note),
            color = colors.textSecondary,
            fontSize = 11.5.sp,
            lineHeight = 16.sp,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        Spacer(modifier = Modifier.height(8.dp))
    }

    if (cloudDialogMode == CloudSessionDialogMode.RESTORE_LEGACY_PASSPHRASE) {
        AlertDialog(
            onDismissRequest = { if (!cloudBusy) cloudDialogMode = null },
            containerColor = colors.sheetBackground,
            titleContentColor = colors.textPrimary,
            textContentColor = colors.textSecondary,
            title = {
                Text(
                    text = stringResource(R.string.instagram_cloud_restore_title),
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.instagram_cloud_passphrase_restore_hint),
                        fontSize = 13.sp,
                        color = colors.textSecondary
                    )
                    OutlinedTextField(
                        value = cloudPassphrase,
                        onValueChange = {
                            cloudPassphrase = it
                            if (cloudStatusIsError) {
                                cloudStatus = null
                                cloudStatusIsError = false
                            }
                        },
                        singleLine = true,
                        enabled = !cloudBusy,
                        visualTransformation = if (passphraseVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done
                        ),
                        trailingIcon = {
                            IconButton(onClick = { passphraseVisible = !passphraseVisible }) {
                                Icon(
                                    imageVector = appIcon(
                                        if (passphraseVisible) AppIconRole.VISIBILITY_OFF else AppIconRole.VISIBILITY
                                    ),
                                    contentDescription = if (passphraseVisible) "Hide passphrase" else "Show passphrase",
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        },
                        placeholder = {
                            Text(stringResource(R.string.instagram_cloud_passphrase_placeholder), color = colors.textSecondary)
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = colors.textPrimary,
                            unfocusedTextColor = colors.textPrimary,
                            focusedBorderColor = colors.textPrimary,
                            unfocusedBorderColor = colors.divider,
                            focusedContainerColor = colors.buttonContainer,
                            unfocusedContainerColor = colors.buttonContainer
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("instagram_cloud_passphrase_input")
                    )
                    if (cloudStatusIsError && !cloudStatus.isNullOrBlank()) {
                        Text(
                            text = cloudStatus.orEmpty(),
                            color = colors.danger,
                            fontSize = 12.sp
                        )
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { cloudDialogMode = null },
                    enabled = !cloudBusy
                ) {
                    Text(stringResource(R.string.instagram_cancel), color = colors.textSecondary)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (cloudBusy) return@Button
                        scope.launch {
                            cloudBusy = true
                            cloudStatus = null
                            cloudStatusIsError = false
                            val res = onRestoreFromCloud?.invoke(cloudPassphrase)
                                ?: Result.failure(IllegalStateException("Cloud sync unavailable."))
                            res.onSuccess { restored ->
                                localHasCloudBackup = true
                                cloudStatus = "Instagram session restored from Supabase."
                                cloudStatusIsError = false
                                cloudDialogMode = null
                                onCloudSessionRestored?.invoke(restored)
                                onDismiss()
                            }.onFailure { err ->
                                cloudStatus = err.message ?: "Could not restore session."
                                cloudStatusIsError = true
                            }
                            cloudBusy = false
                        }
                    },
                    enabled = !cloudBusy && cloudPassphrase.isNotEmpty(),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primaryButtonBg,
                        contentColor = colors.primaryButtonText
                    ),
                    modifier = Modifier.testTag("instagram_cloud_passphrase_confirm")
                ) {
                    if (cloudBusy) {
                        CircularProgressIndicator(
                            color = colors.primaryButtonText,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                    } else {
                        Text(
                            text = "Decrypt & Restore",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        )
    }

    if (showRemoveCloudConfirm) {
        AlertDialog(
            onDismissRequest = { if (!cloudBusy) showRemoveCloudConfirm = false },
            containerColor = colors.sheetBackground,
            titleContentColor = colors.textPrimary,
            textContentColor = colors.textSecondary,
            title = { Text(stringResource(R.string.instagram_cloud_remove_confirm_title), fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(R.string.instagram_cloud_remove_confirm_body)) },
            dismissButton = {
                TextButton(
                    onClick = { showRemoveCloudConfirm = false },
                    enabled = !cloudBusy
                ) {
                    Text(stringResource(R.string.instagram_cancel), color = colors.textSecondary)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            cloudBusy = true
                            val res = onRemoveFromCloud?.invoke()
                                ?: Result.failure(IllegalStateException("Cloud sync unavailable."))
                            res.onSuccess {
                                localHasCloudBackup = false
                                cloudStatus = "Cloud session backup removed."
                                cloudStatusIsError = false
                            }.onFailure { err ->
                                cloudStatus = err.message ?: "Could not remove cloud backup."
                                cloudStatusIsError = true
                            }
                            cloudBusy = false
                            showRemoveCloudConfirm = false
                        }
                    },
                    enabled = !cloudBusy,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.danger,
                        contentColor = Color.White
                    )
                ) {
                    Text("Remove", fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    if (showSignOutConfirm) {
        AlertDialog(
            onDismissRequest = { showSignOutConfirm = false },
            containerColor = colors.sheetBackground,
            titleContentColor = colors.textPrimary,
            textContentColor = colors.textSecondary,
            title = { Text(stringResource(R.string.instagram_sign_out_confirm_title), fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(R.string.instagram_sign_out_confirm_body)) },
            dismissButton = {
                TextButton(onClick = { showSignOutConfirm = false }) {
                    Text(stringResource(R.string.instagram_cancel), color = colors.textSecondary)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSignOutConfirm = false
                        onDismiss()
                        onSignOut()
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.danger,
                        contentColor = Color.White
                    )
                ) {
                    Text(stringResource(R.string.instagram_sign_out), fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

internal fun formatCompactCount(count: Long): String {
    return when {
        count >= 1_000_000L -> String.format(Locale.US, "%.1fM", count / 1_000_000.0).replace(".0M", "M")
        count >= 10_000L -> String.format(Locale.US, "%.1fK", count / 1_000.0).replace(".0K", "K")
        count >= 1_000L -> String.format(Locale.US, "%,d", count)
        else -> count.toString()
    }
}

internal fun formatInstagramRelativeTime(takenAtSeconds: Long): String {
    if (takenAtSeconds <= 0L) return ""
    val diffMs = (System.currentTimeMillis() - (takenAtSeconds * 1000L)).coerceAtLeast(0L)
    val mins = TimeUnit.MILLISECONDS.toMinutes(diffMs)
    val hours = TimeUnit.MILLISECONDS.toHours(diffMs)
    val days = TimeUnit.MILLISECONDS.toDays(diffMs)
    return when {
        mins < 1 -> "Just now"
        mins < 60 -> "${mins}m"
        hours < 24 -> "${hours}h"
        days < 7 -> "${days}d"
        else -> "${days / 7}w"
    }
}
