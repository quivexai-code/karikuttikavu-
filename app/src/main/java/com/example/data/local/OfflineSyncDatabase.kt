package com.example.data.local

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

@Entity(tableName = "sync_mutations")
data class SyncMutationEntity(
    @PrimaryKey val id: String,
    val idempotencyKey: String,
    val entityType: String, // "PAYMENT" | "CASHBOOK" | "MEMBER_NOTE"
    val targetDocId: String,
    val payloadJson: String,
    val summary: String,
    val clientBaseVersionMillis: Long,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val status: String = "PENDING", // PENDING, SYNCED, CONFLICT, FAILED
    val serverConflictSummary: String = "",
    val errorMessage: String = ""
)

@Entity(tableName = "cached_ledger_snapshots")
data class CachedSnapshotEntity(
    @PrimaryKey val snapshotKey: String,
    val payloadJson: String,
    val savedAtMillis: Long = System.currentTimeMillis()
)

@Dao
interface OfflineSyncDao {
    @Query("SELECT * FROM sync_mutations ORDER BY createdAtMillis DESC")
    fun observeAllMutations(): Flow<List<SyncMutationEntity>>

    @Query("SELECT * FROM sync_mutations WHERE status IN ('PENDING', 'FAILED') ORDER BY createdAtMillis ASC")
    suspend fun getPendingMutations(): List<SyncMutationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMutation(item: SyncMutationEntity)

    @Query("DELETE FROM sync_mutations WHERE status = 'SYNCED'")
    suspend fun clearSyncedMutations()

    @Query("DELETE FROM sync_mutations WHERE id = :id")
    suspend fun deleteMutation(id: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveSnapshot(snapshot: CachedSnapshotEntity)

    @Query("SELECT * FROM cached_ledger_snapshots WHERE snapshotKey = :key LIMIT 1")
    suspend fun getSnapshot(key: String): CachedSnapshotEntity?
}

@Database(
    entities = [SyncMutationEntity::class, CachedSnapshotEntity::class],
    version = 1,
    exportSchema = false
)
abstract class OfflineSyncDatabase : RoomDatabase() {
    abstract fun offlineSyncDao(): OfflineSyncDao

    companion object {
        @Volatile
        private var INSTANCE: OfflineSyncDatabase? = null

        fun getInstance(context: Context): OfflineSyncDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    OfflineSyncDatabase::class.java,
                    "temple_kuri_offline_sync.db"
                ).fallbackToDestructiveMigration(true).build().also { INSTANCE = it }
            }
        }
    }
}

object NetworkConnectivityObserver {
    fun isCurrentlyOnline(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun observeOnlineState(context: Context): Flow<Boolean> = callbackFlow {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        trySend(isCurrentlyOnline(context))
        if (cm == null) {
            awaitClose {}
            return@callbackFlow
        }
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                trySend(true)
            }

            override fun onLost(network: Network) {
                trySend(isCurrentlyOnline(context))
            }
        }
        runCatching { cm.registerDefaultNetworkCallback(callback) }
        awaitClose { runCatching { cm.unregisterNetworkCallback(callback) } }
    }
}
