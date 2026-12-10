package com.mizan.atlas.ui.map

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import com.mizan.atlas.R
import com.mizan.atlas.data.model.MapFeature
import com.mizan.atlas.ui.theme.AtlasSpacing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MapCompactClusterSheet(
    features: List<MapFeature>,
    onSelectFeature: (String) -> Unit,
    onClose: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState()
    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        ClusterLeavesContent(
            features = features,
            onSelectFeature = onSelectFeature,
            onClose = onClose,
        )
    }
}

@Composable
internal fun ClusterLeavesContent(
    features: List<MapFeature>,
    onSelectFeature: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AtlasSpacing.md, vertical = AtlasSpacing.xs),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.map_cluster_title, features.size),
                style = MaterialTheme.typography.titleMedium,
            )
            IconButton(onClick = onClose, modifier = Modifier.size(AtlasSpacing.minTouchTarget)) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = stringResource(R.string.action_close),
                )
            }
        }
        HorizontalDivider()
        LazyColumn(modifier = Modifier.fillMaxWidth()) {
            items(features, key = { it.id }) { item ->
                ListItem(
                    headlineContent = {
                        Text(
                            text = item.title,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    supportingContent = {
                        Text(
                            text = "${item.source} • ${item.layer}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                    trailingContent = { SeverityBadge(severity = item.severity) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = AtlasSpacing.minTouchTarget)
                        .clickable(role = Role.Button) { onSelectFeature(item.id) },
                )
            }
        }
    }
}
