package com.termiusx.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface HostGroupDao {
    @Query("SELECT * FROM host_groups ORDER BY name ASC")
    fun observeAll(): Flow<List<HostGroupEntity>>

    @Query("SELECT * FROM host_groups ORDER BY name ASC")
    suspend fun getAllOnce(): List<HostGroupEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(group: HostGroupEntity): Long

    @Query("UPDATE host_groups SET isExpanded = :expanded WHERE id = :id")
    suspend fun setExpanded(id: Long, expanded: Boolean)

    @Delete
    suspend fun delete(group: HostGroupEntity)
}

@Dao
interface HostDao {
    @Query("SELECT * FROM hosts ORDER BY COALESCE(lastConnectedAt, 0) DESC, label ASC")
    fun observeAll(): Flow<List<HostEntity>>

    @Query("SELECT * FROM hosts ORDER BY label ASC")
    suspend fun getAllOnce(): List<HostEntity>

    @Query("SELECT * FROM hosts WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): HostEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(host: HostEntity): Long

    @Query("UPDATE hosts SET lastConnectedAt = :timestamp WHERE id = :id")
    suspend fun touchLastConnected(id: Long, timestamp: Long)

    @Delete
    suspend fun delete(host: HostEntity)
}

@Dao
interface KeychainDao {
    @Query("SELECT * FROM keychain_entries ORDER BY label ASC")
    fun observeAll(): Flow<List<KeychainEntity>>

    @Query("SELECT * FROM keychain_entries ORDER BY label ASC")
    suspend fun getAllOnce(): List<KeychainEntity>

    @Query("SELECT * FROM keychain_entries WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): KeychainEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: KeychainEntity): Long

    @Delete
    suspend fun delete(entry: KeychainEntity)
}

@Dao
interface SnippetDao {
    @Query("SELECT * FROM snippets ORDER BY packageTag ASC, title ASC")
    fun observeAll(): Flow<List<SnippetEntity>>

    @Query("SELECT * FROM snippets ORDER BY packageTag ASC, title ASC")
    suspend fun getAllOnce(): List<SnippetEntity>

    @Query("SELECT * FROM snippets WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): SnippetEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(snippet: SnippetEntity): Long

    @Delete
    suspend fun delete(snippet: SnippetEntity)
}

@Dao
interface PortForwardDao {
    @Query("SELECT * FROM port_forwards ORDER BY label ASC")
    fun observeAll(): Flow<List<PortForwardEntity>>

    @Query("SELECT * FROM port_forwards ORDER BY label ASC")
    suspend fun getAllOnce(): List<PortForwardEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(rule: PortForwardEntity): Long

    @Delete
    suspend fun delete(rule: PortForwardEntity)
}

@Dao
interface KnownHostDao {
    @Query("SELECT * FROM known_hosts ORDER BY trustedAt DESC")
    fun observeAll(): Flow<List<KnownHostEntity>>

    @Query("SELECT * FROM known_hosts ORDER BY trustedAt DESC")
    suspend fun getAllOnce(): List<KnownHostEntity>

    @Query("SELECT * FROM known_hosts WHERE hostAddress = :host AND port = :port LIMIT 1")
    suspend fun findByHostAndPort(host: String, port: Int): KnownHostEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(knownHost: KnownHostEntity): Long

    @Delete
    suspend fun delete(knownHost: KnownHostEntity)

    @Query("DELETE FROM known_hosts")
    suspend fun clearAll()
}

@Dao
interface SessionLogDao {
    @Query("SELECT * FROM session_logs ORDER BY isBookmarked DESC, startedAt DESC")
    fun observeAll(): Flow<List<SessionLogEntity>>

    @Query("SELECT * FROM session_logs ORDER BY startedAt DESC")
    suspend fun getAllOnce(): List<SessionLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(log: SessionLogEntity): Long

    @Update
    suspend fun update(log: SessionLogEntity)

    @Delete
    suspend fun delete(log: SessionLogEntity)

    @Query("DELETE FROM session_logs")
    suspend fun clearAll()
}
