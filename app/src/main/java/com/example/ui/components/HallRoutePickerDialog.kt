package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoorFront
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.CampusBuilding
import com.example.model.CampusHall
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.TacticalCardSurface
import com.example.ui.theme.TacticalDeepNavy
import com.example.ui.theme.TacticalGold
import com.example.ui.theme.TacticalObsidian
import com.example.ui.theme.TacticalTextPrimary
import com.example.ui.theme.TacticalTextSecondary

/**
 * Searchable, building-filterable modal picker allowing the user to pick ANY of the 146
 * verified campus halls, labs, offices, gates, or central facilities as either
 * "موقعي الحالي" (Current Location) or "الوجهة" (Destination).
 */
@Composable
fun HallRoutePickerDialog(
    title: String,
    isOriginPicker: Boolean,
    buildings: List<CampusBuilding>,
    halls: List<CampusHall>,
    selectedHall: CampusHall,
    onSelectHall: (CampusHall) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var buildingFilterId by remember { mutableStateOf<Int?>(null) }
    var floorFilter by remember { mutableStateOf<Int?>(null) }

    val accent = if (isOriginPicker) NeonCyan else NeonEmerald

    val filtered = remember(halls, query, buildingFilterId, floorFilter) {
        val q = query.trim()
        halls.filter { h ->
            val matchBldg = buildingFilterId == null || h.buildingId == buildingFilterId
            val matchFloor = floorFilter == null || h.floorNumber == floorFilter
            val matchQuery = q.isEmpty() ||
                h.rawNumber.contains(q, ignoreCase = true) ||
                h.code.contains(q, ignoreCase = true) ||
                h.officialName.contains(q, ignoreCase = true) ||
                h.englishName.contains(q, ignoreCase = true) ||
                h.buildingName.contains(q, ignoreCase = true) ||
                h.specialtyKeywords.any { it.contains(q, ignoreCase = true) }
            matchBldg && matchFloor && matchQuery
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = TacticalDeepNavy,
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.84f)
                .border(1.5.dp, accent.copy(alpha = 0.7f), RoundedCornerShape(24.dp))
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(accent.copy(alpha = 0.2f))
                        ) {
                            Icon(
                                imageVector = if (isOriginPicker) Icons.Default.MyLocation else Icons.Default.Flag,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = TacticalTextPrimary
                            )
                            Text(
                                text = "اختر من بين ${filtered.size} قاعة ومعمل ومرفق موثّق",
                                style = MaterialTheme.typography.labelMedium,
                                color = accent
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "إغلاق",
                            tint = TacticalTextSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Search Bar
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = {
                        Text(
                            text = "ابحث برقم القاعة (124، 301، 730، 1229) أو الاسم (المكتبة، العيادة، FAB LAB)...",
                            style = MaterialTheme.typography.bodySmall,
                            color = TacticalTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Icon(Icons.Default.Search, contentDescription = null, tint = accent)
                    },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Default.Clear, contentDescription = "مسح", tint = TacticalTextSecondary)
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accent,
                        unfocusedBorderColor = accent.copy(alpha = 0.35f),
                        focusedContainerColor = TacticalObsidian,
                        unfocusedContainerColor = TacticalObsidian,
                        focusedTextColor = TacticalTextPrimary,
                        unfocusedTextColor = TacticalTextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Floor Quick Filter
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    listOf(null to "كل الطوابق", 0 to "الدور الأرضي", 2 to "الدور العلوي").forEach { (flr, lbl) ->
                        FilterChip(
                            selected = floorFilter == flr,
                            onClick = { floorFilter = flr },
                            label = { Text(lbl, style = MaterialTheme.typography.labelMedium) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = accent.copy(alpha = 0.24f),
                                selectedLabelColor = accent,
                                containerColor = TacticalObsidian,
                                labelColor = TacticalTextSecondary
                            )
                        )
                    }
                }

                // Building Filter Chips
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    FilterChip(
                        selected = buildingFilterId == null,
                        onClick = { buildingFilterId = null },
                        label = { Text("كل المباني", style = MaterialTheme.typography.labelMedium) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = TacticalGold.copy(alpha = 0.24f),
                            selectedLabelColor = TacticalGold,
                            containerColor = TacticalObsidian,
                            labelColor = TacticalTextSecondary
                        )
                    )
                    buildings.forEach { b ->
                        FilterChip(
                            selected = buildingFilterId == b.id,
                            onClick = { buildingFilterId = b.id },
                            label = { Text(b.shortTitle, style = MaterialTheme.typography.labelMedium) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = b.tacticalColor.copy(alpha = 0.25f),
                                selectedLabelColor = b.tacticalColor,
                                containerColor = TacticalObsidian,
                                labelColor = TacticalTextSecondary
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Filtered Rooms List
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(filtered, key = { it.graphNodeId }) { hall ->
                        val isCurrent = hall.graphNodeId == selectedHall.graphNodeId
                        val bColor = buildings.find { it.id == hall.buildingId }?.tacticalColor ?: accent
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isCurrent) accent.copy(alpha = 0.16f) else TacticalCardSurface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    width = if (isCurrent) 1.6.dp else 1.dp,
                                    color = if (isCurrent) accent else bColor.copy(alpha = 0.35f),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable {
                                    onSelectHall(hall)
                                    onDismiss()
                                }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = bColor.copy(alpha = 0.2f),
                                    modifier = Modifier.border(1.dp, bColor.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                                ) {
                                    Text(
                                        text = hall.rawNumber,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = bColor,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = hall.officialName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = TacticalTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${hall.buildingName} • ${hall.floorLabel}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TacticalTextSecondary
                                        )
                                        Icon(
                                            imageVector = Icons.Default.DoorFront,
                                            contentDescription = null,
                                            tint = Color.Gray,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Text(
                                            text = hall.doorTypeLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TacticalGold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
