package com.example.data.repository

import com.example.data.local.BookmarkEntity
import com.example.data.local.BrowserDao
import com.example.data.local.BrowserProfileEntity
import com.example.data.local.HistoryEntryEntity
import com.example.data.local.ProfileCookieEntity
import kotlinx.coroutines.flow.Flow

class BrowserRepository(private val dao: BrowserDao) {
    val profiles: Flow<List<BrowserProfileEntity>> = dao.observeProfiles()

    fun observeBookmarks(profileId: Long): Flow<List<BookmarkEntity>> =
        dao.observeBookmarks(profileId)

    fun observeHistory(profileId: Long): Flow<List<HistoryEntryEntity>> =
        dao.observeHistory(profileId)

    suspend fun ensureDefaultProfiles() {
        if (dao.getProfileCount() > 0) return

        val now = System.currentTimeMillis()
        val personalId = dao.insertProfile(
            BrowserProfileEntity(
                name = "Personal",
                notes = "Everyday private browsing with tracker shield & HTTPS-only.",
                accentHex = 0xFF2DD4BF,
                userAgentPresetId = "android_default",
                homepageUrl = "https://duckduckgo.com",
                lastUsedAt = now
            )
        )
        dao.insertProfile(
            BrowserProfileEntity(
                name = "Work Research",
                notes = "Desktop layout with separate cookies and history.",
                accentHex = 0xFF38BDF8,
                userAgentPresetId = "desktop_chrome",
                homepageUrl = "https://en.wikipedia.org",
                lastUsedAt = now - 10_000L
            )
        )
        dao.insertProfile(
            BrowserProfileEntity(
                name = "Ephemeral Sandbox",
                notes = "Auto-wipes session cookies and cache when switching away.",
                accentHex = 0xFFFB7185,
                userAgentPresetId = "minimal_privacy",
                homepageUrl = "https://duckduckgo.com",
                ephemeralSession = true,
                sendDoNotTrack = true,
                sendGpc = true,
                blockThirdPartyCookies = true,
                blockTrackers = true,
                httpsOnly = true,
                denyDevicePermissions = true,
                lastUsedAt = now - 20_000L
            )
        )

        // Helpful starter bookmarks on Personal profile
        dao.insertBookmark(
            BookmarkEntity(profileId = personalId, title = "DuckDuckGo", url = "https://duckduckgo.com")
        )
        dao.insertBookmark(
            BookmarkEntity(profileId = personalId, title = "Wikipedia", url = "https://en.wikipedia.org")
        )
        dao.insertBookmark(
            BookmarkEntity(profileId = personalId, title = "MDN Web Docs", url = "https://developer.mozilla.org")
        )
        dao.insertBookmark(
            BookmarkEntity(profileId = personalId, title = "EFF Privacy", url = "https://www.eff.org")
        )
    }

    suspend fun getProfileById(id: Long): BrowserProfileEntity? = dao.getProfileById(id)

    suspend fun saveProfile(profile: BrowserProfileEntity): Long =
        if (profile.id == 0L) {
            dao.insertProfile(profile)
        } else {
            dao.updateProfile(profile)
            profile.id
        }

    suspend fun duplicateProfile(source: BrowserProfileEntity): Long {
        val copy = source.copy(
            id = 0,
            name = "${source.name} Copy",
            totalTrackersBlocked = 0,
            lastUsedAt = System.currentTimeMillis(),
            createdAt = System.currentTimeMillis()
        )
        return dao.insertProfile(copy)
    }

    suspend fun createBulkProfiles(
        prefix: String,
        count: Int,
        userAgentPresetId: String,
        acceptLanguage: String,
        proxyServer: String,
        ephemeralSession: Boolean
    ): Int {
        val safeCount = count.coerceIn(2, 20)
        val cleanPrefix = prefix.trim().ifBlank { "Session" }
        val accentHexes = listOf(0xFF2DD4BF, 0xFF38BDF8, 0xFF34D399, 0xFFF59E0B, 0xFFA78BFA, 0xFFFB7185)
        val baseTime = System.currentTimeMillis()
        val existingCount = dao.getProfileCount()
        for (i in 1..safeCount) {
            val number = existingCount + i
            dao.insertProfile(
                BrowserProfileEntity(
                    name = "$cleanPrefix $number",
                    notes = "Isolated profile created in bulk batch.",
                    accentHex = accentHexes[(number - 1) % accentHexes.size],
                    userAgentPresetId = userAgentPresetId,
                    acceptLanguage = acceptLanguage.trim(),
                    proxyServer = proxyServer.trim(),
                    ephemeralSession = ephemeralSession,
                    blockTrackers = true,
                    blockThirdPartyCookies = true,
                    httpsOnly = true,
                    sendDoNotTrack = true,
                    sendGpc = true,
                    denyDevicePermissions = true,
                    lastUsedAt = baseTime - (i * 1000L),
                    createdAt = baseTime
                )
            )
        }
        return safeCount
    }

    suspend fun deleteProfile(profile: BrowserProfileEntity) = dao.deleteProfile(profile)

    suspend fun touchProfile(profileId: Long) = dao.touchProfile(profileId)

    suspend fun incrementTrackersBlocked(profileId: Long, delta: Int) {
        if (delta > 0) dao.incrementTrackersBlocked(profileId, delta)
    }

    suspend fun toggleBookmark(profileId: Long, title: String, url: String): Boolean {
        val existing = dao.findBookmark(profileId, url)
        return if (existing != null) {
            dao.deleteBookmarkById(existing.id)
            false
        } else {
            dao.insertBookmark(
                BookmarkEntity(
                    profileId = profileId,
                    title = title.ifBlank { url },
                    url = url
                )
            )
            true
        }
    }

    suspend fun addBookmark(profileId: Long, title: String, url: String) {
        dao.insertBookmark(BookmarkEntity(profileId = profileId, title = title, url = url))
    }

    suspend fun deleteBookmark(bookmarkId: Long) = dao.deleteBookmarkById(bookmarkId)

    suspend fun recordHistory(profileId: Long, title: String, url: String) {
        if (url.isBlank() || (!url.startsWith("http://") && !url.startsWith("https://"))) return
        dao.insertHistory(
            HistoryEntryEntity(
                profileId = profileId,
                title = title.ifBlank { url },
                url = url
            )
        )
    }

    suspend fun deleteHistoryEntry(entryId: Long) = dao.deleteHistoryById(entryId)

    suspend fun clearHistory(profileId: Long) = dao.clearHistoryForProfile(profileId)

    suspend fun getCookieSnapshots(profileId: Long): List<ProfileCookieEntity> =
        dao.getCookiesForProfile(profileId)

    suspend fun saveCookieSnapshot(profileId: Long, origin: String, cookieHeader: String) {
        if (origin.isBlank() || cookieHeader.isBlank()) return
        dao.upsertCookieSnapshot(
            ProfileCookieEntity(
                profileId = profileId,
                origin = origin,
                cookieHeader = cookieHeader
            )
        )
    }

    suspend fun clearCookieSnapshots(profileId: Long) = dao.clearCookiesForProfile(profileId)
}
