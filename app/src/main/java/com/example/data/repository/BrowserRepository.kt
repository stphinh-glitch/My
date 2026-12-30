package com.example.data.repository

import com.example.data.local.AccountSecurity
import com.example.data.local.AccountStatus
import com.example.data.local.BookmarkEntity
import com.example.data.local.BrowserDao
import com.example.data.local.BrowserProfileEntity
import com.example.data.local.HistoryEntryEntity
import com.example.data.local.ProfileCookieEntity
import com.example.data.local.UserAccountEntity
import com.example.data.model.UserAgentPreset
import com.example.privacy.ProxyParser
import kotlinx.coroutines.flow.Flow

sealed interface AccountActionResult {
    data class Success(val account: UserAccountEntity, val message: String) : AccountActionResult
    data class Error(val message: String) : AccountActionResult
}

class BrowserRepository(private val dao: BrowserDao) {
    val profiles: Flow<List<BrowserProfileEntity>> = dao.observeProfiles()
    val accounts: Flow<List<UserAccountEntity>> = dao.observeAccounts()

    fun observeBookmarks(profileId: Long): Flow<List<BookmarkEntity>> =
        dao.observeBookmarks(profileId)

    fun observeHistory(profileId: Long): Flow<List<HistoryEntryEntity>> =
        dao.observeHistory(profileId)

