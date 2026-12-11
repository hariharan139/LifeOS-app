package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.model.FamilyGroup
import com.example.data.model.FamilyInvite
import com.example.data.model.FamilySharedItem
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

class FamilyRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Family Space.")

    private fun generateInviteCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return (1..8).map { chars[Random.nextInt(chars.length)] }.joinToString("")
    }

    fun observeUserFamilies(userId: String): Flow<List<FamilyGroup>> = flow {
        val path = "families"
        emitAll(
            db.collection("families")
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(FamilyGroup::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.name }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeFamilyItems(familyId: String, userId: String): Flow<List<FamilySharedItem>> = flow {
        val path = "families/$familyId/items"
        emitAll(
            db.collection("families").document(familyId).collection("items")
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(FamilySharedItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(compareBy<FamilySharedItem> { it.completed }.thenByDescending { it.createdAt?.seconds ?: 0L })
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    suspend fun createFamilyGroup(name: String, ownerName: String): Result<FamilyGroup> {
        var path = "families"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(80)
            require(cleanName.isNotEmpty()) { "Family name is required." }
            val safeOwnerName = ownerName.trim().ifBlank { "Owner" }.take(80)
            val inviteCode = generateInviteCode()
            val familyRef = db.collection("families").document()
            val inviteRef = db.collection("family_invites").document(inviteCode)
            path = familyRef.path

            val batch = db.batch()
            batch.set(
                familyRef,
                mapOf(
                    "name" to cleanName,
                    "ownerId" to uid,
                    "inviteCode" to inviteCode,
                    "memberUids" to listOf(uid),
                    "memberNames" to mapOf(uid to safeOwnerName),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                inviteRef,
                mapOf(
                    "familyId" to familyRef.id,
                    "familyName" to cleanName,
                    "ownerId" to uid,
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(
                FamilyGroup(
                    id = familyRef.id,
                    name = cleanName,
                    ownerId = uid,
                    inviteCode = inviteCode,
                    memberUids = listOf(uid),
                    memberNames = mapOf(uid to safeOwnerName)
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun joinFamilyByInviteCode(codeInput: String, memberName: String): Result<String> {
        val code = codeInput.trim().uppercase()
        var path = "family_invites/$code"
        return try {
            val uid = requireUserId()
            require(code.length in 6..16 && code.matches(Regex("^[A-Z0-9]+$"))) {
                "Enter a valid 6–16 character invite code."
            }
            val inviteSnap = db.collection("family_invites").document(code).get().await()
            val invite = inviteSnap.toObject(FamilyInvite::class.java)
                ?: return Result.failure(IllegalArgumentException("Invite code not found."))
            if (!invite.active) {
                return Result.failure(IllegalStateException("This invite code is no longer active."))
            }

            val familyRef = db.collection("families").document(invite.familyId)
            path = familyRef.path
            val safeName = memberName.trim().ifBlank { "Member" }.take(80)
            // Use arrayUnion + map field update so rule Action 2 validates cleanly
            familyRef.update(
                mapOf(
                    "memberUids" to FieldValue.arrayUnion(uid),
                    "memberNames.$uid" to safeName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(invite.familyName)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun removeMember(family: FamilyGroup, memberUidToRemove: String): Result<Unit> {
        val path = "families/${family.id}"
        return try {
            val uid = requireUserId()
            require(family.ownerId == uid || uid == memberUidToRemove) { "Only the family owner can remove members." }
            require(memberUidToRemove != family.ownerId) { "Owner cannot be removed from the family group." }
            val nextMembers = family.memberUids.filterNot { it == memberUidToRemove }
            val nextNames = family.memberNames.filterKeys { it != memberUidToRemove }
            db.collection("families").document(family.id).update(
                mapOf(
                    "memberUids" to nextMembers,
                    "memberNames" to nextNames,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addSharedItem(
        family: FamilyGroup,
        itemType: String,
        title: String,
        notes: String = "",
        dueAtMillis: Long = 0L,
        creatorName: String
    ): Result<String> {
        var path = "families/${family.id}/items"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(160)
            require(cleanTitle.isNotEmpty()) { "Title is required." }
            val safeType = itemType.takeIf { it in listOf("SHOPPING", "EVENT", "REMINDER") } ?: "SHOPPING"
            val docRef = db.collection("families").document(family.id).collection("items").document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "familyId" to family.id,
                    "itemType" to safeType,
                    "title" to cleanTitle,
                    "notes" to notes.trim().take(1000),
                    "dueAtMillis" to dueAtMillis.coerceAtLeast(0L),
                    "completed" to false,
                    "createdByUid" to uid,
                    "createdByName" to creatorName.trim().ifBlank { "Member" }.take(80),
                    "memberUids" to family.memberUids.take(20),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleSharedItem(family: FamilyGroup, item: FamilySharedItem): Result<Unit> {
        val path = "families/${family.id}/items/${item.id}"
        return try {
            requireUserId()
            db.collection("families").document(family.id)
                .collection("items").document(item.id)
                .update(
                    mapOf(
                        "completed" to !item.completed,
                        "memberUids" to family.memberUids.take(20),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSharedItem(familyId: String, itemId: String): Result<Unit> {
        val path = "families/$familyId/items/$itemId"
        return try {
            requireUserId()
            db.collection("families").document(familyId)
                .collection("items").document(itemId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private fun logStreamError(error: Throwable, op: OperationType, path: String, uid: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }
}
