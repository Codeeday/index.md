package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.billing.ProBillingUiState
import com.example.data.catalog.ConsistencyBadge
import com.example.data.catalog.RewardCategory
import com.example.data.catalog.RewardItem
import com.example.data.catalog.SecurityCatalog
import com.example.data.model.RedemptionRecord
import com.example.data.model.UserProfile
import com.example.ui.theme.AppThemeSpec

private enum class VaultSection(val label: String) {
    REWARDS("Discounts & Coupons"),
    THEMES("Themes"),
    BADGES("Badges"),
    CODES("My Codes")
}

@Composable
fun VaultScreen(
    profile: UserProfile,
    redemptions: List<RedemptionRecord>,
    billingState: ProBillingUiState,
    busyActionId: String?,
    onOpenProUpgrade: () -> Unit,
    onRedeemReward: (RewardItem) -> Unit,
    onApplyTheme: (String) -> Unit,
    onShareBadge: (ConsistencyBadge) -> Unit,
    onCopyCodeNotification: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var activeSection by remember { mutableStateOf(VaultSection.REWARDS) }

    val partnerRewards = remember {
        SecurityCatalog.rewards.filter { it.category != RewardCategory.THEME }
    }
    val themeRewards = remember {
        SecurityCatalog.rewards.filter { it.category == RewardCategory.THEME }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                VaultHeaderCard(
                    points = profile.points,
                    redemptionCount = redemptions.size,
                    badgeCount = profile.unlockedBadgeIds.size
                )
            }

            item {
                ProVaultBannerCard(
                    proUnlocked = profile.proUnlocked,
                    formattedPrice = billingState.formattedPrice,
                    onOpenProUpgrade = onOpenProUpgrade
                )
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(VaultSection.entries) { section ->
                        val label = if (section == VaultSection.CODES && redemptions.isNotEmpty()) {
                            "${section.label} (${redemptions.size})"
                        } else {
                            section.label
                        }
                        FilterChip(
                            selected = activeSection == section,
                            onClick = { activeSection = section },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.testTag("vault_tab_${section.name.lowercase()}")
                        )
                    }
                }
            }

            when (activeSection) {
                VaultSection.REWARDS -> {
                    items(partnerRewards, key = { it.id }) { reward ->
                        PartnerRewardCard(
                            reward = reward,
                            userPoints = profile.points,
                            streakFreezes = profile.streakFreezes,
                            isBusy = busyActionId == reward.id,
                            onRedeem = { onRedeemReward(reward) }
                        )
                    }
                }

                VaultSection.THEMES -> {
                    item {
                        ThemeCard(
                            spec = AppThemeSpec.OBSIDIAN_SENTINEL,
                            isUnlocked = true,
                            isActive = profile.activeThemeId == AppThemeSpec.OBSIDIAN_SENTINEL.id,
                            userPoints = profile.points,
                            isBusy = false,
                            onUnlockOrApply = { onApplyTheme(AppThemeSpec.OBSIDIAN_SENTINEL.id) }
                        )
                    }
                    items(themeRewards, key = { it.id }) { reward ->
                        val spec = reward.themeSpec ?: return@items
                        val isUnlocked = spec.id in profile.unlockedThemeIds
                        val isActive = profile.activeThemeId == spec.id
                        ThemeCard(
                            spec = spec,
                            isUnlocked = isUnlocked,
                            isActive = isActive,
                            userPoints = profile.points,
                            isBusy = busyActionId == reward.id,
                            onUnlockOrApply = {
                                if (isUnlocked) onApplyTheme(spec.id) else onRedeemReward(reward)
                            }
                        )
                    }
                }

                VaultSection.BADGES -> {
                    items(SecurityCatalog.badges, key = { it.id }) { badge ->
                        val earned = badge.id in profile.unlockedBadgeIds
                        BadgeCard(
                            badge = badge,
                            earned = earned,
                            onShare = { onShareBadge(badge) }
                        )
                    }
                }

                VaultSection.CODES -> {
                    if (redemptions.isEmpty()) {
                        item {
                            EmptyCodesCard()
                        }
                    } else {
                        items(redemptions, key = { it.id.ifBlank { it.promoCode } }) { record ->
                            RedeemedCodeCard(
                                record = record,
                                onCopy = {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    clipboard.setPrimaryClip(
                                        ClipData.newPlainText("ShieldPulse Promo Code", record.promoCode)
                                    )
                                    onCopyCodeNotification("Copied ${record.promoCode}")
                                }
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun VaultHeaderCard(
    points: Long,
    redemptionCount: Int,
    badgeCount: Int
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Image(
                painter = painterResource(id = R.drawable.img_rewards_vault_1796236330934),
                contentDescription = stringResource(R.string.cd_rewards_banner),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .matchParentSize()
                    .clip(MaterialTheme.shapes.large),
                alpha = 0.28f
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                                MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "REWARDS VAULT",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Text(
                    text = "$points pts available",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "$redemptionCount rewards claimed • $badgeCount/${SecurityCatalog.badges.size} consistency badges",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ProVaultBannerCard(
    proUnlocked: Boolean,
    formattedPrice: String?,
    onOpenProUpgrade: () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = if (proUnlocked) {
                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f)
            } else {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
            }
        ),
        border = BorderStroke(
            1.dp,
            if (proUnlocked) MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f)
            else MaterialTheme.colorScheme.tertiary.copy(alpha = 0.75f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.tertiaryContainer,
                shape = CircleShape,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.WorkspacePremium,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = if (proUnlocked) "ShieldPulse Pro Active" else "ShieldPulse Pro — Lifetime",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (proUnlocked) {
                        "All 4 themes, 3 shields, custom checkups & audit reports unlocked."
                    } else {
                        "Unlock all themes, 3 freeze shields, custom checkups, audit reports & Pro cards."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (proUnlocked) {
                OutlinedButton(
                    onClick = onOpenProUpgrade,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("vault_pro_banner_button")
                ) {
                    Text("Perks")
                }
            } else {
                Button(
                    onClick = onOpenProUpgrade,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("vault_pro_banner_button")
                ) {
                    Text(formattedPrice ?: "Go Pro")
                }
            }
        }
    }
}

@Composable
private fun PartnerRewardCard(
    reward: RewardItem,
    userPoints: Long,
    streakFreezes: Long,
    isBusy: Boolean,
    onRedeem: () -> Unit
) {
    val isFreezePerk = reward.category == RewardCategory.STREAK_PERK
    val freezeCapped = isFreezePerk && streakFreezes >= SecurityCatalog.MAX_STREAK_FREEZES
    val canAfford = userPoints >= reward.costPoints
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.dp,
            if (isFreezePerk) MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("reward_card_${reward.id}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (isFreezePerk) Icons.Filled.AcUnit else Icons.Filled.ConfirmationNumber,
                        contentDescription = null,
                        tint = if (isFreezePerk) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "${reward.partnerName} • ${reward.category.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Surface(
                    color = if (isFreezePerk) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = if (isFreezePerk) {
                            "$streakFreezes/${SecurityCatalog.MAX_STREAK_FREEZES} ARMED"
                        } else {
                            "${reward.costPoints} PTS"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isFreezePerk) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = reward.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = reward.subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Button(
                onClick = onRedeem,
                enabled = canAfford && !freezeCapped && !isBusy,
                shape = MaterialTheme.shapes.small,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("redeem_${reward.id}")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else if (freezeCapped) {
                    Text("Max ${SecurityCatalog.MAX_STREAK_FREEZES} Shields Armed")
                } else if (canAfford) {
                    Text(
                        if (isFreezePerk) "Arm Freeze Shield (${reward.costPoints} pts)"
                        else "Claim Code (${reward.costPoints} pts)"
                    )
                } else {
                    Text("Need ${reward.costPoints - userPoints} more pts")
                }
            }
        }
    }
}

@Composable
private fun ThemeCard(
    spec: AppThemeSpec,
    isUnlocked: Boolean,
    isActive: Boolean,
    userPoints: Long,
    isBusy: Boolean,
    onUnlockOrApply: () -> Unit
) {
    val canAfford = userPoints >= spec.costPoints
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (isActive) 2.dp else 1.dp,
            color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("theme_card_${spec.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Palette,
                        contentDescription = null,
                        tint = spec.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = spec.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = spec.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        spec.colorScheme.background,
                        spec.colorScheme.primary,
                        spec.colorScheme.secondary,
                        spec.colorScheme.tertiary
                    ).forEach { swatch ->
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(swatch)
                                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            when {
                isActive -> {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Active",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }

                isUnlocked -> {
                    OutlinedButton(
                        onClick = onUnlockOrApply,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("Apply")
                    }
                }

                else -> {
                    Button(
                        onClick = onUnlockOrApply,
                        enabled = canAfford && !isBusy,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.height(48.dp)
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Text("${spec.costPoints} pts")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BadgeCard(
    badge: ConsistencyBadge,
    earned: Boolean,
    onShare: () -> Unit
) {
    val icon: ImageVector = when (badge.iconKey) {
        "shield" -> Icons.Filled.Shield
        "flame" -> Icons.Filled.LocalFireDepartment
        "verified" -> Icons.Filled.VerifiedUser
        "diamond" -> Icons.Filled.Diamond
        "article" -> Icons.Filled.Newspaper
        "radar" -> Icons.Filled.Radar
        "lock" -> Icons.Filled.Lock
        "pro" -> Icons.Filled.WorkspacePremium
        else -> Icons.Filled.EmojiEvents
    }

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.dp,
            if (earned) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.8f)
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                color = if (earned) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                shape = CircleShape,
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (earned) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = badge.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (earned) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = "Badge earned",
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                Text(
                    text = badge.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = if (earned) "Unlocked" else "Goal: ${badge.requirementLabel}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (earned) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                )
            }

            if (earned) {
                IconButton(
                    onClick = onShare,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Share,
                        contentDescription = "Share ${badge.title} badge",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun RedeemedCodeCard(
    record: RedemptionRecord,
    onCopy: () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = record.partnerName.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                Text(
                    text = record.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = record.promoCode,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            IconButton(
                onClick = onCopy,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.ContentCopy,
                    contentDescription = "Copy promo code",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun EmptyCodesCard() {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.ConfirmationNumber,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(36.dp)
            )
            Text(
                text = "No Codes Claimed Yet",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Complete daily checkups and read briefings to earn points for security tool discounts and custom themes.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
