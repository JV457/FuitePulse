package com.fuitepulse.android.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fuitepulse.android.data.BreachItem
import java.util.Locale

/**
 * Page d'actualité complète intégrée dans FuitePulse.
 * L'utilisateur lit l'intégralité de l'article en français avec les images, les dates exactes,
 * les données exposées et les conseils de protection — sans jamais être renvoyé vers un site externe.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NewsArticlePage(
    item: BreachItem,
    resolvedImage: String?,
    fullBodyFr: String?,
    isLoadingFullBody: Boolean,
    watchlistMatch: String?,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    var showOriginal by remember(item.id) { mutableStateOf(false) }

    val displayTitle = if (showOriginal && !item.originalTitle.isNullOrBlank()) {
        item.originalTitle
    } else {
        item.title
    }

    val bodyText = when {
        showOriginal && !item.originalSummary.isNullOrBlank() -> item.originalSummary
        !fullBodyFr.isNullOrBlank() -> fullBodyFr
        !item.fullArticleBody.isNullOrBlank() -> item.fullArticleBody
        else -> item.summary
    }

    val paragraphs = remember(bodyText) {
        bodyText.split("\n\n").map { it.trim() }.filter { it.isNotBlank() }
    }

    val breachDateLabel = formatFullDateFr(item.breachDateMillis)
    val pubDateLabel = formatFullDateFr(item.publishedAtMillis)
    val hasDistinctDates = breachDateLabel != pubDateLabel
    val advices = remember(item.id, item.dataClasses) { buildProtectionAdvice(item) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF0B1224),
                        PillColors.Background,
                        Color(0xFF06080F)
                    )
                )
            )
            .statusBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Barre supérieure pilule de la page d'actualité
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                shape = CircleShape,
                color = PillColors.SurfaceCard,
                border = BorderStroke(1.dp, PillColors.BorderSoft)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Surface(
                        shape = CircleShape,
                        color = PillColors.SurfacePill,
                        border = BorderStroke(1.dp, PillColors.BorderSoft),
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(onClick = onBack)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Retour",
                                tint = PillColors.Cyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Retour",
                                style = MaterialTheme.typography.labelMedium,
                                color = PillColors.TextPrimary
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Newspaper,
                            contentDescription = null,
                            tint = PillColors.Cyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "PAGE D'ACTUALITÉ",
                            style = MaterialTheme.typography.labelSmall,
                            color = PillColors.Cyan
                        )
                    }

                    Surface(
                        shape = CircleShape,
                        color = PillColors.SurfacePill,
                        border = BorderStroke(1.dp, PillColors.BorderSoft),
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .clickable {
                                val shareText = buildString {
                                    appendLine(displayTitle)
                                    appendLine("Date : $breachDateLabel")
                                    appendLine("Source : ${item.sourceName}")
                                    appendLine()
                                    appendLine(bodyText.take(600))
                                }
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, displayTitle)
                                    putExtra(Intent.EXTRA_TEXT, shareText)
                                }
                                context.startActivity(Intent.createChooser(intent, "Partager cette page d'actualité"))
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = "Partager",
                                tint = PillColors.TextPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Contenu complet scrollable de la page d'actualité
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Grande image pilule d'illustration
                BreachVisualBanner(
                    item = item,
                    effectiveImageUrl = item.imageUrl ?: resolvedImage,
                    watchlistMatch = watchlistMatch,
                    heightDp = 225
                )

                // Pilules de dates exactes et métadonnées principales
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PillTag(
                        text = "Date : $breachDateLabel",
                        containerColor = PillColors.CyanDim,
                        contentColor = PillColors.Cyan,
                        icon = Icons.Rounded.CalendarMonth
                    )
                    if (hasDistinctDates) {
                        PillTag(
                            text = "Révélée le $pubDateLabel",
                            containerColor = PillColors.SurfacePill,
                            contentColor = PillColors.TextSecondary
                        )
                    }
                    item.affectedCount?.let { count ->
                        PillTag(
                            text = formatAffectedCount(count),
                            containerColor = PillColors.CoralDim,
                            contentColor = PillColors.Coral,
                            icon = Icons.Rounded.People
                        )
                    }
                    if (item.isVerified) {
                        PillTag(
                            text = "Source vérifiée",
                            containerColor = PillColors.EmeraldDim,
                            contentColor = PillColors.Emerald,
                            icon = Icons.Rounded.Verified
                        )
                    }
                    if (item.isTranslated && !item.originalTitle.isNullOrBlank()) {
                        Surface(
                            shape = CircleShape,
                            color = PillColors.VioletDim,
                            border = BorderStroke(1.dp, PillColors.Violet.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { showOriginal = !showOriginal }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Translate,
                                    contentDescription = null,
                                    tint = PillColors.Violet,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = if (showOriginal) "Revenir en français" else "Traduit FR • Voir original",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PillColors.Violet
                                )
                            }
                        }
                    }
                }

                // Titre principal de l'article
                Text(
                    text = displayTitle,
                    style = MaterialTheme.typography.headlineSmall,
                    color = PillColors.TextPrimary,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )

                // Corps de la page d'actualité en carte pilule éditoriale
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(36.dp),
                    color = PillColors.SurfaceCard,
                    border = BorderStroke(1.dp, PillColors.BorderSoft)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Newspaper,
                                contentDescription = null,
                                tint = PillColors.Cyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Synthèse & détails complets",
                                style = MaterialTheme.typography.titleMedium,
                                color = PillColors.TextPrimary
                            )
                        }

                        if (isLoadingFullBody) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(CircleShape)
                                    .background(PillColors.SurfaceElevated)
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = PillColors.Cyan
                                )
                                Text(
                                    text = "Rédaction et traduction complète de la page d'actualité...",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = PillColors.Cyan
                                )
                            }
                        }

                        paragraphs.forEach { para ->
                            Text(
                                text = para,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 15.sp,
                                    lineHeight = 23.sp
                                ),
                                color = PillColors.TextPrimary
                            )
                        }
                    }
                }

                // Données exposées (pilules colorées)
                if (item.dataClasses.isNotEmpty()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(36.dp),
                        color = PillColors.SurfaceCard,
                        border = BorderStroke(1.dp, PillColors.Coral.copy(alpha = 0.35f))
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = PillColors.Coral,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Données potentiellement exposées",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = PillColors.TextPrimary
                                )
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                item.dataClasses.forEach { dc ->
                                    PillTag(
                                        text = dc,
                                        containerColor = PillColors.CoralDim.copy(alpha = 0.78f),
                                        contentColor = PillColors.TextPrimary
                                    )
                                }
                            }
                        }
                    }
                }

                // Fiche technique récapitulative (sans lien sortant)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(36.dp),
                    color = PillColors.SurfaceCard,
                    border = BorderStroke(1.dp, PillColors.BorderSoft)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                tint = PillColors.Cyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Fiche d'identité de l'incident",
                                style = MaterialTheme.typography.titleMedium,
                                color = PillColors.TextPrimary
                            )
                        }

                        InfoPillRow("Date de l'incident", breachDateLabel)
                        if (hasDistinctDates) {
                            InfoPillRow("Date de révélation", pubDateLabel)
                        }
                        InfoPillRow("Source d'information", item.sourceName)
                        InfoPillRow("Fiabilité de la source", "Niveau ${item.sourceTier}")
                        InfoPillRow("Catégorie", item.category.label)
                        InfoPillRow("Gravité évaluée", item.severity.label)
                        item.countryOrTag?.let { InfoPillRow("Zone / Domaine", it) }
                        item.affectedCount?.let { InfoPillRow("Volume estimé", formatAffectedCount(it)) }
                    }
                }

                // Conseils de protection immédiats adaptés à la fuite
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(36.dp),
                    color = PillColors.SurfaceCard,
                    border = BorderStroke(1.dp, PillColors.Emerald.copy(alpha = 0.4f))
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = PillColors.Emerald,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Que faire si vous êtes concerné ?",
                                style = MaterialTheme.typography.titleMedium,
                                color = PillColors.TextPrimary
                            )
                        }

                        advices.forEach { tip ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(24.dp))
                                    .background(PillColors.SurfaceElevated)
                                    .padding(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = PillColors.Emerald,
                                    modifier = Modifier
                                        .padding(top = 2.dp)
                                        .size(16.dp)
                                )
                                Text(
                                    text = tip,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = PillColors.TextPrimary
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun InfoPillRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(PillColors.SurfaceElevated)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = PillColors.TextSecondary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = PillColors.TextPrimary
        )
    }
}

private fun buildProtectionAdvice(item: BreachItem): List<String> {
    val joined = (item.dataClasses.joinToString(" ") + " " + item.title + " " + item.summary)
        .lowercase(Locale.ROOT)
    val tips = mutableListOf<String>()

    if (joined.contains("mot de passe") || joined.contains("password") || joined.contains("identifiant")) {
        tips.add("Changez immédiatement votre mot de passe sur ce service ainsi que sur tout autre site où vous utilisiez le même, et activez la double authentification (2FA).")
    }
    if (joined.contains("carte") || joined.contains("iban") || joined.contains("bancaire") || joined.contains("paiement")) {
        tips.add("Surveillez attentivement vos relevés bancaires et mandats SEPA dans votre application bancaire ; contestez tout prélèvement inconnu auprès de votre banque.")
    }
    if (joined.contains("téléphone") || joined.contains("e-mail") || joined.contains("email") || joined.contains("adresse")) {
        tips.add("Méfiez-vous des SMS, e-mails ou appels de « faux conseillers » mentionnant vos vraies coordonnées : ne communiquez jamais de code reçu par SMS.")
    }
    if (joined.contains("santé") || joined.contains("sécurité sociale") || joined.contains("identité") || joined.contains("passeport")) {
        tips.add("En cas de doute d'usurpation d'identité, conservez des preuves, surveillez vos courriers officiels et déposez plainte si un compte est ouvert à votre nom.")
    }
    if (tips.isEmpty()) {
        tips.add("Vérifiez si vous possédez un compte chez l'organisation citée et renouvelez vos accès par précaution avec un mot de passe unique.")
        tips.add("Restez attentif aux tentatives d'hameçonnage (phishing) exploitant l'actualité de cette fuite de données.")
    }
    return tips
}
