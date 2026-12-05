package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Centralized Foundation Design System Tokens for NeuroReset 21.
 * Follows an OLED 60-30-10 dark color hierarchy, 8dp spacing grid,
 * consistent corner radii, and accessible Material 3 typography scales.
 */
object NeuroResetTokens {

    object Colors {
        // 60% Primary OLED Canvas
        val Background = Color(0xFF0A0D14)

        // 30% Subtle Surfaces & Hairline Borders
        val PrimarySurface = Color(0xFF131A27)
        val ElevatedSurface = Color(0xFF1A2436)
        val SubtleBorder = Color(0xFF233047)

        // Text Hierarchy
        val PrimaryText = Color(0xFFE2E8F0)
        val SecondaryText = Color(0xFF94A3B8)
        val MutedText = Color(0xFF64748B)

        // 10% Restrained Accents & Status Tokens
        val PrimaryAccent = Color(0xFFF59E0B)
        val PrimaryAccentSubtle = Color(0xFF261C0B)
        val RoutineFollowed = Color(0xFF10B981)
        val RoutineFollowedSubtle = Color(0xFF0B261E)
        val RoutineAdjustment = Color(0xFFF59E0B)
        val RoutineAdjustmentSubtle = Color(0xFF261C0B)
        val Error = Color(0xFFE57373)
    }

    object Spacing {
        val ExtraSmall = 4.dp
        val Compact = 8.dp
        val Medium = 12.dp
        val Standard = 16.dp
        val Section = 24.dp
        val MajorSection = 32.dp
        val ScreenMargin = 16.dp
        val MinTouchTarget = 48.dp
    }

    object Shapes {
        val HeroSurface = RoundedCornerShape(20.dp)
        val StandardCard = RoundedCornerShape(16.dp)
        val Button = RoundedCornerShape(12.dp)
        val CompactTile = RoundedCornerShape(12.dp)
        val Pill = RoundedCornerShape(999.dp)
    }

    object TypographyScale {
        val MainDayHeading = TextStyle(
            fontFamily = SpaceGroteskFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 28.sp,
            lineHeight = 34.sp,
            letterSpacing = (-0.3).sp
        )

        val SectionHeading = TextStyle(
            fontFamily = SpaceGroteskFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 18.sp,
            lineHeight = 24.sp
        )

        val CardTitle = TextStyle(
            fontFamily = PlusJakartaSansFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 16.sp,
            lineHeight = 22.sp
        )

        val Body = TextStyle(
            fontFamily = PlusJakartaSansFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 14.sp,
            lineHeight = 20.sp
        )

        val ButtonLabel = TextStyle(
            fontFamily = PlusJakartaSansFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            lineHeight = 20.sp
        )

        val SupportingLabel = TextStyle(
            fontFamily = PlusJakartaSansFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            lineHeight = 16.sp
        )

        val StatValue = TextStyle(
            fontFamily = SpaceGroteskFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 22.sp,
            lineHeight = 28.sp
        )
    }
}
