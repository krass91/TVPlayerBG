package com.tvplayerbg.app.ui

import com.tvplayerbg.app.util.tr
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tvplayerbg.app.R

/** The TVPlayerBG mark: a luminous gradient diamond with a play cut-out. */
@Composable
fun BrandMark(size: Dp, modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(R.drawable.brand_mark),
        contentDescription = "TVPlayerBG",
        modifier = modifier.size(size)
    )
}

/**
 * The TVPlayerBG wordmark. Layered blurred shadows plus a gradient face make the
 * letters glow in cyan and violet, matching the luminous Arc-style launch look.
 */
@Composable
fun GlowWordmark(
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 26.sp,
    glow: Float = 1f,
    animated: Boolean = false,
    letterSpacing: TextUnit = (-0.8).sp
) {
    if (animated) {
        // Only the launch intro opts into continuous pulsing; static wordmarks stay idle
        // so low-end TVs/phones do not redraw them every frame.
        val transition = rememberInfiniteTransition(label = "wordmark")
        val pulse by transition.animateFloat(
            initialValue = 0.62f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1700, easing = LinearEasing), RepeatMode.Reverse),
            label = "pulse"
        )
        WordmarkLayers(modifier, fontSize, glow * (0.72f + 0.28f * pulse), letterSpacing)
    } else {
        WordmarkLayers(modifier, fontSize, glow, letterSpacing)
    }
}

@Composable
private fun WordmarkLayers(
    modifier: Modifier,
    fontSize: TextUnit,
    g: Float,
    letterSpacing: TextUnit
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        // Wide cyan halo.
        WordmarkText(
            "tvplayerbg", fontSize, letterSpacing,
            color = Palette.Cyan.copy(alpha = (0.50f * g).coerceIn(0f, 1f)),
            shadow = Shadow(Palette.Cyan, Offset.Zero, blurRadius = 28f * g)
        )
        // Tighter violet halo.
        WordmarkText(
            "tvplayerbg", fontSize, letterSpacing,
            color = Palette.Violet.copy(alpha = (0.46f * g).coerceIn(0f, 1f)),
            shadow = Shadow(Palette.Violet, Offset(0f, 2f), blurRadius = 15f * g)
        )
        // Soft white core glow.
        WordmarkText(
            "tvplayerbg", fontSize, letterSpacing,
            color = Color.White.copy(alpha = (0.36f * g).coerceIn(0f, 1f)),
            shadow = Shadow(Color.White, Offset.Zero, blurRadius = 9f * g)
        )
        // Crisp gradient face.
        androidx.compose.material3.Text(
            text = "tvplayerbg",
            style = TextStyle(
                fontFamily = Montserrat,
                fontWeight = FontWeight.Bold,
                fontSize = fontSize,
                letterSpacing = letterSpacing,
                brush = Brush.linearGradient(
                    colorStops = arrayOf(
                        0.00f to Palette.Cyan,
                        0.24f to Color(0xFF9FEBFF),
                        0.46f to Color.White,
                        0.76f to Color(0xFFEDE7FF),
                        1.00f to Palette.Pink
                    )
                )
            ),
            maxLines = 1
        )
    }
}

@Composable
private fun WordmarkText(
    text: String,
    fontSize: TextUnit,
    letterSpacing: TextUnit,
    color: Color,
    shadow: Shadow
) {
    androidx.compose.material3.Text(
        text = text,
        style = TextStyle(
            fontFamily = Montserrat,
            fontWeight = FontWeight.Bold,
            fontSize = fontSize,
            letterSpacing = letterSpacing,
            color = color,
            shadow = shadow
        ),
        maxLines = 1
    )
}

/** Horizontal lockup: mark + glowing letters. Used in the sidebar and top bar. */
@Composable
fun BrandLockup(modifier: Modifier = Modifier, markSize: Dp = 34.dp, fontSize: TextUnit = 22.sp) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        BrandMark(markSize)
        Spacer(Modifier.width(6.dp))
        GlowWordmark(fontSize = fontSize, glow = 0.8f, letterSpacing = (-0.9).sp)
    }
}

