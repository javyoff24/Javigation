package com.example.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SavedPlaceDao {
    @Query("SELECT * FROM saved_places ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<SavedPlaceEntity>>

    @Query("SELECT * FROM saved_places WHERE category = :category ORDER BY createdAt DESC LIMIT 1")
    fun observeByCategory(category: String): Flow<SavedPlaceEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: SavedPlaceEntity): Long

    @Update
    suspend fun update(entity: SavedPlaceEntity)

    @Query("DELETE FROM saved_places WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM saved_places WHERE category = :category")
    suspend fun deleteByCategory(category: String)
}

@Dao
interface PlaceCollectionDao {
    @Query("SELECT * FROM place_collections ORDER BY createdAt ASC")
    fun observeAll(): Flow<List<PlaceCollectionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: PlaceCollectionEntity): Long

    @Update
    suspend fun update(entity: PlaceCollectionEntity)

    @Query("DELETE FROM place_collections WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface RecentSearchDao {
    @Query("SELECT * FROM recent_searches ORDER BY timestamp DESC LIMIT 25")
    fun observeRecent(): Flow<List<RecentSearchEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: RecentSearchEntity)

    @Query("DELETE FROM recent_searches WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM recent_searches")
    suspend fun clearAll()
}

@Dao
interface OfflineRegionDao {
    @Query("SELECT * FROM offline_regions ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<OfflineRegionEntity>>

    @Query("SELECT * FROM offline_regions WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): OfflineRegionEntity?

    @Query("SELECT * FROM offline_regions WHERE maplibreRegionId = :mlId LIMIT 1")
    suspend fun getByMapLibreId(mlId: Long): OfflineRegionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: OfflineRegionEntity): Long

    @Update
    suspend fun update(entity: OfflineRegionEntity)

    @Query("DELETE FROM offline_regions WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface CachedRouteDao {
    @Query("SELECT * FROM cached_routes ORDER BY savedAt DESC LIMIT 30")
    fun observeAll(): Flow<List<CachedRouteEntity>>

    @Query("SELECT * FROM cached_routes ORDER BY savedAt DESC LIMIT 30")
    suspend fun getAll(): List<CachedRouteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: CachedRouteEntity): Long

    @Query("DELETE FROM cached_routes WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM cached_routes")
    suspend fun clearAll()
}
