package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.AdminInvite
import com.example.data.model.AdminUser
import com.example.data.model.AppPermissions
import com.example.data.model.ConfigVersionSnapshot
import com.example.data.model.InstallmentSchedule
import com.example.data.model.KuriEnrollment
import com.example.data.model.KuriGroup
import com.example.data.model.Member
import com.example.data.model.TempleAppConfig
import com.example.data.model.UserProfile
import com.example.domain.CsvMemberDraft
import com.example.domain.KuriFinancialEngine
import com.example.util.ConfigJsonSerializer
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom

class KuriRepository(
    val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    companion object {
        const val BOOTSTRAPPED_ADMIN_EMAIL = "quivexai@gmail.com"
    }

    fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun currentUserName(): String =
        auth.currentUser?.displayName?.takeIf { it.isNotBlank() }
            ?: auth.currentUser?.email
            ?: "Committee User"

    private fun cleanMap(map: Map<String, Any?>): Map<String, Any> =
        map.filterValues { it != null }.mapValues { it.value!! }

    suspend fun ensureAdminAndFetchProfile(
        uid: String,
        email: String,
        displayName: String,
        isEmailVerified: Boolean
    ): Result<UserProfile?> {
        val path = "userProfiles/$uid"
        return try {
            val isBootstrapped = isEmailVerified && email.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)
            val adminSnap = db.collection("admins").document(uid).get().await()
            val isAdminUser = isBootstrapped || adminSnap.exists()

            if (isBootstrapped && !adminSnap.exists()) {
                val adminPayload = cleanMap(
                    mapOf(
                        "uid" to uid,
                        "email" to email,
                        "displayName" to displayName.ifBlank { "Temple Super Admin" },
                        "roleId" to "super_admin",
                        "roleName" to "Super Admin",
                        "permissions" to AppPermissions.all,
                        "superAdmin" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                db.collection("admins").document(uid).set(adminPayload).await()
            }

            val profileRef = db.collection("userProfiles").document(uid)
            val profileSnap = profileRef.get().await()
            if (profileSnap.exists()) {
                val existing = profileSnap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                if (isAdminUser && existing != null && existing.role != "admin") {
                    profileRef.update(
                        mapOf(
                            "role" to "admin",
                            "approvalStatus" to "approved",
                            "activeStatus" to "active",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    return Result.success(existing.copy(role = "admin", approvalStatus = "approved", activeStatus = "active"))
                }
                return Result.success(existing)
            }

            if (isAdminUser) {
                val adminProfile = cleanMap(
                    mapOf(
                        "uid" to uid,
                        "email" to email,
                        "fullName" to displayName.ifBlank { "Temple Committee Admin" },
                        "role" to "admin",
                        "approvalStatus" to "approved",
                        "activeStatus" to "active",
                        "preferredLanguage" to "en",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                profileRef.set(adminProfile).await()
                val createdSnap = profileRef.get().await()
                return Result.success(createdSnap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
            }

            // Try auto-linking pre-created member by verified email
            if (isEmailVerified && email.isNotBlank()) {
                val matched = db.collection("members")
                    .whereEqualTo("email", email)
                    .limit(1)
                    .get()
                    .await()
                    .documents
                    .firstOrNull()
                if (matched != null) {
                    val member = matched.toObject(Member::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    if (member != null && member.linkedUid.isBlank()) {
                        matched.reference.update(
                            mapOf(
                                "linkedUid" to uid,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                    val profilePayload = cleanMap(
                        mapOf(
                            "uid" to uid,
                            "email" to email,
                            "fullName" to (member?.fullName?.ifBlank { displayName } ?: displayName.ifBlank { "Temple Member" }),
                            "fullNameMl" to member?.fullNameMl?.takeIf { it.isNotBlank() },
                            "phone" to member?.phone?.takeIf { it.isNotBlank() },
                            "houseName" to member?.houseName?.takeIf { it.isNotBlank() },
                            "membershipId" to member?.membershipId?.takeIf { it.isNotBlank() },
                            "role" to "member",
                            "approvalStatus" to "pending",
                            "activeStatus" to "active",
                            "preferredLanguage" to "en",
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    profileRef.set(profilePayload).await()
                    val createdSnap = profileRef.get().await()
                    return Result.success(createdSnap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
                }
            }

            Result.success(null)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    fun observeUserProfile(uid: String): Flow<UserProfile?> {
        if (uid.isBlank()) return flowOf(null)
        return db.collection("userProfiles").document(uid)
            .snapshots()
            .map { snap ->
                if (snap.exists()) snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                else null
            }
    }

    fun observeAdmins(): Flow<List<AdminUser>> {
        if (auth.currentUser?.uid.isNullOrBlank()) return flowOf(emptyList())
        return db.collection("admins")
            .snapshots()
            .map { it.toObjects(AdminUser::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
    }

    fun observeCurrentAdmin(uid: String): Flow<AdminUser?> {
        if (uid.isBlank()) return flowOf(null)
        return db.collection("admins").document(uid)
            .snapshots()
            .map { snap ->
                if (snap.exists()) snap.toObject(AdminUser::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                else null
            }
    }

    fun observeAdminInvites(): Flow<List<AdminInvite>> {
        if (auth.currentUser?.uid.isNullOrBlank()) return flowOf(emptyList())
        return db.collection("adminInvites")
            .snapshots()
            .map { snap ->
                snap.toObjects(AdminInvite::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
    }

    suspend fun createAdminInvite(
        invitedEmail: String,
        roleId: String,
        roleName: String,
        permissions: List<String>,
        expiresDays: Int = 7
    ): Result<String> {
        val path = "adminInvites"
        return try {
            val actorUid = requireUserId()
            val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
            val rnd = SecureRandom()
            val plainCode = "KKT-" + (1..8).map { alphabet[rnd.nextInt(alphabet.length)] }.joinToString("")
            val codeHash = KuriFinancialEngine.sha256Hex(plainCode)
            val expiresMillis = System.currentTimeMillis() + expiresDays * 86_400_000L

            val batch = db.batch()
            batch.set(
                db.collection("adminInvites").document(codeHash),
                cleanMap(
                    mapOf(
                        "codeHash" to codeHash,
                        "invitedEmail" to invitedEmail.trim(),
                        "roleId" to roleId.ifBlank { "treasurer" },
                        "roleName" to roleName.ifBlank { "Committee Officer" },
                        "permissions" to permissions,
                        "used" to false,
                        "expiresAtMillis" to expiresMillis,
                        "createdByUid" to actorUid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            )
            batch.set(
                db.collection("auditLogs").document(),
                cleanMap(
                    mapOf(
                        "actorUid" to actorUid,
                        "actorName" to currentUserName(),
                        "actionType" to "CREATE_ADMIN_INVITE",
                        "targetCollection" to "adminInvites",
                        "targetId" to codeHash,
                        "summary" to "Generated single-use committee invite for role $roleName (${invitedEmail.ifBlank { "any verified Google user" }})",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            )
            batch.commit().await()
            Result.success(plainCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun claimAdminInvite(plainCode: String, displayName: String): Result<Unit> {
        val codeHash = KuriFinancialEngine.sha256Hex(plainCode.trim().uppercase())
        val path = "adminInvites/$codeHash"
        return try {
            val user = auth.currentUser ?: return Result.failure(IllegalStateException("Must be signed in"))
            require(plainCode.trim().length >= 6) { "Enter a valid invite code" }
            val inviteSnap = db.collection("adminInvites").document(codeHash).get().await()
            if (!inviteSnap.exists()) {
                return Result.failure(IllegalArgumentException("Invalid invite code"))
            }
            val invite = inviteSnap.toObject(AdminInvite::class.java)
                ?: return Result.failure(IllegalArgumentException("Invalid invite record"))
            if (invite.used) {
                return Result.failure(IllegalStateException("Invite code has already been claimed"))
            }
            if (invite.expiresAtMillis in 1L until System.currentTimeMillis()) {
                return Result.failure(IllegalStateException("Invite code has expired"))
            }
            if (invite.invitedEmail.isNotBlank() && !invite.invitedEmail.equals(user.email, ignoreCase = true)) {
                return Result.failure(IllegalStateException("This invite is restricted to ${invite.invitedEmail}"))
            }

            val resolvedName = displayName.trim().ifBlank { user.displayName ?: user.email ?: "Committee Officer" }
            val email = user.email ?: "${user.uid}@committee.local"
            val profileRef = db.collection("userProfiles").document(user.uid)
            val profileExists = profileRef.get().await().exists()

            val batch = db.batch()
            batch.set(
                db.collection("admins").document(user.uid),
                cleanMap(
                    mapOf(
                        "uid" to user.uid,
                        "email" to email,
                        "displayName" to resolvedName,
                        "roleId" to invite.roleId,
                        "roleName" to invite.roleName,
                        "permissions" to invite.permissions,
                        "superAdmin" to false,
                        "inviteCodeHash" to codeHash,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            )
            batch.update(
                db.collection("adminInvites").document(codeHash),
                mapOf(
                    "used" to true,
                    "claimedByUid" to user.uid
                )
            )
            if (profileExists) {
                batch.update(
                    profileRef,
                    mapOf(
                        "role" to "admin",
                        "approvalStatus" to "approved",
                        "activeStatus" to "active",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.set(
                    profileRef,
                    cleanMap(
                        mapOf(
                            "uid" to user.uid,
                            "email" to email,
                            "fullName" to resolvedName,
                            "role" to "admin",
                            "approvalStatus" to "approved",
                            "activeStatus" to "active",
                            "preferredLanguage" to "en",
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addAdminByUid(
        targetUid: String,
        email: String,
        displayName: String,
        roleId: String = "treasurer",
        roleName: String = "Committee Treasurer",
        permissions: List<String> = KuriFinancialEngine.defaultPermissionsForRole("treasurer"),
        grantSuperAdmin: Boolean = false
    ): Result<Unit> {
        val cleanUid = targetUid.trim()
        val path = "admins/$cleanUid"
        return try {
            val actorUid = requireUserId()
            require(cleanUid.isNotBlank()) { "Target UID is required" }
            val batch = db.batch()
            batch.set(
                db.collection("admins").document(cleanUid),
                cleanMap(
                    mapOf(
                        "uid" to cleanUid,
                        "email" to email.trim(),
                        "displayName" to displayName.trim().ifBlank { "Committee Member" },
                        "roleId" to roleId,
                        "roleName" to roleName,
                        "permissions" to permissions,
                        "superAdmin" to grantSuperAdmin,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            )
            val logRef = db.collection("auditLogs").document()
            batch.set(
                logRef,
                cleanMap(
                    mapOf(
                        "actorUid" to actorUid,
                        "actorName" to currentUserName(),
                        "actionType" to "GRANT_ADMIN",
                        "targetCollection" to "admins",
                        "targetId" to cleanUid,
                        "summary" to "Granted $roleName access to $email",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- NO-CODE SUPER ADMIN CONFIG, VERSIONING & ROLLBACK ---
    fun observeLiveAppConfig(): Flow<TempleAppConfig> {
        if (auth.currentUser?.uid.isNullOrBlank()) return flowOf(TempleAppConfig())
        return db.collection("appConfigs").document("live")
            .snapshots()
            .map { snap ->
                if (snap.exists()) {
                    snap.toObject(TempleAppConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: TempleAppConfig()
                } else {
                    TempleAppConfig()
                }
            }
    }

    fun observeConfigVersions(): Flow<List<ConfigVersionSnapshot>> {
        if (auth.currentUser?.uid.isNullOrBlank()) return flowOf(emptyList())
        return db.collection("configVersions")
            .snapshots()
            .map { snap ->
                snap.toObjects(ConfigVersionSnapshot::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.version }
            }
    }

    suspend fun publishAppConfig(draft: TempleAppConfig, changeNote: String): Result<Long> {
        val path = "appConfigs/live"
        return try {
            val uid = requireUserId()
            val currentSnap = db.collection("appConfigs").document("live").get().await()
            val currentVersion = (currentSnap.getLong("version") ?: draft.version).coerceAtLeast(1L)
            val nextVersion = if (currentSnap.exists()) currentVersion + 1L else 1L

            val updated = draft.copy(
                id = "live",
                version = nextVersion,
                updatedByUid = uid,
                updatedByName = currentUserName(),
                changeNote = changeNote.ifBlank { "Published configuration v$nextVersion" }
            )
            val json = ConfigJsonSerializer.toJson(updated)

            val payload = cleanMap(
                mapOf(
                    "version" to updated.version,
                    "templeNameEn" to updated.templeNameEn,
                    "templeNameMl" to updated.templeNameMl,
                    "templeAddress" to updated.templeAddress,
                    "themePreset" to updated.themePreset,
                    "defaultDarkMode" to updated.defaultDarkMode,
                    "enabledModules" to updated.enabledModules,
                    "adminTabOrder" to updated.adminTabOrder,
                    "memberTabOrder" to updated.memberTabOrder,
                    "dashboardWidgetOrder" to updated.dashboardWidgetOrder,
                    "customRoles" to updated.customRoles.map { r ->
                        mapOf(
                            "roleId" to r.roleId,
                            "roleName" to r.roleName,
                            "roleNameMl" to r.roleNameMl,
                            "permissions" to r.permissions
                        )
                    },
                    "dynamicFields" to updated.dynamicFields.map { f ->
                        mapOf(
                            "fieldId" to f.fieldId,
                            "formTarget" to f.formTarget,
                            "labelEn" to f.labelEn,
                            "labelMl" to f.labelMl,
                            "fieldType" to f.fieldType,
                            "optionsCsv" to f.optionsCsv,
                            "required" to f.required,
                            "minLength" to f.minLength,
                            "conditionKey" to f.conditionKey,
                            "conditionValue" to f.conditionValue
                        )
                    },
                    "receiptHeaderEn" to updated.receiptHeaderEn,
                    "receiptHeaderMl" to updated.receiptHeaderMl,
                    "receiptFooterEn" to updated.receiptFooterEn,
                    "receiptFooterMl" to updated.receiptFooterMl,
                    "showQrOnReceipt" to updated.showQrOnReceipt,
                    "reminderTemplateEn" to updated.reminderTemplateEn,
                    "reminderTemplateMl" to updated.reminderTemplateMl,
                    "drawTemplateEn" to updated.drawTemplateEn,
                    "drawTemplateMl" to updated.drawTemplateMl,
                    "defaultGraceDays" to updated.defaultGraceDays,
                    "defaultLateFeeAmount" to updated.defaultLateFeeAmount,
                    "makerCheckerThreshold" to updated.makerCheckerThreshold,
                    "requireMakerCheckerForPayout" to updated.requireMakerCheckerForPayout,
                    "requireMakerCheckerForReconcile" to updated.requireMakerCheckerForReconcile,
                    "labelOverridesEn" to updated.labelOverridesEn,
                    "labelOverridesMl" to updated.labelOverridesMl,
                    "updatedByUid" to uid,
                    "updatedByName" to currentUserName(),
                    "changeNote" to updated.changeNote,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            val batch = db.batch()
            batch.set(db.collection("appConfigs").document("live"), payload)
            batch.set(
                db.collection("configVersions").document("v$nextVersion"),
                cleanMap(
                    mapOf(
                        "version" to nextVersion,
                        "configJson" to json,
                        "publishedByUid" to uid,
                        "publishedByName" to currentUserName(),
                        "changeNote" to updated.changeNote,
                        "publishedAt" to FieldValue.serverTimestamp()
                    )
                )
            )
            batch.set(
                db.collection("auditLogs").document(),
                cleanMap(
                    mapOf(
                        "actorUid" to uid,
                        "actorName" to currentUserName(),
                        "actionType" to "PUBLISH_APP_CONFIG",
                        "targetCollection" to "appConfigs",
                        "targetId" to "live",
                        "summary" to "Published Super Admin Studio config v$nextVersion: ${updated.changeNote}",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            )
            batch.commit().await()
            Result.success(nextVersion)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun rollbackToVersion(snapshot: ConfigVersionSnapshot): Result<Long> {
        val parsed = ConfigJsonSerializer.fromJson(snapshot.configJson)
            ?: return Result.failure(IllegalArgumentException("Saved version snapshot could not be parsed"))
        return publishAppConfig(parsed, "Rolled back to v${snapshot.version}")
    }

    suspend fun registerMemberProfile(
        fullName: String,
        fullNameMl: String,
        phone: String,
        houseName: String,
        preferredLanguage: String,
        nomineeName: String = "",
        nomineeRelation: String = "",
        nomineePhone: String = "",
        customFields: Map<String, String> = emptyMap()
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val email = auth.currentUser?.email ?: ""
        val path = "userProfiles/$uid"
        return try {
            require(fullName.isNotBlank()) { "Full name is required" }
            require(phone.trim().length >= 5) { "Valid phone number is required" }
            val membershipId = "KKT-${(1000..9999).random()}"
            val batch = db.batch()

            batch.set(
                db.collection("userProfiles").document(uid),
                cleanMap(
                    mapOf(
                        "uid" to uid,
                        "email" to email.ifBlank { "$uid@member.local" },
                        "fullName" to fullName.trim(),
                        "fullNameMl" to fullNameMl.trim().takeIf { it.isNotBlank() },
                        "phone" to phone.trim(),
                        "houseName" to houseName.trim().takeIf { it.isNotBlank() },
                        "membershipId" to membershipId,
                        "role" to "member",
                        "approvalStatus" to "pending",
                        "activeStatus" to "active",
                        "preferredLanguage" to preferredLanguage,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            )

            batch.set(
                db.collection("members").document(uid),
                cleanMap(
                    mapOf(
                        "membershipId" to membershipId,
                        "fullName" to fullName.trim(),
                        "fullNameMl" to fullNameMl.trim().takeIf { it.isNotBlank() },
                        "phone" to phone.trim(),
                        "houseName" to houseName.trim().takeIf { it.isNotBlank() },
                        "email" to email.takeIf { it.isNotBlank() },
                        "linkedUid" to uid,
                        "approvalStatus" to "pending",
                        "activeStatus" to "active",
                        "nomineeName" to nomineeName.trim().takeIf { it.isNotBlank() },
                        "nomineeRelation" to nomineeRelation.trim().takeIf { it.isNotBlank() },
                        "nomineePhone" to nomineePhone.trim().takeIf { it.isNotBlank() },
                        "customFields" to customFields.takeIf { it.isNotEmpty() },
                        "createdByUid" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateOwnProfile(
        fullName: String,
        fullNameMl: String,
        phone: String,
        houseName: String,
        preferredLanguage: String,
        linkedMemberId: String?
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "userProfiles/$uid"
        return try {
            require(fullName.isNotBlank()) { "Name is required" }
            if (!linkedMemberId.isNullOrBlank() || phone.isNotBlank()) {
                require(phone.trim().length in 5..30) { "Phone number must be 5 to 30 characters" }
            }
            val batch = db.batch()
            batch.update(
                db.collection("userProfiles").document(uid),
                cleanMap(
                    mapOf(
                        "fullName" to fullName.trim(),
                        "fullNameMl" to fullNameMl.trim(),
                        "phone" to phone.trim(),
                        "houseName" to houseName.trim(),
                        "preferredLanguage" to preferredLanguage,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            )
            if (!linkedMemberId.isNullOrBlank()) {
                batch.update(
                    db.collection("members").document(linkedMemberId),
                    cleanMap(
                        mapOf(
                            "fullName" to fullName.trim(),
                            "fullNameMl" to fullNameMl.trim(),
                            "phone" to phone.trim(),
                            "houseName" to houseName.trim(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- MEMBERS ---
    fun observeAllMembers(): Flow<List<Member>> {
        if (auth.currentUser?.uid.isNullOrBlank()) return flowOf(emptyList())
        return db.collection("members")
            .snapshots()
            .map { snap ->
                snap.toObjects(Member::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.fullName.lowercase() }
            }
    }

    fun observeMemberRecordForUser(uid: String): Flow<Member?> {
        if (uid.isBlank()) return flowOf(null)
        return db.collection("members")
            .whereEqualTo("linkedUid", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(Member::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .firstOrNull()
            }
    }

    suspend fun saveMemberByAdmin(
        existingId: String?,
        fullName: String,
        fullNameMl: String,
        phone: String,
        houseName: String,
        email: String,
        notes: String,
        approvalStatus: String,
        activeStatus: String,
        nomineeName: String = "",
        nomineeRelation: String = "",
        nomineePhone: String = "",
        idProofType: String = "",
        idProofNumberMasked: String = "",
        documentBase64: String = "",
        customFields: Map<String, String> = emptyMap()
    ): Result<String> {
        val docRef = if (existingId.isNullOrBlank()) db.collection("members").document()
        else db.collection("members").document(existingId)
        val path = docRef.path
        return try {
            val uid = requireUserId()
            require(fullName.isNotBlank()) { "Member name is required" }
            require(phone.trim().length >= 5) { "Valid phone number is required" }

            val batch = db.batch()
            if (existingId.isNullOrBlank()) {
                val membershipId = "KKT-${(1000..9999).random()}"
                batch.set(
                    docRef,
                    cleanMap(
                        mapOf(
                            "membershipId" to membershipId,
                            "fullName" to fullName.trim(),
                            "fullNameMl" to fullNameMl.trim().takeIf { it.isNotBlank() },
                            "phone" to phone.trim(),
                            "houseName" to houseName.trim().takeIf { it.isNotBlank() },
                            "email" to email.trim().takeIf { it.isNotBlank() },
                            "approvalStatus" to approvalStatus,
                            "activeStatus" to activeStatus,
                            "nomineeName" to nomineeName.trim().takeIf { it.isNotBlank() },
                            "nomineeRelation" to nomineeRelation.trim().takeIf { it.isNotBlank() },
                            "nomineePhone" to nomineePhone.trim().takeIf { it.isNotBlank() },
                            "idProofType" to idProofType.trim().takeIf { it.isNotBlank() },
                            "idProofNumberMasked" to idProofNumberMasked.trim().takeIf { it.isNotBlank() },
                            "documentBase64" to documentBase64.takeIf { it.isNotBlank() && it.length <= 180_000 },
                            "customFields" to customFields.takeIf { it.isNotEmpty() },
                            "notes" to notes.trim().takeIf { it.isNotBlank() },
                            "createdByUid" to uid,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            } else {
                batch.update(
                    docRef,
                    cleanMap(
                        mapOf(
                            "fullName" to fullName.trim(),
                            "fullNameMl" to fullNameMl.trim(),
                            "phone" to phone.trim(),
                            "houseName" to houseName.trim(),
                            "email" to email.trim(),
                            "approvalStatus" to approvalStatus,
                            "activeStatus" to activeStatus,
                            "nomineeName" to nomineeName.trim(),
                            "nomineeRelation" to nomineeRelation.trim(),
                            "nomineePhone" to nomineePhone.trim(),
                            "idProofType" to idProofType.trim(),
                            "idProofNumberMasked" to idProofNumberMasked.trim(),
                            "documentBase64" to documentBase64.takeIf { it.isNotBlank() && it.length <= 180_000 },
                            "customFields" to customFields.takeIf { it.isNotEmpty() },
                            "notes" to notes.trim(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            }

            val logRef = db.collection("auditLogs").document()
            batch.set(
                logRef,
                cleanMap(
                    mapOf(
                        "actorUid" to uid,
                        "actorName" to currentUserName(),
                        "actionType" to if (existingId.isNullOrBlank()) "CREATE_MEMBER" else "UPDATE_MEMBER",
                        "targetCollection" to "members",
                        "targetId" to docRef.id,
                        "summary" to "${if (existingId.isNullOrBlank()) "Added" else "Updated"} member $fullName ($approvalStatus/$activeStatus)",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            )
            batch.commit().await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (existingId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun importMembersFromCsv(drafts: List<CsvMemberDraft>): Result<Int> {
        val path = "members"
        return try {
            val uid = requireUserId()
            require(drafts.isNotEmpty()) { "No valid member rows found in CSV" }
            val limited = drafts.take(150)
            val batch = db.batch()
            limited.forEach { d ->
                val ref = db.collection("members").document()
                val membershipId = "KKT-${(1000..9999).random()}"
                batch.set(
                    ref,
                    cleanMap(
                        mapOf(
                            "membershipId" to membershipId,
                            "fullName" to d.fullName,
                            "fullNameMl" to d.fullNameMl.takeIf { it.isNotBlank() },
                            "phone" to d.phone,
                            "houseName" to d.houseName.takeIf { it.isNotBlank() },
                            "email" to d.email.takeIf { it.isNotBlank() },
                            "nomineeName" to d.nomineeName.takeIf { it.isNotBlank() },
                            "approvalStatus" to "approved",
                            "activeStatus" to "active",
                            "createdByUid" to uid,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            }
            batch.set(
                db.collection("auditLogs").document(),
                cleanMap(
                    mapOf(
                        "actorUid" to uid,
                        "actorName" to currentUserName(),
                        "actionType" to "CSV_IMPORT_MEMBERS",
                        "targetCollection" to "members",
                        "targetId" to "batch_${limited.size}",
                        "summary" to "Imported ${limited.size} temple members from CSV",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            )
            batch.commit().await()
            Result.success(limited.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateMemberApprovalAndStatus(
        member: Member,
        approvalStatus: String,
        activeStatus: String
    ): Result<Unit> {
        val path = "members/${member.id}"
        return try {
            val uid = requireUserId()
            val batch = db.batch()
            batch.update(
                db.collection("members").document(member.id),
                mapOf(
                    "approvalStatus" to approvalStatus,
                    "activeStatus" to activeStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (member.linkedUid.isNotBlank()) {
                val profRef = db.collection("userProfiles").document(member.linkedUid)
                val profSnap = profRef.get().await()
                if (profSnap.exists()) {
                    batch.update(
                        profRef,
                        mapOf(
                            "approvalStatus" to approvalStatus,
                            "activeStatus" to activeStatus,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            val logRef = db.collection("auditLogs").document()
            batch.set(
                logRef,
                cleanMap(
                    mapOf(
                        "actorUid" to uid,
                        "actorName" to currentUserName(),
                        "actionType" to "MEMBER_STATUS",
                        "targetCollection" to "members",
                        "targetId" to member.id,
                        "summary" to "Set ${member.fullName} to approval=$approvalStatus, status=$activeStatus",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- KURI GROUPS & ENROLLMENTS ---
    fun observeAllKuriGroups(): Flow<List<KuriGroup>> {
        if (auth.currentUser?.uid.isNullOrBlank()) return flowOf(emptyList())
        return db.collection("kuriGroups")
            .snapshots()
            .map { snap ->
                snap.toObjects(KuriGroup::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
    }

    fun observeMemberKuriGroups(uid: String): Flow<List<KuriGroup>> {
        if (uid.isBlank()) return flowOf(emptyList())
        return db.collection("kuriGroups")
            .whereArrayContains("participantUids", uid)
            .snapshots()
            .map { it.toObjects(KuriGroup::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
    }

    fun observeAllEnrollments(): Flow<List<KuriEnrollment>> {
        if (auth.currentUser?.uid.isNullOrBlank()) return flowOf(emptyList())
        return db.collection("kuriEnrollments")
            .snapshots()
            .map { snap ->
                snap.toObjects(KuriEnrollment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.tokenNumber }
            }
    }

    fun observeMemberEnrollments(uid: String): Flow<List<KuriEnrollment>> {
        if (uid.isBlank()) return flowOf(emptyList())
        return db.collection("kuriEnrollments")
            .whereEqualTo("linkedUid", uid)
            .snapshots()
            .map { it.toObjects(KuriEnrollment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
    }

    fun observeAllInstallments(): Flow<List<InstallmentSchedule>> {
        if (auth.currentUser?.uid.isNullOrBlank()) return flowOf(emptyList())
        return db.collection("installments")
            .snapshots()
            .map { snap ->
                snap.toObjects(InstallmentSchedule::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.monthNumber }
            }
    }

    fun observeMemberInstallments(uid: String): Flow<List<InstallmentSchedule>> {
        if (uid.isBlank()) return flowOf(emptyList())
        return db.collection("installments")
            .whereEqualTo("linkedUid", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(InstallmentSchedule::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.monthNumber }
            }
    }

    suspend fun createOrUpdateKuriGroup(
        existingGroup: KuriGroup?,
        name: String,
        nameMl: String,
        kuriAmount: Long,
        installmentAmount: Long,
        durationMonths: Long,
        collectionDay: Long,
        graceDays: Long = 5L,
        lateFeeAmount: Long = 50L,
        maxAdvanceMonths: Long = 6L,
        rulesText: String,
        rulesTextMl: String,
        status: String
    ): Result<String> {
        val docRef = if (existingGroup == null) db.collection("kuriGroups").document()
        else db.collection("kuriGroups").document(existingGroup.id)
        val path = docRef.path
        return try {
            val uid = requireUserId()
            require(name.trim().length >= 2) { "Group name must be at least 2 characters" }
            require(kuriAmount > 0 && installmentAmount > 0) { "Amounts must be positive" }
            require(durationMonths in 1L..120L) { "Duration must be 1 to 120 months" }
            require(collectionDay in 1L..28L) { "Collection day must be 1 to 28" }
            require(graceDays in 0L..30L) { "Grace days must be 0 to 30" }
            require(lateFeeAmount in 0L..50000L) { "Late fee must be 0 to 50000" }
            require(maxAdvanceMonths in 1L..60L) { "Max advance months must be 1 to 60" }

            val batch = db.batch()
            if (existingGroup == null) {
                batch.set(
                    docRef,
                    cleanMap(
                        mapOf(
                            "name" to name.trim(),
                            "nameMl" to nameMl.trim().ifBlank { name.trim() },
                            "kuriAmount" to kuriAmount,
                            "installmentAmount" to installmentAmount,
                            "durationMonths" to durationMonths,
                            "currentMonth" to 1L,
                            "collectionDay" to collectionDay,
                            "graceDays" to graceDays,
                            "lateFeeAmount" to lateFeeAmount,
                            "maxAdvanceMonths" to maxAdvanceMonths,
                            "rulesText" to rulesText.trim().takeIf { it.isNotBlank() },
                            "rulesTextMl" to rulesTextMl.trim().takeIf { it.isNotBlank() },
                            "status" to status,
                            "participantUids" to emptyList<String>(),
                            "createdByUid" to uid,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            } else {
                batch.update(
                    docRef,
                    cleanMap(
                        mapOf(
                            "name" to name.trim(),
                            "nameMl" to nameMl.trim().ifBlank { name.trim() },
                            "kuriAmount" to kuriAmount,
                            "installmentAmount" to installmentAmount,
                            "durationMonths" to durationMonths,
                            "collectionDay" to collectionDay,
                            "graceDays" to graceDays,
                            "lateFeeAmount" to lateFeeAmount,
                            "maxAdvanceMonths" to maxAdvanceMonths,
                            "rulesText" to rulesText.trim(),
                            "rulesTextMl" to rulesTextMl.trim(),
                            "status" to status,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            }

            val logRef = db.collection("auditLogs").document()
            batch.set(
                logRef,
                cleanMap(
                    mapOf(
                        "actorUid" to uid,
                        "actorName" to currentUserName(),
                        "actionType" to if (existingGroup == null) "CREATE_KURI" else "UPDATE_KURI",
                        "targetCollection" to "kuriGroups",
                        "targetId" to docRef.id,
                        "summary" to "${if (existingGroup == null) "Created" else "Updated"} Kuri group $name ($status)",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            )
            batch.commit().await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (existingGroup == null) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun enrollMemberInKuri(
        group: KuriGroup,
        member: Member,
        tokenNumber: Long
    ): Result<String> {
        val enrollmentId = "${group.id}_t$tokenNumber"
        val enrollmentRef = db.collection("kuriEnrollments").document(enrollmentId)
        val path = enrollmentRef.path
        return try {
            val uid = requireUserId()
            require(tokenNumber in 1L..500L) { "Token must be between 1 and 500" }
            val totalExpected = group.installmentAmount * group.durationMonths
            val batch = db.batch()

            batch.set(
                enrollmentRef,
                cleanMap(
                    mapOf(
                        "groupId" to group.id,
                        "groupName" to group.name,
                        "groupNameMl" to group.nameMl.takeIf { it.isNotBlank() },
                        "memberId" to member.id,
                        "memberName" to member.fullName,
                        "memberNameMl" to member.fullNameMl.takeIf { it.isNotBlank() },
                        "membershipId" to member.membershipId,
                        "linkedUid" to member.linkedUid.takeIf { it.isNotBlank() },
                        "tokenNumber" to tokenNumber,
                        "totalPaid" to 0L,
                        "advanceBalance" to 0L,
                        "outstandingBalance" to totalExpected,
                        "paidMonthsCount" to 0L,
                        "status" to "active",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            )

            // Generate monthly installment schedule (1..durationMonths)
            for (month in 1L..group.durationMonths) {
                val instRef = db.collection("installments").document("${enrollmentId}_m$month")
                val initialStatus = if (month < group.currentMonth) "overdue" else "pending"
                batch.set(
                    instRef,
                    cleanMap(
                        mapOf(
                            "groupId" to group.id,
                            "enrollmentId" to enrollmentId,
                            "memberId" to member.id,
                            "linkedUid" to member.linkedUid.takeIf { it.isNotBlank() },
                            "tokenNumber" to tokenNumber,
                            "monthNumber" to month,
                            "dueDateLabel" to "Month $month (Day ${group.collectionDay})",
                            "expectedAmount" to group.installmentAmount,
                            "paidAmount" to 0L,
                            "advanceApplied" to 0L,
                            "status" to initialStatus,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            }

            if (member.linkedUid.isNotBlank() && member.linkedUid !in group.participantUids) {
                batch.update(
                    db.collection("kuriGroups").document(group.id),
                    mapOf(
                        "participantUids" to FieldValue.arrayUnion(member.linkedUid),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            val logRef = db.collection("auditLogs").document()
            batch.set(
                logRef,
                cleanMap(
                    mapOf(
                        "actorUid" to uid,
                        "actorName" to currentUserName(),
                        "actionType" to "ENROLL_MEMBER",
                        "targetCollection" to "kuriEnrollments",
                        "targetId" to enrollmentId,
                        "summary" to "Assigned Token #$tokenNumber to ${member.fullName} in ${group.name}",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            )
            batch.commit().await()
            Result.success(enrollmentId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }
}