    suspend fun ensureDefaultProfiles() {
        if (dao.getProfileCount() > 0) return

        val now = System.currentTimeMillis()
        val personalId = dao.insertProfile(
            BrowserProfileEntity(
                name = "Profile 1",
                notes = "Private browsing with separate cookies, history, and proxy.",
                accentHex = 0xFF2DD4BF,
                userAgentPresetId = "android_default",
                homepageUrl = "https://whoer.net",
                ephemeralSession = false,
                lastUsedAt = now
            )
        )
        dao.insertProfile(
            BrowserProfileEntity(
                name = "Profile 2",
                notes = "Separate browsing session with independent cookies and history.",
                accentHex = 0xFF38BDF8,
                userAgentPresetId = "android_default",
                homepageUrl = "https://whoer.net",
                ephemeralSession = false,
                lastUsedAt = now - 10_000L
            )
        )
        dao.insertProfile(
            BrowserProfileEntity(
                name = "Profile 3",
                notes = "Separate browsing session with tracker shield and HTTPS-only.",
                accentHex = 0xFFFB7185,
                userAgentPresetId = "android_default",
                homepageUrl = "https://whoer.net",
                ephemeralSession = false,
                sendDoNotTrack = true,
                sendGpc = true,
                blockThirdPartyCookies = true,
                blockTrackers = true,
                httpsOnly = true,
                denyDevicePermissions = true,
                lastUsedAt = now - 20_000L
            )
        )

        dao.insertBookmark(
            BookmarkEntity(profileId = personalId, title = "Whoer", url = "https://whoer.net")
        )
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

    suspend fun updateProfileTimezoneMeta(profileId: Long, timezone: String, ip: String) {
        dao.updateProfileTimezoneMeta(profileId, timezone.trim(), ip.trim())
    }

    suspend fun updateProfileIpMeta(profileId: Long, timezone: String, ip: String, acceptLanguage: String) {
        dao.updateProfileIpMeta(profileId, timezone.trim(), ip.trim(), acceptLanguage.trim())
    }

    suspend fun updateProfileTimezoneAndIp(
        profileId: Long,
        ipBasedTimezone: Boolean,
        timezone: String,
        ip: String,
        acceptLanguage: String
    ) {
        dao.updateProfileTimezoneAndIp(
            profileId = profileId,
            ipBasedTimezone = ipBasedTimezone,
            timezone = timezone.trim(),
            ip = ip.trim(),
            acceptLanguage = acceptLanguage.trim()
        )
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

    /**
     * Strict 1-to-1 bulk creator:
     * Each created profile receives at most ONE User-Agent string (from userAgentList[i] if provided,
     * otherwise the selected preset) and at most ONE proxy rule (from proxyList[i] if provided).
     * Multiple UAs or proxies are never combined onto a single profile.
     */
    suspend fun createBulkProfiles(
        prefix: String,
        count: Int,
        fallbackUserAgentPresetId: String,
        rotateUserAgentPresets: Boolean = false,
        userAgentList: List<String>,
        acceptLanguage: String,
        proxyList: List<String>,
        ipBasedTimezone: Boolean,
        ephemeralSession: Boolean
    ): Int {
        val safeCount = count.coerceIn(2, 20)
        val cleanPrefix = prefix.trim().ifBlank { "Profile" }
        val accentHexes = listOf(0xFF2DD4BF, 0xFF38BDF8, 0xFF34D399, 0xFFF59E0B, 0xFFA78BFA, 0xFFFB7185)
        val rotatablePresets = UserAgentPreset.entries.filter { it != UserAgentPreset.CUSTOM }
        val baseTime = System.currentTimeMillis()
        val existingCount = dao.getProfileCount()
        for (i in 0 until safeCount) {
            val number = existingCount + i + 1
            val perProfileUa = userAgentList.getOrNull(i)?.trim().orEmpty()
            val perProfileProxy = ProxyParser.normalizeForStorage(proxyList.getOrNull(i).orEmpty())
            val presetId = when {
                perProfileUa.isNotEmpty() -> UserAgentPreset.CUSTOM.id
                rotateUserAgentPresets && rotatablePresets.isNotEmpty() ->
                    rotatablePresets[i % rotatablePresets.size].id
                else -> fallbackUserAgentPresetId
            }

            dao.insertProfile(
                BrowserProfileEntity(
                    name = "$cleanPrefix $number",
                    notes = buildString {
                        append("Profile #$number")
                        if (perProfileProxy.isNotEmpty()) append(" • 1 proxy assigned")
                        when {
                            perProfileUa.isNotEmpty() -> append(" • 1 custom UA assigned")
                            rotateUserAgentPresets -> append(" • ${UserAgentPreset.fromId(presetId).shortLabel} UA")
                        }
                    },
                    accentHex = accentHexes[(number - 1) % accentHexes.size],
                    userAgentPresetId = presetId,
                    customUserAgent = perProfileUa,
                    acceptLanguage = acceptLanguage.trim(),
                    proxyServer = perProfileProxy,
                    ipBasedTimezone = ipBasedTimezone,
                    ephemeralSession = ephemeralSession,
                    blockTrackers = true,
                    blockThirdPartyCookies = true,
                    httpsOnly = true,
                    sendDoNotTrack = true,
                    sendGpc = true,
                    denyDevicePermissions = true,
                    lastUsedAt = baseTime - ((i + 1) * 1000L),
                    createdAt = baseTime
                )
            )
        }
        return safeCount
    }

    suspend fun deleteProfile(profile: BrowserProfileEntity) = dao.deleteProfile(profile)

    suspend fun deleteProfilesByIds(ids: List<Long>) {
        if (ids.isNotEmpty()) dao.deleteProfilesByIds(ids)
    }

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

    // ----- Local Account & Single-Device Enforcement -----

    suspend fun getAccountById(id: Long): UserAccountEntity? = dao.getAccountById(id)

    suspend fun registerAccount(
        fullName: String,
        rawEmail: String,
        password: String,
        deviceId: String
    ): AccountActionResult {
        val cleanName = fullName.trim()
        val email = rawEmail.trim().lowercase()
        if (cleanName.isBlank()) return AccountActionResult.Error("Please enter your full name.")
        if (!email.contains("@") || !email.contains(".")) {
            return AccountActionResult.Error("Please enter a valid email address.")
        }
        if (password.length < 6) {
            return AccountActionResult.Error("Password must be at least 6 characters.")
        }
        if (dao.getAccountByEmail(email) != null) {
            return AccountActionResult.Error("An account with this email is already registered.")
        }

        val isFirstOwner = dao.getAccountCount() == 0
        val salt = AccountSecurity.generateSalt()
        val hash = AccountSecurity.hashPassword(password, salt)
        val now = System.currentTimeMillis()
        val entity = UserAccountEntity(
            fullName = cleanName,
            email = email,
            passwordHash = hash,
            passwordSalt = salt,
            status = if (isFirstOwner) AccountStatus.APPROVED else AccountStatus.PENDING,
            isAdmin = isFirstOwner,
            boundDeviceId = deviceId,
            createdAt = now,
            lastLoginAt = if (isFirstOwner) now else 0L
        )
        val id = dao.insertAccount(entity)
        val saved = entity.copy(id = id)
        val msg = if (isFirstOwner) {
            "Registered as local Admin owner (approved on this device)."
        } else {
            "Registration submitted. Waiting for Admin approval."
        }
        return AccountActionResult.Success(saved, msg)
    }

    suspend fun loginAccount(
        rawEmail: String,
        password: String,
        currentDeviceId: String
    ): AccountActionResult {
        val email = rawEmail.trim().lowercase()
        if (email.isBlank() || password.isBlank()) {
            return AccountActionResult.Error("Enter both email and password.")
        }
        val existing = dao.getAccountByEmail(email)
            ?: return AccountActionResult.Error("No account found for this email.")

        if (!AccountSecurity.verifyPassword(password, existing.passwordSalt, existing.passwordHash)) {
            return AccountActionResult.Error("Incorrect password.")
        }

        // Single-device binding check: suspend if another device attempts login
        if (existing.boundDeviceId.isNotBlank() && existing.boundDeviceId != currentDeviceId) {
            val suspended = existing.copy(
                status = AccountStatus.SUSPENDED,
                suspensionReason = "Multiple device login detected ($currentDeviceId)"
            )
            dao.updateAccount(suspended)
            return AccountActionResult.Error(
                "Account suspended: multiple device login detected. Visit velabrowser.site.je"
            )
        }

        return when (existing.status) {
            AccountStatus.PENDING -> AccountActionResult.Error(
                "Account is pending Admin approval."
            )
            AccountStatus.DECLINED -> AccountActionResult.Error(
                "Account was declined by Admin. Visit velabrowser.site.je"
            )
            AccountStatus.SUSPENDED -> AccountActionResult.Error(
                "Account suspended (${existing.suspensionReason.ifBlank { "Security lock" }}). Visit velabrowser.site.je"
            )
            else -> {
                val updated = existing.copy(
                    boundDeviceId = existing.boundDeviceId.ifBlank { currentDeviceId },
                    lastLoginAt = System.currentTimeMillis()
                )
                dao.updateAccount(updated)
                AccountActionResult.Success(updated, "Signed in as ${updated.email}")
            }
        }
    }

    suspend fun updateAccountStatus(
        accountId: Long,
        newStatus: String,
        reason: String = "",
        clearDeviceBinding: Boolean = false
    ): Boolean {
        val account = dao.getAccountById(accountId) ?: return false
        val updated = account.copy(
            status = newStatus,
            suspensionReason = reason,
            boundDeviceId = if (clearDeviceBinding) "" else account.boundDeviceId
        )
        dao.updateAccount(updated)
        return true
    }

    suspend fun deleteAccount(accountId: Long) {
        dao.deleteAccountById(accountId)
    }
}
