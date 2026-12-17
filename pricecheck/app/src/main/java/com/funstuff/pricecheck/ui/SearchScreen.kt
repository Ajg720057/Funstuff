package com.funstuff.pricecheck.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.funstuff.pricecheck.data.PriceResult
import com.funstuff.pricecheck.data.PriceSource
import com.funstuff.pricecheck.data.PriceText
import com.funstuff.pricecheck.data.Refine
import com.funstuff.pricecheck.data.StoreGroup
import com.funstuff.pricecheck.data.Stores

private val QUICK_ITEMS = listOf(
    "Ham", "Milk", "Eggs", "Bread", "Butter", "Chicken breast", "Ground beef", "Bacon",
    "Cheese", "Turkey", "Bananas", "Coffee", "Cereal", "Orange juice", "Pork chops", "Salmon",
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(vm: PriceViewModel, onOpenSettings: () -> Unit) {
    val focus = LocalFocusManager.current
    var addFor by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("PriceCheck") },
                actions = {
                    IconButton(onClick = onOpenSettings) { Icon(Icons.Default.Settings, "Settings") }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).imePadding(),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            if (vm.zip.length != 5) {
                item { ZipPrompt(vm) }
            }

            item {
                OutlinedTextField(
                    value = vm.query,
                    onValueChange = { vm.query = it },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    placeholder = { Text("Search an item, like ham") },
                    leadingIcon = { Icon(Icons.Default.Search, null) },
                    trailingIcon = {
                        if (vm.query.isNotEmpty()) {
                            IconButton(onClick = { vm.clearResults() }) { Icon(Icons.Default.Clear, "Clear") }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(28.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { focus.clearFocus(); vm.search() }),
                    enabled = vm.zip.length == 5,
                )
            }

            item {
                SectionLabel("Stores")
                FlowRow(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Stores.KNOWN.forEach { store ->
                        FilterChip(
                            selected = store in vm.picked,
                            onClick = { vm.togglePicked(store) },
                            label = { Text(store) },
                        )
                    }
                }
            }

            if (vm.loading) {
                item { LinearProgressIndicator(Modifier.fillMaxWidth().padding(16.dp)) }
            }

            val outcome = vm.outcome
            if (outcome == null && !vm.loading) {
                if (vm.recent.isNotEmpty()) {
                    item { SectionLabel("Recent") }
                    item { ChipRow(vm.recent) { focus.clearFocus(); vm.search(it) } }
                }
                item { SectionLabel("Popular items") }
                item { ChipRow(QUICK_ITEMS) { focus.clearFocus(); vm.search(it) } }
                item { HowItWorks() }
            }

            if (outcome != null) {
                items(outcome.notices) { Notice(it) }
                val options = Refine.options(outcome.results, outcome.query, vm.refine)
                if (options.isNotEmpty()) {
                    item(key = "narrow") { NarrowDown(options, vm.refine, vm::toggleRefine, vm::clearRefine) }
                }
                val chosenLabels = options.filter { it.key in vm.refine }.map { it.label }
                val what = (chosenLabels + outcome.query).joinToString(" ")
                val total = outcome.groups.sumOf { it.results.size }
                item {
                    Text(
                        if (total == 0) "Nothing found for \"$what\" this week."
                        else "$total result${if (total == 1) "" else "s"} for \"$what\"",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp),
                    )
                }
                val firstOther = outcome.groups.indexOfFirst { !it.picked }
                outcome.groups.forEachIndexed { i, group ->
                    if (i == firstOther) item(key = "others-label") { SectionLabel("Other stores nearby") }
                    item(key = "store-" + group.store) {
                        StoreCard(group, what, onAddPrice = { addFor = group.store })
                    }
                }
            }
        }
    }

    addFor?.let { store ->
        AddPriceDialog(
            store = store,
            initialItem = vm.outcome?.query.orEmpty().replaceFirstChar { it.uppercase() },
            onDismiss = { addFor = null },
            onSave = { item, price, unit -> vm.savePrice(store, item, price, unit); addFor = null },
        )
    }
}

