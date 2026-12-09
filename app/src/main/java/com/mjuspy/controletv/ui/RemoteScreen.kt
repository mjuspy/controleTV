package com.mjuspy.controletv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Input
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.VolumeDown
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.mjuspy.controletv.RemoteViewModel
import com.mjuspy.controletv.tv.Brand
import com.mjuspy.controletv.tv.LgTvClient
import com.mjuspy.controletv.tv.TvRemote
import com.mjuspy.controletv.tv.TvState
import kotlin.math.abs

private enum class Panel(val title: String, val icon: ImageVector) {
    Remote("Controle", Icons.Filled.Gamepad),
    Touchpad("Touchpad", Icons.Filled.Mouse),
    Apps("Apps", Icons.Filled.Apps),
    Numbers("Números", Icons.Filled.Dialpad),
}

@Composable
fun RemoteScreen(vm: RemoteViewModel) {
    val state by vm.tv.state.collectAsStateWithLifecycle()
    val name by vm.tvName.collectAsStateWithLifecycle()
    val waking by vm.waking.collectAsStateWithLifecycle()
    var panel by rememberSaveable { mutableStateOf(Panel.Remote) }
    var typing by rememberSaveable { mutableStateOf(false) }
    val connected = state == TvState.Connected
    val tv = vm.tv
    val panels = Panel.entries.filter { it != Panel.Touchpad || tv.brand == Brand.Lg }
    val shown = if (panel in panels) panel else Panel.Remote

    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
        Header(
            name = name,
            state = state,
            waking = waking,
            onKeyboard = { typing = true },
            onChangeTv = vm::changeTv,
        )

        StatusBanner(
            state = state,
            waking = waking,
            onWake = vm::wake,
            onRetry = vm::reconnect,
            onCode = vm::submitCode,
        )

        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RemoteKey(
                label = if (connected) "Desligar a TV" else "Ligar a TV",
                onPress = vm::power,
                icon = Icons.Filled.PowerSettingsNew,
                shape = CircleShape,
                container = Palette.power,
                pressedContainer = Palette.power.copy(alpha = 0.75f),
                contentColor = Color.White,
                modifier = Modifier.size(58.dp),
            )
            Spacer(Modifier.weight(1f))
            Group(enabled = connected) {
                RemoteKey("Entradas", { panel = Panel.Apps }, icon = Icons.Filled.Input, shape = CircleShape, modifier = Modifier.size(52.dp))
                RemoteKey("Início", { tv.button("HOME") }, icon = Icons.Filled.Home, shape = CircleShape, modifier = Modifier.size(52.dp))
                RemoteKey("Configurações", { tv.settings() }, icon = Icons.Filled.Settings, shape = CircleShape, modifier = Modifier.size(52.dp))
            }
        }

        PanelTabs(panels = panels, selected = shown, onSelect = { panel = it })

        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(top = 14.dp)
                .alpha(if (connected) 1f else 0.45f),
        ) {
            when (shown) {
                Panel.Remote -> RemotePanel(tv)
                Panel.Touchpad -> (tv as? LgTvClient)?.let { TouchpadPanel(it) }
                Panel.Apps -> AppsPanel(vm)
                Panel.Numbers -> NumbersPanel(tv)
            }
        }
    }

    if (typing) {
        TypeDialog(
            onDismiss = { typing = false },
            onSend = { text, enter ->
                tv.typeText(text, enter)
                typing = false
            },
            onBackspace = { tv.deleteCharacters(1) },
        )
    }
}

@Composable
private fun Group(enabled: Boolean, content: @Composable () -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.alpha(if (enabled) 1f else 0.45f),
    ) { content() }
}

@Composable
private fun Header(
    name: String,
    state: TvState,
    waking: Boolean,
    onKeyboard: () -> Unit,
    onChangeTv: () -> Unit,
) {
    val (label, color) = when {
        waking -> "Ligando…" to Palette.waiting
        state == TvState.Connected -> "Conectada" to Palette.online
        state == TvState.Connecting -> "Conectando…" to Palette.waiting
        state == TvState.Pairing -> "Aceite na TV" to Palette.waiting
        state is TvState.AwaitingCode -> "Digite o código" to Palette.waiting
        else -> "Desconectada" to Palette.muted
    }
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                name,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(color))
                Spacer(Modifier.width(6.dp))
                Text(label, color = Palette.muted, style = MaterialTheme.typography.bodySmall)
            }
        }
        IconButton(onClick = onKeyboard) {
            Icon(Icons.Filled.Keyboard, contentDescription = "Digitar na TV", tint = Palette.onKey)
        }
        IconButton(onClick = onChangeTv) {
            Icon(Icons.Filled.SwapHoriz, contentDescription = "Trocar de TV", tint = Palette.onKey)
        }
    }
}

