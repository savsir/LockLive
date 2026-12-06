package com.savsir.locklive.ui

import android.content.ComponentName
import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockReset
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilledTonalToggleButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.savsir.locklive.R
import com.savsir.locklive.data.LiveWallpaper
import com.savsir.locklive.shizuku.ShizukuWallpaperBinder.FailureKind
import com.savsir.locklive.shizuku.Target

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MainScreen(
    viewModel: MainViewModel,
    onShizukuAction: (ShizukuState) -> Unit,
    onOpenSettings: (ComponentName) -> Unit,
    onApplied: () -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    LaunchedEffect(Unit) {
        viewModel.messages.collect { msg ->
            if (msg is UiMessage.Failed) {
                val text = when (msg.kind) {
                    FailureKind.SECURITY -> context.getString(R.string.msg_failed_security)
                    FailureKind.UNSUPPORTED -> context.getString(R.string.msg_failed_unsupported)
                    FailureKind.REJECTED -> context.getString(R.string.msg_failed_rejected)
                    FailureKind.OTHER -> context.getString(R.string.msg_failed, msg.reason)
                }
                val result = snackbar.showSnackbar(
                    message = text,
                    actionLabel = context.getString(R.string.action_copy_details),
                    withDismissAction = true,
                    duration = SnackbarDuration.Long
                )
                if (result == SnackbarResult.ActionPerformed) viewModel.copyDiagnostics()
                return@collect
            }
            val text = when (msg) {
                UiMessage.Applied -> context.getString(R.string.msg_applied)
                UiMessage.PermissionDenied -> context.getString(R.string.msg_permission_denied)
                UiMessage.ShizukuUnavailable -> context.getString(R.string.msg_shizuku_unavailable)
                is UiMessage.Failed -> return@collect
                UiMessage.LockCleared -> context.getString(R.string.msg_lock_cleared)
                UiMessage.LockClearFailed -> context.getString(R.string.msg_lock_clear_failed)
                UiMessage.DiagnosticsCopied -> context.getString(R.string.msg_diagnostics_copied)
            }
            if (msg == UiMessage.Applied) onApplied()
            snackbar.showSnackbar(text)
        }
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                subtitle = { Text(stringResource(R.string.app_tagline)) },
                actions = {
                    IconButton(onClick = viewModel::copyDiagnostics) {
                        Icon(Icons.Rounded.BugReport, contentDescription = stringResource(R.string.action_copy_diagnostics))
                    }
                    IconButton(onClick = viewModel::loadWallpapers) {
                        Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.action_reload))
                    }
                },
                scrollBehavior = scrollBehavior
            )
        },
        bottomBar = {
            ApplyPanel(
                state = state,
                onTarget = viewModel::setTarget,
                onApply = viewModel::apply,
                onClearLock = viewModel::clearLock
            )
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { padding ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 156.dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding() + 8.dp,
                bottom = padding.calculateBottomPadding() + 16.dp
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                ShizukuCard(state.shizuku, onAction = { onShizukuAction(state.shizuku) })
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                CurrentRow(state)
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    text = stringResource(R.string.section_wallpapers),
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 8.dp, start = 4.dp)
                )
            }
            when {
                state.loading && state.wallpapers.isEmpty() -> item(span = { GridItemSpan(maxLineSpan) }) {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        ContainedLoadingIndicator()
                    }
                }
                state.wallpapers.isEmpty() -> item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        text = stringResource(R.string.empty_wallpapers),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
                else -> items(state.wallpapers, key = { it.component.flattenToString() }) { wp ->
                    WallpaperCard(
                        wallpaper = wp,
                        selected = wp.component == state.selected,
                        onLock = state.current?.lock == wp.component,
                        onHome = state.current?.home == wp.component,
                        onClick = { viewModel.select(wp.component) },
                        onSettings = wp.settingsActivity?.let { c -> { onOpenSettings(c) } }
                    )
                }
            }
        }
    }
}

