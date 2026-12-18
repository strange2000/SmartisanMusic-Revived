package com.smartisan.music.data.online

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

private const val NeteaseStoreName = "netease_session"

private val Context.neteaseDataStore by preferencesDataStore(name = NeteaseStoreName)

/** 网易云会话持久化：cookie、账号资料、缓存的「我喜欢的音乐」id。 */
internal class NeteaseStore(private val context: Context) {

    val cookie: Flow<String> = context.neteaseDataStore.data
        .map { it[CookieKey].orEmpty() }
        .distinctUntilChanged()

    val profile: Flow<NeteaseProfile?> = context.neteaseDataStore.data
        .map { it.toProfile() }
        .distinctUntilChanged()

    val likedSongIds: Flow<Set<Long>> = context.neteaseDataStore.data
        .map { preferences ->
            preferences[LikedIdsKey].orEmpty().mapNotNull(String::toLongOrNull).toSet()
        }
        .distinctUntilChanged()

    suspend fun commitCookie(cookie: String) {
        context.neteaseDataStore.edit { it[CookieKey] = cookie }
    }

    suspend fun commitProfile(profile: NeteaseProfile?) {
        context.neteaseDataStore.edit { preferences ->
            if (profile == null) {
                preferences.remove(UserIdKey)
                preferences.remove(NicknameKey)
                preferences.remove(AvatarKey)
                preferences.remove(SignatureKey)
                preferences.remove(VipTypeKey)
            } else {
                preferences[UserIdKey] = profile.userId
                preferences[NicknameKey] = profile.nickname
                preferences[AvatarKey] = profile.avatarUrl.orEmpty()
                preferences[SignatureKey] = profile.signature
                preferences[VipTypeKey] = profile.vipType.toLong()
            }
        }
    }

    suspend fun commitLikedIds(ids: Set<Long>) {
        context.neteaseDataStore.edit { preferences ->
            preferences[LikedIdsKey] = ids.map(Long::toString).toSet()
        }
    }

    suspend fun clear() {
        context.neteaseDataStore.edit { it.clear() }
    }

    private fun Preferences.toProfile(): NeteaseProfile? {
        val userId = this[UserIdKey] ?: return null
        if (userId <= 0L) return null
        return NeteaseProfile(
            userId = userId,
            nickname = this[NicknameKey].orEmpty(),
            avatarUrl = this[AvatarKey]?.takeIf(String::isNotBlank),
            signature = this[SignatureKey].orEmpty(),
            vipType = (this[VipTypeKey] ?: 0L).toInt(),
        )
    }

    private companion object {
        val CookieKey = stringPreferencesKey("cookie")
        val UserIdKey = longPreferencesKey("user_id")
        val NicknameKey = stringPreferencesKey("nickname")
        val AvatarKey = stringPreferencesKey("avatar")
        val SignatureKey = stringPreferencesKey("signature")
        val VipTypeKey = longPreferencesKey("vip_type")
        val LikedIdsKey = stringSetPreferencesKey("liked_ids")
    }
}
