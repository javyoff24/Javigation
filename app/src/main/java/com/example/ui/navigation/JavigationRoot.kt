package com.example.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.di.AppContainer
import com.example.core.localization.AppStrings
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.stringsFor
import com.example.core.map.MapCameraBounds
import com.example.core.model.AppSettings
import com.example.core.model.Place
import com.example.ui.components.JavigationLogoMark
import com.example.ui.screens.explore.ExploreScreen
import com.example.ui.screens.explore.ExploreViewModel
import com.example.ui.screens.map.MapScreen
import com.example.ui.screens.map.MapViewModel
import com.example.ui.screens.map.SearchTargetField
import com.example.ui.screens.offline.OfflineMapsScreen
import com.example.ui.screens.offline.OfflineMapsViewModel
import com.example.ui.screens.profile.ProfileScreen
import com.example.ui.screens.profile.ProfileViewModel
import com.example.ui.screens.saved.SavedScreen
import com.example.ui.screens.saved.SavedViewModel
import com.example.ui.theme.JavigationTheme

enum class JavigationTab(val selectedIcon: ImageVector, val unselectedIcon: ImageVector, val testTag: String) {
    MAP(Icons.Rounded.Map, Icons.Outlined.Map, "tab_map"),
    EXPLORE(Icons.Rounded.Explore, Icons.Outlined.Explore, "tab_explore"),
    SAVED(Icons.Rounded.Bookmark, Icons.Outlined.BookmarkBorder, "tab_saved"),
    OFFLINE(Icons.Rounded.CloudDone, Icons.Outlined.CloudDownload, "tab_offline"),
    PROFILE(Icons.Rounded.Person, Icons.Outlined.Person, "tab_profile")
}

