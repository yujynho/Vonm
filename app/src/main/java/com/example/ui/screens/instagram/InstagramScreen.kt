package com.example.ui.screens.instagram

import android.content.Context
import android.content.ContextWrapper
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.network.InstagramClient
import com.example.network.InstagramPost
import com.example.ui.MainViewModel
import com.example.ui.components.AppMotion
import com.example.ui.components.GroupedCard
import com.example.ui.components.HeaderActionIconButton
import com.example.ui.components.SafeScreenBackHandler
import com.example.ui.components.SettingsCircleIconButton
import com.example.ui.components.SettingsColors
import com.example.ui.components.SettingsSectionHeader
import com.example.ui.components.SettingsTokens
import com.example.ui.components.TopheadInlineSearchFocusEffect
import com.example.ui.components.TopheadInlineSearchRow
import com.example.ui.components.rememberSettingsColors
import com.example.ui.components.topheadInlineSearchTransitionSpec
import com.example.ui.theme.LocalAccentColor
import com.example.ui.theme.appHeaderBackground
import com.example.ui.theme.appInnerSurfaceBackground
import com.example.ui.theme.appScaffoldContainerColor
import com.example.ui.theme.appScreenBackground
import com.example.ui.theme.icons.AppIconRole
import com.example.ui.theme.icons.appIcon

@Composable
internal fun rememberInstagramViewModel(): InstagramViewModel {
    val context = LocalContext.current
    val owner = remember(context) { context.findComponentActivity() }
    return if (owner != null) {
        viewModel(viewModelStoreOwner = owner)
    } else {
        viewModel()
    }
}

