package com.fuitepulse.android.ui

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Biotech
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.GppBad
import androidx.compose.material.icons.rounded.HistoryEdu
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.fuitepulse.android.data.BreachItem
import com.fuitepulse.android.data.BreachSeverity
import com.fuitepulse.android.data.SourceCategory
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun severityColor(severity: BreachSeverity): Color = when (severity) {
    BreachSeverity.CRITICAL -> PillColors.Coral
    BreachSeverity.HIGH -> PillColors.Amber
    BreachSeverity.MEDIUM -> PillColors.Cyan
    BreachSeverity.INFO -> PillColors.Violet
}

fun severityBgColor(severity: BreachSeverity): Color = when (severity) {
    BreachSeverity.CRITICAL -> PillColors.CoralDim
    BreachSeverity.HIGH -> PillColors.AmberDim
    BreachSeverity.MEDIUM -> PillColors.CyanDim
    BreachSeverity.INFO -> PillColors.VioletDim
}

fun categoryAccent(category: SourceCategory): Color = when (category) {
    SourceCategory.VERIFIED_BREACHES -> PillColors.Coral
    SourceCategory.FRANCE -> PillColors.Cyan
    SourceCategory.RANSOMWARE -> Color(0xFFF97316)
    SourceCategory.OFFICIAL -> PillColors.Emerald
    SourceCategory.THREAT_INTEL -> Color(0xFF34D399)
    SourceCategory.PRESS -> PillColors.Violet
    SourceCategory.HISTORY -> PillColors.Amber
}

fun categoryIcon(category: SourceCategory): ImageVector = when (category) {
    SourceCategory.VERIFIED_BREACHES -> Icons.Rounded.GppBad
    SourceCategory.FRANCE -> Icons.Rounded.Shield
    SourceCategory.RANSOMWARE -> Icons.Rounded.BugReport
    SourceCategory.OFFICIAL -> Icons.Rounded.Security
    SourceCategory.THREAT_INTEL -> Icons.Rounded.Biotech
    SourceCategory.PRESS -> Icons.Rounded.Public
    SourceCategory.HISTORY -> Icons.Rounded.HistoryEdu
}

fun formatFullDateFr(timestampMillis: Long): String {
    if (timestampMillis <= 0L) return "Date inconnue"
    val sdf = SimpleDateFormat("d MMMM yyyy", Locale.FRENCH)
    sdf.timeZone = java.util.TimeZone.getTimeZone("UTC")
    return sdf.format(Date(timestampMillis))
}

fun formatShortDateFr(timestampMillis: Long): String {
    if (timestampMillis <= 0L) return "—"
    val sdf = SimpleDateFormat("dd MMM yyyy", Locale.FRENCH)
    sdf.timeZone = java.util.TimeZone.getTimeZone("UTC")
    return sdf.format(Date(timestampMillis))
}

fun formatRelativeTimeFr(timestampMillis: Long): String {
    if (timestampMillis <= 0L) return "Récent"
    val diffSec = ((System.currentTimeMillis() - timestampMillis) / 1000L).coerceAtLeast(0L)
    return when {
        diffSec < 60 -> "À l'instant"
        diffSec < 3600 -> "Il y a ${diffSec / 60} min"
        diffSec < 86400 -> "Il y a ${diffSec / 3600} h"
        diffSec < 172800 -> "Hier"
        diffSec < 604800 -> "Il y a ${diffSec / 86400} j"
        else -> formatShortDateFr(timestampMillis)
    }
}

fun formatAffectedCount(count: Long): String = when {
    count >= 1_000_000_000L -> String.format(Locale.FRENCH, "%.1f Md comptes", count / 1_000_000_000.0)
    count >= 1_000_000L -> String.format(Locale.FRENCH, "%.1f M comptes", count / 1_000_000.0)
    count >= 1_000L -> String.format(Locale.FRENCH, "%d K comptes", count / 1_000L)
    else -> "$count comptes"
}

@Composable
fun PulsingLiveDot(color: Color = PillColors.Emerald) {
    val transition = rememberInfiniteTransition(label = "liveDot")
    val scale by transition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.45f,
        animationSpec = infiniteRepeatable(
            animation = tween(950, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dotScale"
    )
    val alpha by transition.animateFloat(
        initialValue = 0.9f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(950, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dotAlpha"
    )

    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(14.dp)) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .scale(scale)
                .alpha(alpha)
                .clip(CircleShape)
                .background(color)
        )
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color)
        )
    }
}

