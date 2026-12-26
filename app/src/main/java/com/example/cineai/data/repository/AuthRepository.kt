package com.example.cineai.data.repository

import android.content.Context
import android.content.SharedPreferences
import com.example.cineai.CineApplication
import com.example.cineai.data.model.*
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class AuthRepository(
    private val auth: FirebaseAuth? = try { FirebaseAuth.getInstance() } catch (_: Exception) { null },
    private val firestore: FirebaseFirestore? = try { FirebaseFirestore.getInstance() } catch (_: Exception) { null }
) {
    companion object {
        private val ADMIN_EMAIL_HASHES = setOf(
            "008d819ee50e97289c65bb6c3d93d602e00c2ae0180a40f316503ad970865d62",
            "8d15d2e3316f91d03f37c6474e13ef52095c414d30d301c1f80e9650402ab03b"
        )

        fun isAdminEmail(email: String?): Boolean {
            if (email.isNullOrBlank()) return false
            val clean = email.trim().lowercase()
            return try {
                val bytes = java.security.MessageDigest.getInstance("SHA-256")
                    .digest(clean.toByteArray(Charsets.UTF_8))
                val hex = bytes.joinToString("") { "%02x".format(it) }
                ADMIN_EMAIL_HASHES.contains(hex)
            } catch (_: Exception) {
                false
            }
        }

        fun generateReferralCode(uid: String): String {
            val hash = if (uid.length >= 4) uid.takeLast(4).uppercase() else "USER"
            val random = UUID.randomUUID().toString().take(4).uppercase()
            return "CINE-$hash$random"
        }
    }

    private fun getPrefs(): SharedPreferences? {
        return try {
            CineApplication.instance?.getSharedPreferences("cinemora_user_session", Context.MODE_PRIVATE)
        } catch (_: Exception) {
            null
        }
    }

    private fun saveProfileLocally(profile: UserProfile?) {
        try {
            val prefs = getPrefs() ?: return
            if (profile == null) {
                prefs.edit().clear().apply()
            } else {
                prefs.edit()
                    .putString("uid", profile.uid)
                    .putString("displayName", profile.displayName)
                    .putString("email", profile.email)
                    .putString("avatarUrl", profile.avatarUrl)
                    .putString("bio", profile.bio)
                    .putString("role", profile.role.name)
                    .putLong("followersCount", profile.followersCount)
                    .putLong("followingCount", profile.followingCount)
                    .putString("referralCode", profile.referralCode)
                    .putString("referredBy", profile.referredBy ?: "")
                    .putLong("referralCount", profile.referralCount)
                    .putBoolean("isMonetizationActive", profile.isMonetizationActive)
                    .putLong("activeQualifiedViews", profile.activeQualifiedViews)
                    .putLong("monthlyQualifiedViews", profile.monthlyQualifiedViews)
                    .putLong("approvedFilmsCount", profile.approvedFilmsCount)
                    .putInt("age", profile.age)
                    .putBoolean("hasAcceptedTerms", profile.hasAcceptedTerms)
                    .putLong("consentTimestamp", profile.consentTimestamp)
                    .putString("policyVersion", profile.policyVersion)
                    .putBoolean("parentalConsentConfirmed", profile.parentalConsentConfirmed)
                    .putBoolean("isDeleted", profile.isDeleted)
                    .putBoolean("isSuspended", profile.isSuspended)
                    .putLong("lastAgeUpdateTimestamp", profile.lastAgeUpdateTimestamp)
                    .putLong("createdAt", profile.createdAt)
                    .apply()
            }
        } catch (_: Exception) {}
    }

    private fun loadProfileLocally(): UserProfile? {
        try {
            val prefs = getPrefs() ?: return null
            val uid = prefs.getString("uid", null) ?: return null
            if (uid.isBlank()) return null
            val roleName = prefs.getString("role", UserRole.VIEWER.name) ?: UserRole.VIEWER.name
            val parsedRole = try { UserRole.valueOf(roleName) } catch (_: Exception) { UserRole.VIEWER }
            val verifiedAuthEmail = auth?.currentUser?.email
            val role = if (parsedRole == UserRole.ADMIN && !isAdminEmail(verifiedAuthEmail)) {
                UserRole.VIEWER
            } else {
                parsedRole
            }
            return UserProfile(
                uid = uid,
                displayName = prefs.getString("displayName", "") ?: "",
                email = prefs.getString("email", "") ?: "",
                avatarUrl = prefs.getString("avatarUrl", "") ?: "",
                bio = prefs.getString("bio", "") ?: "",
                role = role,
                followersCount = prefs.getLong("followersCount", 0L),
                followingCount = prefs.getLong("followingCount", 0L),
                referralCode = prefs.getString("referralCode", "") ?: "",
                referredBy = prefs.getString("referredBy", null)?.takeIf { it.isNotBlank() },
                referralCount = prefs.getLong("referralCount", 0L),
                isMonetizationActive = prefs.getBoolean("isMonetizationActive", false),
                activeQualifiedViews = prefs.getLong("activeQualifiedViews", 0L),
                monthlyQualifiedViews = prefs.getLong("monthlyQualifiedViews", 0L),
                approvedFilmsCount = prefs.getLong("approvedFilmsCount", 0L),
                age = prefs.getInt("age", 0),
                hasAcceptedTerms = prefs.getBoolean("hasAcceptedTerms", false),
                consentTimestamp = prefs.getLong("consentTimestamp", 0L),
                policyVersion = prefs.getString("policyVersion", "v1.0") ?: "v1.0",
                parentalConsentConfirmed = prefs.getBoolean("parentalConsentConfirmed", false),
                isDeleted = prefs.getBoolean("isDeleted", false),
                isSuspended = prefs.getBoolean("isSuspended", false),
                lastAgeUpdateTimestamp = prefs.getLong("lastAgeUpdateTimestamp", 0L),
                createdAt = prefs.getLong("createdAt", System.currentTimeMillis())
            )
        } catch (_: Exception) {
            return null
        }
    }

    private val _currentUser = MutableStateFlow<UserProfile?>(
        loadProfileLocally() ?: auth?.currentUser?.let { u ->
            val isAdmin = isAdminEmail(u.email)
            UserProfile(
                uid = u.uid,
                displayName = u.displayName?.takeIf { it.isNotBlank() } ?: (if (isAdmin) "Cinemora Admin" else (u.email?.substringBefore("@") ?: "Cinemora Cineaste")),
                email = u.email ?: "",
                avatarUrl = u.photoUrl?.toString() ?: "",
                role = if (isAdmin) UserRole.ADMIN else UserRole.VIEWER,
                referralCode = generateReferralCode(u.uid)
            )
        }
    )
    val currentUser: StateFlow<UserProfile?> = _currentUser.asStateFlow()

    private var profileListener: ListenerRegistration? = null

    init {
        // Automatically sync and refresh session if already authenticated
        val existingAuth = auth?.currentUser
        if (existingAuth != null) {
            fetchUserProfile(existingAuth.uid)
        }

        // Observe Firebase Auth state
        auth?.addAuthStateListener { firebaseAuth ->
            val user = firebaseAuth.currentUser
            if (user != null) {
                if (_currentUser.value == null || _currentUser.value?.uid != user.uid) {
                    val local = loadProfileLocally()
                    if (local != null && local.uid == user.uid) {
                        _currentUser.value = local
                    } else {
                        val isAdmin = isAdminEmail(user.email)
                        val profile = UserProfile(
                            uid = user.uid,
                            displayName = user.displayName?.takeIf { it.isNotBlank() } ?: (if (isAdmin) "Cinemora Admin" else (user.email?.substringBefore("@") ?: "Cinemora Cineaste")),
                            email = user.email ?: "",
                            avatarUrl = user.photoUrl?.toString() ?: "",
                            role = if (isAdmin) UserRole.ADMIN else UserRole.VIEWER,
                            referralCode = generateReferralCode(user.uid)
                        )
                        _currentUser.value = profile
                        saveProfileLocally(profile)
                    }
                }
                fetchUserProfile(user.uid)
            } else {
                profileListener?.remove()
                profileListener = null
                // Do NOT wipe local session on temporary auth re-inits or offline launches.
                // Session is only wiped when the user explicitly triggers signOut().
            }
        }
    }

    fun isLoggedIn(): Boolean {
        return auth?.currentUser != null || _currentUser.value != null || loadProfileLocally() != null
    }

    private fun fetchUserProfile(uid: String) {
        profileListener?.remove()
        profileListener = firestore?.collection("users")?.document(uid)?.addSnapshotListener { snapshot, error ->
            if (error != null) {
                // Network or permissions fluctuation: preserve local session
                return@addSnapshotListener
            }
            if (snapshot != null && snapshot.exists()) {
                val profile = snapshot.toObject(UserProfile::class.java)
                if (profile != null) {
                    _currentUser.value = profile
                    saveProfileLocally(profile)
                }
            }
        }

        // Perform initial fetch or profile creation if user doc doesn't exist yet
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val doc = firestore?.collection("users")?.document(uid)?.get()?.await()
                if (doc != null && doc.exists()) {
                    val profile = doc.toObject(UserProfile::class.java)
                    if (profile != null) {
                        if (profile.referralCode.isBlank()) {
                            val newCode = generateReferralCode(uid)
                            firestore?.collection("users")?.document(uid)?.set(mapOf("referralCode" to newCode), SetOptions.merge())?.await()
                            val updated = profile.copy(referralCode = newCode)
                            _currentUser.value = updated
                            saveProfileLocally(updated)
                        } else {
                            _currentUser.value = profile
                            saveProfileLocally(profile)
                        }
                    }
                } else {
                    val authUser = auth?.currentUser
                    if (authUser != null) {
                        val isAdminUser = isAdminEmail(authUser.email)
                        val newProfile = UserProfile(
                            uid = authUser.uid,
                            displayName = authUser.displayName?.takeIf { it.isNotBlank() } ?: if (isAdminUser) "Cinemora Admin" else (authUser.email?.substringBefore("@")?.takeIf { it.isNotBlank() } ?: "Cinemora Viewer"),
                            email = authUser.email ?: "",
                            avatarUrl = authUser.photoUrl?.toString() ?: "",
                            role = if (isAdminUser) UserRole.ADMIN else UserRole.VIEWER,
                            referralCode = generateReferralCode(authUser.uid),
                            age = 18,
                            hasAcceptedTerms = true
                        )
                        firestore?.collection("users")?.document(uid)?.set(newProfile)?.await()
                        _currentUser.value = newProfile
                        saveProfileLocally(newProfile)
                    }
                }
            } catch (_: Exception) {}
        }
    }

    fun updateFollowersCount(count: Long) {
        val current = _currentUser.value ?: return
        if (current.followersCount != count) {
            val updated = current.copy(followersCount = count)
            _currentUser.value = updated
            saveProfileLocally(updated)
        }
    }

    fun updateFollowingCount(count: Long) {
        val current = _currentUser.value ?: return
        if (current.followingCount != count) {
            val updated = current.copy(followingCount = count)
            _currentUser.value = updated
            saveProfileLocally(updated)
        }
    }

    suspend fun signInWithEmail(email: String, password: String): Result<UserProfile> {
        return try {
            val authClient = auth ?: throw Exception("Firebase Auth not initialized")
            val cleanEmail = email.trim()
            val result = authClient.signInWithEmailAndPassword(cleanEmail, password).await()
            val user = result.user ?: throw Exception("Authentication returned empty user")
            val isAdminUser = isAdminEmail(cleanEmail)

            val doc = firestore?.collection("users")?.document(user.uid)?.get()?.await()
            val existingProfile = doc?.toObject(UserProfile::class.java)

            val profile = if (existingProfile != null) {
                if (isAdminUser && existingProfile.role != UserRole.ADMIN) {
                    val updated = existingProfile.copy(role = UserRole.ADMIN)
                    firestore?.collection("users")?.document(user.uid)?.update("role", UserRole.ADMIN.name)?.await()
                    updated
                } else {
                    existingProfile
                }
            } else {
                val newProfile = UserProfile(
                    uid = user.uid,
                    displayName = user.displayName ?: if (isAdminUser) "Cinemora Admin" else cleanEmail.substringBefore("@"),
                    email = cleanEmail,
                    role = if (isAdminUser) UserRole.ADMIN else UserRole.VIEWER,
                    referralCode = generateReferralCode(user.uid)
                )
                firestore?.collection("users")?.document(user.uid)?.set(newProfile)?.await()
                newProfile
            }

            _currentUser.value = profile
            saveProfileLocally(profile)
            Result.success(profile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun signUpWithEmail(
        email: String,
        password: String,
        displayName: String,
        age: Int = 18,
        hasAcceptedTerms: Boolean = true,
        parentalConsentConfirmed: Boolean = false,
        referralCodeInput: String? = null
    ): Result<UserProfile> {
        return try {
            val authClient = auth ?: throw Exception("Firebase Auth not initialized")
            val cleanEmail = email.trim()
            val result = authClient.createUserWithEmailAndPassword(cleanEmail, password).await()
            val user = result.user ?: throw Exception("Account creation failed")
            val isAdminUser = isAdminEmail(cleanEmail)

            var referrerUid: String? = null
            val cleanReferral = referralCodeInput?.trim()?.uppercase()
            if (!cleanReferral.isNullOrBlank() && firestore != null) {
                try {
                    val query = firestore.collection("users")
                        .whereEqualTo("referralCode", cleanReferral)
                        .limit(1)
                        .get()
                        .await()
                    if (!query.isEmpty) {
                        val referrerDoc = query.documents[0]
                        referrerUid = referrerDoc.id
                        // Atomically increment BOTH referralCount and followersCount for community synchronization
                        firestore.collection("users").document(referrerDoc.id)
                            .set(
                                mapOf(
                                    "referralCount" to FieldValue.increment(1L),
                                    "followersCount" to FieldValue.increment(1L)
                                ),
                                SetOptions.merge()
                            )
                            .await()

                        // Record Follow relationship in Firestore
                        val followDocId = "${user.uid}_$referrerUid"
                        firestore.collection("follows").document(followDocId)
                            .set(Follow(followerId = user.uid, creatorId = referrerUid), SetOptions.merge())
                            .await()

                        // Notify creator
                        val notif = NotificationItem(
                            id = "n_" + UUID.randomUUID().toString().take(8),
                            userId = referrerUid,
                            title = "New Community Follower!",
                            message = "${displayName.ifBlank { "A new member" }} joined using your invite code and followed your studio!",
                            type = NotificationType.NEW_FOLLOWER,
                            createdAt = System.currentTimeMillis()
                        )
                        firestore.collection("notifications").document(notif.id)
                            .set(notif, SetOptions.merge())
                            .await()

                        // Update local cache if current user is the referrer
                        if (_currentUser.value?.uid == referrerUid) {
                            val cur = _currentUser.value!!
                            _currentUser.value = cur.copy(
                                referralCount = cur.referralCount + 1,
                                followersCount = cur.followersCount + 1
                            )
                        }
                    }
                } catch (_: Exception) {}
            }

            val profile = UserProfile(
                uid = user.uid,
                displayName = displayName.ifBlank { if (isAdminUser) "Cinemora Admin" else cleanEmail.substringBefore("@") },
                email = cleanEmail,
                age = age,
                hasAcceptedTerms = hasAcceptedTerms,
                consentTimestamp = System.currentTimeMillis(),
                policyVersion = "v1.0",
                parentalConsentConfirmed = parentalConsentConfirmed,
                role = if (isAdminUser) UserRole.ADMIN else UserRole.VIEWER,
                referralCode = generateReferralCode(user.uid),
                referredBy = referrerUid
            )
            firestore?.collection("users")?.document(user.uid)?.set(profile, SetOptions.merge())?.await()
            _currentUser.value = profile
            saveProfileLocally(profile)
            Result.success(profile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateAvatarUrl(uid: String, avatarUrl: String): Result<UserProfile> {
        val current = _currentUser.value ?: return Result.failure(Exception("No active user"))
        val updated = current.copy(avatarUrl = avatarUrl)
        _currentUser.value = updated
        saveProfileLocally(updated)
        try {
            firestore?.collection("users")?.document(uid)
                ?.set(mapOf("avatarUrl" to avatarUrl), SetOptions.merge())?.await()
        } catch (_: Exception) {}
        return Result.success(updated)
    }

    suspend fun updateInterests(genres: List<String>) {
        val current = _currentUser.value ?: return
        val updated = current.copy(genresInterested = genres)
        _currentUser.value = updated
        saveProfileLocally(updated)
        try {
            firestore?.collection("users")?.document(current.uid)
                ?.set(mapOf("genresInterested" to genres), SetOptions.merge())?.await()
        } catch (_: Exception) {}
    }

    suspend fun upgradeToCreator(): Result<UserProfile> {
        val current = _currentUser.value ?: return Result.failure(Exception("No active user"))
        val updated = current.copy(role = UserRole.CREATOR)
        _currentUser.value = updated
        saveProfileLocally(updated)
        try {
            firestore?.collection("users")?.document(current.uid)
                ?.set(mapOf("role" to UserRole.CREATOR.name), SetOptions.merge())?.await()
        } catch (_: Exception) {}
        return Result.success(updated)
    }

    suspend fun redeemReferralCode(rawCode: String): Result<String> {
        val current = _currentUser.value ?: return Result.failure(Exception("Please log in to redeem a code."))
        if (!current.referredBy.isNullOrBlank()) {
            return Result.failure(Exception("You have already redeemed an invite code."))
        }
        val cleanCode = rawCode.trim().uppercase()
        if (cleanCode.isBlank()) {
            return Result.failure(Exception("Referral code cannot be empty."))
        }
        if (cleanCode.equals(current.referralCode, ignoreCase = true)) {
            return Result.failure(Exception("You cannot redeem your own referral code."))
        }
        val fs = firestore ?: return Result.failure(Exception("Firestore not available."))
        return try {
            val query = fs.collection("users")
                .whereEqualTo("referralCode", cleanCode)
                .limit(1)
                .get()
                .await()
            if (query.isEmpty) {
                Result.failure(Exception("Referral code '$cleanCode' not found. Please verify and try again."))
            } else {
                val referrerDoc = query.documents[0]
                val referrerUid = referrerDoc.id
                val referrerName = referrerDoc.getString("displayName") ?: "Cinemora Creator"
                if (referrerUid == current.uid) {
                    return Result.failure(Exception("You cannot redeem your own referral code."))
                }
                // Atomically increment BOTH referralCount and followersCount on creator document
                fs.collection("users").document(referrerUid)
                    .set(
                        mapOf(
                            "referralCount" to FieldValue.increment(1L),
                            "followersCount" to FieldValue.increment(1L)
                        ),
                        SetOptions.merge()
                    )
                    .await()

                // Record Follow document
                val followDocId = "${current.uid}_$referrerUid"
                fs.collection("follows").document(followDocId)
                    .set(Follow(followerId = current.uid, creatorId = referrerUid), SetOptions.merge())
                    .await()

                // Send notification to creator
                val notif = NotificationItem(
                    id = "n_" + UUID.randomUUID().toString().take(8),
                    userId = referrerUid,
                    title = "New Community Follower!",
                    message = "${current.displayName} joined using your invite code and followed your studio!",
                    type = NotificationType.NEW_FOLLOWER,
                    createdAt = System.currentTimeMillis()
                )
                fs.collection("notifications").document(notif.id).set(notif, SetOptions.merge()).await()

                // Update current user
                fs.collection("users").document(current.uid)
                    .set(
                        mapOf(
                            "referredBy" to referrerUid,
                            "followingCount" to FieldValue.increment(1L)
                        ),
                        SetOptions.merge()
                    )
                    .await()
                val updatedProfile = current.copy(
                    referredBy = referrerUid,
                    followingCount = current.followingCount + 1
                )
                _currentUser.value = updatedProfile
                saveProfileLocally(updatedProfile)
                Result.success(referrerName)
            }
        } catch (e: Exception) {
            Result.failure(Exception(e.message ?: "Failed to redeem code"))
        }
    }

    suspend fun deleteAccount(): Result<Unit> {
        val user = auth?.currentUser ?: return Result.failure(Exception("No active user session"))
        val uid = user.uid
        return try {
            // Anonymize personal details in Firestore for privacy and legal retention
            try {
                firestore?.collection("users")?.document(uid)?.set(
                    mapOf(
                        "displayName" to "Deleted Cineaste",
                        "email" to "",
                        "bio" to "",
                        "avatarUrl" to "",
                        "isDeleted" to true,
                        "deletedAt" to System.currentTimeMillis()
                    ),
                    SetOptions.merge()
                )?.await()
            } catch (_: Exception) {}

            // Delete Firebase Authentication record
            user.delete().await()

            // Wipe local session cache
            signOut()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateUserAge(age: Int): Result<Unit> {
        val current = _currentUser.value ?: return Result.failure(Exception("No active user"))
        val now = System.currentTimeMillis()
        val updated = current.copy(age = age, lastAgeUpdateTimestamp = now)
        _currentUser.value = updated
        saveProfileLocally(updated)
        try {
            firestore?.collection("users")?.document(current.uid)
                ?.set(mapOf("age" to age, "lastAgeUpdateTimestamp" to now), SetOptions.merge())?.await()
        } catch (_: Exception) {}
        return Result.success(Unit)
    }

    fun signOut() {
        profileListener?.remove()
        profileListener = null
        try {
            auth?.signOut()
        } catch (_: Exception) {}
        saveProfileLocally(null)
        _currentUser.value = null
    }
}
