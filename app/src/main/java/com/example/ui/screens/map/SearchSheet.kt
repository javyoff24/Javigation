package com.example.ui.screens.map

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.localization.LocalAppStrings
import com.example.core.model.DistanceUnit
import com.example.core.model.Place
import com.example.core.model.RecentSearch
import com.example.core.model.UiResource
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.PlaceResultRow
import com.example.ui.components.SectionHeader

@Composable
fun SearchOverlaySheet(
    query: String, targetField: SearchTargetField, results: UiResource<List<Place>>,
    recentSearches: List<RecentSearch>, distanceUnit: DistanceUnit,
    onQueryChange: (String) -> Unit, onSelectPlace: (Place) -> Unit,
    onSelectRecent: (RecentSearch) -> Unit, onClearRecents: () -> Unit, onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val focusRequester = remember { FocusRequester() }
    BackHandler(onBack = onDismiss)
    LaunchedEffect(Unit) { runCatching { focusRequester.requestFocus() } }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onDismiss, modifier = Modifier.testTag("search_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = strings.cancel)
                }
                OutlinedTextField(
                    value = query, onValueChange = onQueryChange,
                    modifier = Modifier.weight(1f).focusRequester(focusRequester).testTag("search_query_input"),
                    placeholder = { Text(if (targetField == SearchTargetField.ORIGIN) strings.searchOriginPlaceholder else strings.searchPlaceholder) },
                    singleLine = true, shape = RoundedCornerShape(16.dp),
                    leadingIcon = { Icon(Icons.Rounded.Search, null, tint = MaterialTheme.colorScheme.primary) },
                    trailingIcon = {
                        if (query.isNotEmpty()) IconButton(onClick = { onQueryChange("") }, modifier = Modifier.testTag("search_clear_button")) {
                            Icon(Icons.Rounded.Close, contentDescription = strings.clearAll)
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                    )
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            when {
                query.trim().length < 2 -> {
                    if (recentSearches.isEmpty()) EmptyStatePanel(Icons.Rounded.Search, strings.searchPlaceholder, strings.noRecentSearches)
                    else {
                        SectionHeader(strings.recentSearches, actionLabel = strings.clearAll, onAction = onClearRecents)
                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            items(recentSearches, key = { it.id }) { item ->
                                Row(modifier = Modifier.fillMaxWidth().clickable { onSelectRecent(item) }.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(modifier = Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
                                        Icon(Icons.Rounded.History, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(item.placeName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        if (item.subtitle.isNotBlank()) Text(item.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                }
                results is UiResource.Loading -> Box(modifier = Modifier.fillMaxWidth().padding(36.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                results is UiResource.Error -> EmptyStatePanel(Icons.Rounded.DeleteOutline, strings.searchError, results.message)
                results is UiResource.Success -> if (results.data.isEmpty()) EmptyStatePanel(Icons.Rounded.Search, strings.searchNoResults, strings.noRecentSearches)
                else LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    items(results.data, key = { it.id }) { place -> PlaceResultRow(place, distanceUnit, onClick = { onSelectPlace(place) }) }
                }
                else -> Spacer(Modifier.height(16.dp))
            }
        }
    }
}