@Composable
fun PillTag(
    text: String,
    containerColor: Color,
    contentColor: Color,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = containerColor,
        border = BorderStroke(1.dp, contentColor.copy(alpha = 0.28f))
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(13.dp)
                )
            }
            Text(
                text = text,
                color = contentColor,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PillBreachCard(
    item: BreachItem,
    resolvedOgImage: String?,
    watchlistMatch: String?,
    onNeedOgImage: () -> Unit,
    onNeedTranslation: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    LaunchedEffect(item.id, item.needsTranslation) {
        if (item.imageUrl == null && resolvedOgImage == null) {
            onNeedOgImage()
        }
        if (item.needsTranslation && !item.isTranslated) {
            onNeedTranslation()
        }
    }

    val effectiveImageUrl = item.imageUrl ?: resolvedOgImage
    val sevColor = severityColor(item.severity)
    val cardBorder = if (watchlistMatch != null) {
        PillColors.Violet.copy(alpha = 0.8f)
    } else {
        PillColors.BorderSoft
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(36.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(36.dp),
        color = PillColors.SurfaceCard,
        border = BorderStroke(if (watchlistMatch != null) 1.5.dp else 1.dp, cardBorder)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // === VISUEL PILULE (TOUJOURS PRÉSENT AVEC L'INFORMATION) ===
            BreachVisualBanner(
                item = item,
                effectiveImageUrl = effectiveImageUrl,
                watchlistMatch = watchlistMatch
            )

            // === INFORMATIONS PRINCIPALES ===
            Column(
                modifier = Modifier.padding(horizontal = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = PillColors.TextPrimary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = item.summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = PillColors.TextSecondary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )

                // Pilules de métadonnées (volume + types de données exposées)
                if (item.affectedCount != null || item.dataClasses.isNotEmpty() || item.countryOrTag != null) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        item.affectedCount?.let { count ->
                            PillTag(
                                text = formatAffectedCount(count),
                                containerColor = PillColors.CoralDim,
                                contentColor = PillColors.Coral,
                                icon = Icons.Rounded.People
                            )
                        }
                        item.countryOrTag?.let { tag ->
                            PillTag(
                                text = tag,
                                containerColor = PillColors.SurfacePill,
                                contentColor = PillColors.Cyan
                            )
                        }
                        item.dataClasses.take(4).forEach { dataClass ->
                            PillTag(
                                text = dataClass,
                                containerColor = PillColors.SurfaceElevated,
                                contentColor = PillColors.TextPrimary
                            )
                        }
                        if (item.dataClasses.size > 4) {
                            PillTag(
                                text = "+${item.dataClasses.size - 4}",
                                containerColor = PillColors.SurfacePill,
                                contentColor = PillColors.TextSecondary
                            )
                        }
                    }
                }

                // Pied de carte pilule (date exacte toujours visible + bouton page d'actualité)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp, bottom = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(PillColors.SurfaceElevated)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarMonth,
                            contentDescription = null,
                            tint = PillColors.Cyan,
                            modifier = Modifier.size(13.dp)
                        )
                        val exactDate = formatShortDateFr(item.breachDateMillis)
                        val rel = formatRelativeTimeFr(item.publishedAtMillis)
                        val dateText = if (rel != exactDate && !item.isHistoricalMilestone &&
                            (System.currentTimeMillis() - item.publishedAtMillis) < 172_800_000L
                        ) {
                            "$exactDate • $rel"
                        } else {
                            exactDate
                        }
                        Text(
                            text = dateText,
                            style = MaterialTheme.typography.labelSmall,
                            color = PillColors.TextPrimary
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (item.isTranslated) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(PillColors.CyanDim)
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Translate,
                                    contentDescription = null,
                                    tint = PillColors.Cyan,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = "FR",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PillColors.Cyan
                                )
                            }
                        } else if (item.needsTranslation) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(PillColors.SurfacePill)
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "Traduction...",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PillColors.TextMuted
                                )
                            }
                        }

                        if (item.isVerified) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(PillColors.EmeraldDim)
                                    .padding(horizontal = 9.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Verified,
                                    contentDescription = null,
                                    tint = PillColors.Emerald,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "Vérifiée",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PillColors.Emerald
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(sevColor.copy(alpha = 0.14f))
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "Lire l'article →",
                                style = MaterialTheme.typography.labelSmall,
                                color = sevColor
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BreachVisualBanner(
    item: BreachItem,
    effectiveImageUrl: String?,
    watchlistMatch: String?,
    heightDp: Int = 176
) {
    val context = LocalContext.current
    val sevColor = severityColor(item.severity)
    val catColor = categoryAccent(item.category)
    var imageFailed by remember(effectiveImageUrl) { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(heightDp.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        catColor.copy(alpha = 0.25f),
                        PillColors.SurfaceElevated,
                        sevColor.copy(alpha = 0.22f)
                    )
                )
            )
            .border(1.dp, PillColors.BorderSoft.copy(alpha = 0.7f), RoundedCornerShape(28.dp))
    ) {
        if (!effectiveImageUrl.isNullOrBlank() && !imageFailed) {
            if (item.isLogoImage) {
                // Mise en valeur pilule pour les logos officiels HIBP
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(126.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.94f))
                            .border(2.dp, sevColor.copy(alpha = 0.45f), CircleShape)
                            .padding(18.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        SubcomposeAsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(effectiveImageUrl)
                                .crossfade(true)
                                .build(),
                            contentDescription = item.title,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize(),
                            onError = { imageFailed = true }
                        )
                    }
                }
            } else {
                // Vraie photo / capture de fuite (Ransomware.live, presse cyber, og:image)
                SubcomposeAsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(effectiveImageUrl)
                        .crossfade(true)
                        .build(),
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    loading = {
                        FallbackCyberVisual(item = item, accent = catColor)
                    },
                    error = {
                        imageFailed = true
                        FallbackCyberVisual(item = item, accent = catColor)
                    }
                )
                // Dégradé doux pour lisibilité parfaite des pilules par-dessus l'image
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.48f),
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.52f)
                                )
                            )
                        )
                )
            }
        } else {
            FallbackCyberVisual(item = item, accent = catColor)
        }

        // Pilules flottantes en haut de l'image
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            PillTag(
                text = item.severity.label,
                containerColor = Color(0xDD0B1120),
                contentColor = sevColor,
                icon = if (item.severity == BreachSeverity.CRITICAL) Icons.Rounded.Warning else Icons.Rounded.Bolt
            )

            PillTag(
                text = item.sourceShortName,
                containerColor = Color(0xDD0B1120),
                contentColor = PillColors.TextPrimary
            )
        }

        // Pilule Watchlist en bas si un mot-clé surveillé correspond
        if (watchlistMatch != null) {
            PillTag(
                text = "Surveillance : $watchlistMatch",
                containerColor = PillColors.VioletDim.copy(alpha = 0.94f),
                contentColor = PillColors.Violet,
                icon = Icons.Rounded.AutoAwesome,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp)
            )
        }
    }
}

