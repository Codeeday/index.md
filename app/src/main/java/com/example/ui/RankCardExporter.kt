package com.example.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.FileProvider
import com.example.data.catalog.SecurityCatalog
import com.example.data.model.RankTier
import com.example.data.model.UserProfile
import com.example.ui.theme.AppThemeSpec
import java.io.File
import java.io.FileOutputStream

object RankCardExporter {

    const val STYLE_CLASSIC = "classic"
    const val STYLE_CYBER_GRID = "cyber_grid"
    const val STYLE_GOLD_APEX = "gold_apex"

    fun createRankCardBitmap(
        profile: UserProfile,
        globalRank: Int?,
        themeSpec: AppThemeSpec,
        styleId: String = profile.rankCardStyleId
    ): Bitmap {
        val width = 1080
        val height = 560
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val effectiveStyle = if (profile.proUnlocked) styleId else STYLE_CLASSIC

        val bgColor = when (effectiveStyle) {
            STYLE_GOLD_APEX -> Color.rgb(18, 15, 10)
            STYLE_CYBER_GRID -> Color.rgb(6, 16, 28)
            else -> themeSpec.colorScheme.background.toArgb()
        }
        val surfaceColor = when (effectiveStyle) {
            STYLE_GOLD_APEX -> Color.rgb(34, 26, 14)
            STYLE_CYBER_GRID -> Color.rgb(12, 28, 46)
            else -> themeSpec.colorScheme.surface.toArgb()
        }
        val surfaceHighColor = when (effectiveStyle) {
            STYLE_GOLD_APEX -> Color.rgb(48, 37, 20)
            STYLE_CYBER_GRID -> Color.rgb(18, 40, 62)
            else -> themeSpec.colorScheme.surfaceVariant.toArgb()
        }
        val primaryColor = when (effectiveStyle) {
            STYLE_GOLD_APEX -> Color.rgb(251, 191, 36)
            STYLE_CYBER_GRID -> Color.rgb(34, 211, 238)
            else -> themeSpec.colorScheme.primary.toArgb()
        }
        val secondaryColor = when (effectiveStyle) {
            STYLE_GOLD_APEX -> Color.rgb(245, 158, 11)
            STYLE_CYBER_GRID -> Color.rgb(16, 185, 129)
            else -> themeSpec.colorScheme.secondary.toArgb()
        }
        val tertiaryColor = when (effectiveStyle) {
            STYLE_GOLD_APEX -> Color.rgb(253, 224, 71)
            else -> themeSpec.colorScheme.tertiary.toArgb()
        }
        val textColor = when (effectiveStyle) {
            STYLE_CLASSIC -> themeSpec.colorScheme.onSurface.toArgb()
            else -> Color.rgb(248, 250, 252)
        }
        val mutedTextColor = when (effectiveStyle) {
            STYLE_CLASSIC -> themeSpec.colorScheme.onSurfaceVariant.toArgb()
            else -> Color.rgb(148, 163, 184)
        }

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                bgColor, surfaceColor, Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(RectF(0f, 0f, width.toFloat(), height.toFloat()), 42f, 42f, bgPaint)

        // Optional Cyber Grid tactical overlay
        if (effectiveStyle == STYLE_CYBER_GRID) {
            val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = primaryColor
                alpha = 26
                strokeWidth = 1.5f
            }
            var gx = 54f
            while (gx < width) {
                canvas.drawLine(gx, 0f, gx, height.toFloat(), gridPaint)
                gx += 54f
            }
            var gy = 54f
            while (gy < height) {
                canvas.drawLine(0f, gy, width.toFloat(), gy, gridPaint)
                gy += 54f
            }
        }

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = if (effectiveStyle == STYLE_GOLD_APEX) 6f else 4f
            color = primaryColor
            alpha = if (effectiveStyle == STYLE_GOLD_APEX) 220 else 180
        }
        canvas.drawRoundRect(RectF(10f, 10f, width - 10f, height - 10f), 38f, 38f, borderPaint)

        // Decorative shield emblem on the right
        val shieldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primaryColor
            alpha = if (effectiveStyle == STYLE_GOLD_APEX) 48 else 32
        }
        val cx = 900f
        val cy = 220f
        val shieldPath = Path().apply {
            moveTo(cx, cy - 110f)
            lineTo(cx + 92f, cy - 66f)
            lineTo(cx + 80f, cy + 36f)
            lineTo(cx, cy + 115f)
            lineTo(cx - 80f, cy + 36f)
            lineTo(cx - 92f, cy - 66f)
            close()
        }
        canvas.drawPath(shieldPath, shieldPaint)

        val shieldStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 6f
            color = secondaryColor
            alpha = 200
        }
        canvas.drawPath(shieldPath, shieldStroke)

        val headerTitle = when (effectiveStyle) {
            STYLE_GOLD_APEX -> "SHIELDPULSE PRO • APEX CREST"
            STYLE_CYBER_GRID -> "SHIELDPULSE PRO • TACTICAL MATRIX"
            else -> "SHIELDPULSE SECURITY RANK"
        }
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primaryColor
            textSize = 26f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            letterSpacing = 0.14f
        }
        canvas.drawText(headerTitle, 64f, 84f, brandPaint)

        val rankLabel = if (globalRank != null && globalRank > 0) "#$globalRank GLOBAL" else "VERIFIED MEMBER"
        val tier = RankTier.forPoints(profile.lifetimePoints).label.uppercase()
        val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = surfaceHighColor
        }
        canvas.drawRoundRect(RectF(64f, 106f, 490f, 158f), 16f, 16f, pillPaint)
        val pillTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = tertiaryColor
            textSize = 24f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        canvas.drawText("$rankLabel • $tier TIER", 84f, 141f, pillTextPaint)

        if (profile.proUnlocked) {
            val proPillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = primaryColor
            }
            canvas.drawRoundRect(RectF(508f, 106f, 678f, 158f), 16f, 16f, proPillPaint)
            val proTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = bgColor
                textSize = 22f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            }
            canvas.drawText("PRO MEMBER", 528f, 140f, proTextPaint)
        }

        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            textSize = 56f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText(profile.displayName.take(22), 64f, 238f, namePaint)

        val pointsPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primaryColor
            textSize = 44f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        canvas.drawText("${profile.lifetimePoints} Lifetime Pts", 64f, 304f, pointsPaint)

        val tileY = 360f
        val tileH = 128f
        val tileW = 292f
        val gap = 38f
        val metrics = listOf(
            Triple("STREAK", "${profile.streakDays} Days", tertiaryColor),
            Triple("CHECKUPS", "${profile.totalCheckupsCompleted} Done", secondaryColor),
            Triple("BADGES", "${profile.unlockedBadgeIds.size}/${SecurityCatalog.badges.size}", primaryColor)
        )
        metrics.forEachIndexed { idx, (label, value, accent) ->
            val left = 64f + idx * (tileW + gap)
            canvas.drawRoundRect(RectF(left, tileY, left + tileW, tileY + tileH), 22f, 22f, pillPaint)

            val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = mutedTextColor
                textSize = 22f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            }
            val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accent
                textSize = 36f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            canvas.drawText(label, left + 24f, tileY + 48f, labelPaint)
            canvas.drawText(value, left + 24f, tileY + 98f, valPaint)
        }

        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedTextColor
            textSize = 22f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        canvas.drawText("Daily security checkups • Threat briefings • Verified defense habits", 64f, 526f, footerPaint)

        return bitmap
    }

    fun shareRankCardImage(
        context: Context,
        profile: UserProfile,
        globalRank: Int?,
        themeSpec: AppThemeSpec,
        styleId: String,
        summaryText: String
    ) {
        val bitmap = createRankCardBitmap(profile, globalRank, themeSpec, styleId)
        val outDir = File(context.cacheDir, "rank_cards").apply { mkdirs() }
        val outFile = File(outDir, "shieldpulse_rank_${System.currentTimeMillis()}.png")
        FileOutputStream(outFile).use { stream ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
        }
        bitmap.recycle()

        val uri: Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            outFile
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "My ShieldPulse Security Rank")
            putExtra(Intent.EXTRA_TEXT, summaryText)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "Share Rank Card").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }
}
