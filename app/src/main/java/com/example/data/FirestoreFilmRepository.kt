package com.example.data

import android.content.Context
import com.example.R
import com.example.model.Film
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

class FirestoreFilmRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        auth = Firebase.auth,
    )

    private fun filmsCollection(userId: String) =
        db.collection("users").document(userId).collection("films")

    fun observeFilms(userId: String): Flow<List<Film>> {
        val path = "users/$userId/films"
        return filmsCollection(userId)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc -> Film.fromFirestoreSnapshot(doc) }
            }
            .catch { throwable ->
                if (throwable is CancellationException) throw throwable
                handleFirestoreError(
                    exception = throwable as? Exception ?: Exception(throwable.message, throwable),
                    operationType = OperationType.LIST,
                    path = path,
                )
            }
    }

    suspend fun addFilm(userId: String, film: Film): Result<Unit> {
        val docId = Film.normalizeDocId(film.id)
        val path = "users/$userId/films/$docId"
        return try {
            filmsCollection(userId)
                .document(docId)
                .set(film.toFirestoreCreateMap(userId))
                .awaitTask()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            runCatching { handleFirestoreError(e, OperationType.CREATE, path) }
            Result.failure(e)
        }
    }

    suspend fun updateFilm(userId: String, oldFilm: Film, newFilm: Film): Result<Unit> {
        val docId = Film.normalizeDocId(newFilm.id)
        val updates = newFilm.toFirestoreUpdateMap(oldFilm)
        if (updates.isEmpty()) return Result.success(Unit)
        val path = "users/$userId/films/$docId"
        return try {
            filmsCollection(userId)
                .document(docId)
                .update(updates)
                .awaitTask()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            runCatching { handleFirestoreError(e, OperationType.UPDATE, path) }
            Result.failure(e)
        }
    }

    suspend fun swapPositions(
        userId: String,
        firstId: String,
        firstNewPos: Long,
        secondId: String,
        secondNewPos: Long,
    ): Result<Unit> {
        val col = filmsCollection(userId)
        val path = "users/$userId/films"
        return try {
            val batch = db.batch()
            batch.update(
                col.document(Film.normalizeDocId(firstId)),
                mapOf("pos" to firstNewPos.coerceAtLeast(0L), "updatedAt" to FieldValue.serverTimestamp()),
            )
            batch.update(
                col.document(Film.normalizeDocId(secondId)),
                mapOf("pos" to secondNewPos.coerceAtLeast(0L), "updatedAt" to FieldValue.serverTimestamp()),
            )
            batch.commit().awaitTask()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            runCatching { handleFirestoreError(e, OperationType.UPDATE, path) }
            Result.failure(e)
        }
    }

    suspend fun deleteFilm(userId: String, filmId: String): Result<Unit> {
        val docId = Film.normalizeDocId(filmId)
        val path = "users/$userId/films/$docId"
        return try {
            filmsCollection(userId)
                .document(docId)
                .delete()
                .awaitTask()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            runCatching { handleFirestoreError(e, OperationType.DELETE, path) }
            Result.failure(e)
        }
    }

    suspend fun importMissingFilms(userId: String, films: List<Film>): Result<Unit> {
        if (films.isEmpty()) return Result.success(Unit)
        val col = filmsCollection(userId)
        val path = "users/$userId/films"
        return try {
            films.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { film ->
                    val docId = Film.normalizeDocId(film.id)
                    batch.set(col.document(docId), film.toFirestoreCreateMap(userId))
                }
                batch.commit().awaitTask()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            runCatching { handleFirestoreError(e, OperationType.WRITE, path) }
            Result.failure(e)
        }
    }

    suspend fun replaceAllFilms(
        userId: String,
        existingIds: List<String>,
        newFilms: List<Film>,
    ): Result<Unit> {
        val col = filmsCollection(userId)
        val path = "users/$userId/films"
        return try {
            existingIds.distinct().chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { id ->
                    batch.delete(col.document(Film.normalizeDocId(id)))
                }
                batch.commit().awaitTask()
            }
            val usedIds = HashSet<String>(newFilms.size)
            val normalizedNew = newFilms.mapIndexed { idx, f ->
                var docId = Film.normalizeDocId(f.id)
                while (!usedIds.add(docId)) {
                    docId = Film.normalizeDocId("${docId}_$idx")
                }
                f.copy(id = docId)
            }
            normalizedNew.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { film ->
                    batch.set(col.document(film.id), film.toFirestoreCreateMap(userId))
                }
                batch.commit().awaitTask()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            runCatching { handleFirestoreError(e, OperationType.WRITE, path) }
            Result.failure(e)
        }
    }
}
