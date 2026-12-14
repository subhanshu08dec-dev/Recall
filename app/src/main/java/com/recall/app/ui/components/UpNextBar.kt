package com.recall.app.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.recall.app.data.TopicEntity
import com.recall.app.data.nextRevisionNumber

val UpNextHeight = 58.dp

/**
 * The "Up next" glass pill above the tab bar — RECALL's take on the iOS mini player.
 * Artwork = a colour tile for the subject; play = revise now; fast-forward = next due topic.
 */
@Composable
fun UpNextBar(
    topic: TopicEntity,
    position: Int,
    count: Int,
    today: Long,
    backdrop: GraphicsLayer,
    onOpen: () -> Unit,
    onRevise: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = glassColors()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val (statusText, statusColor) = statusOf(topic, today)

    GlassContainer(backdrop = backdrop, modifier = modifier.fillMaxWidth().height(UpNextHeight), pressed = pressed) {
        Row(
            Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(percent = 50))
                .clickable(interactionSource = interaction, indication = null, onClickLabel = "Open topic", onClick = onOpen)
                .padding(start = 8.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Crossfade(targetState = topic, animationSpec = tween(220), label = "upNext", modifier = Modifier.weight(1f)) { t ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SubjectArt(t, 42.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                        Text(
                            t.name,
                            style = TextStyle(fontSize = 15.sp, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold),
                            color = colors.content,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val parts = buildList {
                            val subject = t.subject.ifBlank { t.exam }
                            if (subject.isNotBlank()) add(subject)
                            add("Revision ${t.nextRevisionNumber}")
                            if (count > 1) add("${position + 1} of $count")
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(6.dp).background(statusColor, CircleShape))
                            Spacer(Modifier.width(5.dp))
                            Text(
                                (listOf(statusText) + parts).joinToString(" · "),
                                style = TextStyle(fontSize = 12.5.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
                                color = colors.secondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.width(4.dp))
            GlyphButton(onClick = onRevise, label = "Revise now", size = 46.dp) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = colors.content, modifier = Modifier.size(34.dp))
            }
            GlyphButton(onClick = onSkip, label = "Next due topic", size = 44.dp, enabled = count > 1) {
                Icon(
                    Icons.Rounded.FastForward, contentDescription = null,
                    tint = colors.content.copy(alpha = if (count > 1) 0.9f else 0.3f),
                    modifier = Modifier.size(27.dp),
                )
            }
        }
    }
}

/** The circular glass + button beside the tab bar (like Search in Apple's apps). */
@Composable
fun GlassAddButton(backdrop: GraphicsLayer, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = glassColors()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    GlassContainer(backdrop = backdrop, modifier = modifier.size(LiquidBarHeight), pressed = pressed) {
        Box(
            Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .clickable(interactionSource = interaction, indication = null, onClick = onClick)
                .semantics {
                    role = Role.Button
                    contentDescription = "Add topic"
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, tint = colors.accent, modifier = Modifier.size(30.dp))
        }
    }
}

@Composable
private fun GlyphButton(onClick: () -> Unit, label: String, size: Dp, enabled: Boolean = true, content: @Composable () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val colors = glassColors()
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .drawWithContent {
                if (pressed) drawCircle(colors.selection)
                drawContent()
            }
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, onClickLabel = label, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { content() }
}

// ---------------------------------------------------------------------------------------------

private val ArtPalettes = listOf(
    Color(0xFFFF5E62) to Color(0xFFFF9966),
    Color(0xFF7F5AF0) to Color(0xFFC06CFF),
    Color(0xFF1B98E0) to Color(0xFF2EC4B6),
    Color(0xFFF7971E) to Color(0xFFFFC94A),
    Color(0xFF11998E) to Color(0xFF38D97D),
    Color(0xFF3F5EFB) to Color(0xFFFC466B),
    Color(0xFF4568DC) to Color(0xFFB06AB3),
    Color(0xFFEE0979) to Color(0xFFFF6A00),
)

/** A colour tile per subject, standing in for album art. Same subject → same colours. */
@Composable
fun SubjectArt(topic: TopicEntity, size: Dp) {
    val key = topic.subject.ifBlank { topic.exam }.ifBlank { topic.name }.trim().lowercase()
    val (a, b) = ArtPalettes[Math.floorMod(key.hashCode(), ArtPalettes.size)]
    val initials = key.split(' ', '-', '/', '&').filter { it.isNotBlank() }.take(2)
        .joinToString("") { it.first().uppercase() }.ifBlank { "R" }
    Box(
        Modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.24f))
            .background(Brush.linearGradient(listOf(a, b)))
            .drawWithContent {
                drawContent()
                drawRect(Brush.verticalGradient(0f to Color.White.copy(alpha = 0.22f), 0.5f to Color.Transparent))
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            initials,
            style = TextStyle(fontSize = (size.value * 0.36f).sp, fontWeight = FontWeight.Bold, letterSpacing = 0.sp),
            color = Color.White,
            maxLines = 1,
        )
    }
}
