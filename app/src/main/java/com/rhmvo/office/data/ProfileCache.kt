package com.rhmvo.office.data

import com.rhmvo.office.model.OfficeDirectory
import com.rhmvo.office.model.UserProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

object ProfileCache {
    private const val CACHE_TTL_MS = 5 * 60 * 1000L

    private val mutex = Mutex()
    private val _profiles = MutableStateFlow<Map<String, UserProfile>>(emptyMap())
    val profiles: StateFlow<Map<String, UserProfile>> = _profiles.asStateFlow()

    @Volatile
    private var lastFetchEpochMs: Long = 0L

    fun putProfile(profile: UserProfile) {
        val normalized = profile.copy(
            displayName = OfficeDirectory.resolveDisplayName(profile.username, profile.displayName)
        )
        _profiles.value = _profiles.value.toMutableMap().apply {
            put(normalized.username, normalized)
        }
    }

    fun putAll(list: List<UserProfile>) {
        if (list.isEmpty()) return
        val updated = _profiles.value.toMutableMap()
        for (item in list) {
            val normalized = item.copy(
                displayName = OfficeDirectory.resolveDisplayName(item.username, item.displayName)
            )
            updated[normalized.username] = normalized
        }
        _profiles.value = updated
        lastFetchEpochMs = System.currentTimeMillis()
    }

    suspend fun ensureLoaded(
        repository: FirestoreRepository,
        requesterUsername: String,
        forceRefresh: Boolean = false
    ) {
        val now = System.currentTimeMillis()
        if (FirestoreBackoffTracker.isQuotaCoolingDown() || FirestoreBackoffTracker.isAutoRetryPaused()) {
            return
        }
        if (!forceRefresh && _profiles.value.isNotEmpty() && now - lastFetchEpochMs < CACHE_TTL_MS) {
            return
        }
        mutex.withLock {
            val checkNow = System.currentTimeMillis()
            if (FirestoreBackoffTracker.isQuotaCoolingDown() || FirestoreBackoffTracker.isAutoRetryPaused()) {
                return
            }
            if (!forceRefresh && _profiles.value.isNotEmpty() && checkNow - lastFetchEpochMs < CACHE_TTL_MS) {
                return
            }
            val fetched = runCatching {
                repository.fetchAllUserProfiles(requesterUsername)
            }.getOrNull()
            if (fetched != null) {
                putAll(fetched)
                lastFetchEpochMs = System.currentTimeMillis()
            }
        }
    }

    fun resolveDisplayName(username: String, map: Map<String, UserProfile> = _profiles.value): String {
        return OfficeDirectory.resolveDisplayName(username, map[username]?.displayName)
    }

    fun resolvePhotoBase64(username: String, map: Map<String, UserProfile> = _profiles.value): String? {
        return map[username]?.photoBase64?.takeIf { it.isNotBlank() }
    }

    fun clear() {
        _profiles.value = emptyMap()
        lastFetchEpochMs = 0L
    }
}
