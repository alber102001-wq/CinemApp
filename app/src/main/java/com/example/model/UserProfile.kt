package com.example.model

import androidx.annotation.Keep
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import java.text.Normalizer
import java.util.Locale

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId
    val userId: String = "",
    val handle: String = "",
    val displayName: String = "",
    val bio: String = "",
    val avatarColor: Int = 0,
    val photoBase64: String? = null,
    val isPublic: Boolean = true,
    val movieCount: Int = 0,
    val tvCount: Int = 0,
) {
    fun toCreateMap(): Map<String, Any> {
        val cleanHandle = sanitizeHandle(handle).ifBlank { "user_${userId.take(6)}" }
        val cleanName = displayName.trim().take(60).ifBlank { "Cinéfilo" }
        return buildMap {
            put("userId", userId)
            put("handle", cleanHandle)
            put("handleLower", cleanHandle.lowercase(Locale.ROOT))
            put("displayName", cleanName)
            put("displayNameLower", cleanName.lowercase(Locale.ROOT))
            put("bio", bio.trim().take(160))
            put("avatarColor", avatarColor.coerceIn(0, AVATAR_COLORS.lastIndex))
            put("photoBase64", photoBase64?.takeIf { it.startsWith("data:image/", ignoreCase = true) && it.length <= 100_000 } ?: "")
            put("isPublic", isPublic)
            put("movieCount", movieCount.coerceAtLeast(0))
            put("tvCount", tvCount.coerceAtLeast(0))
            put("createdAt", FieldValue.serverTimestamp())
            put("updatedAt", FieldValue.serverTimestamp())
        }
    }

    fun toUpdateMap(): Map<String, Any> {
        val cleanHandle = sanitizeHandle(handle).ifBlank { "user_${userId.take(6)}" }
        val cleanName = displayName.trim().take(60).ifBlank { "Cinéfilo" }
        return buildMap {
            put("handle", cleanHandle)
            put("handleLower", cleanHandle.lowercase(Locale.ROOT))
            put("displayName", cleanName)
            put("displayNameLower", cleanName.lowercase(Locale.ROOT))
            put("bio", bio.trim().take(160))
            put("avatarColor", avatarColor.coerceIn(0, AVATAR_COLORS.lastIndex))
            put("photoBase64", photoBase64?.takeIf { it.startsWith("data:image/", ignoreCase = true) && it.length <= 100_000 } ?: "")
            put("isPublic", isPublic)
            put("movieCount", movieCount.coerceAtLeast(0))
            put("tvCount", tvCount.coerceAtLeast(0))
            put("updatedAt", FieldValue.serverTimestamp())
        }
    }

    companion object {
        val AVATAR_COLORS = listOf(
            0xFFE5372AL, // CinemaNeonRed
            0xFF0A84FFL, // CinemaAccent
            0xFFF5A30AL, // CinemaAmber
            0xFF34C759L, // CinemaGreen
            0xFFAF52DEL, // Purple
            0xFFFF2D55L, // Pink
            0xFF5AC8FAL, // Teal
            0xFFFF6B35L, // Retro Orange
        )

        fun sanitizeHandle(raw: String): String {
            val nfd = Normalizer.normalize(raw.trim().removePrefix("@"), Normalizer.Form.NFD)
            val ascii = nfd.replace("\\p{InCombiningDiacriticalMarks}+".toRegex(), "")
            val cleaned = ascii.replace("[^a-zA-Z0-9_.]".toRegex(), "_").replace("_+".toRegex(), "_").trim('_')
            return when {
                cleaned.length >= 3 -> cleaned.take(30)
                cleaned.isNotEmpty() -> "${cleaned}_vhs".take(30)
                else -> ""
            }
        }

        fun defaultHandle(displayName: String?, uid: String): String {
            val base = displayName?.let { sanitizeHandle(it.lowercase()) }.orEmpty()
            val suffix = uid.take(4).lowercase().replace("[^a-z0-9]".toRegex(), "x")
            return if (base.length >= 3) {
                "${base.take(22)}_$suffix"
            } else {
                "cinefilo_$suffix"
            }
        }

        fun defaultAvatarColor(uid: String): Int =
            (uid.hashCode() and 0x7FFFFFFF) % AVATAR_COLORS.size

        fun fromSnapshot(doc: DocumentSnapshot): UserProfile? {
            if (!doc.exists()) return null
            val handle = doc.getString("handle")?.trim().orEmpty()
            val name = doc.getString("displayName")?.trim().orEmpty()
            if (handle.isBlank() && name.isBlank()) return null
            return UserProfile(
                userId = doc.getString("userId") ?: doc.id,
                handle = handle.ifBlank { "user_${doc.id.take(6)}" },
                displayName = name.ifBlank { handle.ifBlank { "Cinéfilo" } },
                bio = doc.getString("bio").orEmpty(),
                avatarColor = (doc.get("avatarColor") as? Number)?.toInt()?.coerceIn(0, AVATAR_COLORS.lastIndex) ?: 0,
                photoBase64 = doc.getString("photoBase64")?.takeIf { it.startsWith("data:image/", ignoreCase = true) },
                isPublic = doc.getBoolean("isPublic") ?: true,
                movieCount = (doc.get("movieCount") as? Number)?.toInt()?.coerceAtLeast(0) ?: 0,
                tvCount = (doc.get("tvCount") as? Number)?.toInt()?.coerceAtLeast(0) ?: 0,
            )
        }
    }
}

@Keep
@IgnoreExtraProperties
data class FriendEntry(
    @DocumentId
    val targetId: String = "",
    val handle: String = "",
    val displayName: String = "",
    val avatarColor: Int = 0,
    val addedAt: Long = 0L,
) {
    companion object {
        fun fromSnapshot(doc: DocumentSnapshot): FriendEntry? {
            if (!doc.exists()) return null
            return FriendEntry(
                targetId = doc.getString("targetId") ?: doc.id,
                handle = doc.getString("handle").orEmpty(),
                displayName = doc.getString("displayName").orEmpty(),
                avatarColor = (doc.get("avatarColor") as? Number)?.toInt() ?: 0,
                addedAt = (doc.get("addedAt") as? Number)?.toLong() ?: 0L,
            )
        }
    }
}

@Keep
@IgnoreExtraProperties
data class FriendRequest(
    @DocumentId
    val requesterId: String = "",
    val handle: String = "",
    val displayName: String = "",
    val avatarColor: Int = 0,
    val createdAt: Long = 0L,
) {
    companion object {
        fun fromSnapshot(doc: DocumentSnapshot): FriendRequest? {
            if (!doc.exists()) return null
            return FriendRequest(
                requesterId = doc.getString("requesterId") ?: doc.id,
                handle = doc.getString("handle").orEmpty(),
                displayName = doc.getString("displayName").orEmpty(),
                avatarColor = (doc.get("avatarColor") as? Number)?.toInt() ?: 0,
                createdAt = (doc.get("createdAt") as? Number)?.toLong() ?: 0L,
            )
        }
    }
}
