package com.example.pettranslator.ui.navigation

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.pettranslator.R
import com.example.pettranslator.ui.theme.PetFontFamilies

private val BerryInk = Color(0xFF55304D)
private val BerryMuted = Color(0xFF705B73)

@Composable
internal fun VipHero(onBack: () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val stackHeader = maxWidth < 340.dp || LocalDensity.current.fontScale > 1.25f
        if (stackHeader) {
            Column(Modifier.fillMaxWidth()) {
                VipHeroHeading(onBack, Modifier.fillMaxWidth())
                VipHeroArt(Modifier.align(Alignment.CenterHorizontally).fillMaxWidth(.86f))
            }
        } else {
            VipHeroArt(Modifier.align(Alignment.BottomEnd).fillMaxWidth(.72f))
            VipHeroHeading(onBack, Modifier.align(Alignment.TopStart).fillMaxWidth(.59f))
        }
    }
}

@Composable
private fun VipHeroArt(modifier: Modifier) {
    Image(
        painter = painterResource(R.drawable.vip_hero_pets),
        contentDescription = "戴着皇冠的猫咪和狗狗",
        modifier = modifier.aspectRatio(580f / 385f).testTag("vip_hero_image"),
        contentScale = ContentScale.Fit,
    )
}

@Composable
private fun VipHeroHeading(onBack: () -> Unit, modifier: Modifier) {
    Column(modifier.padding(top = 8.dp)) {
        val brandShape = RoundedCornerShape(50)
        Row(
            Modifier.padding(start = 32.dp)
                .shadow(2.dp, brandShape, ambientColor = Color(0xFFE390BF), spotColor = Color(0xFFE390BF))
                .background(Brush.verticalGradient(listOf(Color(0xFFFFE9F7), Color(0xFFFFBADE))), brandShape)
                .border(1.dp, Color.White.copy(alpha = .86f), brandShape)
                .padding(horizontal = 7.dp, vertical = 3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            VipPaw(Color.White, Modifier.size(17.dp))
            Text(
                stringResource(R.string.app_name),
                color = Color(0xFFAF4472),
                fontFamily = PetFontFamilies.Body,
                fontSize = 11.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("vip_back")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回", tint = BerryInk, modifier = Modifier.size(23.dp))
            }
            Text(
                "开通VIP",
                modifier = Modifier.semantics { heading() },
                color = BerryInk,
                fontFamily = PetFontFamilies.Body,
                fontSize = 27.sp,
                lineHeight = 34.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        Text(
            "解锁无限次翻译与全部逗宠音效",
            modifier = Modifier.padding(start = 23.dp, bottom = 4.dp),
            color = BerryInk,
            fontFamily = PetFontFamilies.Body,
            fontSize = 11.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

private enum class Benefit(val title: String, val description: String) {
    Translation("无限次猫狗心声翻译", "不限次数体验猫狗心声趣味翻译"),
    Voice("无限次把我的话说给它听", "人声趣味转换不限次数"),
    Play("解锁全部趣味逗宠音效", "解锁全部10条趣味音效"),
}

@Composable
internal fun VipBenefits(modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Benefit.entries.forEach { benefit -> BenefitCard(benefit) }
    }
}

@Composable
private fun BenefitCard(benefit: Benefit) {
    val shape = RoundedCornerShape(15.dp)
    Row(
        Modifier.fillMaxWidth()
            .heightIn(min = 44.dp)
            .shadow(3.dp, shape, ambientColor = Color(0xFFD9A3C5), spotColor = Color(0xFFD9A3C5))
            .background(Brush.horizontalGradient(listOf(Color(0xFFFEF5FB), Color(0xFFFFEEF8))), shape)
            .border(1.dp, Color.White.copy(alpha = .83f), shape)
            .padding(horizontal = 11.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BenefitIcon(benefit, Modifier.size(30.dp))
        Box(Modifier.width(1.dp).height(22.dp).background(Color(0xFFDDC4D9)))
        Column(Modifier.weight(1f)) {
            Text(benefit.title, color = BerryInk, fontFamily = PetFontFamilies.Body,
                fontSize = 13.sp, lineHeight = 17.sp, fontWeight = FontWeight.Bold)
            Text(benefit.description, color = BerryMuted, fontFamily = PetFontFamilies.Body,
                fontSize = 11.sp, lineHeight = 15.sp)
        }
        if (benefit == Benefit.Voice) VipQuietWave(Modifier.size(24.dp))
        else VipPaw(Color(0xFFEFA4CE).copy(alpha = .50f), Modifier.size(24.dp))
    }
}

@Composable
private fun BenefitIcon(benefit: Benefit, modifier: Modifier) {
    Canvas(modifier) {
        val scale = size.width / 40f
        fun point(x: Float, y: Float) = Offset(x * scale, y * scale)
        fun iconSize(width: Float, height: Float) = Size(width * scale, height * scale)
        val line = Stroke(width = 1.5f * scale, cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (benefit) {
            Benefit.Translation -> {
                val fill = Brush.linearGradient(listOf(Color(0xFFFFA8D4), Color(0xFFF46CAB)))
                drawRoundRect(fill, point(0f, 3f), iconSize(40f, 31f), CornerRadius(10f * scale))
                val tail = Path().apply {
                    moveTo(10f * scale, 30f * scale)
                    lineTo(10f * scale, 38f * scale)
                    lineTo(19f * scale, 32f * scale)
                    close()
                }
                drawPath(tail, fill)
                val face = Path().apply {
                    moveTo(11f * scale, 17f * scale)
                    lineTo(11f * scale, 10f * scale)
                    lineTo(16f * scale, 14f * scale)
                    quadraticTo(20f * scale, 12f * scale, 24f * scale, 14f * scale)
                    lineTo(29f * scale, 10f * scale)
                    lineTo(29f * scale, 17f * scale)
                    cubicTo(35f * scale, 29f * scale, 5f * scale, 29f * scale, 11f * scale, 17f * scale)
                }
                drawPath(face, Color.White, style = line)
                drawCircle(Color.White, 1.15f * scale, point(17f, 19.5f))
                drawCircle(Color.White, 1.15f * scale, point(23f, 19.5f))
            }
            Benefit.Voice -> {
                val lavender = Brush.linearGradient(listOf(Color(0xFFCFC1FF), Color(0xFF859AF8)))
                val blue = Color(0xFF7DA7F3)
                drawRoundRect(lavender, point(9f, 2f), iconSize(14f, 23f), CornerRadius(7f * scale))
                drawArc(blue, 0f, 180f, false, topLeft = point(5f, 8f), size = iconSize(22f, 23f), style = line)
                drawLine(blue, point(16f, 30f), point(16f, 37f), 2f * scale, StrokeCap.Round)
                drawLine(blue, point(11f, 37f), point(21f, 37f), 2f * scale, StrokeCap.Round)
                drawArc(blue, -36f, 72f, false, topLeft = point(21f, 9f), size = iconSize(12f, 20f), style = line)
                drawArc(blue, -36f, 72f, false, topLeft = point(18f, 5f), size = iconSize(21f, 28f), style = line)
            }
            Benefit.Play -> {
                val apricot = Brush.linearGradient(listOf(Color(0xFFFFD4AB), Color(0xFFFA9A6C)))
                val note = Path().apply {
                    moveTo(11f * scale, 10f * scale)
                    quadraticTo(11f * scale, 7.5f * scale, 14f * scale, 7f * scale)
                    lineTo(33f * scale, 2f * scale)
                    quadraticTo(36f * scale, 1f * scale, 36f * scale, 4f * scale)
                    lineTo(36f * scale, 27f * scale)
                    lineTo(32f * scale, 27f * scale)
                    lineTo(32f * scale, 12f * scale)
                    lineTo(15f * scale, 16.5f * scale)
                    lineTo(15f * scale, 33f * scale)
                    lineTo(11f * scale, 33f * scale)
                    close()
                }
                drawPath(note, apricot)
                drawOval(apricot, point(2f, 27f), iconSize(13f, 10f))
                drawOval(apricot, point(23f, 22f), iconSize(13f, 10f))
            }
        }
    }
}

@Composable
private fun VipPaw(tint: Color, modifier: Modifier) {
    Canvas(modifier) {
        val side = size.width
        drawOval(tint, Offset(side * .22f, side * .42f), Size(side * .56f, side * .45f))
        drawCircle(tint, side * .11f, Offset(side * .15f, side * .40f))
        drawCircle(tint, side * .12f, Offset(side * .34f, side * .22f))
        drawCircle(tint, side * .12f, Offset(side * .62f, side * .20f))
        drawCircle(tint, side * .11f, Offset(side * .83f, side * .38f))
    }
}

@Composable
private fun VipQuietWave(modifier: Modifier) {
    Canvas(modifier) {
        val tint = Color(0xFFEEB1E5).copy(alpha = .60f)
        val amplitudes = listOf(.13f, .25f, .41f, .29f, .16f)
        amplitudes.forEachIndexed { index, amplitude ->
            val x = size.width * (.12f + .18f * index)
            val dy = size.height * amplitude
            drawLine(tint, Offset(x + dy * .16f, size.height / 2 - dy),
                Offset(x - dy * .16f, size.height / 2 + dy), 2.dp.toPx(), StrokeCap.Round)
        }
    }
}