private tailrec fun Context.findComponentActivity(): ComponentActivity? = when (this) {
    is ComponentActivity -> this
    is ContextWrapper -> baseContext.findComponentActivity()
    else -> null
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InstagramScreen(
    mainViewModel: MainViewModel,
    onOpenProfile: (String) -> Unit,
    onOpenSaved: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val igViewModel = rememberInstagramViewModel()
    val state by igViewModel.hubState.collectAsStateWithLifecycle()
    val appSettings by mainViewModel.settings.collectAsStateWithLifecycle()
    val supabaseState by mainViewModel.supabaseSyncState.collectAsStateWithLifecycle()
    val cloudSyncStatus by mainViewModel.instagramCloudSyncStatus.collectAsStateWithLifecycle()
    val colors = rememberSettingsColors()
    val accent = LocalAccentColor.current
    val context = LocalContext.current

    var showLoginSheet by rememberSaveable { mutableStateOf(false) }
    var loginInitialUrl by rememberSaveable { mutableStateOf(InstagramClient.LOGIN_URL) }
    var showAccountSheet by rememberSaveable { mutableStateOf(false) }
    var isSearchActive by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var activePostViewerId by rememberSaveable { mutableStateOf<String?>(null) }

    val searchFocusRequester = remember { FocusRequester() }
    TopheadInlineSearchFocusEffect(
        isSearchActive = isSearchActive,
        focusRequester = searchFocusRequester
    )

    val activePostViewer: InstagramPost? = remember(activePostViewerId, state.feedPosts, state.savedPosts) {
        val targetId = activePostViewerId ?: return@remember null
        state.feedPosts.firstOrNull { it.id == targetId }
            ?: state.savedPosts.firstOrNull { it.id == targetId }
    }

    val submitHeaderSearch: () -> Unit = {
        val (cleanUsername, validation) = InstagramClient.validateProfileInput(searchQuery)
        when (validation) {
            InstagramClient.ProfileInputValidation.VALID -> {
                isSearchActive = false
                searchQuery = ""
                onOpenProfile(cleanUsername)
            }
            InstagramClient.ProfileInputValidation.MEDIA_URL -> {
                Toast.makeText(
                    context,
                    context.getString(R.string.instagram_lookup_invalid_media),
                    Toast.LENGTH_SHORT
                ).show()
            }
            InstagramClient.ProfileInputValidation.INVALID_CHARS -> {
                Toast.makeText(
                    context,
                    context.getString(R.string.instagram_lookup_invalid_chars),
                    Toast.LENGTH_SHORT
                ).show()
            }
            InstagramClient.ProfileInputValidation.EMPTY -> Unit
        }
    }

    SafeScreenBackHandler(
        enabled = isSearchActive && activePostViewer == null && state.activeStoryReel == null && !showLoginSheet,
        onBack = {
            isSearchActive = false
            searchQuery = ""
        }
    )

    SafeScreenBackHandler(
        enabled = !isSearchActive && activePostViewer == null && state.activeStoryReel == null && !showLoginSheet,
        onBack = onBack
    )

    LaunchedEffect(
        state.session.isLoggedIn,
        state.session.sessionId,
        state.session.csrfToken,
        state.session.username,
        supabaseState.isAuthenticated
    ) {
        if (state.session.isLoggedIn) {
            igViewModel.ensureInitialLoad()
            if (supabaseState.isAuthenticated) {
                mainViewModel.autoBackupInstagramSessionToSupabase()
            }
        } else if (supabaseState.isAuthenticated) {
            mainViewModel.refreshInstagramCloudSyncStatus()
        }
    }

    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val subtitleText: String? = if (!state.session.isLoggedIn) "Sign in via Web" else null

    val allowInlineVideo = activePostViewer == null &&
        state.activeStoryReel == null &&
        !showLoginSheet &&
        !showAccountSheet

    Box(modifier = modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.fillMaxSize().appScreenBackground(colors.background),
            containerColor = appScaffoldContainerColor(colors.background),
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .appInnerSurfaceBackground(colors.background)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .appHeaderBackground(colors.background)
                            .padding(top = statusTop)
                    ) {
                        val isRadialNavEnabled = com.example.ui.screens.LocalIsRadialNavEnabled.current
                        AnimatedContent(
                            targetState = isSearchActive,
                            transitionSpec = topheadInlineSearchTransitionSpec(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 600.dp)
                                .height(SettingsTokens.TopBarHeight)
                                .align(Alignment.Center),
                            label = "instagram_header_search"
                        ) { searching ->
                            if (searching) {
                                TopheadInlineSearchRow(
                                    searchQuery = searchQuery,
                                    onSearchQueryChange = { searchQuery = it },
                                    onCloseSearch = {
                                        isSearchActive = false
                                        searchQuery = ""
                                    },
                                    placeholder = stringResource(R.string.instagram_lookup_placeholder),
                                    focusRequester = searchFocusRequester,
                                    searchInputTestTag = "instagram_header_search_input",
                                    closeSearchTestTag = "instagram_header_search_close",
                                    clearSearchTestTag = "instagram_header_search_clear",
                                    onSearchSubmit = submitHeaderSearch,
                                    colors = colors
                                )
                            } else {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 10.dp)
                                ) {
                                    if (!isRadialNavEnabled) {
                                        SettingsCircleIconButton(
                                            icon = appIcon(AppIconRole.BACK),
                                            contentDescription = "Back",
                                            onClick = onBack,
                                            colors = colors,
                                            modifier = Modifier.testTag("instagram_back_button")
                                        )
                                    }
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(
                                                start = if (isRadialNavEnabled) 8.dp else 10.dp,
                                                end = 6.dp
                                            )
                                    ) {
                                        Text(
                                            text = stringResource(R.string.instagram_title),
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 18.sp
                                            ),
                                            color = colors.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (subtitleText != null) {
                                            Text(
                                                text = subtitleText,
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.Medium
                                                ),
                                                color = colors.textSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    HeaderActionIconButton(
                                        onClick = onOpenSaved,
                                        containerColor = colors.buttonContainer,
                                        colors = colors,
                                        modifier = Modifier.testTag("instagram_header_saved_button")
                                    ) { iconSize, _ ->
                                        Icon(
                                            imageVector = appIcon(AppIconRole.BOOKMARK),
                                            contentDescription = stringResource(R.string.instagram_open_saved_cd),
                                            tint = colors.textPrimary,
                                            modifier = Modifier.size(iconSize)
                                        )
                                    }
                                    HeaderActionIconButton(
                                        onClick = { isSearchActive = true },
                                        containerColor = colors.buttonContainer,
                                        colors = colors,
                                        modifier = Modifier.testTag("instagram_lookup_profile_button")
                                    ) { iconSize, _ ->
                                        Icon(
                                            imageVector = appIcon(AppIconRole.SEARCH),
                                            contentDescription = stringResource(R.string.instagram_search_profile_cd),
                                            tint = colors.textPrimary,
                                            modifier = Modifier.size(iconSize)
                                        )
                                    }
                                    HeaderActionIconButton(
                                        onClick = { showAccountSheet = true },
                                        containerColor = colors.buttonContainer,
                                        colors = colors,
                                        modifier = Modifier.testTag("instagram_account_button")
                                    ) { iconSize, _ ->
                                        Icon(
                                            imageVector = appIcon(AppIconRole.ACTOR),
                                            contentDescription = stringResource(R.string.instagram_account_cd),
                                            tint = colors.textPrimary,
                                            modifier = Modifier.size(iconSize)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        ) { paddingValues ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = paddingValues.calculateTopPadding())
                    .navigationBarsPadding()
                    .clipToBounds()
            ) {
                AnimatedContent(
                    targetState = state.session.isLoggedIn,
                    transitionSpec = {
                        (fadeIn(AppMotion.DefaultFloatSpec) +
                            slideInVertically(AppMotion.DefaultIntOffsetSpec) { (it * 0.04f).toInt() }) togetherWith
                            (fadeOut(AppMotion.DefaultFloatSpec) +
                                slideOutVertically(AppMotion.DefaultIntOffsetSpec) { -(it * 0.04f).toInt() })
                    },
                    modifier = Modifier.fillMaxSize(),
                    label = "instagram_auth_feed_transition"
                ) { loggedIn ->
                    if (!loggedIn) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = SettingsTokens.PageGutter, vertical = 28.dp),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            InstagramNoticeCard(
                                title = "Connect Instagram",
                                subtitle = "Sign in through Instagram Web to browse your Feed, Stories, Actor Profiles, and account Bookmarks (Saved).",
                                actionLabel = stringResource(R.string.instagram_sign_in_web),
                                onAction = {
                                    loginInitialUrl = InstagramClient.LOGIN_URL
                                    showLoginSheet = true
                                },
                                colors = colors,
                                useInstagramIcon = true,
                                modifier = Modifier.widthIn(max = 520.dp)
                            )
                        }
                    } else {
                        InstagramFeedTabContent(
                            state = state,
                            colors = colors,
                            accent = accent,
                            blurCovers = appSettings.blurCovers,
                            allowInlineVideo = allowInlineVideo,
                            onRefresh = { igViewModel.refreshFeedAndStories(force = true) },
                            onRetryStories = { igViewModel.refreshStoriesOnly() },
                            onLoadMore = { igViewModel.loadMoreFeed() },
                            onOpenStory = { reel -> igViewModel.openStoryForUser(reel.user, reel) },
                            onOpenProfile = onOpenProfile,
                            onOpenPost = { activePostViewerId = it.id },
                            onToggleBookmark = { igViewModel.toggleBookmark(it) },
                            onUpgradeMedia = { igViewModel.upgradePostMediaIfNeeded(it) },
                            onReAuth = {
                                loginInitialUrl = state.feedIssue.challengeUrl.ifBlank { InstagramClient.LOGIN_URL }
                                showLoginSheet = true
                            }
                        )
                    }
                }
            }
        }

        // Retain last non-null post during exit transition for smooth fade/scale out
        var retainedPostViewer by remember { mutableStateOf<InstagramPost?>(null) }
        LaunchedEffect(activePostViewer) {
            if (activePostViewer != null) retainedPostViewer = activePostViewer
        }
        AnimatedVisibility(
            visible = activePostViewer != null,
            enter = scaleIn(
                initialScale = AppMotion.ViewerScaleStart,
                animationSpec = AppMotion.DefaultFloatSpec
            ) + fadeIn(AppMotion.DefaultFloatSpec),
            exit = scaleOut(
                targetScale = AppMotion.ViewerScaleStart,
                animationSpec = AppMotion.DefaultFloatSpec
            ) + fadeOut(AppMotion.DefaultFloatSpec),
            modifier = Modifier.fillMaxSize()
        ) {
            val viewerPost = activePostViewer ?: retainedPostViewer
            if (viewerPost != null) {
                LaunchedEffect(viewerPost.id) {
                    igViewModel.upgradePostMediaIfNeeded(viewerPost)
                }
                InstagramPostDetailViewer(
                    post = viewerPost,
                    session = state.session,
                    colors = colors,
                    accent = accent,
                    blurCovers = appSettings.blurCovers,
                    isTogglingBookmark = viewerPost.id in state.togglingSaveIds,
                    onOpenProfile = { username ->
                        activePostViewerId = null
                        onOpenProfile(username)
                    },
                    onToggleBookmark = { igViewModel.toggleBookmark(it) },
                    onDismiss = { activePostViewerId = null }
                )
            }
        }

        // Retain last non-null story reel & items during exit transition for smooth scale/fade out
        var retainedStoryReel by remember { mutableStateOf<com.example.network.InstagramStoryReel?>(null) }
        var retainedStoryItems by remember { mutableStateOf<List<com.example.network.InstagramStoryItem>>(emptyList()) }
        LaunchedEffect(state.activeStoryReel, state.activeStoryItems) {
            val liveReel = state.activeStoryReel
            if (liveReel != null) {
                retainedStoryReel = liveReel
                retainedStoryItems = state.activeStoryItems
            }
        }
        AnimatedVisibility(
            visible = state.activeStoryReel != null,
            enter = scaleIn(initialScale = 0.94f, animationSpec = AppMotion.DefaultFloatSpec) +
                fadeIn(AppMotion.DefaultFloatSpec),
            exit = scaleOut(targetScale = 0.94f, animationSpec = AppMotion.DefaultFloatSpec) +
                fadeOut(AppMotion.DefaultFloatSpec),
            modifier = Modifier.fillMaxSize()
        ) {
            val viewerReel = state.activeStoryReel ?: retainedStoryReel
            val viewerItems = if (state.activeStoryReel != null) state.activeStoryItems else retainedStoryItems
            if (viewerReel != null) {
                InstagramStoryViewer(
                    reel = viewerReel,
                    items = viewerItems,
                    isLoading = state.isLoadingStoryItems,
                    errorMessage = state.storyError,
                    session = state.session,
                    colors = colors,
                    blurCovers = appSettings.blurCovers,
                    onRetry = { igViewModel.retryActiveStory() },
                    onNextReel = { igViewModel.openNextStoryReel() },
                    onUpgradeStoryMedia = { userId, item -> igViewModel.upgradeStoryMediaIfNeeded(userId, item) },
                    onOpenProfile = { username ->
                        igViewModel.dismissStoryViewer()
                        onOpenProfile(username)
                    },
                    onDismiss = { igViewModel.dismissStoryViewer() }
                )
            }
        }

        if (showLoginSheet) {
            InstagramLoginSheet(
                colors = colors,
                initialUrl = loginInitialUrl,
                onSessionCaptured = { captured ->
                    showLoginSheet = false
                    loginInitialUrl = InstagramClient.LOGIN_URL
                    igViewModel.onWebSessionCaptured(captured)
                },
                onDismiss = {
                    showLoginSheet = false
                    loginInitialUrl = InstagramClient.LOGIN_URL
                }
            )
        }
    }

    if (showAccountSheet) {
        InstagramAccountSheet(
            session = state.session,
            colors = colors,
            onSignInWeb = {
                loginInitialUrl = InstagramClient.LOGIN_URL
                showLoginSheet = true
            },
            onOpenOwnProfile = onOpenProfile,
            onSignOut = { igViewModel.signOut() },
            onDismiss = { showAccountSheet = false },
            isSupabaseAuthenticated = supabaseState.isAuthenticated,
            cloudSyncStatus = cloudSyncStatus,
            onRetryAutoBackup = { mainViewModel.autoBackupInstagramSessionToSupabase(force = true) },
            onAutoRestoreFromCloud = { mainViewModel.autoRestoreInstagramSessionFromSupabase() },
            onRestoreFromCloud = { passphrase -> mainViewModel.restoreInstagramSessionFromSupabase(passphrase) },
            onRemoveFromCloud = { mainViewModel.removeInstagramSessionFromSupabase() },
            onCloudSessionRestored = { restored -> igViewModel.onWebSessionCaptured(restored, refreshFeed = true) }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InstagramSavedScreen(
    mainViewModel: MainViewModel,
    onOpenProfile: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val igViewModel = rememberInstagramViewModel()
    val state by igViewModel.hubState.collectAsStateWithLifecycle()
    val appSettings by mainViewModel.settings.collectAsStateWithLifecycle()
    val colors = rememberSettingsColors()
    val accent = LocalAccentColor.current

    var showLoginSheet by rememberSaveable { mutableStateOf(false) }
    var loginInitialUrl by rememberSaveable { mutableStateOf(InstagramClient.LOGIN_URL) }
    var activePostViewerId by rememberSaveable { mutableStateOf<String?>(null) }

    SafeScreenBackHandler(
        enabled = activePostViewerId == null && !showLoginSheet,
        onBack = onBack
    )

    LaunchedEffect(state.session.isLoggedIn) {
        if (state.session.isLoggedIn) {
            igViewModel.ensureSavedLoaded()
        }
    }

    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val subtitleText = "Instagram Bookmarks"

    Box(modifier = modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.fillMaxSize().appScreenBackground(colors.background),
            containerColor = appScaffoldContainerColor(colors.background),
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .appHeaderBackground(colors.background)
                        .padding(top = statusTop)
                ) {
                    val isRadialNavEnabled = com.example.ui.screens.LocalIsRadialNavEnabled.current
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 600.dp)
                            .height(SettingsTokens.TopBarHeight)
                            .align(Alignment.Center)
                            .padding(horizontal = 10.dp)
                    ) {
                        if (!isRadialNavEnabled) {
                            SettingsCircleIconButton(
                                icon = appIcon(AppIconRole.BACK),
                                contentDescription = "Back",
                                onClick = onBack,
                                colors = colors,
                                modifier = Modifier.testTag("instagram_saved_back_button")
                            )
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 10.dp, end = 6.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.instagram_saved_title),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp
                                ),
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = subtitleText,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        ) { paddingValues ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = paddingValues.calculateTopPadding())
                    .navigationBarsPadding()
                    .clipToBounds()
            ) {
                AnimatedContent(
                    targetState = state.session.isLoggedIn,
                    transitionSpec = {
                        (fadeIn(AppMotion.DefaultFloatSpec) +
                            slideInVertically(AppMotion.DefaultIntOffsetSpec) { (it * 0.04f).toInt() }) togetherWith
                            (fadeOut(AppMotion.DefaultFloatSpec) +
                                slideOutVertically(AppMotion.DefaultIntOffsetSpec) { -(it * 0.04f).toInt() })
                    },
                    modifier = Modifier.fillMaxSize(),
                    label = "instagram_saved_auth_transition"
                ) { loggedIn ->
                    if (!loggedIn) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = SettingsTokens.PageGutter, vertical = 28.dp),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            InstagramNoticeCard(
                                title = "Connect Instagram",
                                subtitle = "Sign in through Instagram Web to view your saved bookmarks.",
                                actionLabel = stringResource(R.string.instagram_sign_in_web),
                                onAction = {
                                    loginInitialUrl = InstagramClient.LOGIN_URL
                                    showLoginSheet = true
                                },
                                colors = colors,
                                useInstagramIcon = true,
                                modifier = Modifier.widthIn(max = 520.dp)
                            )
                        }
                    } else {
                        InstagramSavedTabContent(
                            state = state,
                            colors = colors,
                            blurCovers = appSettings.blurCovers,
                            onRefresh = { igViewModel.refreshSaved(force = true) },
                            onLoadMore = { igViewModel.loadMoreSaved() },
                            onOpenPost = { activePostViewerId = it.id },
                            onReAuth = {
                                loginInitialUrl = state.savedIssue.challengeUrl.ifBlank { InstagramClient.LOGIN_URL }
                                showLoginSheet = true
                            }
                        )
                    }
                }
            }
        }

        val viewerId = activePostViewerId
        var retainedSavedViewerId by remember { mutableStateOf<String?>(null) }
        var retainedSavedPosts by remember { mutableStateOf<List<InstagramPost>>(emptyList()) }
        LaunchedEffect(viewerId, state.savedPosts) {
            if (viewerId != null && state.savedPosts.isNotEmpty()) {
                retainedSavedViewerId = viewerId
                retainedSavedPosts = state.savedPosts
            }
        }
        AnimatedVisibility(
            visible = viewerId != null && state.savedPosts.isNotEmpty(),
            enter = slideInVertically(AppMotion.DefaultIntOffsetSpec) { (it * 0.08f).toInt() } +
                fadeIn(AppMotion.DefaultFloatSpec),
            exit = slideOutVertically(AppMotion.DefaultIntOffsetSpec) { (it * 0.08f).toInt() } +
                fadeOut(AppMotion.DefaultFloatSpec),
            modifier = Modifier.fillMaxSize()
        ) {
            val activeId = viewerId ?: retainedSavedViewerId
            val activePosts = if (state.savedPosts.isNotEmpty()) state.savedPosts else retainedSavedPosts
            if (activeId != null && activePosts.isNotEmpty()) {
                InstagramFeedPostBrowser(
                    posts = activePosts,
                    initialPostId = activeId,
                    title = stringResource(R.string.instagram_saved_title),
                    session = state.session,
                    colors = colors,
                    accent = accent,
                    blurCovers = appSettings.blurCovers,
                    togglingSaveIds = state.togglingSaveIds,
                    onOpenProfile = { username ->
                        activePostViewerId = null
                        onOpenProfile(username)
                    },
                    onToggleBookmark = { igViewModel.toggleBookmark(it) },
                    onUpgradeMedia = { igViewModel.upgradePostMediaIfNeeded(it) },
                    onDismiss = { activePostViewerId = null }
                )
            }
        }

        if (showLoginSheet) {
            InstagramLoginSheet(
                colors = colors,
                initialUrl = loginInitialUrl,
                onSessionCaptured = { captured ->
                    showLoginSheet = false
                    loginInitialUrl = InstagramClient.LOGIN_URL
                    igViewModel.onWebSessionCaptured(captured, refreshFeed = false)
                    igViewModel.refreshSaved(force = true)
                },
                onDismiss = {
                    showLoginSheet = false
                    loginInitialUrl = InstagramClient.LOGIN_URL
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InstagramFeedTabContent(
    state: InstagramHubUiState,
    colors: SettingsColors,
    accent: Color,
    blurCovers: Boolean,
    allowInlineVideo: Boolean,
    onRefresh: () -> Unit,
    onRetryStories: () -> Unit,
    onLoadMore: () -> Unit,
    onOpenStory: (com.example.network.InstagramStoryReel) -> Unit,
    onOpenProfile: (String) -> Unit,
    onOpenPost: (InstagramPost) -> Unit,
    onToggleBookmark: (InstagramPost) -> Unit,
    onUpgradeMedia: (InstagramPost) -> Unit,
    onReAuth: () -> Unit
) {
    val listState = rememberLazyListState()
    val pullState = rememberPullToRefreshState()
    var isFeedMuted by rememberSaveable { mutableStateOf(true) }

    val shouldLoadMore by remember {
        derivedStateOf {
            val total = listState.layoutInfo.totalItemsCount
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 0 && lastVisible >= total - 4
        }
    }
    LaunchedEffect(
        shouldLoadMore,
        state.feedMoreAvailable,
        state.isFeedLoadingMore,
        state.isFeedLoading,
        state.feedPosts.size,
        state.feedNextMaxId,
        state.feedIssue.kind
    ) {
        if (shouldLoadMore &&
            state.feedMoreAvailable &&
            !state.isFeedLoadingMore &&
            !state.isFeedLoading &&
            state.feedIssue.kind == InstagramIssueKind.NONE
        ) {
            onLoadMore()
        }
    }

    PullToRefreshBox(
        state = pullState,
        isRefreshing = state.isFeedLoading && state.feedPosts.isNotEmpty(),
        onRefresh = onRefresh,
        indicator = {
            PullToRefreshDefaults.Indicator(
                state = pullState,
                isRefreshing = state.isFeedLoading && state.feedPosts.isNotEmpty(),
                containerColor = colors.cardContainer,
                color = colors.textPrimary,
                modifier = Modifier.align(Alignment.TopCenter)
            )
        },
        modifier = Modifier.fillMaxSize()
    ) {
        val isRadialNavEnabled = com.example.ui.screens.LocalIsRadialNavEnabled.current
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(
                top = 6.dp,
                bottom = if (isRadialNavEnabled) 84.dp else 28.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize().testTag("instagram_feed_list")
        ) {
            // Stories tray cleanly rendered without a GroupedCard underneath
            val storiesSlotState = when {
                state.storyReels.isNotEmpty() -> 1
                state.isStoriesLoading -> 2
                !state.storiesError.isNullOrBlank() -> 3
                else -> 0
            }
            if (storiesSlotState != 0) {
                item(key = "stories_section", contentType = "stories_tray") {
                    AnimatedContent(
                        targetState = storiesSlotState,
                        transitionSpec = {
                            fadeIn(AppMotion.DefaultFloatSpec) togetherWith fadeOut(AppMotion.DefaultFloatSpec)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateContentSize(animationSpec = AppMotion.DefaultIntSizeSpec),
                        label = "instagram_stories_state"
                    ) { slot ->
                        when (slot) {
                            1 -> {
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    items(
                                        items = state.storyReels,
                                        key = { it.user.id },
                                        contentType = { "story_item" }
                                    ) { reel ->
                                        InstagramStoryTrayItem(
                                            reel = reel,
                                            colors = colors,
                                            blurImages = blurCovers,
                                            onClick = { onOpenStory(reel) },
                                            modifier = Modifier.animateItem(
                                                fadeInSpec = AppMotion.DefaultFloatSpec,
                                                placementSpec = AppMotion.DefaultIntOffsetSpec,
                                                fadeOutSpec = AppMotion.DefaultFloatSpec
                                            )
                                        )
                                    }
                                }
                            }
                            2 -> {
                                InstagramStoriesTraySkeleton(count = 6)
                            }
                            3 -> {
                                val hidingRedundantAuthGate = state.feedPosts.isEmpty() && (
                                    state.feedIssue.kind == InstagramIssueKind.AUTH_REQUIRED ||
                                        state.feedIssue.kind == InstagramIssueKind.CHALLENGE_REQUIRED
                                    )
                                if (!hidingRedundantAuthGate) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = SettingsTokens.PageGutter, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = appIcon(AppIconRole.WARNING),
                                            contentDescription = null,
                                            tint = colors.textSecondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Stories unavailable",
                                                color = colors.textPrimary,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = state.storiesError.orEmpty(),
                                                color = colors.textSecondary,
                                                fontSize = 12.sp,
                                                lineHeight = 16.sp,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Button(
                                            onClick = onRetryStories,
                                            shape = CircleShape,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = colors.buttonContainer,
                                                contentColor = colors.textPrimary
                                            ),
                                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag("instagram_stories_retry_button")
                                        ) {
                                            Text(
                                                text = stringResource(R.string.instagram_retry),
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (state.feedIssue.kind != InstagramIssueKind.NONE && state.feedPosts.isEmpty()) {
                item(key = "feed_issue", contentType = "notice") {
                    val needsAuth = state.feedIssue.kind == InstagramIssueKind.AUTH_REQUIRED ||
                        state.feedIssue.kind == InstagramIssueKind.CHALLENGE_REQUIRED
                    Box(modifier = Modifier.padding(horizontal = SettingsTokens.PageGutter, vertical = 8.dp)) {
                        InstagramNoticeCard(
                            title = when (state.feedIssue.kind) {
                                InstagramIssueKind.AUTH_REQUIRED -> "Session Expired"
                                InstagramIssueKind.CHALLENGE_REQUIRED -> "Verification Required"
                                InstagramIssueKind.RATE_LIMITED -> "Rate Limited"
                                else -> "Could Not Load Feed"
                            },
                            subtitle = state.feedIssue.message,
                            actionLabel = if (needsAuth) stringResource(R.string.instagram_sign_in_web) else "Retry",
                            onAction = if (needsAuth) onReAuth else onRefresh,
                            colors = colors
                        )
                    }
                }
            } else if (state.isFeedLoading && state.feedPosts.isEmpty()) {
                item(key = "feed_loading", contentType = "loading") {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = accent)
                    }
                }
            } else if (state.feedPosts.isEmpty()) {
                item(key = "feed_empty", contentType = "notice") {
                    Box(modifier = Modifier.padding(horizontal = SettingsTokens.PageGutter, vertical = 8.dp)) {
                        InstagramNoticeCard(
                            title = "Feed is Empty",
                            subtitle = "Follow accounts on Instagram or pull down to refresh.",
                            actionLabel = "Refresh",
                            onAction = onRefresh,
                            colors = colors,
                            useInstagramIcon = true
                        )
                    }
                }
            } else {
                items(
                    items = state.feedPosts,
                    key = { it.id },
                    contentType = { "feed_post" }
                ) { post ->
                    InstagramPostCard(
                        post = post,
                        userAgent = state.session.userAgent,
                        colors = colors,
                        accent = accent,
                        blurCovers = blurCovers,
                        isTogglingBookmark = post.id in state.togglingSaveIds,
                        isInlineVideoActive = allowInlineVideo,
                        isMuted = isFeedMuted,
                        onToggleMute = { isFeedMuted = !isFeedMuted },
                        onOpenProfile = onOpenProfile,
                        onOpenMedia = onOpenPost,
                        onToggleBookmark = onToggleBookmark,
                        onUpgradeMedia = onUpgradeMedia,
                        modifier = Modifier.animateItem(
                            fadeInSpec = AppMotion.DefaultFloatSpec,
                            placementSpec = AppMotion.DefaultIntOffsetSpec,
                            fadeOutSpec = AppMotion.DefaultFloatSpec
                        )
                    )
                }
            }

            if (state.isFeedLoadingMore) {
                item(key = "feed_loading_more", contentType = "footer") {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            color = accent,
                            modifier = Modifier.size(24.dp),
                            strokeWidth = 2.4.dp
                        )
                    }
                }
            } else if (state.feedPosts.isNotEmpty() && state.feedIssue.kind != InstagramIssueKind.NONE) {
                item(key = "feed_pagination_error", contentType = "footer") {
                    val needsAuth = state.feedIssue.kind == InstagramIssueKind.AUTH_REQUIRED ||
                        state.feedIssue.kind == InstagramIssueKind.CHALLENGE_REQUIRED
                    Box(modifier = Modifier.padding(horizontal = SettingsTokens.PageGutter)) {
                        GroupedCard(
                            colors = colors,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = state.feedIssue.message.ifBlank { "Could not load more posts." },
                                    color = colors.textSecondary,
                                    fontSize = 12.5.sp,
                                    modifier = Modifier.weight(1f)
                                )
                                Button(
                                    onClick = if (needsAuth) onReAuth else onLoadMore,
                                    shape = CircleShape,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colors.buttonContainer,
                                        contentColor = colors.textPrimary
                                    ),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text(
                                        text = if (needsAuth) stringResource(R.string.instagram_sign_in_web) else stringResource(R.string.instagram_retry),
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            } else if (state.feedPosts.isNotEmpty() && state.feedMoreAvailable) {
                item(key = "feed_load_more_footer", contentType = "footer") {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Button(
                            onClick = onLoadMore,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.buttonContainer,
                                contentColor = colors.textPrimary
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("instagram_feed_load_more_button")
                        ) {
                            Text(
                                text = stringResource(R.string.instagram_load_more),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InstagramSavedTabContent(
    state: InstagramHubUiState,
    colors: SettingsColors,
    blurCovers: Boolean,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onOpenPost: (InstagramPost) -> Unit,
    onReAuth: () -> Unit
) {
    val gridState = rememberLazyGridState()
    val pullState = rememberPullToRefreshState()

    val shouldLoadMore by remember {
        derivedStateOf {
            val total = gridState.layoutInfo.totalItemsCount
            val lastVisible = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 0 && lastVisible >= total - 6
        }
    }
    LaunchedEffect(
        shouldLoadMore,
        state.savedMoreAvailable,
        state.isSavedLoadingMore,
        state.isSavedLoading,
        state.savedPosts.size,
        state.savedNextMaxId,
        state.savedIssue.kind
    ) {
        if (shouldLoadMore &&
            state.savedMoreAvailable &&
            !state.isSavedLoadingMore &&
            !state.isSavedLoading &&
            state.savedIssue.kind == InstagramIssueKind.NONE
        ) {
            onLoadMore()
        }
    }

    PullToRefreshBox(
        state = pullState,
        isRefreshing = state.isSavedLoading && state.savedPosts.isNotEmpty(),
        onRefresh = onRefresh,
        indicator = {
            PullToRefreshDefaults.Indicator(
                state = pullState,
                isRefreshing = state.isSavedLoading && state.savedPosts.isNotEmpty(),
                containerColor = colors.cardContainer,
                color = colors.textPrimary,
                modifier = Modifier.align(Alignment.TopCenter)
            )
        },
        modifier = Modifier.fillMaxSize()
    ) {
        val isRadialNavEnabled = com.example.ui.screens.LocalIsRadialNavEnabled.current
        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Fixed(3),
            contentPadding = PaddingValues(
                start = 2.dp,
                end = 2.dp,
                top = 0.dp,
                bottom = if (isRadialNavEnabled) 84.dp else 28.dp
            ),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.fillMaxSize().testTag("instagram_saved_list")
        ) {
            if (state.savedIssue.kind != InstagramIssueKind.NONE && state.savedPosts.isEmpty()) {
                item(key = "saved_issue", span = { GridItemSpan(maxLineSpan) }) {
                    val needsAuth = state.savedIssue.kind == InstagramIssueKind.AUTH_REQUIRED ||
                        state.savedIssue.kind == InstagramIssueKind.CHALLENGE_REQUIRED
                    Box(modifier = Modifier.padding(horizontal = SettingsTokens.PageGutter, vertical = 14.dp)) {
                        InstagramNoticeCard(
                            title = when (state.savedIssue.kind) {
                                InstagramIssueKind.AUTH_REQUIRED -> "Session Expired"
                                InstagramIssueKind.CHALLENGE_REQUIRED -> "Verification Required"
                                InstagramIssueKind.RATE_LIMITED -> "Rate Limited"
                                else -> "Could Not Load Bookmarks"
                            },
                            subtitle = state.savedIssue.message,
                            actionLabel = if (needsAuth) stringResource(R.string.instagram_sign_in_web) else stringResource(R.string.instagram_retry),
                            onAction = if (needsAuth) onReAuth else onRefresh,
                            colors = colors
                        )
                    }
                }
            } else if (state.isSavedLoading && state.savedPosts.isEmpty()) {
                item(key = "saved_skeleton", span = { GridItemSpan(maxLineSpan) }) {
                    InstagramGridSkeleton(tileCount = 15)
                }
            } else if (state.savedPosts.isEmpty()) {
                item(key = "saved_empty", span = { GridItemSpan(maxLineSpan) }) {
                    Box(modifier = Modifier.padding(horizontal = SettingsTokens.PageGutter, vertical = 14.dp)) {
                        InstagramNoticeCard(
                            title = stringResource(R.string.instagram_saved_empty_title),
                            subtitle = stringResource(R.string.instagram_saved_empty_hint),
                            actionLabel = "Refresh",
                            onAction = onRefresh,
                            colors = colors,
                            useInstagramIcon = true
                        )
                    }
                }
            } else {
                items(
                    items = state.savedPosts,
                    key = { it.id },
                    contentType = { "saved_tile" }
                ) { post ->
                    InstagramGridTile(
                        post = post,
                        colors = colors,
                        blurCovers = blurCovers,
                        onClick = { onOpenPost(post) },
                        modifier = Modifier.animateItem(
                            fadeInSpec = AppMotion.DefaultFloatSpec,
                            placementSpec = AppMotion.DefaultIntOffsetSpec,
                            fadeOutSpec = AppMotion.DefaultFloatSpec
                        )
                    )
                }
            }

            if (state.isSavedLoadingMore) {
                item(key = "saved_loading_more", span = { GridItemSpan(maxLineSpan) }) {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            color = colors.textPrimary,
                            modifier = Modifier.size(24.dp),
                            strokeWidth = 2.4.dp
                        )
                    }
                }
            } else if (state.savedPosts.isNotEmpty() && state.savedIssue.kind != InstagramIssueKind.NONE) {
                item(key = "saved_pagination_error", span = { GridItemSpan(maxLineSpan) }) {
                    val needsAuth = state.savedIssue.kind == InstagramIssueKind.AUTH_REQUIRED ||
                        state.savedIssue.kind == InstagramIssueKind.CHALLENGE_REQUIRED
                    Box(modifier = Modifier.padding(horizontal = SettingsTokens.PageGutter, vertical = 8.dp)) {
                        GroupedCard(
                            colors = colors,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = state.savedIssue.message.ifBlank { "Could not load more posts." },
                                    color = colors.textSecondary,
                                    fontSize = 12.5.sp,
                                    lineHeight = 16.sp,
                                    modifier = Modifier.weight(1f)
                                )
                                Button(
                                    onClick = if (needsAuth) onReAuth else onLoadMore,
                                    shape = CircleShape,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colors.buttonContainer,
                                        contentColor = colors.textPrimary
                                    ),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("instagram_saved_retry_more_button")
                                ) {
                                    Text(
                                        text = if (needsAuth) stringResource(R.string.instagram_sign_in_web) else stringResource(R.string.instagram_retry),
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            } else if (state.savedPosts.isNotEmpty() && state.savedMoreAvailable) {
                item(key = "saved_load_more_footer", span = { GridItemSpan(maxLineSpan) }) {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Button(
                            onClick = onLoadMore,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.buttonContainer,
                                contentColor = colors.textPrimary
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("instagram_saved_load_more_button")
                        ) {
                            Text(
                                text = stringResource(R.string.instagram_load_more),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}
