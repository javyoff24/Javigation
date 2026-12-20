package com.example.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        SavedPlaceEntity::class,
        PlaceCollectionEntity::class,
        RecentSearchEntity::class,
        OfflineRegionEntity::class,
        CachedRouteEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class JavigationDatabase : RoomDatabase() {
    abstract fun savedPlaceDao(): SavedPlaceDao
    abstract fun placeCollectionDao(): PlaceCollectionDao
    abstract fun recentSearchDao(): RecentSearchDao
    abstract fun offlineRegionDao(): OfflineRegionDao
    abstract fun cachedRouteDao(): CachedRouteDao

    companion object {
        @Volatile
        private var INSTANCE: JavigationDatabase? = null

        fun getInstance(context: Context): JavigationDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    JavigationDatabase::class.java,
                    "javigation.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
