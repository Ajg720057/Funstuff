package com.funstuff.pricecheck.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.funstuff.pricecheck.data.PriceText
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(vm: PriceViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    var id by rememberSaveable { mutableStateOf(vm.settings.krogerClientId) }
    var secret by rememberSaveable { mutableStateOf(vm.settings.krogerClientSecret) }
    val keyChanged = id.trim() != vm.settings.krogerClientId || secret.trim() != vm.settings.krogerClientSecret

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Heading("Your area")
            OutlinedTextField(
                value = vm.zip,
                onValueChange = vm::updateZip,
                label = { Text("ZIP code") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Show other stores", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "List deals from stores you haven't picked, below your stores.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = vm.showOtherStores, onCheckedChange = vm::updateShowOtherStores)
            }

            HorizontalDivider()
            Heading("Mariano's regular prices")
            Text(
                "Mariano's is owned by Kroger, and Kroger lets anyone look up shelf prices with a free " +
                    "developer key. To get one:\n" +
                    "1. Sign up at developer.kroger.com.\n" +
                    "2. Choose Create App, give it any name, and pick the Production environment.\n" +
                    "3. Copy its Client ID and Client Secret into the boxes below.",
                style = MaterialTheme.typography.bodyMedium,
            )
            OutlinedButton(onClick = {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://developer.kroger.com/")))
            }) { Text("Open developer.kroger.com") }
            OutlinedTextField(
                value = id, onValueChange = { id = it }, label = { Text("Client ID") },
                singleLine = true, modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = secret, onValueChange = { secret = it }, label = { Text("Client secret") },
                singleLine = true, visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Button(
                    enabled = id.isNotBlank() && secret.isNotBlank() && vm.zip.length == 5 && !vm.krogerChecking,
                    onClick = {
                        if (keyChanged) vm.saveKroger(id, secret)
                        vm.findMarianos()
                    },
                ) { Text(if (keyChanged) "Save and find my Mariano's" else "Find my Mariano's") }
                if (vm.krogerChecking) {
                    Spacer(Modifier.size(12.dp))
                    CircularProgressIndicator(Modifier.size(24.dp))
                }
            }
            vm.krogerStatus?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }

            HorizontalDivider()
            Heading("Your saved regular prices")
            if (vm.savedPrices.isEmpty()) {
                Text(
                    "None yet. After a search, tap \"Add a regular price\" under a store to note what an item " +
                        "usually costs there. Handy for Jewel-Osco and ALDI, which only publish their sales.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            val fmt = SimpleDateFormat("MMM d", Locale.US)
            vm.savedPrices.sortedWith(compareBy({ it.store }, { it.item })).forEach { p ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(p.item, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "${p.store} · ${PriceText.money(p.price)}${if (p.unit == "lb") " /lb" else ""} · saved ${fmt.format(Date(p.savedAt))}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = { vm.deleteSaved(p) }) { Icon(Icons.Default.Delete, "Delete") }
                }
            }

            HorizontalDivider()
            Heading("Where prices come from")
            Text(
                "Sale prices are this week's printed ads for stores near your ZIP, the same ads the Flipp " +
                    "app shows. Ads can differ a little from store to store, and the shelf tag wins. " +
                    "PriceCheck isn't made by or connected with any of these stores.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun Heading(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
}