/**
 * After a broad search, chips for the kinds of product found ("Spiral", "Half", "12 pack").
 * Nothing is chosen at first, so every result shows; each chip you turn on keeps only the
 * products that have it.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NarrowDown(
    options: List<Refine.Option>,
    chosen: Set<String>,
    onToggle: (String) -> Unit,
    onClear: () -> Unit,
) {
    var showAll by rememberSaveable { mutableStateOf(false) }
    val firstCount = 8
    val shown = if (showAll) options else options.take(maxOf(firstCount, chosen.size))
    SectionLabel("Narrow it down")
    FlowRow(
        modifier = Modifier.padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilterChip(selected = chosen.isEmpty(), onClick = onClear, label = { Text("All") })
        shown.forEach { o ->
            val on = o.key in chosen
            FilterChip(
                selected = on,
                onClick = { onToggle(o.key) },
                label = { Text(if (on) o.label else "${o.label} · ${o.count}") },
            )
        }
        if (options.size > shown.size || showAll) {
            TextButton(onClick = { showAll = !showAll }) {
                Text(if (showAll) "Fewer" else "More (${options.size - shown.size})")
            }
        }
    }
}

@Composable
private fun ZipPrompt(vm: PriceViewModel) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text("Where do you shop?", style = MaterialTheme.typography.titleMedium)
            Text("Enter your ZIP code to see the stores near you.", style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = vm.zip,
                onValueChange = vm::updateZip,
                label = { Text("ZIP code") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 6.dp),
    )
}

@Composable
private fun ChipRow(items: List<String>, onClick: (String) -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(items) { AssistChip(onClick = { onClick(it) }, label = { Text(it) }) }
    }
}

@Composable
private fun Notice(text: String) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
        Text(text, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp))
    }
}

@Composable
private fun HowItWorks() {
    Column(Modifier.padding(16.dp)) {
        Text("How it works", style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(4.dp))
        Text(
            "• Sale prices come from this week's ads at stores near your ZIP code.\n" +
                "• After a search, tap a chip under \"Narrow it down\", like Spiral or 12 pack, to keep just that item. Tap All to see everything again.\n" +
                "• Mariano's regular prices come from Kroger, its parent company. Add a free Kroger key in Settings.\n" +
                "• Jewel-Osco, ALDI and Target don't publish regular prices. Note them with \"Add a regular price\" and they'll show up whenever there's no sale.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun StoreCard(group: StoreGroup, query: String, onAddPrice: () -> Unit) {
    var expanded by rememberSaveable(group.store, query) { mutableStateOf(false) }
    val shown = if (expanded) group.results else group.results.take(5)

    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.padding(vertical = 12.dp)) {
            Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(group.store, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                val deals = group.saleCount
                if (deals > 0) {
                    Surface(color = MaterialTheme.colorScheme.tertiaryContainer, shape = RoundedCornerShape(50)) {
                        Text(
                            "$deals on sale",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                        )
                    }
                }
            }

            if (group.results.isEmpty()) {
                Text(
                    "No \"$query\" here this week.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }

            var lastSource: PriceSource? = null
            shown.forEach { r ->
                val heading = sourceHeading(r)
                if (heading != null && r.source != lastSource) {
                    Text(
                        heading,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 16.dp, top = 10.dp),
                    )
                }
                lastSource = r.source
                ResultRow(r)
            }

            Row(Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (group.results.size > 5) {
                    TextButton(onClick = { expanded = !expanded }) {
                        Text(if (expanded) "Show fewer" else "Show all ${group.results.size}")
                    }
                }
                Spacer(Modifier.weight(1f))
                if (group.picked || group.results.any { it.source == PriceSource.MY_PRICE }) {
                    TextButton(onClick = onAddPrice) {
                        Icon(Icons.Default.Add, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add a regular price")
                    }
                }
            }
        }
    }
}

private fun sourceHeading(r: PriceResult): String? = when (r.source) {
    PriceSource.WEEKLY_AD -> "This week's ad"
    PriceSource.STORE_PRICE -> "Store prices"
    PriceSource.MY_PRICE -> "Your saved regular prices"
}

@Composable
private fun ResultRow(r: PriceResult) {
    HorizontalDivider(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), color = MaterialTheme.colorScheme.outlineVariant)
    Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.Top) {
        if (r.imageUrl != null) {
            AsyncImage(
                model = r.imageUrl,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(56.dp).clip(RoundedCornerShape(8.dp)),
            )
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(r.name, style = MaterialTheme.typography.bodyLarge, maxLines = 3, overflow = TextOverflow.Ellipsis)
            val details = listOfNotNull(r.size, r.dealText, r.validText).joinToString(" · ")
            if (details.isNotBlank()) {
                Text(details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(horizontalAlignment = Alignment.End) {
            val sale = r.onSale
            Text(
                r.priceText,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (sale) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                textAlign = TextAlign.End,
                modifier = Modifier.widthIn(max = 120.dp),
            )
            r.regularPrice?.let {
                Text(
                    "Reg " + PriceText.money(it),
                    style = MaterialTheme.typography.bodySmall,
                    textDecoration = TextDecoration.LineThrough,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (!sale && r.source != PriceSource.WEEKLY_AD) {
                Text("Regular", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun AddPriceDialog(
    store: String,
    initialItem: String,
    onDismiss: () -> Unit,
    onSave: (item: String, price: Double, unit: String) -> Unit,
) {
    var item by remember { mutableStateOf(initialItem) }
    var price by remember { mutableStateOf("") }
    var unit by remember { mutableStateOf("ea") }
    val parsed = price.replace("$", "").trim().toDoubleOrNull()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Regular price at $store") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Type what you see on the shelf tag. It shows up in searches whenever there's no sale.",
                    style = MaterialTheme.typography.bodySmall,
                )
                OutlinedTextField(item, { item = it }, label = { Text("Item, e.g. Oscar Mayer ham 16 oz") }, singleLine = true)
                OutlinedTextField(
                    price, { price = it }, label = { Text("Price") }, prefix = { Text("$") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("ea" to "Each", "lb" to "Per lb").forEach { (k, label) ->
                        FilterChip(selected = unit == k, onClick = { unit = k }, label = { Text(label) })
                    }
                }
            }
        },
        confirmButton = {
            Button(enabled = item.isNotBlank() && parsed != null && parsed > 0, onClick = { onSave(item, parsed!!, unit) }) {
                Text("Save")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