@Composable
fun JavigationRoot(
    container: AppContainer,
    incomingPlace: Place? = null,
    onIncomingPlaceConsumed: () -> Unit = {}
) {
    val factory = JavigationViewModelFactory(container)
    val mapViewModel: MapViewModel = viewModel(factory = factory)
    val exploreViewModel: ExploreViewModel = viewModel(factory = factory)
    val savedViewModel: SavedViewModel = viewModel(factory = factory)
    val offlineViewModel: OfflineMapsViewModel = viewModel(factory = factory)
    val profileViewModel: ProfileViewModel = viewModel(factory = factory)

    val settings by profileViewModel.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    val activeNav by mapViewModel.activeNav.collectAsStateWithLifecycle()
    val mapUiState by mapViewModel.uiState.collectAsStateWithLifecycle()
    var currentTab by rememberSaveable { mutableStateOf(JavigationTab.MAP) }
    val strings = stringsFor(settings.language)

    LaunchedEffect(incomingPlace) {
        if (incomingPlace != null) {
            currentTab = JavigationTab.MAP
            mapViewModel.onExternalPlaceSelected(incomingPlace, startRouteImmediately = false)
            onIncomingPlaceConsumed()
        }
    }

    BackHandler(enabled = currentTab != JavigationTab.MAP) { currentTab = JavigationTab.MAP }

    JavigationTheme(themeMode = settings.themeMode) {
        CompositionLocalProvider(LocalAppStrings provides strings) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useRail = maxWidth >= 600.dp
                val showChrome = activeNav == null
                if (useRail) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        if (showChrome) NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                            header = { JavigationLogoMark(size = 38.dp, modifier = Modifier.padding(vertical = 12.dp)) },
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            JavigationTab.entries.forEach { tab ->
                                val selected = currentTab == tab; val label = tabLabel(tab, strings)
                                NavigationRailItem(
                                    selected = selected, onClick = { currentTab = tab },
                                    icon = { Icon(if (selected) tab.selectedIcon else tab.unselectedIcon, label) },
                                    label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    colors = NavigationRailItemDefaults.colors(selectedIconColor = MaterialTheme.colorScheme.primary, selectedTextColor = MaterialTheme.colorScheme.primary, indicatorColor = MaterialTheme.colorScheme.primaryContainer),
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                        TabContentHost(currentTab, mapViewModel, exploreViewModel, savedViewModel, offlineViewModel, profileViewModel, mapUiState.lastBounds, { currentTab = it }, Modifier.weight(1f).fillMaxHeight())
                    }
                } else {
                    Scaffold(
                        containerColor = MaterialTheme.colorScheme.background,
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        bottomBar = {
                            if (showChrome) NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 8.dp, windowInsets = WindowInsets.navigationBars) {
                                JavigationTab.entries.forEach { tab ->
                                    val selected = currentTab == tab; val label = tabLabel(tab, strings)
                                    NavigationBarItem(
                                        selected = selected, onClick = { currentTab = tab },
                                        icon = { Icon(if (selected) tab.selectedIcon else tab.unselectedIcon, label) },
                                        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium) },
                                        colors = NavigationBarItemDefaults.colors(selectedIconColor = MaterialTheme.colorScheme.primary, selectedTextColor = MaterialTheme.colorScheme.primary, unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant, unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant, indicatorColor = MaterialTheme.colorScheme.primaryContainer),
                                        modifier = Modifier.testTag(tab.testTag)
                                    )
                                }
                            }
                        }
                    ) { innerPadding ->
                        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                            TabContentHost(currentTab, mapViewModel, exploreViewModel, savedViewModel, offlineViewModel, profileViewModel, mapUiState.lastBounds, { currentTab = it }, Modifier.fillMaxSize())
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TabContentHost(
    currentTab: JavigationTab, mapViewModel: MapViewModel, exploreViewModel: ExploreViewModel,
    savedViewModel: SavedViewModel, offlineViewModel: OfflineMapsViewModel, profileViewModel: ProfileViewModel,
    lastMapBounds: MapCameraBounds?, onSwitchTab: (JavigationTab) -> Unit, modifier: Modifier = Modifier
) {
    AnimatedContent(targetState = currentTab, transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) }, modifier = modifier, label = "tab_transition") { tab ->
        when (tab) {
            JavigationTab.MAP -> MapScreen(mapViewModel)
            JavigationTab.EXPLORE -> ExploreScreen(exploreViewModel, lastMapBounds?.center, { mapViewModel.onPermissionStateChanged(true) }, { mapViewModel.onExternalPlaceSelected(it, false); onSwitchTab(JavigationTab.MAP) }, { mapViewModel.onExternalPlaceSelected(it, true); onSwitchTab(JavigationTab.MAP) })
            JavigationTab.SAVED -> SavedScreen(savedViewModel, { mapViewModel.onExternalPlaceSelected(it, false); onSwitchTab(JavigationTab.MAP) }, { mapViewModel.onExternalPlaceSelected(it, true); onSwitchTab(JavigationTab.MAP) }, { mapViewModel.openSearch(SearchTargetField.DESTINATION); onSwitchTab(JavigationTab.MAP) })
            JavigationTab.OFFLINE -> OfflineMapsScreen(viewModel = offlineViewModel, currentMapBounds = lastMapBounds, onOpenCachedRoute = { routeId -> mapViewModel.loadCachedRouteAndPreview(routeId); onSwitchTab(JavigationTab.MAP) })
            JavigationTab.PROFILE -> ProfileScreen(viewModel = profileViewModel, onOpenOfflineMaps = { onSwitchTab(JavigationTab.OFFLINE) })
        }
    }
}

private fun tabLabel(tab: JavigationTab, strings: AppStrings): String = when (tab) {
    JavigationTab.MAP -> strings.tabMap; JavigationTab.EXPLORE -> strings.tabExplore
    JavigationTab.SAVED -> strings.tabSaved; JavigationTab.OFFLINE -> strings.tabOffline; JavigationTab.PROFILE -> strings.tabProfile
}

private class JavigationViewModelFactory(private val container: AppContainer) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = when {
        modelClass.isAssignableFrom(MapViewModel::class.java) -> MapViewModel(container.locationTracker, container.searchRepository, container.routingRepository, container.savedPlacesRepository, container.settingsRepository, container.voiceNavigator, container.offlineMapManager) as T
        modelClass.isAssignableFrom(ExploreViewModel::class.java) -> ExploreViewModel(container.exploreRepository, container.locationTracker, container.settingsRepository, container.savedPlacesRepository) as T
        modelClass.isAssignableFrom(SavedViewModel::class.java) -> SavedViewModel(container.savedPlacesRepository, container.searchRepository) as T
        modelClass.isAssignableFrom(OfflineMapsViewModel::class.java) -> OfflineMapsViewModel(container.offlineMapManager, container.routingRepository, container.settingsRepository) as T
        modelClass.isAssignableFrom(ProfileViewModel::class.java) -> ProfileViewModel(container.settingsRepository, container.locationTracker) as T
        else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