@Composable
private fun FallbackCyberVisual(
    item: BreachItem,
    accent: Color
) {
    val context = LocalContext.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        accent.copy(alpha = 0.34f),
                        PillColors.SurfaceElevated,
                        PillColors.Background
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        // Anneaux radar pilules décoratifs
        Box(
            modifier = Modifier
                .size(134.dp)
                .clip(CircleShape)
                .border(1.dp, accent.copy(alpha = 0.22f), CircleShape)
        )
        Box(
            modifier = Modifier
                .size(96.dp)
                .clip(CircleShape)
                .border(1.5.dp, accent.copy(alpha = 0.38f), CircleShape)
                .background(PillColors.SurfaceCard.copy(alpha = 0.85f)),
            contentAlignment = Alignment.Center
        ) {
            if (!item.fallbackLogoUrl.isNullOrBlank()) {
                SubcomposeAsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(item.fallbackLogoUrl)
                        .crossfade(true)
                        .build(),
                    contentDescription = item.sourceName,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape),
                    error = {
                        Icon(
                            imageVector = categoryIcon(item.category),
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(40.dp)
                        )
                    }
                )
            } else {
                Icon(
                    imageVector = categoryIcon(item.category),
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(40.dp)
                )
            }
        }
    }
}

fun getAppSignatureSha256(context: Context): String {
    return try {
        val pm = context.packageManager
        val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
        }
        val sigBytes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pkgInfo.signingInfo?.apkContentsSigners?.firstOrNull()?.toByteArray()
        } else {
            @Suppress("DEPRECATION")
            pkgInfo.signatures?.firstOrNull()?.toByteArray()
        } ?: return "Non détectée"

        val digest = MessageDigest.getInstance("SHA-256").digest(sigBytes)
        digest.joinToString(":") { "%02X".format(it) }
    } catch (_: Exception) {
        "Indisponible"
    }
}
