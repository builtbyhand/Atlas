package com.mizan.atlas.ui.map

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import com.mizan.atlas.R
import com.mizan.atlas.data.map.EventSortOrder
import com.mizan.atlas.data.model.MapFeature
import com.mizan.atlas.ui.theme.AtlasSpacing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MapCompactEventListSheet(
    events: List<MapFeature>,
    searchQuery: String,
    sortOrder: EventSortOrder,
    onSearchChange: (String) -> Unit,
    onSortChange: (EventSortOrder) -> Unit,
    onSelectFeature: (String) -> Unit,
    onClose: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState()
    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        EventListContent(
            events = events,
            searchQuery = searchQuery,
            sortOrder = sortOrder,
            onSearchChange = onSearchChange,
            onSortChange = onSortChange,
            onSelectFeature = onSelectFeature,
            onClose = onClose,
        )
    }
}

@Composable
internal fun EventListContent(
    events: List<MapFeature>,
    searchQuery: String,
    sortOrder: EventSortOrder,
    onSearchChange: (String) -> Unit,
    onSortChange: (EventSortOrder) -> Unit,
    onSelectFeature: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        EventListHeader(
            count = events.size,
            searchQuery = searchQuery,
            sortOrder = sortOrder,
            onSearchChange = onSearchChange,
            onSortChange = onSortChange,
            onClose = onClose,
        )
        HorizontalDivider()
        if (events.isEmpty()) {
            Text(
                text = stringResource(R.string.map_events_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(AtlasSpacing.md),
            )
        } else {
            LazyColumn(modifier = Modifier.fillMaxWidth()) {
                items(events, key = { it.id }) { item ->
                    EventListItemRow(item = item, onClick = { onSelectFeature(item.id) })
                }
            }
        }
    }
}

@Composable
private fun EventListHeader(
    count: Int,
    searchQuery: String,
    sortOrder: EventSortOrder,
    onSearchChange: (String) -> Unit,
    onSortChange: (EventSortOrder) -> Unit,
    onClose: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AtlasSpacing.md, vertical = AtlasSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.map_events_title, count),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onClose, modifier = Modifier.size(AtlasSpacing.minTouchTarget)) {
            Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = stringResource(R.string.action_close),
            )
        }
    }
    OutlinedTextField(
        value = searchQuery,
        onValueChange = onSearchChange,
        singleLine = true,
        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
        placeholder = { Text(stringResource(R.string.map_events_search_hint)) },
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AtlasSpacing.md),
    )
    SingleChoiceSegmentedButtonRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AtlasSpacing.md, vertical = AtlasSpacing.xs),
    ) {
        EventSortOrder.entries.forEachIndexed { index, order ->
            val label = if (order == EventSortOrder.SEVERITY) {
                stringResource(R.string.map_events_sort_severity)
            } else {
                stringResource(R.string.map_events_sort_time)
            }
            SegmentedButton(
                selected = sortOrder == order,
                onClick = { onSortChange(order) },
                shape = SegmentedButtonDefaults.itemShape(index, EventSortOrder.entries.size),
                colors = SegmentedButtonDefaults.colors(
                    activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
                label = { Text(label) },
            )
        }
    }
}

@Composable
private fun EventListItemRow(
    item: MapFeature,
    onClick: () -> Unit,
) {
    val layerRes = MapLayer.entries.firstOrNull { it.id == item.layer }?.labelRes
    val layerLabel = if (layerRes != null) stringResource(layerRes) else item.layer
    val timeLabel = formatEventTimestamp(item.timeEpochMs, item.timeIso)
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
                text = "${item.source} • $layerLabel • $timeLabel",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        },
        trailingContent = { SeverityBadge(severity = item.severity) },
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = AtlasSpacing.minTouchTarget)
            .clickable(role = Role.Button, onClick = onClick),
    )
}
