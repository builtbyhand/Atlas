package com.mizan.atlas.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import com.mizan.atlas.R
import com.mizan.atlas.ui.theme.AtlasSpacing
import com.mizan.atlas.ui.theme.AtlasTheme
import com.mizan.atlas.ui.theme.Motion
import com.mizan.atlas.ui.theme.rememberReducedMotion

@Composable
fun <T> StateHost(
    state: UiState<T>,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    onEmptyAction: (() -> Unit)? = null,
    content: @Composable (T) -> Unit,
) {
    val reducedMotion = rememberReducedMotion()
    AnimatedContent(
        targetState = state,
        transitionSpec = {
            fadeIn(Motion.standardSpec(reducedMotion)) togetherWith
                fadeOut(Motion.fastSpec(reducedMotion))
        },
        modifier = modifier,
        label = "StateHostTransition",
    ) { target ->
        when (target) {
            is UiState.Loading -> ShimmerPlaceholder(modifier = Modifier.fillMaxSize())
            is UiState.Empty -> EmptyState(
                reason = target.reason,
                actionLabel = target.actionLabel,
                onAction = onEmptyAction,
                modifier = Modifier.fillMaxSize(),
            )
            is UiState.Error -> ErrorState(
                message = target.message,
                onRetry = onRetry,
                modifier = Modifier.fillMaxSize(),
            )
            is UiState.Ready -> Column(modifier = Modifier.fillMaxSize()) {
                if (target.offlineAgeLabel != null) {
                    OfflineBanner(ageLabel = target.offlineAgeLabel)
                }
                content(target.data)
            }
        }
    }
}

@Composable
private fun ShimmerPlaceholder(modifier: Modifier = Modifier) {
    val loadingCd = stringResource(R.string.state_loading)
    Column(
        modifier = modifier
            .padding(AtlasSpacing.md)
            .semantics {
                contentDescription = loadingCd
                liveRegion = LiveRegionMode.Polite
            },
        verticalArrangement = Arrangement.spacedBy(AtlasSpacing.sm),
    ) {
        repeat(4) { index ->
            Box(
                modifier = Modifier
                    .fillMaxWidth(if (index % 2 == 0) 1f else 0.72f)
                    .height(AtlasSpacing.shimmerLineHeight)
                    .clip(MaterialTheme.shapes.small)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            )
        }
    }
}

@Composable
private fun EmptyState(
    reason: String,
    actionLabel: String?,
    onAction: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .padding(AtlasSpacing.lg)
            .semantics { liveRegion = LiveRegionMode.Polite },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.widthIn(max = AtlasSpacing.compactMessageMaxWidth),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(AtlasSpacing.sm),
        ) {
            Text(text = reason, style = MaterialTheme.typography.bodyMedium)
            if (actionLabel != null && onAction != null) {
                Button(onClick = onAction) {
                    Text(text = actionLabel)
                }
            }
        }
    }
}

@Composable
private fun ErrorState(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .padding(AtlasSpacing.lg)
            .semantics { liveRegion = LiveRegionMode.Polite },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.widthIn(max = AtlasSpacing.compactMessageMaxWidth),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(AtlasSpacing.sm),
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Button(onClick = onRetry) {
                Text(text = stringResource(R.string.state_retry))
            }
        }
    }
}

@Composable
private fun OfflineBanner(ageLabel: String, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = AtlasSpacing.md, vertical = AtlasSpacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "${stringResource(R.string.state_offline_prefix)} · $ageLabel",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun StateHostErrorPreview() {
    AtlasTheme(darkTheme = true) {
        StateHost(
            state = UiState.Error("Unable to reach the Atlas API."),
            onRetry = {},
        ) {}
    }
}
