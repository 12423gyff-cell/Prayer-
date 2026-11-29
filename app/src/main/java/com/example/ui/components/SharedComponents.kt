package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.GoldSoftContainer
import com.example.ui.theme.NeutralBadgeBg
import com.example.ui.theme.SoftMintCard
import com.example.ui.theme.TealPrimary
import com.example.ui.theme.WarningBadgeBg
import com.example.ui.theme.WarningBadgeText

@Composable
fun RafiqCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(content = content)
    }
}

@DrawableRes
fun prayerCategoryDrawableRes(category: String, prayerId: String = ""): Int = when {
    category == "fard" || prayerId.startsWith("fard_") -> R.drawable.img_icon_fard_mosque
    category == "sunnah_rawatib" || prayerId == "nafilah_duha" -> R.drawable.img_icon_sunnah_rawatib
    category == "nawafil" -> R.drawable.img_icon_nawafil_night
    else -> R.drawable.img_icon_causal_dua
}

@Composable
fun PrayerCategoryCircleBadge(
    category: String,
    prayerId: String = "",
    size: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.size(size),
        shape = CircleShape,
        color = SoftMintCard,
        border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.45f))
    ) {
        Image(
            painter = painterResource(prayerCategoryDrawableRes(category, prayerId)),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
        )
    }
}

@Composable
fun StatusPillBadge(
    text: String,
    tone: String,
    modifier: Modifier = Modifier
) {
    val (bg, fg) = when (tone) {
        "fard_ayn", "fard_kifayah", "primary" -> GoldSoftContainer to Color(0xFF8C6214)
        "sunnah_muakkadah", "gold" -> GoldSoftContainer to GoldAccent
        "sunnah_ghayr_muakkadah", "nafilah", "soft" -> SoftMintCard to TealPrimary
        "disputed", "warning" -> WarningBadgeBg to WarningBadgeText
        else -> NeutralBadgeBg to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = bg
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = fg,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

fun recordTypeArabicLabel(recordType: String): String = when (recordType) {
    "standalone_prayer" -> "صلاة مستقلة"
    "weekly_obligatory_replacement" -> "فريضة أسبوعية (الجمعة)"
    "prayer_group" -> "مجموعة مرجعية"
    "prostration_worship" -> "عبادة سجود"
    "performance_description" -> "وصف تعليمي"
    "fiqh_concession" -> "رخصة فقهية"
    "disputed_practice" -> "مسألة مختلف فيها"
    else -> "سجل مرجعي"
}
