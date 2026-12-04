package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    val userId: String = "",
    val displayName: String = "Sentinel",
    val email: String? = null,
    val points: Long = 0L,
    val lifetimePoints: Long = 0L,
    val streakDays: Long = 0L,
    val streakFreezes: Long = 0L,
    val claimedMilestoneDays: List<String> = emptyList(),
    val lastCheckupDate: String = "",
    val activeThemeId: String = "obsidian_sentinel",
    val unlockedThemeIds: List<String> = listOf("obsidian_sentinel"),
    val unlockedBadgeIds: List<String> = emptyList(),
    val completedCheckupIdsToday: List<String> = emptyList(),
    val readArticleIds: List<String> = emptyList(),
    val quizCompletedArticleIds: List<String> = emptyList(),
    val totalCheckupsCompleted: Long = 0L,
    val totalArticlesRead: Long = 0L,
    val proUnlocked: Boolean = false,
    val proProductId: String = "",
    val rankCardStyleId: String = "classic",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CustomCheckup(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val note: String = "",
    val category: String = "Personal",
    val lastCompletedDate: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RedemptionRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val rewardId: String = "",
    val title: String = "",
    val partnerName: String = "",
    val category: String = "DISCOUNT",
    val promoCode: String = "",
    val pointsSpent: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DailyCheckupLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dateKey: String = "",
    val completedIds: List<String> = emptyList(),
    val pointsEarned: Long = 0L,
    val allCompleted: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LeaderboardEntry(
    val userId: String = "",
    val displayName: String = "Sentinel",
    val avatarInitials: String = "SP",
    val lifetimePoints: Long = 0L,
    val streakDays: Long = 0L,
    val checkupsCompleted: Long = 0L,
    val articlesRead: Long = 0L,
    val badgeCount: Long = 0L,
    val rankTier: String = "Sentinel",
    val featuredBadgeId: String = "",
    val publicVisible: Boolean = true,
    val proSupporter: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class RankTier(val label: String, val minPoints: Long) {
    SENTINEL("Sentinel", 0L),
    GUARDIAN("Guardian", 200L),
    VANGUARD("Vanguard", 500L),
    CIPHER("Cipher", 1000L),
    APEX("Apex", 2000L);

    companion object {
        fun forPoints(points: Long): RankTier {
            return entries.lastOrNull { points >= it.minPoints } ?: SENTINEL
        }

        fun nextTier(points: Long): RankTier? {
            return entries.firstOrNull { points < it.minPoints }
        }
    }
}