// --- Shizuku status ---------------------------------------------------------

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ShizukuCard(state: ShizukuState, onAction: () -> Unit) {
    val ready = state == ShizukuState.Ready
    Card(
        shape = RoundedCornerShape(if (ready) 20.dp else 28.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (ready) MaterialTheme.colorScheme.surfaceContainerHigh
            else MaterialTheme.colorScheme.tertiaryContainer
        )
    ) {
        AnimatedContent(
            targetState = state,
            transitionSpec = { (fadeIn() + scaleIn(initialScale = 0.96f)) togetherWith fadeOut() },
            label = "shizuku"
        ) { s ->
            if (s == ShizukuState.Ready) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        stringResource(R.string.shizuku_ready),
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            } else {
                val (title, body, action, icon) = shizukuCopy(s)
                Column(Modifier.fillMaxWidth().padding(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(MaterialShapes.Cookie9Sided.toShape())
                                .background(MaterialTheme.colorScheme.tertiary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onTertiary)
                        }
                        Spacer(Modifier.width(14.dp))
                        Text(
                            title,
                            style = MaterialTheme.typography.titleLargeEmphasized,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        body,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = onAction,
                        shapes = ButtonDefaults.shapes(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.tertiary,
                            contentColor = MaterialTheme.colorScheme.onTertiary
                        )
                    ) { Text(action) }
                }
            }
        }
    }
}

private data class ShizukuCopy(val title: String, val body: String, val action: String, val icon: ImageVector)

@Composable
private fun shizukuCopy(state: ShizukuState): ShizukuCopy = when (state) {
    ShizukuState.NotInstalled -> ShizukuCopy(
        stringResource(R.string.shizuku_missing_title),
        stringResource(R.string.shizuku_missing_body),
        stringResource(R.string.shizuku_download),
        Icons.Rounded.Download
    )
    ShizukuState.NotRunning -> ShizukuCopy(
        stringResource(R.string.shizuku_stopped_title),
        stringResource(R.string.shizuku_stopped_body),
        stringResource(R.string.shizuku_open),
        Icons.AutoMirrored.Rounded.OpenInNew
    )
    ShizukuState.Outdated -> ShizukuCopy(
        stringResource(R.string.shizuku_outdated_title),
        stringResource(R.string.shizuku_outdated_body),
        stringResource(R.string.shizuku_download),
        Icons.Rounded.Warning
    )
    ShizukuState.NeedsPermission, ShizukuState.Ready -> ShizukuCopy(
        stringResource(R.string.shizuku_permission_title),
        stringResource(R.string.shizuku_permission_body),
        stringResource(R.string.shizuku_grant),
        Icons.Rounded.Key
    )
}

// --- Current wallpapers -----------------------------------------------------

@Composable
private fun CurrentRow(state: UiState) {
    val current = state.current
    fun labelOf(c: ComponentName?): String? = state.wallpapers.firstOrNull { it.component == c }?.label
    val notLive = stringResource(R.string.current_not_live)
    val lockText = when {
        current == null -> "…"
        !current.lockKnown -> stringResource(R.string.current_unknown)
        else -> labelOf(current.lock) ?: notLive
    }
    val homeText = if (current == null) "…" else labelOf(current.home) ?: notLive
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        CurrentPill(Icons.Rounded.Lock, stringResource(R.string.current_lock), lockText, Modifier.weight(1f))
        CurrentPill(Icons.Rounded.Home, stringResource(R.string.current_home), homeText, Modifier.weight(1f))
    }
}

