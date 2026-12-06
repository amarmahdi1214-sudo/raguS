package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import java.util.Date
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class GlucoseRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    fun observeReadings(userId: String): Flow<List<GlucoseReading>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/readings"
        emitAll(
            db.collection("users")
                .document(userId)
                .collection("readings")
                .orderBy("recordedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        GlucoseReading::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeSettings(userId: String): Flow<UserGlucoseSettings> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId"
        emitAll(
            db.collection("users")
                .document(userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(
                        UserGlucoseSettings::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ) ?: UserGlucoseSettings(userId = userId)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addReading(
        userId: String,
        valueMgDl: Int,
        context: MealContext,
        note: String?,
        recordedAtMillis: Long
    ): Result<Unit> {
        var docPath = "users/$userId/readings"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            require(valueMgDl in 20..800) { "Blood sugar must be between 20 and 800 mg/dL." }
            val trimmedNote = note?.trim()?.takeIf { it.isNotEmpty() }
            require(trimmedNote == null || trimmedNote.length <= 240) {
                "Note must be 240 characters or fewer."
            }

            val safeMillis = minOf(recordedAtMillis, System.currentTimeMillis() + 60_000L)
            val docRef = db.collection("users").document(uid).collection("readings").document()
            docPath = docRef.path

            val payload = mapOf<String, Any?>(
                "userId" to uid,
                "valueMgDl" to valueMgDl.toLong(),
                "context" to context.name,
                "note" to trimmedNote,
                "recordedAt" to Timestamp(Date(safeMillis)),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateReading(
        userId: String,
        readingId: String,
        valueMgDl: Int,
        context: MealContext,
        note: String?,
        recordedAtMillis: Long
    ): Result<Unit> {
        var docPath = "users/$userId/readings/$readingId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            require(readingId.isNotBlank()) { "Reading ID must not be blank." }
            require(valueMgDl in 20..800) { "Blood sugar must be between 20 and 800 mg/dL." }
            val trimmedNote = note?.trim()?.takeIf { it.isNotEmpty() }
            require(trimmedNote == null || trimmedNote.length <= 240) {
                "Note must be 240 characters or fewer."
            }

            val safeMillis = minOf(recordedAtMillis, System.currentTimeMillis() + 60_000L)
            val docRef = db.collection("users")
                .document(uid)
                .collection("readings")
                .document(readingId)
            docPath = docRef.path

            val updates = mapOf<String, Any>(
                "valueMgDl" to valueMgDl.toLong(),
                "context" to context.name,
                "note" to (trimmedNote ?: FieldValue.delete()),
                "recordedAt" to Timestamp(Date(safeMillis)),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteReading(userId: String, readingId: String): Result<Unit> {
        var docPath = "users/$userId/readings/$readingId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user delete." }
            require(readingId.isNotBlank()) { "Reading ID must not be blank." }
            val docRef = db.collection("users")
                .document(uid)
                .collection("readings")
                .document(readingId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveSettings(
        userId: String,
        unit: GlucoseUnit,
        targetLowMgDl: Int,
        targetHighMgDl: Int,
        fastingTargetHighMgDl: Int
    ): Result<Unit> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user settings write." }
            require(targetLowMgDl in 40..150) { "Low target must be between 40 and 150 mg/dL." }
            require(targetHighMgDl in 100..350) { "High target must be between 100 and 350 mg/dL." }
            require(targetHighMgDl > targetLowMgDl) { "High target must exceed low target." }
            require(fastingTargetHighMgDl in 70..200) {
                "Fasting target must be between 70 and 200 mg/dL."
            }

            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "preferredUnit" to unit.name,
                        "targetLowMgDl" to targetLowMgDl.toLong(),
                        "targetHighMgDl" to targetHighMgDl.toLong(),
                        "fastingTargetHighMgDl" to fastingTargetHighMgDl.toLong(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "preferredUnit" to unit.name,
                        "targetLowMgDl" to targetLowMgDl.toLong(),
                        "targetHighMgDl" to targetHighMgDl.toLong(),
                        "fastingTargetHighMgDl" to fastingTargetHighMgDl.toLong(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }
}
