package com.example.data.remote

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import org.json.JSONObject

class FirestoreSyncClient(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before cloud sync.")
    }

    suspend fun pushQueuedChange(
        userId: String,
        entityType: String,
        entityId: String,
        operation: String,
        payloadJson: String
    ): Result<Unit> {
        val docPath = "users/$userId/$entityType/$entityId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch; refusing cross-user sync." }
            val docRef = db.collection("users").document(uid)
                .collection(entityType).document(entityId)

            if (operation == "DELETE") {
                if (entityType != "payments" && entityType != "inventory" && entityType != "sales" && entityType != "purchases") {
                    docRef.delete().await()
                }
                return Result.success(Unit)
            }

            val json = JSONObject(payloadJson)
            val dataMap = jsonToSafeMap(json, uid)
            val snapshot = docRef.get().await()

            when (entityType) {
                "payments", "inventory" -> {
                    // Immutable ledgers: create only if absent (idempotent retry)
                    if (!snapshot.exists()) {
                        dataMap["createdAt"] = FieldValue.serverTimestamp()
                        dataMap["updatedAt"] = FieldValue.serverTimestamp()
                        docRef.set(dataMap.filterValues { it != null }).await()
                    }
                }
                "sales", "purchases" -> {
                    if (!snapshot.exists()) {
                        dataMap["createdAt"] = FieldValue.serverTimestamp()
                        dataMap["updatedAt"] = FieldValue.serverTimestamp()
                        docRef.set(dataMap.filterValues { it != null }).await()
                    } else if (snapshot.getString("status") == "COMPLETED") {
                        val updateFields = mutableMapOf<String, Any>(
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                        dataMap["status"]?.let { updateFields["status"] = it }
                        dataMap["paidAmount"]?.let { updateFields["paidAmount"] = it }
                        val remKey = if (entityType == "sales") "remainingBalance" else "remainingPayable"
                        dataMap[remKey]?.let { updateFields[remKey] = it }
                        docRef.update(updateFields).await()
                    }
                }
                else -> {
                    if (!snapshot.exists()) {
                        dataMap["createdAt"] = FieldValue.serverTimestamp()
                        dataMap["updatedAt"] = FieldValue.serverTimestamp()
                        docRef.set(dataMap.filterValues { it != null }).await()
                    } else {
                        dataMap.remove("userId")
                        dataMap.remove("createdAt")
                        dataMap["updatedAt"] = FieldValue.serverTimestamp()
                        docRef.update(dataMap.filterValues { it != null }).await()
                    }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun fetchRemoteStore(userId: String): Result<DocumentSnapshot?> {
        val path = "users/$userId/store/profile"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val snap = db.collection("users").document(uid)
                .collection("store").document("profile")
                .get()
                .await()
            Result.success(if (snap.exists()) snap else null)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun fetchCollection(userId: String, collectionName: String): Result<List<DocumentSnapshot>> {
        val path = "users/$userId/$collectionName"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val snap = db.collection("users").document(uid)
                .collection(collectionName)
                .get()
                .await()
            Result.success(snap.documents)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCloudStoreProfile(userId: String): Result<Unit> {
        val path = "users/$userId/store/profile"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            db.collection("users").document(uid).collection("store").document("profile").delete().await()
            db.collection("users").document(uid).collection("settings").document("app").delete().await()
            db.collection("users").document(uid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private fun jsonToSafeMap(json: JSONObject, uid: String): MutableMap<String, Any?> {
        val map = mutableMapOf<String, Any?>()
        val keys = json.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            if (key == "id" || key == "createdAt" || key == "updatedAt") continue
            val value = json.opt(key)
            if (value == null || value == JSONObject.NULL) continue
            map[key] = when (value) {
                is Boolean -> value
                is Int -> value.toLong()
                is Long -> value
                is Double -> value
                is Number -> value.toDouble()
                else -> value.toString()
            }
        }
        map["userId"] = uid
        return map
    }
}