/** Full-screen launch intro with a pulsing luminous logo. */
@Composable
fun SplashScreen() {
    val transition = rememberInfiniteTransition(label = "splash")
    val breathe by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Reverse),
        label = "breathe"
    )
    val sweep by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1900, easing = LinearEasing), RepeatMode.Restart),
        label = "sweep"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Palette.Bg),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Palette.Blue.copy(alpha = 0.30f + 0.10f * breathe),
                        Palette.Violet.copy(alpha = 0.14f + 0.08f * breathe),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.50f, h * 0.44f),
                    radius = w * 0.46f
                )
            )
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Palette.Cyan.copy(alpha = 0.12f + 0.06f * breathe), Color.Transparent),
                    center = Offset(w * 0.20f, h * 0.20f),
                    radius = w * 0.36f
                )
            )
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Palette.Pink.copy(alpha = 0.10f + 0.05f * breathe), Color.Transparent),
                    center = Offset(w * 0.86f, h * 0.80f),
                    radius = w * 0.38f
                )
            )
            // Faint diagonal streaks for the Arc-style ignition backdrop.
            for (i in 0..5) {
                val y = h * (0.18f + i * 0.13f)
                drawLine(
                    brush = Brush.horizontalGradient(
                        listOf(Color.Transparent, Color.White.copy(alpha = 0.035f), Color.Transparent)
                    ),
                    start = Offset(w * (0.02f + 0.03f * i), y),
                    end = Offset(w * (0.98f - 0.02f * i), y - h * 0.10f),
                    strokeWidth = 1.2f
                )
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier.graphicsLayer {
                    scaleX = 0.94f + 0.06f * breathe
                    scaleY = 0.94f + 0.06f * breathe
                    alpha = 0.88f + 0.12f * breathe
                },
                contentAlignment = Alignment.Center
            ) {
                BrandMark(size = 184.dp)
            }
            Spacer(Modifier.height(8.dp))
            GlowWordmark(fontSize = 56.sp, glow = 1.15f, animated = true, letterSpacing = (-1.8).sp)
            Spacer(Modifier.height(14.dp))
            androidx.compose.material3.Text(
                text = tr("ТВ. ТВОИТЕ КАНАЛИ. НАВСЯКЪДЕ."),
                style = TextStyle(
                    fontFamily = DMSans,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    letterSpacing = 3.2.sp,
                    color = Palette.TextSecondary
                )
            )
            Spacer(Modifier.height(40.dp))
            // Shimmering loading bar.
            Box(
                modifier = Modifier
                    .width(150.dp)
                    .height(3.dp)
                    .background(Color.White.copy(alpha = 0.10f), RoundedCornerShape(50))
            ) {
                Box(
                    modifier = Modifier
                        .width(58.dp)
                        .height(3.dp)
                        .graphicsLayer { translationX = sweep * 150f * (0.5f + 0.5f) - 58f }
                        .background(
                            Brush.horizontalGradient(listOf(Color.Transparent, Palette.Cyan, Color.White, Palette.Violet, Color.Transparent)),
                            RoundedCornerShape(50)
                        )
                )
            }
            Spacer(Modifier.height(16.dp))
            androidx.compose.material3.Text(
                text = tr("iptv player за България"),
                style = TextStyle(fontFamily = DMSans, fontSize = 12.sp, color = Palette.TextTertiary, letterSpacing = 0.6.sp)
            )
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 28.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlowWordmark(fontSize = 13.sp, glow = 0.35f, letterSpacing = (-0.3).sp)
            androidx.compose.material3.Text("•  M3U  •  MAG  •  XTREAM", style = TextStyle(fontFamily = DMSans, fontSize = 11.sp, color = Palette.TextTertiary, letterSpacing = 1.2.sp))
        }
    }
}
