package com.example.data

import android.content.Context
import com.example.R
import com.example.data.catalog.DailyCheckupItem
import com.example.data.catalog.RewardCategory
import com.example.data.catalog.RewardItem
import com.example.data.catalog.SecurityArticle
import com.example.data.catalog.SecurityCatalog
import com.example.data.model.CustomCheckup
import com.example.data.model.DailyCheckupLog
import com.example.data.model.LeaderboardEntry
import com.example.data.model.RankTier
import com.example.data.model.RedemptionRecord
import com.example.data.model.UserProfile
import com.example.ui.theme.AppThemeSpec
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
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
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.random.Random

data class CheckupOutcome(
    val alreadyCompleted: Boolean,
    val pointsEarned: Int,
    val sweepBonusAwarded: Boolean,
    val freezeConsumed: Boolean = false,
    val unlockedMilestones: List<com.example.data.catalog.StreakMilestone> = emptyList(),
    val newlyUnlockedBadges: List<String> = emptyList()
)

data class ArticleOutcome(
    val alreadyRead: Boolean,
    val pointsEarned: Int,
    val newlyUnlockedBadges: List<String>
)

data class QuizOutcome(
    val alreadyCompleted: Boolean,
    val pointsEarned: Int,
    val newlyUnlockedBadges: List<String>
)

