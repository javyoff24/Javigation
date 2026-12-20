package com.example.ui.screens.saved

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.localization.LocalAppStrings
import com.example.core.model.GeoPoint
import com.example.core.model.Place
import com.example.core.model.SavedPlace
import com.example.core.model.SavedPlaceCategory
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.SectionHeader

@Composable
fun SavedScreen(
    viewModel: SavedViewModel, onOpenPlaceOnMap: (Place) -> Unit,
    onNavigateToPlace: (Place) -> Unit, onOpenSearch: () -> Unit, modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val savedPlaces by viewModel.savedPlaces.collectAsStateWithLifecycle()
    val collections by viewModel.collections.collectAsStateWithLifecycle()
    val recentSearches by viewModel.recentSearches.collectAsStateWithLifecycle()

    var selectedCollectionId by remember { mutableStateOf<Long?>(null) }
    var showNewCollectionDialog by remember { mutableStateOf(false) }
    var newCollectionName by remember { mutableStateOf("") }
    var editingPlace by remember { mutableStateOf<SavedPlace?>(null) }
    var editTitle by remember { mutableStateOf("") }
    var editNote by remember { mutableStateOf("") }

    val homePlace = savedPlaces.firstOrNull { it.category == SavedPlaceCategory.HOME }
    val workPlace = savedPlaces.firstOrNull { it.category == SavedPlaceCategory.WORK }
    val filteredPlaces = savedPlaces.filter { it.category != SavedPlaceCategory.HOME && it.category != SavedPlaceCategory.WORK && (selectedCollectionId == null || it.collectionId == selectedCollectionId) }

    Box(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.TopCenter) {
        LazyColumn(modifier = Modifier.fillMaxSize().widthIn(max = 680.dp).statusBarsPadding(), contentPadding = PaddingValues(bottom = 24.dp)) {
            item { Text(strings.savedTitle, style = MaterialTheme.typography.headlineLarge, modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) }
            item {
                Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ShortcutCard(Icons.Rounded.Home, strings.homeLabel, homePlace?.title ?: strings.notSetLabel, Modifier.weight(1f).testTag("saved_home_card")) {
                        if (homePlace != null) onNavigateToPlace(homePlace.toPlace()) else onOpenSearch()
                    }
                    ShortcutCard(Icons.Rounded.Work, strings.workLabel, workPlace?.title ?: strings.notSetLabel, Modifier.weight(1f).testTag("saved_work_card")) {
                        if (workPlace != null) onNavigateToPlace(workPlace.toPlace()) else onOpenSearch()
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
            item {
                SectionHeader(strings.collectionsLabel, actionLabel = "+ ${strings.newCollection}", onAction = { newCollectionName = ""; showNewCollectionDialog = true })
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item { FilterChip(selected = selectedCollectionId == null, onClick = { selectedCollectionId = null }, label = { Text(strings.favoritesLabel) }, leadingIcon = { Icon(Icons.Rounded.Bookmark, null, Modifier.size(16.dp)) }, modifier = Modifier.height(48.dp)) }
                    items(collections, key = { it.id }) { c -> FilterChip(selected = selectedCollectionId == c.id, onClick = { selectedCollectionId = c.id }, label = { Text(c.name) }, leadingIcon = { Icon(Icons.Rounded.Folder, null, Modifier.size(16.dp)) }, modifier = Modifier.height(48.dp)) }
                    item { FilterChip(selected = false, onClick = { newCollectionName = ""; showNewCollectionDialog = true }, label = { Text(strings.newCollection) }, leadingIcon = { Icon(Icons.Rounded.Add, null, Modifier.size(16.dp)) }, modifier = Modifier.height(48.dp).testTag("create_collection_chip")) }
                }
                Spacer(Modifier.height(12.dp))
            }
            if (filteredPlaces.isEmpty()) item { EmptyStatePanel(Icons.Rounded.Bookmark, strings.savedEmptyTitle, strings.savedEmptyBody, actionLabel = strings.searchPlaceholder, onAction = onOpenSearch) }
            else items(filteredPlaces, key = { it.id }) { saved ->
                Surface(onClick = { onOpenPlaceOnMap(saved.toPlace()) }, shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp)) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.size(42.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Bookmark, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(20.dp)) }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(saved.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (saved.address.isNotBlank()) Text(saved.address, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (saved.note.isNotBlank()) Text(saved.note, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, maxLines = 1)
                        }
                        IconButton(onClick = { editingPlace = saved; editTitle = saved.title; editNote = saved.note }) { Icon(Icons.Rounded.Edit, strings.edit) }
                        IconButton(onClick = { viewModel.deleteSavedPlace(saved.id) }) { Icon(Icons.Rounded.DeleteOutline, strings.delete, tint = MaterialTheme.colorScheme.error) }
                        IconButton(onClick = { onNavigateToPlace(saved.toPlace()) }) { Icon(Icons.Rounded.Directions, strings.navigateHere, tint = MaterialTheme.colorScheme.primary) }
                    }
                }
            }
            if (recentSearches.isNotEmpty()) {
                item { Spacer(Modifier.height(14.dp)); SectionHeader(strings.recentDestinations, actionLabel = strings.clearAll, onAction = viewModel::clearRecentSearches) }
                items(recentSearches.take(10), key = { "rec_${it.id}" }) { recent ->
                    Row(modifier = Modifier.fillMaxWidth().clickable { onOpenPlaceOnMap(Place("rec_${recent.id}", recent.placeName, recent.subtitle, recent.subtitle, GeoPoint(recent.latitude, recent.longitude))) }.padding(horizontal = 20.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.History, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(recent.placeName, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (recent.subtitle.isNotBlank()) Text(recent.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }

    if (showNewCollectionDialog) {
        AlertDialog(
            onDismissRequest = { showNewCollectionDialog = false },
            title = { Text(strings.newCollection) },
            text = { OutlinedTextField(newCollectionName, { newCollectionName = it }, label = { Text(strings.collectionNameHint) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("collection_name_input")) },
            confirmButton = { Button(onClick = { viewModel.createCollection(newCollectionName); showNewCollectionDialog = false }, enabled = newCollectionName.isNotBlank()) { Text(strings.save) } },
            dismissButton = { TextButton(onClick = { showNewCollectionDialog = false }) { Text(strings.cancel) } }
        )
    }

    editingPlace?.let { target ->
        AlertDialog(
            onDismissRequest = { editingPlace = null },
            title = { Text(strings.editPlaceTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(editTitle, { editTitle = it }, label = { Text(strings.placeTitleHint) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(editNote, { editNote = it }, label = { Text(strings.placeNoteHint) }, maxLines = 2, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = { Button(onClick = { viewModel.updateSavedPlace(target.copy(title = editTitle.ifBlank { target.title }, note = editNote)); editingPlace = null }) { Text(strings.save) } },
            dismissButton = { TextButton(onClick = { editingPlace = null }) { Text(strings.cancel) } }
        )
    }
}

@Composable
private fun ShortcutCard(icon: ImageVector, label: String, subtitle: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 4.dp, modifier = modifier) {
        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) { Icon(icon, label, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp)) }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

private fun SavedPlace.toPlace(): Place = Place("saved_$id", title, address, address, GeoPoint(latitude, longitude))