@Composable
private fun StatusBanner(
    state: TvState,
    waking: Boolean,
    onWake: () -> Unit,
    onRetry: () -> Unit,
    onCode: (String) -> Unit,
) {
    if (state is TvState.AwaitingCode) {
        CodeEntry(error = state.error, onCode = onCode)
        return
    }
    val message = when {
        waking -> "Mandando o sinal para ligar. A TV costuma levar uns 10 segundos."
        state == TvState.Pairing -> "Apareceu um pedido na tela da TV. Aceite com o controle de verdade, só precisa fazer isso uma vez."
        state is TvState.Offline -> state.reason
        state == TvState.Idle -> "Desconectada"
        else -> null
    } ?: return

    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 12.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Palette.surface)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (waking || state == TvState.Pairing) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Palette.waiting)
                Spacer(Modifier.width(12.dp))
            }
            Text(message, style = MaterialTheme.typography.bodyMedium)
        }
        if (!waking && (state is TvState.Offline || state == TvState.Idle)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = onWake) { Text("Ligar a TV") }
                TextButton(onClick = onRetry) { Text("Tentar de novo") }
            }
        }
    }
}

@Composable
private fun CodeEntry(error: String?, onCode: (String) -> Unit) {
    var code by rememberSaveable { mutableStateOf("") }
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 12.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Palette.surface)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            "Apareceu um código de 6 letras e números na tela da TV. Digite ele aqui, só precisa fazer isso uma vez.",
            style = MaterialTheme.typography.bodyMedium,
        )
        if (error != null) {
            Text(error, color = Palette.power, style = MaterialTheme.typography.bodySmall)
        }
        OutlinedTextField(
            value = code,
            onValueChange = { input -> code = input.uppercase().filter { it in '0'..'9' || it in 'A'..'F' }.take(6) },
            label = { Text("Código da TV") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Characters,
                keyboardType = KeyboardType.Ascii,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = { if (code.length == 6) onCode(code) }),
            modifier = Modifier.fillMaxWidth(),
        )
        Button(onClick = { onCode(code) }, enabled = code.length == 6, modifier = Modifier.fillMaxWidth()) {
            Text("Parear")
        }
    }
}

