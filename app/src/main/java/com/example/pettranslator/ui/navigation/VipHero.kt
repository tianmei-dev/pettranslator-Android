package com.example.pettranslator.ui.navigation

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.pettranslator.ui.theme.Blush
import com.example.pettranslator.ui.theme.Ink
import com.example.pettranslator.ui.theme.Mist

@Composable
internal fun VipHero(artwork: Painter, aspectRatio: Float, onBack: () -> Unit) {
    Box(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Mist, Blush)))) {
        Image(
            painter = artwork,
            contentDescription = "开通VIP。无限次猫狗心声翻译，无限次把我的话说给它听，解锁全部趣味逗宠音效。",
            modifier = Modifier.fillMaxWidth().aspectRatio(aspectRatio)
                .testTag("vip_hero_image")
                .semantics { heading() },
            contentScale = ContentScale.Fit,
        )
        IconButton(
            onClick = onBack,
            modifier = Modifier.align(Alignment.TopStart)
                .padding(start = 7.dp, top = 4.dp)
                .size(48.dp)
                .testTag("vip_back"),
        ) {
            Box(
                Modifier.size(34.dp).background(Mist.copy(alpha = .92f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "返回",
                    modifier = Modifier.size(22.dp),
                    tint = Ink,
                )
            }
        }
    }
}

@Composable
internal fun VipPaw(tint: Color, modifier: Modifier) {
    Canvas(modifier) {
        val side = size.width
        drawOval(tint, Offset(side * .22f, side * .42f), Size(side * .56f, side * .45f))
        drawCircle(tint, side * .11f, Offset(side * .15f, side * .40f))
        drawCircle(tint, side * .12f, Offset(side * .34f, side * .22f))
        drawCircle(tint, side * .12f, Offset(side * .62f, side * .20f))
        drawCircle(tint, side * .11f, Offset(side * .83f, side * .38f))
    }
}
