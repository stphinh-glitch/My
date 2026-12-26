package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface BrowserDao {
    // Profiles
    @Query("SELECT * FROM browser_profiles ORDER BY lastUsedAt DESC, id ASC")
    fun observeProfiles(): Flow<List<BrowserProfileEntity>>

    @Query("SELECT * FROM browser_profiles WHERE id = :id LIMIT 1")
    suspend fun getProfileById(id: Long): BrowserProfileEntity?

    @Query("SELECT COUNT(*) FROM browser_profiles")
    suspend fun getProfileCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProfile(profile: BrowserProfileEntity): Long

    @Update
    suspend fun updateProfile(profile: BrowserProfileEntity)

    @Delete
    suspend fun deleteProfile(profile: BrowserProfileEntity)

    @Query("UPDATE browser_profiles SET lastUsedAt = :timestamp WHERE id = :profileId")
    suspend fun touchProfile(profileId: Long, timestamp: Long = System.currentTimeMillis())

    @Query("UPDATE browser_profiles SET totalTrackersBlocked = totalTrackersBlocked + :delta WHERE id = :profileId")
    suspend fun incrementTrackersBlocked(profileId: Long, delta: Int)

    // Bookmarks
    @Query("SELECT * FROM bookmarks WHERE profileId = :profileId ORDER BY createdAt DESC")
    fun observeBookmarks(profileId: Long): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmarks WHERE profileId = :profileId AND url = :url LIMIT 1")
    suspend fun findBookmark(profileId: Long, url: String): BookmarkEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBookmark(bookmark: BookmarkEntity): Long

    @Query("DELETE FROM bookmarks WHERE id = :bookmarkId")
    suspend fun deleteBookmarkById(bookmarkId: Long)

    // History
    @Query("SELECT * FROM history_entries WHERE profileId = :profileId ORDER BY visitedAt DESC LIMIT 200")
    fun observeHistory(profileId: Long): Flow<List<HistoryEntryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistory(entry: HistoryEntryEntity): Long

    @Query("DELETE FROM history_entries WHERE id = :entryId")
    suspend fun deleteHistoryById(entryId: Long)

    @Query("DELETE FROM history_entries WHERE profileId = :profileId")
    suspend fun clearHistoryForProfile(profileId: Long)

    // Profile cookie snapshots for session isolation
    @Query("SELECT * FROM profile_cookies WHERE profileId = :profileId")
    suspend fun getCookiesForProfile(profileId: Long): List<ProfileCookieEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCookieSnapshot(snapshot: ProfileCookieEntity)

    @Query("DELETE FROM profile_cookies WHERE profileId = :profileId")
    suspend fun clearCookiesForProfile(profileId: Long)
}
