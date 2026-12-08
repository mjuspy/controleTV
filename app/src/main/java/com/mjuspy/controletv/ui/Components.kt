package com.mjuspy.controletv.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun RemoteKey(
    label: String,
    onPress: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    text: String? = null,
    repeat: Boolean = false,
    shape: Shape = RoundedCornerShape(18.dp),
    container: Color = Palette.key,
    pressedContainer: Color = Palette.keyPressed,
    contentColor: Color = Palette.onKey,
    textSize: TextUnit = 15.sp,
) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val action by rememberUpdatedState(onPress)
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (pressed) 0.93f else 1f, label = "escala")
    val background by animateColorAsState(if (pressed) pressedContainer else container, label = "fundo")

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(background)
            .semantics {
                role = Role.Button
                contentDescription = label
                onClick(label = label) {
                    action()
                    true
                }
            }
            .pointerInput(repeat) {
                awaitEachGesture {
                    awaitFirstDown()
                    pressed = true
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    action()
                    val job = if (repeat) {
                        scope.launch {
                            delay(420)
                            while (true) {
                                action()
                                delay(120)
                            }
                        }
                    } else {
                        null
                    }
                    waitForUpOrCancellation()
                    job?.cancel()
                    pressed = false
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        when {
            icon != null -> Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(26.dp))
            text != null -> Text(text, color = contentColor, fontWeight = FontWeight.SemiBold, fontSize = textSize)
        }
    }
}

@Composable
fun Rocker(
    upLabel: String,
    downLabel: String,
    upIcon: ImageVector,
    downIcon: ImageVector,
    onUp: () -> Unit,
    onDown: () -> Unit,
    modifier: Modifier = Modifier,
    center: @Composable () -> Unit,
) {
    Column(
        modifier = modifier
            .width(78.dp)
            .clip(RoundedCornerShape(39.dp))
            .background(Palette.key),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        RemoteKey(
            label = upLabel,
            onPress = onUp,
            icon = upIcon,
            repeat = true,
            container = Color.Transparent,
            shape = RoundedCornerShape(topStart = 39.dp, topEnd = 39.dp),
            modifier = Modifier.fillMaxWidth().height(68.dp),
        )
        Box(Modifier.height(34.dp), contentAlignment = Alignment.Center) { center() }
        RemoteKey(
            label = downLabel,
            onPress = onDown,
            icon = downIcon,
            repeat = true,
            container = Color.Transparent,
            shape = RoundedCornerShape(bottomStart = 39.dp, bottomEnd = 39.dp),
            modifier = Modifier.fillMaxWidth().height(68.dp),
        )
    }
}
