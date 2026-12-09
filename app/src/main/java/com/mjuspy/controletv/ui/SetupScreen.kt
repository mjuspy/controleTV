@file:OptIn(ExperimentalMaterial3Api::class)

package com.mjuspy.controletv.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mjuspy.controletv.RemoteViewModel
import com.mjuspy.controletv.tv.Brand

@Composable
fun SetupScreen(vm: RemoteViewModel) {
    val found by vm.found.collectAsStateWithLifecycle()
    val searching by vm.searching.collectAsStateWithLifecycle()
    val brand by vm.brand.collectAsStateWithLifecycle()
    val saved = vm.savedTv(brand)
    var ip by rememberSaveable { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(Icons.Filled.Tv, contentDescription = null, tint = Palette.accent, modifier = Modifier.size(44.dp))
        Text("Encontrar a TV", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Brand.entries.forEach { option ->
                FilterChip(
                    selected = brand == option,
                    onClick = { vm.selectBrand(option) },
                    label = { Text(option.label) },
                )
            }
        }
        Text(
            if (brand == Brand.Google) {
                "Deixe a Google TV ligada e o celular no mesmo Wi-Fi que ela. Na primeira vez vai aparecer um código na tela da TV."
            } else {
                "Deixe a TV ligada e o celular no mesmo Wi-Fi que ela."
            },
            color = Palette.muted,
            style = MaterialTheme.typography.bodyLarge,
        )

        if (saved != null && found.none { it.host == saved.host }) {
            Card(
                onClick = { vm.choose(saved) },
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Palette.key),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Tv, contentDescription = null, tint = Palette.accent)
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Text("Usar a última TV: ${saved.name}", fontWeight = FontWeight.SemiBold)
                        Text(saved.host, color = Palette.muted, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        Spacer(Modifier.height(4.dp))

        if (searching) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = Palette.accent)
                Spacer(Modifier.width(12.dp))
                Text("Procurando na rede…", color = Palette.muted)
            }
        }

        found.forEach { tv ->
            Card(
                onClick = { vm.choose(tv) },
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Palette.key),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Tv, contentDescription = null, tint = Palette.onKey)
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Text(tv.name, fontWeight = FontWeight.SemiBold)
                        Text(tv.host, color = Palette.muted, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        if (!searching && found.isEmpty()) {
            Text("Nenhuma TV apareceu. Confira se ela está ligada e tente de novo, ou digite o IP abaixo.", color = Palette.muted)
        }

        OutlinedButton(onClick = vm::search, enabled = !searching) {
            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Procurar de novo")
        }

        HorizontalDivider(Modifier.padding(vertical = 8.dp))

        Text("Ou digite o IP da TV", fontWeight = FontWeight.SemiBold)
        Text(
            if (brand == Brand.Google) {
                "Na TV: Configurações > Rede e Internet > toque na rede Wi-Fi conectada."
            } else {
                "Na TV: Configurações > Geral > Rede > Wi-Fi > Configurações avançadas."
            },
            color = Palette.muted,
            style = MaterialTheme.typography.bodySmall,
        )
        OutlinedTextField(
            value = ip,
            onValueChange = { ip = it },
            label = { Text("Ex.: 192.168.0.25") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { vm.connectManual(ip) }),
            modifier = Modifier.fillMaxWidth(),
        )
        Button(onClick = { vm.connectManual(ip) }, enabled = ip.isNotBlank(), modifier = Modifier.fillMaxWidth()) {
            Text("Conectar")
        }
    }
}