class ShieldRepository(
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
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun todayDateKey(): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return fmt.format(Calendar.getInstance().time)
    }

    private fun yesterdayDateKey(): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
        return fmt.format(cal.time)
    }

    private fun computeInitials(name: String): String {
        val parts = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        val raw = when {
            parts.size >= 2 -> "${parts[0].first()}${parts[1].first()}"
            parts.size == 1 -> parts[0].take(2)
            else -> "SP"
        }
        return raw.uppercase(Locale.US).take(3).ifBlank { "SP" }
    }

    private fun evaluateBadges(
        existingBadges: List<String>,
        streakDays: Long,
        totalCheckups: Long,
        totalArticles: Long,
        lifetimePoints: Long,
        redemptionCount: Int,
        proUnlocked: Boolean
    ): Pair<List<String>, List<String>> {
        val newlyUnlocked = mutableListOf<String>()
        val combined = existingBadges.toMutableList()
        for (badge in SecurityCatalog.badges) {
            if (badge.id !in combined &&
                badge.isEarned(
                    streakDays,
                    totalCheckups,
                    totalArticles,
                    lifetimePoints,
                    redemptionCount,
                    proUnlocked
                )
            ) {
                combined.add(badge.id)
                newlyUnlocked.add(badge.id)
            }
        }
        return combined.take(30) to newlyUnlocked
    }

    suspend fun ensureProfileInitialized(user: FirebaseUser): Result<Unit> {
        val uid = user.uid
        val userPath = "users/$uid"
        return try {
            val currentUid = requireUserId()
            check(currentUid == uid) { "Signed-in user changed; refusing cross-user write." }

            val userRef = db.collection("users").document(uid)
            val userSnap = userRef.get().await()
            val safeName = (user.displayName ?: user.email?.substringBefore("@") ?: "Sentinel")
                .trim()
                .take(40)
                .ifBlank { "Sentinel" }

            if (!userSnap.exists()) {
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "displayName" to safeName,
                    "points" to 0L,
                    "lifetimePoints" to 0L,
                    "streakDays" to 0L,
                    "streakFreezes" to 0L,
                    "claimedMilestoneDays" to emptyList<String>(),
                    "lastCheckupDate" to "",
                    "activeThemeId" to "obsidian_sentinel",
                    "unlockedThemeIds" to listOf("obsidian_sentinel"),
                    "unlockedBadgeIds" to emptyList<String>(),
                    "completedCheckupIdsToday" to emptyList<String>(),
                    "readArticleIds" to emptyList<String>(),
                    "quizCompletedArticleIds" to emptyList<String>(),
                    "totalCheckupsCompleted" to 0L,
                    "totalArticlesRead" to 0L,
                    "proUnlocked" to false,
                    "proProductId" to "",
                    "rankCardStyleId" to "classic",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                val email = user.email?.trim()?.take(120)
                if (!email.isNullOrBlank()) {
                    payload["email"] = email
                }
                userRef.set(payload).await()
            }

            val lbRef = db.collection("leaderboard").document(uid)
            val lbSnap = lbRef.get().await()
            if (!lbSnap.exists()) {
                val existingProfile = userRef.get().await()
                    .toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                val pts = existingProfile?.lifetimePoints ?: 0L
                val lbPayload = mapOf(
                    "userId" to uid,
                    "displayName" to (existingProfile?.displayName ?: safeName).take(40),
                    "avatarInitials" to computeInitials(existingProfile?.displayName ?: safeName),
                    "lifetimePoints" to pts,
                    "streakDays" to (existingProfile?.streakDays ?: 0L),
                    "checkupsCompleted" to (existingProfile?.totalCheckupsCompleted ?: 0L),
                    "articlesRead" to (existingProfile?.totalArticlesRead ?: 0L),
                    "badgeCount" to (existingProfile?.unlockedBadgeIds?.size?.toLong() ?: 0L),
                    "rankTier" to RankTier.forPoints(pts).label,
                    "featuredBadgeId" to (existingProfile?.unlockedBadgeIds?.lastOrNull() ?: ""),
                    "publicVisible" to true,
                    "proSupporter" to (existingProfile?.proUnlocked ?: false),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                lbRef.set(lbPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, userPath)
            Result.failure(e)
        }
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user profile observation" }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(
                        UserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeRedemptions(userId: String): Flow<List<RedemptionRecord>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/redemptions"
        emitAll(
            db.collection("users").document(uid).collection("redemptions")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        RedemptionRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeCheckupLogs(userId: String): Flow<List<DailyCheckupLog>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/checkup_logs"
        emitAll(
            db.collection("users").document(uid).collection("checkup_logs")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        DailyCheckupLog::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.dateKey }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeCustomCheckups(userId: String): Flow<List<CustomCheckup>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/custom_checkups"
        emitAll(
            db.collection("users").document(uid).collection("custom_checkups")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CustomCheckup::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeLeaderboard(): Flow<List<LeaderboardEntry>> = flow {
        val uid = requireUserId()
        val path = "leaderboard"
        emitAll(
            db.collection("leaderboard")
                .whereEqualTo("publicVisible", true)
                .limit(100)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        LeaderboardEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<LeaderboardEntry> { it.lifetimePoints }
                            .thenByDescending { it.streakDays }
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun completeDailyCheckup(
        userId: String,
        item: DailyCheckupItem,
        redemptionCount: Int
    ): Result<CheckupOutcome> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val userRef = db.collection("users").document(uid)
            val profile = userRef.get().await()
                .toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: throw IllegalStateException("Profile not initialized yet")

            val today = todayDateKey()
            val yesterday = yesterdayDateKey()
            val currentCompleted = if (profile.lastCheckupDate == today) {
                profile.completedCheckupIdsToday
            } else {
                emptyList()
            }

            if (item.id in currentCompleted) {
                return Result.success(
                    CheckupOutcome(
                        alreadyCompleted = true,
                        pointsEarned = 0,
                        sweepBonusAwarded = false
                    )
                )
            }

            val updatedCompleted = (currentCompleted + item.id).distinct().take(20)
            val sweepCompleted = updatedCompleted.size >= SecurityCatalog.dailyCheckups.size
            val sweepBonus = if (sweepCompleted) SecurityCatalog.DAILY_SWEEP_BONUS_POINTS else 0

            val freezeEligible = profile.lastCheckupDate.isNotBlank() &&
                profile.lastCheckupDate != today &&
                profile.lastCheckupDate != yesterday &&
                profile.streakDays > 0L &&
                profile.streakFreezes > 0L

            val newStreak = when {
                profile.lastCheckupDate == today -> maxOf(1L, profile.streakDays)
                profile.lastCheckupDate == yesterday -> profile.streakDays + 1L
                freezeEligible -> profile.streakDays + 1L
                else -> 1L
            }
            val newFreezes = if (freezeEligible) {
                (profile.streakFreezes - 1L).coerceAtLeast(0L)
            } else {
                profile.streakFreezes.coerceIn(0L, SecurityCatalog.MAX_STREAK_FREEZES)
            }

            val newlyUnlockedMilestones = SecurityCatalog.streakMilestones.filter { milestone ->
                newStreak >= milestone.days && milestone.days.toString() !in profile.claimedMilestoneDays
            }
            val milestoneBonus = newlyUnlockedMilestones.sumOf { it.bonusPoints }
            val updatedMilestones = (profile.claimedMilestoneDays + newlyUnlockedMilestones.map { it.days.toString() })
                .distinct()
                .take(10)

            val totalEarned = item.points + sweepBonus + milestoneBonus
            val newPoints = profile.points + totalEarned
            val newLifetime = profile.lifetimePoints + totalEarned
            val newTotalCheckups = profile.totalCheckupsCompleted + 1L

            val (allBadges, newlyUnlocked) = evaluateBadges(
                existingBadges = profile.unlockedBadgeIds,
                streakDays = newStreak,
                totalCheckups = newTotalCheckups,
                totalArticles = profile.totalArticlesRead,
                lifetimePoints = newLifetime,
                redemptionCount = redemptionCount,
                proUnlocked = profile.proUnlocked
            )

            userRef.update(
                mapOf(
                    "points" to newPoints,
                    "lifetimePoints" to newLifetime,
                    "streakDays" to newStreak,
                    "streakFreezes" to newFreezes,
                    "claimedMilestoneDays" to updatedMilestones,
                    "lastCheckupDate" to today,
                    "completedCheckupIdsToday" to updatedCompleted,
                    "totalCheckupsCompleted" to newTotalCheckups,
                    "unlockedBadgeIds" to allBadges,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val logRef = userRef.collection("checkup_logs").document(today)
            val logSnap = logRef.get().await()
            if (logSnap.exists()) {
                val existingEarned = logSnap.getLong("pointsEarned") ?: 0L
                logRef.update(
                    mapOf(
                        "completedIds" to updatedCompleted,
                        "pointsEarned" to (existingEarned + totalEarned).coerceAtMost(5000L),
                        "allCompleted" to sweepCompleted,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                logRef.set(
                    mapOf(
                        "userId" to uid,
                        "dateKey" to today,
                        "completedIds" to updatedCompleted,
                        "pointsEarned" to totalEarned.toLong().coerceAtMost(5000L),
                        "allCompleted" to sweepCompleted,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            syncLeaderboard(
                uid = uid,
                displayName = profile.displayName,
                lifetimePoints = newLifetime,
                streakDays = newStreak,
                checkupsCompleted = newTotalCheckups,
                articlesRead = profile.totalArticlesRead,
                badgeIds = allBadges,
                proSupporter = profile.proUnlocked
            )

            Result.success(
                CheckupOutcome(
                    alreadyCompleted = false,
                    pointsEarned = totalEarned,
                    sweepBonusAwarded = sweepCompleted,
                    freezeConsumed = freezeEligible,
                    unlockedMilestones = newlyUnlockedMilestones,
                    newlyUnlockedBadges = newlyUnlocked
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun markArticleRead(
        userId: String,
        article: SecurityArticle,
        redemptionCount: Int
    ): Result<ArticleOutcome> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val userRef = db.collection("users").document(uid)
            val profile = userRef.get().await()
                .toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: throw IllegalStateException("Profile not initialized yet")

            if (article.id in profile.readArticleIds) {
                return Result.success(
                    ArticleOutcome(
                        alreadyRead = true,
                        pointsEarned = 0,
                        newlyUnlockedBadges = emptyList()
                    )
                )
            }

            val updatedReadIds = (profile.readArticleIds + article.id).takeLast(60)
            val newPoints = profile.points + article.bonusPoints
            val newLifetime = profile.lifetimePoints + article.bonusPoints
            val newTotalArticles = profile.totalArticlesRead + 1L

            val (allBadges, newlyUnlocked) = evaluateBadges(
                existingBadges = profile.unlockedBadgeIds,
                streakDays = profile.streakDays,
                totalCheckups = profile.totalCheckupsCompleted,
                totalArticles = newTotalArticles,
                lifetimePoints = newLifetime,
                redemptionCount = redemptionCount,
                proUnlocked = profile.proUnlocked
            )

            userRef.update(
                mapOf(
                    "points" to newPoints,
                    "lifetimePoints" to newLifetime,
                    "readArticleIds" to updatedReadIds,
                    "totalArticlesRead" to newTotalArticles,
                    "unlockedBadgeIds" to allBadges,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            syncLeaderboard(
                uid = uid,
                displayName = profile.displayName,
                lifetimePoints = newLifetime,
                streakDays = profile.streakDays,
                checkupsCompleted = profile.totalCheckupsCompleted,
                articlesRead = newTotalArticles,
                badgeIds = allBadges,
                proSupporter = profile.proUnlocked
            )

            Result.success(
                ArticleOutcome(
                    alreadyRead = false,
                    pointsEarned = article.bonusPoints,
                    newlyUnlockedBadges = newlyUnlocked
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun submitQuizAnswer(
        userId: String,
        articleId: String,
        bonusPoints: Int,
        redemptionCount: Int
    ): Result<QuizOutcome> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val userRef = db.collection("users").document(uid)
            val profile = userRef.get().await()
                .toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: throw IllegalStateException("Profile not initialized yet")

            if (articleId in profile.quizCompletedArticleIds) {
                return Result.success(
                    QuizOutcome(
                        alreadyCompleted = true,
                        pointsEarned = 0,
                        newlyUnlockedBadges = emptyList()
                    )
                )
            }

            val updatedQuizIds = (profile.quizCompletedArticleIds + articleId).takeLast(60)
            val newPoints = profile.points + bonusPoints
            val newLifetime = profile.lifetimePoints + bonusPoints

            val (allBadges, newlyUnlocked) = evaluateBadges(
                existingBadges = profile.unlockedBadgeIds,
                streakDays = profile.streakDays,
                totalCheckups = profile.totalCheckupsCompleted,
                totalArticles = profile.totalArticlesRead,
                lifetimePoints = newLifetime,
                redemptionCount = redemptionCount,
                proUnlocked = profile.proUnlocked
            )

            userRef.update(
                mapOf(
                    "points" to newPoints,
                    "lifetimePoints" to newLifetime,
                    "quizCompletedArticleIds" to updatedQuizIds,
                    "unlockedBadgeIds" to allBadges,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            syncLeaderboard(
                uid = uid,
                displayName = profile.displayName,
                lifetimePoints = newLifetime,
                streakDays = profile.streakDays,
                checkupsCompleted = profile.totalCheckupsCompleted,
                articlesRead = profile.totalArticlesRead,
                badgeIds = allBadges,
                proSupporter = profile.proUnlocked
            )

            Result.success(
                QuizOutcome(
                    alreadyCompleted = false,
                    pointsEarned = bonusPoints,
                    newlyUnlockedBadges = newlyUnlocked
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun redeemReward(
        userId: String,
        reward: RewardItem,
        currentRedemptionCount: Int
    ): Result<RedemptionRecord> {
        val docPath = "users/$userId/redemptions"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val userRef = db.collection("users").document(uid)
            val profile = userRef.get().await()
                .toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: throw IllegalStateException("Profile not initialized yet")

            val themeId = reward.themeSpec?.id
            if (reward.category == RewardCategory.THEME && themeId != null && themeId in profile.unlockedThemeIds) {
                userRef.update(
                    mapOf(
                        "activeThemeId" to themeId,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                return Result.success(
                    RedemptionRecord(
                        userId = uid,
                        rewardId = reward.id,
                        title = reward.title,
                        partnerName = reward.partnerName,
                        category = reward.category.name,
                        promoCode = "UNLOCKED",
                        pointsSpent = 0L
                    )
                )
            }

            if (reward.category == RewardCategory.STREAK_PERK && profile.streakFreezes >= SecurityCatalog.MAX_STREAK_FREEZES) {
                return Result.failure(
                    IllegalStateException("Maximum ${SecurityCatalog.MAX_STREAK_FREEZES} Streak Freeze Shields are already armed.")
                )
            }

            if (profile.points < reward.costPoints) {
                return Result.failure(
                    IllegalStateException("Need ${reward.costPoints - profile.points} more points to claim ${reward.title}.")
                )
            }

            val suffix = Random.nextInt(1000, 9999)
            val promoCode = when (reward.category) {
                RewardCategory.THEME -> "${reward.codePrefix}-ACTIVE"
                RewardCategory.STREAK_PERK -> "SHIELD-$suffix"
                else -> "SP-${reward.codePrefix}-$suffix"
            }

            val redemptionRef = userRef.collection("redemptions").document()
            val redemptionPayload = mapOf(
                "userId" to uid,
                "rewardId" to reward.id.take(64),
                "title" to reward.title.take(100),
                "partnerName" to reward.partnerName.take(60),
                "category" to reward.category.name,
                "promoCode" to promoCode.take(40),
                "pointsSpent" to reward.costPoints.toLong(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            redemptionRef.set(redemptionPayload).await()

            val newPoints = (profile.points - reward.costPoints).coerceAtLeast(0L)
            val newThemes = if (themeId != null && themeId !in profile.unlockedThemeIds) {
                (profile.unlockedThemeIds + themeId).take(10)
            } else {
                profile.unlockedThemeIds
            }
            val newActiveTheme = themeId ?: profile.activeThemeId
            val newFreezes = if (reward.category == RewardCategory.STREAK_PERK) {
                (profile.streakFreezes + 1L).coerceAtMost(SecurityCatalog.MAX_STREAK_FREEZES)
            } else {
                profile.streakFreezes.coerceIn(0L, SecurityCatalog.MAX_STREAK_FREEZES)
            }

            val (allBadges, _) = evaluateBadges(
                existingBadges = profile.unlockedBadgeIds,
                streakDays = profile.streakDays,
                totalCheckups = profile.totalCheckupsCompleted,
                totalArticles = profile.totalArticlesRead,
                lifetimePoints = profile.lifetimePoints,
                redemptionCount = currentRedemptionCount + 1,
                proUnlocked = profile.proUnlocked
            )

            userRef.update(
                mapOf(
                    "points" to newPoints,
                    "streakFreezes" to newFreezes,
                    "unlockedThemeIds" to newThemes,
                    "activeThemeId" to newActiveTheme,
                    "unlockedBadgeIds" to allBadges,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            syncLeaderboard(
                uid = uid,
                displayName = profile.displayName,
                lifetimePoints = profile.lifetimePoints,
                streakDays = profile.streakDays,
                checkupsCompleted = profile.totalCheckupsCompleted,
                articlesRead = profile.totalArticlesRead,
                badgeIds = allBadges,
                proSupporter = profile.proUnlocked
            )

            Result.success(
                RedemptionRecord(
                    id = redemptionRef.id,
                    userId = uid,
                    rewardId = reward.id,
                    title = reward.title,
                    partnerName = reward.partnerName,
                    category = reward.category.name,
                    promoCode = promoCode,
                    pointsSpent = reward.costPoints.toLong()
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun applyTheme(userId: String, themeId: String): Result<Unit> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val userRef = db.collection("users").document(uid)
            val profile = userRef.get().await()
                .toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalStateException("Profile missing"))

            if (themeId !in profile.unlockedThemeIds) {
                return Result.failure(IllegalStateException("Unlock this theme in the Vault first."))
            }

            userRef.update(
                mapOf(
                    "activeThemeId" to themeId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateLeaderboardSettings(
        userId: String,
        displayName: String,
        publicVisible: Boolean
    ): Result<Unit> {
        val docPath = "leaderboard/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val cleanName = displayName.trim().take(40).ifBlank { "Sentinel" }

            db.collection("users").document(uid).update(
                mapOf(
                    "displayName" to cleanName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val lbRef = db.collection("leaderboard").document(uid)
            val lbSnap = lbRef.get().await()
            if (lbSnap.exists()) {
                lbRef.update(
                    mapOf(
                        "displayName" to cleanName,
                        "avatarInitials" to computeInitials(cleanName),
                        "publicVisible" to publicVisible,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun activateProEntitlement(
        userId: String,
        productId: String,
        redemptionCount: Int
    ): Result<Unit> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val userRef = db.collection("users").document(uid)
            val profile = userRef.get().await()
                .toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: throw IllegalStateException("Profile not initialized yet")

            val allThemeIds = (profile.unlockedThemeIds + AppThemeSpec.entries.map { it.id })
                .distinct()
                .take(10)
            val maxFreezes = SecurityCatalog.MAX_STREAK_FREEZES
            val (allBadges, _) = evaluateBadges(
                existingBadges = profile.unlockedBadgeIds,
                streakDays = profile.streakDays,
                totalCheckups = profile.totalCheckupsCompleted,
                totalArticles = profile.totalArticlesRead,
                lifetimePoints = profile.lifetimePoints,
                redemptionCount = redemptionCount,
                proUnlocked = true
            )

            userRef.update(
                mapOf(
                    "proUnlocked" to true,
                    "proProductId" to productId.trim().take(64).ifBlank { "shieldpulse_pro_lifetime" },
                    "unlockedThemeIds" to allThemeIds,
                    "streakFreezes" to maxFreezes,
                    "unlockedBadgeIds" to allBadges,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            syncLeaderboard(
                uid = uid,
                displayName = profile.displayName,
                lifetimePoints = profile.lifetimePoints,
                streakDays = profile.streakDays,
                checkupsCompleted = profile.totalCheckupsCompleted,
                articlesRead = profile.totalArticlesRead,
                badgeIds = allBadges,
                proSupporter = true
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateRankCardStyle(userId: String, styleId: String): Result<Unit> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val allowedStyles = listOf("classic", "cyber_grid", "gold_apex")
            if (styleId !in allowedStyles) {
                return Result.failure(IllegalArgumentException("Unsupported rank card style"))
            }
            val userRef = db.collection("users").document(uid)
            val profile = userRef.get().await()
                .toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalStateException("Profile missing"))

            if (styleId != "classic" && !profile.proUnlocked) {
                return Result.failure(IllegalStateException("Upgrade to ShieldPulse Pro to save Pro rank card styles."))
            }

            userRef.update(
                mapOf(
                    "rankCardStyleId" to styleId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addCustomCheckup(
        userId: String,
        title: String,
        note: String,
        category: String
    ): Result<Unit> {
        val docPath = "users/$userId/custom_checkups"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val cleanTitle = title.trim().take(80)
            if (cleanTitle.isEmpty()) {
                return Result.failure(IllegalArgumentException("Enter a checkup title."))
            }
            val cleanNote = note.trim().take(200)
            val cleanCategory = category.trim().take(30).ifBlank { "Personal" }

            val userRef = db.collection("users").document(uid)
            val profile = userRef.get().await()
                .toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: throw IllegalStateException("Profile not initialized yet")

            if (!profile.proUnlocked) {
                return Result.failure(IllegalStateException("ShieldPulse Pro is required for custom personal checkups."))
            }

            val ref = userRef.collection("custom_checkups").document()
            ref.set(
                mapOf(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "note" to cleanNote,
                    "category" to cleanCategory,
                    "lastCompletedDate" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun completeCustomCheckup(
        userId: String,
        customCheckup: CustomCheckup,
        redemptionCount: Int
    ): Result<CheckupOutcome> {
        val docPath = "users/$userId/custom_checkups/${customCheckup.id}"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val userRef = db.collection("users").document(uid)
            val profile = userRef.get().await()
                .toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: throw IllegalStateException("Profile not initialized yet")

            if (!profile.proUnlocked) {
                return Result.failure(IllegalStateException("ShieldPulse Pro is required to claim custom checkups."))
            }

            val today = todayDateKey()
            if (customCheckup.lastCompletedDate == today) {
                return Result.success(
                    CheckupOutcome(
                        alreadyCompleted = true,
                        pointsEarned = 0,
                        sweepBonusAwarded = false
                    )
                )
            }

            val yesterday = yesterdayDateKey()
            val freezeEligible = profile.lastCheckupDate.isNotBlank() &&
                profile.lastCheckupDate != today &&
                profile.lastCheckupDate != yesterday &&
                profile.streakDays > 0L &&
                profile.streakFreezes > 0L

            val newStreak = when {
                profile.lastCheckupDate == today -> maxOf(1L, profile.streakDays)
                profile.lastCheckupDate == yesterday -> profile.streakDays + 1L
                freezeEligible -> profile.streakDays + 1L
                else -> 1L
            }
            val newFreezes = if (freezeEligible) {
                (profile.streakFreezes - 1L).coerceAtLeast(0L)
            } else {
                profile.streakFreezes.coerceIn(0L, SecurityCatalog.MAX_STREAK_FREEZES)
            }
            val keptCompletedToday = if (profile.lastCheckupDate == today) {
                profile.completedCheckupIdsToday
            } else {
                emptyList()
            }

            val newlyUnlockedMilestones = SecurityCatalog.streakMilestones.filter { milestone ->
                newStreak >= milestone.days && milestone.days.toString() !in profile.claimedMilestoneDays
            }
            val milestoneBonus = newlyUnlockedMilestones.sumOf { it.bonusPoints }
            val updatedMilestones = (profile.claimedMilestoneDays + newlyUnlockedMilestones.map { it.days.toString() })
                .distinct()
                .take(10)

            val totalEarned = SecurityCatalog.CUSTOM_CHECKUP_POINTS + milestoneBonus
            val newPoints = profile.points + totalEarned
            val newLifetime = profile.lifetimePoints + totalEarned
            val newTotalCheckups = profile.totalCheckupsCompleted + 1L

            val (allBadges, newlyUnlocked) = evaluateBadges(
                existingBadges = profile.unlockedBadgeIds,
                streakDays = newStreak,
                totalCheckups = newTotalCheckups,
                totalArticles = profile.totalArticlesRead,
                lifetimePoints = newLifetime,
                redemptionCount = redemptionCount,
                proUnlocked = profile.proUnlocked
            )

            userRef.collection("custom_checkups").document(customCheckup.id).update(
                mapOf(
                    "lastCompletedDate" to today,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            userRef.update(
                mapOf(
                    "points" to newPoints,
                    "lifetimePoints" to newLifetime,
                    "streakDays" to newStreak,
                    "streakFreezes" to newFreezes,
                    "claimedMilestoneDays" to updatedMilestones,
                    "lastCheckupDate" to today,
                    "completedCheckupIdsToday" to keptCompletedToday,
                    "totalCheckupsCompleted" to newTotalCheckups,
                    "unlockedBadgeIds" to allBadges,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            syncLeaderboard(
                uid = uid,
                displayName = profile.displayName,
                lifetimePoints = newLifetime,
                streakDays = newStreak,
                checkupsCompleted = newTotalCheckups,
                articlesRead = profile.totalArticlesRead,
                badgeIds = allBadges,
                proSupporter = profile.proUnlocked
            )

            Result.success(
                CheckupOutcome(
                    alreadyCompleted = false,
                    pointsEarned = totalEarned,
                    sweepBonusAwarded = false,
                    freezeConsumed = freezeEligible,
                    unlockedMilestones = newlyUnlockedMilestones,
                    newlyUnlockedBadges = newlyUnlocked
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCustomCheckup(userId: String, checkupId: String): Result<Unit> {
        val docPath = "users/$userId/custom_checkups/$checkupId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            db.collection("users").document(uid)
                .collection("custom_checkups").document(checkupId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    private suspend fun syncLeaderboard(
        uid: String,
        displayName: String,
        lifetimePoints: Long,
        streakDays: Long,
        checkupsCompleted: Long,
        articlesRead: Long,
        badgeIds: List<String>,
        proSupporter: Boolean
    ) {
        val lbRef = db.collection("leaderboard").document(uid)
        val safeName = displayName.trim().take(40).ifBlank { "Sentinel" }
        val rankTier = RankTier.forPoints(lifetimePoints).label
        val featuredBadge = badgeIds.lastOrNull() ?: ""
        val lbSnap = lbRef.get().await()
        if (lbSnap.exists()) {
            lbRef.update(
                mapOf(
                    "displayName" to safeName,
                    "avatarInitials" to computeInitials(safeName),
                    "lifetimePoints" to lifetimePoints,
                    "streakDays" to streakDays,
                    "checkupsCompleted" to checkupsCompleted,
                    "articlesRead" to articlesRead,
                    "badgeCount" to badgeIds.size.toLong(),
                    "rankTier" to rankTier,
                    "featuredBadgeId" to featuredBadge,
                    "proSupporter" to proSupporter,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            lbRef.set(
                mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "avatarInitials" to computeInitials(safeName),
                    "lifetimePoints" to lifetimePoints,
                    "streakDays" to streakDays,
                    "checkupsCompleted" to checkupsCompleted,
                    "articlesRead" to articlesRead,
                    "badgeCount" to badgeIds.size.toLong(),
                    "rankTier" to rankTier,
                    "featuredBadgeId" to featuredBadge,
                    "publicVisible" to true,
                    "proSupporter" to proSupporter,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }
}
