package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.DevicePostureSnapshot
import com.example.data.NewsFetchResult
import com.example.data.SecurityNewsRepository
import com.example.data.ShieldRepository
import com.example.data.catalog.ConsistencyBadge
import com.example.data.catalog.DailyCheckupItem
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
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class NewsUiState(
    val isLoading: Boolean = true,
    val articles: List<SecurityArticle> = emptyList(),
    val isLiveFeedActive: Boolean = false
)

class ShieldViewModel(
    private val repository: ShieldRepository,
    private val newsRepository: SecurityNewsRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastEvents: SharedFlow<String> = _toastEvents.asSharedFlow()

    private val _devicePosture = MutableStateFlow<DevicePostureSnapshot?>(null)
    val devicePosture: StateFlow<DevicePostureSnapshot?> = _devicePosture.asStateFlow()

    private val _newsState = MutableStateFlow(NewsUiState())
    val newsState: StateFlow<NewsUiState> = _newsState.asStateFlow()

    private val _selectedArticle = MutableStateFlow<SecurityArticle?>(null)
    val selectedArticle: StateFlow<SecurityArticle?> = _selectedArticle.asStateFlow()

    private val _busyActionId = MutableStateFlow<String?>(null)
    val busyActionId: StateFlow<String?> = _busyActionId.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _activeTipIndex = MutableStateFlow(
        Calendar.getInstance().get(Calendar.DAY_OF_YEAR) % SecurityCatalog.securityTips.size
    )
    val activeTipIndex: StateFlow<Int> = _activeTipIndex.asStateFlow()

    val profileState: StateFlow<UiState<UserProfile>> = repository.observeUserProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile>> { profile ->
            UiState.Success(profile ?: UserProfile(userId = currentUserId))
        }
        .catch { error ->
            emit(toErrorState("profile", error))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val redemptionsState: StateFlow<UiState<List<RedemptionRecord>>> =
        repository.observeRedemptions(currentUserId)
            .map<List<RedemptionRecord>, UiState<List<RedemptionRecord>>> { UiState.Success(it) }
            .catch { error ->
                emit(toErrorState("redemptions", error))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val checkupLogsState: StateFlow<UiState<List<DailyCheckupLog>>> =
        repository.observeCheckupLogs(currentUserId)
            .map<List<DailyCheckupLog>, UiState<List<DailyCheckupLog>>> { UiState.Success(it) }
            .catch { error ->
                emit(toErrorState("checkup logs", error))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val leaderboardState: StateFlow<UiState<List<LeaderboardEntry>>> =
        repository.observeLeaderboard()
            .map<List<LeaderboardEntry>, UiState<List<LeaderboardEntry>>> { UiState.Success(it) }
            .catch { error ->
                emit(toErrorState("leaderboard", error))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val customCheckupsState: StateFlow<UiState<List<CustomCheckup>>> =
        repository.observeCustomCheckups(currentUserId)
            .map<List<CustomCheckup>, UiState<List<CustomCheckup>>> { UiState.Success(it) }
            .catch { error ->
                emit(toErrorState("custom checkups", error))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    init {
        refreshNews()
    }

    fun ensureUserInitialized(user: FirebaseUser) {
        viewModelScope.launch {
            repository.ensureProfileInitialized(user).onFailure { err ->
                _toastEvents.tryEmit(err.localizedMessage ?: "Failed to sync account profile")
            }
        }
    }

    fun updateDevicePosture(snapshot: DevicePostureSnapshot) {
        _devicePosture.value = snapshot
    }

    fun triggerSecurityScan(
        inspectAction: () -> DevicePostureSnapshot,
        onComplete: (DevicePostureSnapshot) -> Unit = {}
    ) {
        if (_isScanning.value) return
        viewModelScope.launch {
            _isScanning.value = true
            kotlinx.coroutines.delay(450L)
            val snapshot = inspectAction()
            _devicePosture.value = snapshot
            _isScanning.value = false
            onComplete(snapshot)
            _toastEvents.tryEmit("Security scan complete: ${snapshot.scanScore}/${snapshot.maxScore} checks safe")
        }
    }

    fun recordCacheCleared(freedBytes: Long, updatedSnapshot: DevicePostureSnapshot, formattedSize: String) {
        _devicePosture.value = updatedSnapshot
        if (freedBytes > 0L) {
            _toastEvents.tryEmit("Cleared $formattedSize of app cache")
        } else {
            _toastEvents.tryEmit("App cache is already clean. Tap System Storage for OS caches.")
        }
    }

    fun cycleNextTip() {
        val count = SecurityCatalog.securityTips.size
        if (count > 0) {
            _activeTipIndex.value = (_activeTipIndex.value + 1) % count
        }
    }

    fun refreshNews() {
        viewModelScope.launch {
            _newsState.value = _newsState.value.copy(isLoading = true)
            val result: NewsFetchResult = newsRepository.fetchArticles()
            _newsState.value = NewsUiState(
                isLoading = false,
                articles = result.articles,
                isLiveFeedActive = result.isLiveFeedActive
            )
        }
    }

    fun openArticle(article: SecurityArticle) {
        _selectedArticle.value = article
    }

    fun closeArticle() {
        _selectedArticle.value = null
    }

    fun todayDateKey(): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Calendar.getInstance().time)
    }

    fun completeCheckup(item: DailyCheckupItem) {
        val currentRedemptions = (redemptionsState.value as? UiState.Success)?.data?.size ?: 0
        viewModelScope.launch {
            _busyActionId.value = item.id
            repository.completeDailyCheckup(currentUserId, item, currentRedemptions)
                .onSuccess { outcome ->
                    if (outcome.alreadyCompleted) {
                        _toastEvents.tryEmit("Already completed today.")
                    } else {
                        val badgeSuffix = if (outcome.newlyUnlockedBadges.isNotEmpty()) {
                            val firstBadgeTitle = SecurityCatalog.badges
                                .firstOrNull { it.id == outcome.newlyUnlockedBadges.first() }?.title
                            " • Badge: ${firstBadgeTitle ?: "Unlocked"}!"
                        } else {
                            ""
                        }
                        val sweepSuffix = if (outcome.sweepBonusAwarded) {
                            " (+${SecurityCatalog.DAILY_SWEEP_BONUS_POINTS} sweep bonus!)"
                        } else {
                            ""
                        }
                        val freezeSuffix = if (outcome.freezeConsumed) {
                            " • Freeze Shield saved your streak!"
                        } else {
                            ""
                        }
                        val milestoneSuffix = if (outcome.unlockedMilestones.isNotEmpty()) {
                            val m = outcome.unlockedMilestones.first()
                            " • ${m.title} (+${m.bonusPoints} pts)"
                        } else {
                            ""
                        }
                        _toastEvents.tryEmit(
                            "+${outcome.pointsEarned} pts earned$sweepSuffix$milestoneSuffix$freezeSuffix$badgeSuffix"
                        )
                    }
                }
                .onFailure { err ->
                    _toastEvents.tryEmit(err.localizedMessage ?: "Could not save checkup")
                }
            _busyActionId.value = null
        }
    }

    fun claimArticlePoints(article: SecurityArticle) {
        val currentRedemptions = (redemptionsState.value as? UiState.Success)?.data?.size ?: 0
        viewModelScope.launch {
            _busyActionId.value = article.id
            repository.markArticleRead(currentUserId, article, currentRedemptions)
                .onSuccess { outcome ->
                    if (outcome.alreadyRead) {
                        _toastEvents.tryEmit("Briefing already credited.")
                    } else {
                        val badgeNote = if (outcome.newlyUnlockedBadges.isNotEmpty()) {
                            " • New Badge Unlocked!"
                        } else {
                            ""
                        }
                        _toastEvents.tryEmit("+${outcome.pointsEarned} bonus pts for reading briefing$badgeNote")
                    }
                }
                .onFailure { err ->
                    _toastEvents.tryEmit(err.localizedMessage ?: "Could not credit article points")
                }
            _busyActionId.value = null
        }
    }

    fun submitArticleQuiz(article: SecurityArticle, bonusPoints: Int) {
        val currentRedemptions = (redemptionsState.value as? UiState.Success)?.data?.size ?: 0
        viewModelScope.launch {
            val actionKey = "quiz_${article.id}"
            _busyActionId.value = actionKey
            repository.submitQuizAnswer(currentUserId, article.id, bonusPoints, currentRedemptions)
                .onSuccess { outcome ->
                    if (outcome.alreadyCompleted) {
                        _toastEvents.tryEmit("Quiz bonus already claimed for this briefing.")
                    } else {
                        val badgeNote = if (outcome.newlyUnlockedBadges.isNotEmpty()) {
                            " • New Badge Unlocked!"
                        } else {
                            ""
                        }
                        _toastEvents.tryEmit("+${outcome.pointsEarned} quiz mastery pts awarded$badgeNote")
                    }
                }
                .onFailure { err ->
                    _toastEvents.tryEmit(err.localizedMessage ?: "Could not credit quiz points")
                }
            _busyActionId.value = null
        }
    }

    fun redeemReward(reward: RewardItem) {
        val currentRedemptions = (redemptionsState.value as? UiState.Success)?.data?.size ?: 0
        viewModelScope.launch {
            _busyActionId.value = reward.id
            repository.redeemReward(currentUserId, reward, currentRedemptions)
                .onSuccess { record ->
                    if (record.pointsSpent == 0L) {
                        _toastEvents.tryEmit("Applied ${reward.title}")
                    } else if (record.category == "STREAK_PERK") {
                        _toastEvents.tryEmit("Streak Freeze Shield armed! Protected against missed days.")
                    } else {
                        _toastEvents.tryEmit("Unlocked ${reward.title} (${record.promoCode})")
                    }
                }
                .onFailure { err ->
                    _toastEvents.tryEmit(err.localizedMessage ?: "Redemption failed")
                }
            _busyActionId.value = null
        }
    }

    fun applyTheme(themeId: String) {
        viewModelScope.launch {
            repository.applyTheme(currentUserId, themeId)
                .onSuccess {
                    _toastEvents.tryEmit("Theme applied")
                }
                .onFailure { err ->
                    _toastEvents.tryEmit(err.localizedMessage ?: "Failed to switch theme")
                }
        }
    }

    fun updatePublicProfile(displayName: String, publicVisible: Boolean) {
        viewModelScope.launch {
            repository.updateLeaderboardSettings(currentUserId, displayName, publicVisible)
                .onSuccess {
                    _toastEvents.tryEmit("Ranking profile updated")
                }
                .onFailure { err ->
                    _toastEvents.tryEmit(err.localizedMessage ?: "Failed to update ranking profile")
                }
        }
    }

    fun emitUserMessage(message: String) {
        if (message.isNotBlank()) {
            _toastEvents.tryEmit(message)
        }
    }

    fun activateProPurchase(productId: String) {
        val currentProfile = (profileState.value as? UiState.Success)?.data
        val alreadySynced = currentProfile != null &&
            currentProfile.proUnlocked &&
            AppThemeSpec.entries.all { it.id in currentProfile.unlockedThemeIds } &&
            "pro_supporter" in currentProfile.unlockedBadgeIds
        if (alreadySynced) return

        val currentRedemptions = (redemptionsState.value as? UiState.Success)?.data?.size ?: 0
        viewModelScope.launch {
            repository.activateProEntitlement(currentUserId, productId, currentRedemptions)
                .onSuccess {
                    _toastEvents.tryEmit("ShieldPulse Pro activated! All themes, 3 shields & Pro tools unlocked.")
                }
                .onFailure { err ->
                    _toastEvents.tryEmit(err.localizedMessage ?: "Could not sync Pro entitlement")
                }
        }
    }

    fun selectRankCardStyle(styleId: String) {
        viewModelScope.launch {
            repository.updateRankCardStyle(currentUserId, styleId)
                .onFailure { err ->
                    _toastEvents.tryEmit(err.localizedMessage ?: "Could not update rank card style")
                }
        }
    }

    fun addCustomCheckup(title: String, note: String, category: String) {
        viewModelScope.launch {
            _busyActionId.value = "add_custom_checkup"
            repository.addCustomCheckup(currentUserId, title, note, category)
                .onSuccess {
                    _toastEvents.tryEmit("Personal checkup added")
                }
                .onFailure { err ->
                    _toastEvents.tryEmit(err.localizedMessage ?: "Could not add personal checkup")
                }
            _busyActionId.value = null
        }
    }

    fun completeCustomCheckup(item: CustomCheckup) {
        val currentRedemptions = (redemptionsState.value as? UiState.Success)?.data?.size ?: 0
        viewModelScope.launch {
            _busyActionId.value = "custom_${item.id}"
            repository.completeCustomCheckup(currentUserId, item, currentRedemptions)
                .onSuccess { outcome ->
                    if (outcome.alreadyCompleted) {
                        _toastEvents.tryEmit("Already verified today.")
                    } else {
                        val badgeSuffix = if (outcome.newlyUnlockedBadges.isNotEmpty()) " • Badge Unlocked!" else ""
                        _toastEvents.tryEmit("+${outcome.pointsEarned} pts earned for ${item.title}$badgeSuffix")
                    }
                }
                .onFailure { err ->
                    _toastEvents.tryEmit(err.localizedMessage ?: "Could not complete personal checkup")
                }
            _busyActionId.value = null
        }
    }

    fun deleteCustomCheckup(checkupId: String) {
        viewModelScope.launch {
            repository.deleteCustomCheckup(currentUserId, checkupId)
                .onSuccess {
                    _toastEvents.tryEmit("Personal checkup removed")
                }
                .onFailure { err ->
                    _toastEvents.tryEmit(err.localizedMessage ?: "Could not delete checkup")
                }
        }
    }

    fun buildProgressShareText(profile: UserProfile, globalRank: Int?): String {
        val tier = RankTier.forPoints(profile.lifetimePoints).label
        val rankLine = if (globalRank != null && globalRank > 0) {
            "Global Rank: #$globalRank ($tier Tier)"
        } else {
            "Rank Tier: $tier"
        }
        return buildString {
            append("ShieldPulse Security Report — ${profile.displayName}\n")
            append("$rankLine\n")
            append("Lifetime Security Points: ${profile.lifetimePoints} pts\n")
            append("Daily Checkup Streak: ${profile.streakDays} days\n")
            append("Checkups Completed: ${profile.totalCheckupsCompleted} | Briefings Read: ${profile.totalArticlesRead}\n")
            append("Badges Earned: ${profile.unlockedBadgeIds.size}/${SecurityCatalog.badges.size}\n")
            append("Building daily digital security & privacy habits with ShieldPulse!")
        }
    }

    fun buildBadgeShareText(badge: ConsistencyBadge, profile: UserProfile): String {
        return "I just unlocked the \"${badge.title}\" badge on ShieldPulse! " +
            "${badge.description} (${profile.streakDays}-day streak • ${profile.lifetimePoints} security pts)"
    }

    private fun <T> toErrorState(label: String, error: Throwable): UiState<T> {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing $label", rootError)
        return UiState.Error(rootError.localizedMessage ?: "Failed to load $label")
    }

    private companion object {
        const val TAG = "ShieldVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