@Composable
private fun PanelTabs(panels: List<Panel>, selected: Panel, onSelect: (Panel) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Palette.surface)
            .padding(4.dp),
    ) {
        panels.forEach { item ->
            val active = item == selected
            Row(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (active) Palette.key else Color.Transparent)
                    .clickable { onSelect(item) }
                    .padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    item.icon,
                    contentDescription = null,
                    tint = if (active) Palette.accent else Palette.muted,
                    modifier = Modifier.size(18.dp),
                )
                if (active) {
                    Spacer(Modifier.width(6.dp))
                    Text(item.title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun RemotePanel(tv: TvRemote) {
    val volume by tv.volume.collectAsStateWithLifecycle()
    val muted = volume?.muted == true

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        DPad(tv)

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            RemoteKey("Voltar", { tv.button("BACK") }, icon = Icons.Filled.ArrowBack, modifier = Modifier.size(width = 110.dp, height = 52.dp))
            if (tv.brand == Brand.Lg) {
                RemoteKey("Sair", { tv.button("EXIT") }, icon = Icons.Filled.Close, modifier = Modifier.size(width = 110.dp, height = 52.dp))
            } else {
                RemoteKey("Menu", { tv.button("MENU") }, icon = Icons.Filled.Menu, modifier = Modifier.size(width = 110.dp, height = 52.dp))
            }
        }

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Rocker(
                upLabel = "Aumentar volume",
                downLabel = "Diminuir volume",
                upIcon = Icons.Filled.VolumeUp,
                downIcon = Icons.Filled.VolumeDown,
                onUp = tv::volumeUp,
                onDown = tv::volumeDown,
            ) {
                val level = volume?.level?.takeIf { it >= 0 }?.toString() ?: "VOL"
                Text(level, color = Palette.muted, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            }

            RemoteKey(
                label = if (muted) "Tirar do mudo" else "Mudo",
                onPress = tv::toggleMute,
                icon = Icons.Filled.VolumeOff,
                shape = CircleShape,
                container = if (muted) Palette.accent else Palette.key,
                pressedContainer = if (muted) Palette.accent.copy(alpha = 0.8f) else Palette.keyPressed,
                contentColor = if (muted) Color.White else Palette.onKey,
                modifier = Modifier.size(64.dp),
            )

            Rocker(
                upLabel = "Próximo canal",
                downLabel = "Canal anterior",
                upIcon = Icons.Filled.KeyboardArrowUp,
                downIcon = Icons.Filled.KeyboardArrowDown,
                onUp = tv::channelUp,
                onDown = tv::channelDown,
            ) {
                Text("CH", color = Palette.muted, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            }
        }

        Row(
            Modifier.fillMaxWidth().padding(bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val keyModifier = Modifier.weight(1f).height(50.dp)
            RemoteKey("Voltar o vídeo", tv::rewind, icon = Icons.Filled.FastRewind, modifier = keyModifier)
            RemoteKey("Tocar", tv::play, icon = Icons.Filled.PlayArrow, modifier = keyModifier)
            RemoteKey("Pausar", tv::pause, icon = Icons.Filled.Pause, modifier = keyModifier)
            RemoteKey("Parar", tv::stop, icon = Icons.Filled.Stop, modifier = keyModifier)
            RemoteKey("Avançar o vídeo", tv::fastForward, icon = Icons.Filled.FastForward, modifier = keyModifier)
        }
    }
}

@Composable
private fun DPad(tv: TvRemote) {
    Box(
        Modifier
            .padding(top = 4.dp)
            .size(244.dp)
            .clip(CircleShape)
            .background(Palette.surface),
        contentAlignment = Alignment.Center,
    ) {
        val arrow = Modifier.size(width = 76.dp, height = 70.dp)
        RemoteKey("Cima", { tv.button("UP") }, arrow.align(Alignment.TopCenter), icon = Icons.Filled.KeyboardArrowUp, repeat = true, container = Color.Transparent, shape = CircleShape)
        RemoteKey("Baixo", { tv.button("DOWN") }, arrow.align(Alignment.BottomCenter), icon = Icons.Filled.KeyboardArrowDown, repeat = true, container = Color.Transparent, shape = CircleShape)
        RemoteKey("Esquerda", { tv.button("LEFT") }, Modifier.size(width = 70.dp, height = 76.dp).align(Alignment.CenterStart), icon = Icons.Filled.KeyboardArrowLeft, repeat = true, container = Color.Transparent, shape = CircleShape)
        RemoteKey("Direita", { tv.button("RIGHT") }, Modifier.size(width = 70.dp, height = 76.dp).align(Alignment.CenterEnd), icon = Icons.Filled.KeyboardArrowRight, repeat = true, container = Color.Transparent, shape = CircleShape)
        RemoteKey(
            label = "OK",
            onPress = { tv.button("ENTER") },
            text = "OK",
            shape = CircleShape,
            container = Palette.accent,
            pressedContainer = Palette.accent.copy(alpha = 0.8f),
            contentColor = Color.White,
            textSize = 18.sp,
            modifier = Modifier.size(96.dp),
        )
    }
}

@Composable
private fun TouchpadPanel(tv: LgTvClient) {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(28.dp))
                    .background(Palette.surface)
                    .pointerInput(Unit) { detectTapGestures(onTap = { tv.click() }) }
                    .pointerInput(Unit) {
                        var restX = 0f
                        var restY = 0f
                        detectDragGestures { change, drag ->
                            change.consume()
                            restX += drag.x / density * 1.6f
                            restY += drag.y / density * 1.6f
                            val dx = restX.toInt()
                            val dy = restY.toInt()
                            if (dx != 0 || dy != 0) {
                                tv.move(dx, dy)
                                restX -= dx
                                restY -= dy
                            }
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Filled.Mouse, contentDescription = null, tint = Palette.muted, modifier = Modifier.size(32.dp))
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Arraste para mover o cursor\nToque para clicar",
                        color = Palette.muted,
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            Box(
                Modifier
                    .width(54.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(27.dp))
                    .background(Palette.surface)
                    .pointerInput(Unit) {
                        var rest = 0f
                        detectVerticalDragGestures { change, amount ->
                            change.consume()
                            rest += amount / density
                            if (abs(rest) >= 12f) {
                                tv.scroll(0, if (rest > 0) -1 else 1)
                                rest = 0f
                            }
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text("ROLAR", color = Palette.muted, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        Row(Modifier.fillMaxWidth().padding(bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val keyModifier = Modifier.weight(1f).height(54.dp)
            RemoteKey("Voltar", { tv.button("BACK") }, keyModifier, icon = Icons.Filled.ArrowBack)
            RemoteKey("Início", { tv.button("HOME") }, keyModifier, icon = Icons.Filled.Home)
            RemoteKey("OK", { tv.button("ENTER") }, keyModifier, text = "OK", container = Palette.accent, contentColor = Color.White, pressedContainer = Palette.accent.copy(alpha = 0.8f))
        }
    }
}

@Composable
private fun AppsPanel(vm: RemoteViewModel) {
    val apps by vm.tv.apps.collectAsStateWithLifecycle()
    val inputs by vm.tv.inputs.collectAsStateWithLifecycle()
    val state by vm.tv.state.collectAsStateWithLifecycle()

    LaunchedEffect(state) {
        if (state == TvState.Connected) vm.refreshLists()
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(88.dp),
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (inputs.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) { SectionTitle("Entradas") }
            items(inputs, key = { "in_" + it.id }) { input ->
                Tile(title = input.label, icon = null, fallback = Icons.Filled.Input) { vm.tv.switchInput(input.id) }
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            SectionTitle(if (vm.tv.brand == Brand.Google) "Apps (atalhos)" else "Apps")
        }
        if (apps.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text("Os apps da TV aparecem aqui quando ela estiver conectada.", color = Palette.muted)
            }
        }
        items(apps, key = { "app_" + it.id }) { app ->
            Tile(title = app.title, icon = app.icon, fallback = null) { vm.tv.launch(app.id) }
        }
        item(span = { GridItemSpan(maxLineSpan) }) { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = Palette.muted,
        modifier = Modifier.padding(top = 4.dp),
    )
}

@Composable
private fun Tile(title: String, icon: String?, fallback: ImageVector?, onClick: () -> Unit) {
    Column(
        Modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(18.dp))
                .background(tileColor(title)),
            contentAlignment = Alignment.Center,
        ) {
            if (fallback != null) {
                Icon(fallback, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
            } else {
                Text(title.take(1).uppercase(), color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            }
            if (icon != null) {
                AsyncImage(
                    model = icon,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            title,
            fontSize = 12.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

private val tileColors = listOf(
    Color(0xFF4F5BD5),
    Color(0xFF2E8B7A),
    Color(0xFFB5487A),
    Color(0xFFC07A2C),
    Color(0xFF5A6B85),
    Color(0xFF7A4FB5),
)

private fun tileColor(title: String): Color = tileColors[abs(title.hashCode()) % tileColors.size]

@Composable
private fun NumbersPanel(tv: TvRemote) {
    val rows = listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9"),
        listOf("-", "0", "OK"),
    )
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { key ->
                    val button = when (key) {
                        "-" -> "DASH"
                        "OK" -> "ENTER"
                        else -> key
                    }
                    val isOk = key == "OK"
                    RemoteKey(
                        label = key,
                        onPress = { tv.button(button) },
                        text = key,
                        textSize = 22.sp,
                        container = if (isOk) Palette.accent else Palette.key,
                        pressedContainer = if (isOk) Palette.accent.copy(alpha = 0.8f) else Palette.keyPressed,
                        contentColor = if (isOk) Color.White else Palette.onKey,
                        modifier = Modifier.weight(1f).height(62.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(
                "Vermelho" to Color(0xFFE5484D) to "RED",
                "Verde" to Color(0xFF3DD68C) to "GREEN",
                "Amarelo" to Color(0xFFF5C13D) to "YELLOW",
                "Azul" to Color(0xFF4C8DFF) to "BLUE",
            ).forEach { (pair, code) ->
                val (label, color) = pair
                RemoteKey(
                    label = label,
                    onPress = { tv.button(code) },
                    container = color,
                    pressedContainer = color.copy(alpha = 0.7f),
                    modifier = Modifier.weight(1f).height(36.dp),
                )
            }
        }
        Row(Modifier.padding(bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            RemoteKey("Informações", { tv.button("INFO") }, Modifier.weight(1f).height(50.dp), text = "Info")
            RemoteKey("Guia", { tv.button("GUIDE") }, Modifier.weight(1f).height(50.dp), text = "Guia")
            if (tv.brand == Brand.Lg) {
                RemoteKey("Menu rápido", { tv.button("QMENU") }, Modifier.weight(1f).height(50.dp), text = "Menu")
            }
        }
    }
}

@Composable
private fun TypeDialog(onDismiss: () -> Unit, onSend: (String, Boolean) -> Unit, onBackspace: () -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    var erased by rememberSaveable { mutableIntStateOf(0) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Palette.surface,
        title = { Text("Digitar na TV") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Abra um campo de texto na TV antes, como a busca do YouTube.",
                    color = Palette.muted,
                    style = MaterialTheme.typography.bodySmall,
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    label = { Text("Texto") },
                    modifier = Modifier.fillMaxWidth(),
                )
                TextButton(onClick = {
                    erased++
                    onBackspace()
                }) {
                    Text(if (erased == 0) "Apagar uma letra na TV" else "Apagar mais uma ($erased)")
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSend(text, true) }, enabled = text.isNotBlank()) { Text("Enviar") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Fechar") }
        },
    )
}