@Composable
private fun CurrentPill(icon: ImageVector, title: String, value: String, modifier: Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Column {
                Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(value, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

// --- Wallpaper card ---------------------------------------------------------

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun WallpaperCard(
    wallpaper: LiveWallpaper,
    selected: Boolean,
    onLock: Boolean,
    onHome: Boolean,
    onClick: () -> Unit,
    onSettings: (() -> Unit)?
) {
    // Expressive shape morph: the selected card rounds out and gains a thick outline
    val corner by animateDpAsState(
        targetValue = if (selected) 40.dp else 24.dp,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "corner"
    )
    val outline by animateDpAsState(
        targetValue = if (selected) 3.dp else 0.dp,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "outline"
    )
    val shape = RoundedCornerShape(corner)
    Card(
        onClick = onClick,
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = if (outline > 0.dp) BorderStroke(outline, MaterialTheme.colorScheme.primary) else null,
        modifier = Modifier.semantics { role = Role.RadioButton }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.82f)
                .padding(6.dp)
                .clip(RoundedCornerShape((corner - 6.dp).coerceAtLeast(8.dp)))
        ) {
            Thumbnail(wallpaper)
            Row(
                modifier = Modifier.align(Alignment.BottomStart).padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (onLock) Badge(Icons.Rounded.Lock, stringResource(R.string.badge_lock))
                if (onHome) Badge(Icons.Rounded.Home, stringResource(R.string.badge_home))
            }
            androidx.compose.animation.AnimatedVisibility(
                visible = selected,
                enter = scaleIn(MaterialTheme.motionScheme.fastSpatialSpec()) + fadeIn(),
                exit = scaleOut() + fadeOut(),
                modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(MaterialShapes.Cookie9Sided.toShape())
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary)
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 6.dp, top = 2.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    wallpaper.label,
                    style = MaterialTheme.typography.titleSmallEmphasized,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    wallpaper.appLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (onSettings != null) {
                FilledTonalIconButton(onClick = onSettings, modifier = Modifier.size(36.dp)) {
                    Icon(
                        Icons.Rounded.Tune,
                        contentDescription = stringResource(R.string.action_wallpaper_settings),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun Thumbnail(wallpaper: LiveWallpaper) {
    val thumb = remember(wallpaper.thumbnail) { wallpaper.thumbnail?.asImageBitmap() }
    if (thumb != null) {
        Image(
            bitmap = thumb,
            contentDescription = wallpaper.label,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        return
    }
    // No preview: the app icon on a soft gradient
    val icon = remember(wallpaper.icon) { wallpaper.icon?.asImageBitmap() }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    listOf(MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.tertiaryContainer)
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        if (icon != null) {
            Image(bitmap = icon, contentDescription = wallpaper.label, modifier = Modifier.size(56.dp))
        } else {
            Icon(
                Icons.Rounded.Wallpaper,
                contentDescription = wallpaper.label,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(40.dp)
            )
        }
    }
}

@Composable
private fun Badge(icon: ImageVector, text: String) {
    Surface(
        shape = CircleShape,
        color = Color.Black.copy(alpha = 0.55f),
        contentColor = Color.White
    ) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(12.dp))
            Spacer(Modifier.width(4.dp))
            Text(text, style = MaterialTheme.typography.labelSmall)
        }
    }
}

// --- Bottom apply panel -----------------------------------------------------

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ApplyPanel(
    state: UiState,
    onTarget: (Target) -> Unit,
    onApply: () -> Unit,
    onClearLock: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        shadowElevation = 6.dp
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 12.dp)
        ) {
            Text(
                text = state.selectedWallpaper?.let { stringResource(R.string.selected_x, it.label) }
                    ?: stringResource(R.string.selected_none),
                style = MaterialTheme.typography.titleMediumEmphasized,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 4.dp, bottom = 10.dp)
            )

            // Connected button group: one choice of three screens
            val options = listOf(
                Triple(Target.BOTH, R.string.target_both, null),
                Triple(Target.LOCK, R.string.target_lock, Icons.Rounded.Lock),
                Triple(Target.HOME, R.string.target_home, Icons.Rounded.Home)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
            ) {
                options.forEachIndexed { index, (target, label, icon) ->
                    ToggleButton(
                        checked = state.target == target,
                        onCheckedChange = { onTarget(target) },
                        modifier = Modifier
                            .weight(if (target == Target.BOTH) 1.4f else 1f)
                            .semantics { role = Role.RadioButton },
                        shapes = when (index) {
                            0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                            options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                        },
                        colors = FilledTonalToggleButtonDefaults.colors()
                    ) {
                        if (icon != null) {
                            Icon(icon, contentDescription = null, modifier = Modifier.size(ToggleButtonDefaults.IconSize))
                            Spacer(Modifier.width(ToggleButtonDefaults.IconSpacing))
                        }
                        Text(stringResource(label), maxLines = 1)
                    }
                }
            }
            Text(
                text = stringResource(
                    when (state.target) {
                        Target.BOTH -> R.string.target_both_hint
                        Target.LOCK -> R.string.target_lock_hint
                        Target.HOME -> R.string.target_home_hint
                    }
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 12.dp)
            )
            // Below Android 14 the lock screen cannot be read back, so a user change goes unnoticed
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE && state.target != Target.HOME) {
                Text(
                    text = stringResource(R.string.target_lock_legacy_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp, top = 0.dp, bottom = 12.dp)
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onClearLock,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.heightIn(min = ButtonDefaults.MediumContainerHeight)
                ) {
                    Icon(Icons.Rounded.LockReset, contentDescription = null)
                    Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                    Text(stringResource(R.string.action_clear_lock))
                }
                Button(
                    onClick = onApply,
                    // Stays enabled while applying so the loading indicator sits on the primary color
                    enabled = state.canApply || state.applying,
                    shapes = ButtonDefaults.shapes(),
                    contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MediumContainerHeight),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = ButtonDefaults.MediumContainerHeight)
                ) {
                    if (state.applying) {
                        LoadingIndicator(
                            modifier = Modifier.size(28.dp),
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Text(
                            stringResource(R.string.action_apply),
                            style = ButtonDefaults.textStyleFor(ButtonDefaults.MediumContainerHeight)
                        )
                    }
                }
            }
        }
    }
}
