package com.example.core.repository

import com.example.core.database.PlaceCollectionDao
import com.example.core.database.PlaceCollectionEntity
import com.example.core.database.SavedPlaceDao
import com.example.core.database.SavedPlaceEntity
import com.example.core.model.Place
import com.example.core.model.PlaceCollection
import com.example.core.model.SavedPlace
import com.example.core.model.SavedPlaceCategory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class SavedPlacesRepository(
    private val savedPlaceDao: SavedPlaceDao,
    private val collectionDao: PlaceCollectionDao
) {
    val allSavedPlaces: Flow<List<SavedPlace>> = savedPlaceDao.observeAll().map { entities ->
        entities.map {
            SavedPlace(it.id, it.title, it.address, it.latitude, it.longitude, SavedPlaceCategory.entries.firstOrNull { c -> c.key == it.category } ?: SavedPlaceCategory.FAVORITE, it.collectionId, it.note, it.createdAt)
        }
    }

    val collections: Flow<List<PlaceCollection>> = collectionDao.observeAll().map { entities ->
        entities.map { PlaceCollection(it.id, it.name, it.iconKey, it.createdAt) }
    }

    suspend fun setHomeOrWork(place: Place, category: SavedPlaceCategory) {
        savedPlaceDao.deleteByCategory(category.key)
        savedPlaceDao.insert(SavedPlaceEntity(title = place.name, address = place.address.ifBlank { place.subtitle }, latitude = place.location.latitude, longitude = place.location.longitude, category = category.key))
    }

    suspend fun addFavorite(place: Place, collectionId: Long? = null, note: String = "") {
        savedPlaceDao.insert(SavedPlaceEntity(title = place.name, address = place.address.ifBlank { place.subtitle }, latitude = place.location.latitude, longitude = place.location.longitude, category = if (collectionId != null) SavedPlaceCategory.CUSTOM.key else SavedPlaceCategory.FAVORITE.key, collectionId = collectionId, note = note))
    }

    suspend fun updateSavedPlace(place: SavedPlace) {
        savedPlaceDao.update(SavedPlaceEntity(place.id, place.title, place.address, place.latitude, place.longitude, place.category.key, place.collectionId, place.note, place.createdAt))
    }

    suspend fun deleteSavedPlace(id: Long) = savedPlaceDao.deleteById(id)
    suspend fun createCollection(name: String, iconKey: String = "bookmark"): Long = collectionDao.insert(PlaceCollectionEntity(name = name.trim(), iconKey = iconKey))
    suspend fun deleteCollection(id: Long) = collectionDao.deleteById(id)
}
