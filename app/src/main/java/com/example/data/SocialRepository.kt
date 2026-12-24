package com.example.data

import android.content.Context
import com.example.R
import com.example.model.Film
import com.example.model.FriendEntry
import com.example.model.FriendRequest
import com.example.model.UserProfile
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

class SocialRepository(
    private val db: FirebaseFirestore,
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
    )

    private fun profilesCol() = db.collection("profiles")
    private fun profileDoc(userId: String) = profilesCol().document(userId)
    private fun followingCol(userId: String) = db.collection("users").document(userId).collection("following")
    private fun requestsCol(userId: String) = db.collection("users").document(userId).collection("friendRequests")

    suspend fun ensureOwnProfile(
        userId: String,
        defaultDisplayName: String?,
        movieCount: Int,
        tvCount: Int,
    ): Result<UserProfile> {
        return try {
            val docRef = profileDoc(userId)
            val snap = docRef.get().awaitTask()
            val existing = UserProfile.fromSnapshot(snap)
            if (existing != null) {
                return Result.success(existing)
            }
            val cleanName = defaultDisplayName?.trim()?.take(60)?.ifBlank { null } ?: "Cinéfilo"
            val profile = UserProfile(
                userId = userId,
                handle = UserProfile.defaultHandle(cleanName, userId),
                displayName = cleanName,
                bio = "",
                avatarColor = UserProfile.defaultAvatarColor(userId),
                isPublic = true,
                movieCount = movieCount.coerceAtLeast(0),
                tvCount = tvCount.coerceAtLeast(0),
            )
            docRef.set(profile.toCreateMap()).awaitTask()
            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun observeOwnProfile(userId: String): Flow<UserProfile?> =
        profileDoc(userId)
            .snapshots()
            .map { UserProfile.fromSnapshot(it) }
            .catch { throwable ->
                if (throwable is CancellationException) throw throwable
                emit(null)
            }

    suspend fun updateOwnProfile(profile: UserProfile): Result<UserProfile> {
        return try {
            val cleanHandle = UserProfile.sanitizeHandle(profile.handle)
            if (cleanHandle.length < 3) {
                return Result.failure(IllegalArgumentException("El @alias debe tener al menos 3 caracteres válidos."))
            }
            val cleanName = profile.displayName.trim().take(60)
            if (cleanName.isBlank()) {
                return Result.failure(IllegalArgumentException("El nombre no puede estar vacío."))
            }
            val lower = cleanHandle.lowercase()
            val dupCheck = profilesCol()
                .whereEqualTo("handleLower", lower)
                .limit(2)
                .get()
                .awaitTask()
            val takenByOther = dupCheck.documents.any { it.id != profile.userId }
            if (takenByOther) {
                return Result.failure(IllegalArgumentException("Ese @alias ya está en uso."))
            }
            val updated = profile.copy(
                handle = cleanHandle,
                displayName = cleanName,
                bio = profile.bio.trim().take(160),
            )
            val docRef = profileDoc(profile.userId)
            val existingSnap = docRef.get().awaitTask()
            if (existingSnap.exists()) {
                docRef.update(updated.toUpdateMap()).awaitTask()
            } else {
                docRef.set(updated.toCreateMap()).awaitTask()
            }
            Result.success(updated)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncFilmCounts(userId: String, movieCount: Int, tvCount: Int) {
        runCatching {
            profileDoc(userId).update(
                mapOf(
                    "movieCount" to movieCount.coerceAtLeast(0),
                    "tvCount" to tvCount.coerceAtLeast(0),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).awaitTask()
        }
    }

    suspend fun searchProfiles(query: String, currentUserId: String): Result<List<UserProfile>> {
        val q = query.trim().removePrefix("@").lowercase().take(40)
        if (q.length < 2) return Result.success(emptyList())
        return try {
            val end = "$q\uf8ff"
            val byHandle = profilesCol()
                .orderBy("handleLower")
                .startAt(q)
                .endAt(end)
                .limit(12)
                .get()
                .awaitTask()
            val byName = profilesCol()
                .orderBy("displayNameLower")
                .startAt(q)
                .endAt(end)
                .limit(12)
                .get()
                .awaitTask()
            val merged = linkedMapOf<String, UserProfile>()
            for (doc in byHandle.documents + byName.documents) {
                val p = UserProfile.fromSnapshot(doc) ?: continue
                if (p.userId != currentUserId) {
                    merged[p.userId] = p
                }
            }
            Result.success(merged.values.take(15))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun observeFollowing(userId: String): Flow<List<FriendEntry>> =
        followingCol(userId)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { FriendEntry.fromSnapshot(it) }
                    .sortedBy { it.displayName.lowercase() }
            }
            .catch { throwable ->
                if (throwable is CancellationException) throw throwable
                emit(emptyList())
            }

    fun observeIncomingRequests(userId: String): Flow<List<FriendRequest>> =
        requestsCol(userId)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { FriendRequest.fromSnapshot(it) }
                    .sortedByDescending { it.createdAt }
            }
            .catch { throwable ->
                if (throwable is CancellationException) throw throwable
                emit(emptyList())
            }

    suspend fun hasPendingRequestTo(myUserId: String, targetId: String): Boolean {
        return runCatching {
            requestsCol(targetId).document(myUserId).get().awaitTask().exists()
        }.getOrDefault(false)
    }

    suspend fun followPublicUser(myUserId: String, target: UserProfile): Result<Unit> {
        return try {
            val now = System.currentTimeMillis()
            val batch = db.batch()
            batch.set(
                profileDoc(target.userId).collection("followers").document(myUserId),
                mapOf(
                    "followerId" to myUserId,
                    "createdAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.set(
                followingCol(myUserId).document(target.userId),
                mapOf(
                    "targetId" to target.userId,
                    "handle" to target.handle.take(30),
                    "displayName" to target.displayName.take(60),
                    "avatarColor" to target.avatarColor,
                    "addedAt" to now,
                ),
            )
            batch.commit().awaitTask()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun unfollowUser(myUserId: String, targetId: String): Result<Unit> {
        return try {
            val batch = db.batch()
            batch.delete(profileDoc(targetId).collection("followers").document(myUserId))
            batch.delete(followingCol(myUserId).document(targetId))
            batch.commit().awaitTask()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun sendFriendRequest(myProfile: UserProfile, targetId: String): Result<Unit> {
        return try {
            requestsCol(targetId).document(myProfile.userId).set(
                mapOf(
                    "requesterId" to myProfile.userId,
                    "handle" to myProfile.handle.take(30),
                    "displayName" to myProfile.displayName.take(60),
                    "avatarColor" to myProfile.avatarColor,
                    "createdAt" to System.currentTimeMillis(),
                )
            ).awaitTask()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun cancelFriendRequest(myUserId: String, targetId: String): Result<Unit> {
        return try {
            requestsCol(targetId).document(myUserId).delete().awaitTask()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun acceptFriendRequest(myProfile: UserProfile, request: FriendRequest): Result<Unit> {
        return try {
            val now = System.currentTimeMillis()
            val batch = db.batch()
            batch.set(
                profileDoc(myProfile.userId).collection("followers").document(request.requesterId),
                mapOf(
                    "followerId" to request.requesterId,
                    "createdAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.set(
                followingCol(request.requesterId).document(myProfile.userId),
                mapOf(
                    "targetId" to myProfile.userId,
                    "handle" to myProfile.handle.take(30),
                    "displayName" to myProfile.displayName.take(60),
                    "avatarColor" to myProfile.avatarColor,
                    "addedAt" to now,
                ),
            )
            batch.delete(requestsCol(myProfile.userId).document(request.requesterId))
            batch.commit().awaitTask()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun rejectFriendRequest(myUserId: String, requesterId: String): Result<Unit> {
        return try {
            requestsCol(myUserId).document(requesterId).delete().awaitTask()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getProfile(userId: String): UserProfile? =
        runCatching { UserProfile.fromSnapshot(profileDoc(userId).get().awaitTask()) }.getOrNull()

    suspend fun loadFriendFilms(targetUserId: String): Result<List<Film>> {
        return try {
            val snap = db.collection("users").document(targetUserId).collection("films").get().awaitTask()
            val films = snap.documents.mapNotNull { Film.fromFirestoreSnapshot(it) }
            Result.success(films)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
