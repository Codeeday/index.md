package com.example.ui

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.data.DevicePostureSnapshot
import com.example.data.DeviceSecurityInspector
import com.example.data.catalog.SecurityCatalog
import com.example.data.model.CustomCheckup
import com.example.data.model.RankTier
import com.example.data.model.UserProfile
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

object ReportExporter {

    fun buildAuditReportText(
        profile: UserProfile,
        posture: DevicePostureSnapshot?,
        customCheckups: List<CustomCheckup>,
        todayKey: String
    ): String {
        val generatedAt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Calendar.getInstance().time)
        val tier = RankTier.forPoints(profile.lifetimePoints).label
        val completedToday = if (profile.lastCheckupDate == todayKey) {
            profile.completedCheckupIdsToday.toSet()
        } else {
            emptySet()
        }

        return buildString {
            appendLine("SHIELDPULSE SECURITY & PRIVACY AUDIT REPORT")
            appendLine("Generated: $generatedAt")
            appendLine("====================================================")
            appendLine("Member: ${profile.displayName} ${if (profile.proUnlocked) "[PRO]" else ""}")
            appendLine("Tier: $tier | Lifetime Points: ${profile.lifetimePoints} | Spendable: ${profile.points}")
            appendLine("Daily Streak: ${profile.streakDays} days | Freeze Shields: ${profile.streakFreezes}/${SecurityCatalog.MAX_STREAK_FREEZES}")
            appendLine("Total Checkups: ${profile.totalCheckupsCompleted} | Briefings Read: ${profile.totalArticlesRead}")
            appendLine()

            if (posture != null) {
                appendLine("DEVICE POSTURE SCAN (${posture.scanScore}/${posture.maxScore} SAFE @ ${posture.scannedAtLabel})")
                appendLine("OS Security Patch: ${posture.securityPatchLevel}")
                appendLine("App Cache Footprint: ${DeviceSecurityInspector.formatByteSize(posture.appCacheBytes)}")
                posture.findings.forEach { finding ->
                    val status = if (finding.passed) "PASS" else "REVIEW"
                    appendLine("- [$status] ${finding.label}: ${finding.detail}")
                }
                appendLine()
            }

            appendLine("DAILY AUDIT PROGRESS ($todayKey)")
            SecurityCatalog.dailyCheckups.forEach { item ->
                val mark = if (item.id in completedToday) "DONE" else "PENDING"
                appendLine("- [$mark] ${item.title} (${item.category.label})")
            }

            if (customCheckups.isNotEmpty()) {
                appendLine()
                appendLine("PERSONAL CUSTOM CHECKUPS")
                customCheckups.forEach { item ->
                    val mark = if (item.lastCompletedDate == todayKey) "DONE" else "PENDING"
                    appendLine("- [$mark] ${item.title} (${item.category})${if (item.note.isNotBlank()) " — ${item.note}" else ""}")
                }
            }

            appendLine()
            appendLine("UNLOCKED BADGES (${profile.unlockedBadgeIds.size}/${SecurityCatalog.badges.size})")
            val earnedTitles = SecurityCatalog.badges
                .filter { it.id in profile.unlockedBadgeIds }
                .joinToString(", ") { it.title }
                .ifBlank { "None yet" }
            appendLine(earnedTitles)
        }
    }

    fun exportAndShareReport(
        context: Context,
        profile: UserProfile,
        posture: DevicePostureSnapshot?,
        customCheckups: List<CustomCheckup>,
        todayKey: String
    ) {
        val reportText = buildAuditReportText(profile, posture, customCheckups, todayKey)
        val outDir = File(context.cacheDir, "reports").apply { mkdirs() }
        val file = File(outDir, "shieldpulse_audit_$todayKey.txt")
        file.writeText(reportText)

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "ShieldPulse Security Audit Report ($todayKey)")
            putExtra(Intent.EXTRA_TEXT, reportText)
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "Export Audit Report").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }
}
