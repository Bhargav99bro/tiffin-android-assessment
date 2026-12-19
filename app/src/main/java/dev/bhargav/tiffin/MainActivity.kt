package dev.bhargav.tiffin

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.util.Locale

private val Cream = Color(0xFFFFF8EC)
private val White = Color(0xFFFFFCF6)
private val Green = Color(0xFF214638)
private val GreenQuiet = Color(0xFF446456)
private val OliveLine = Color(0xFFD7DFD2)
private val SoftGreen = Color(0xFFE5EFE4)
private val Rust = Color(0xFF99452E)
private val SoftRust = Color(0xFFFFE9D7)
private val Corners = RoundedCornerShape(20.dp)

class MainActivity : ComponentActivity() {
    private val vm by viewModels<TiffinViewModel>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
        )
        vm.start(savedInstanceState == null)
        setContent {
            MaterialTheme(colorScheme = lightColorScheme(
                primary = Green, onPrimary = Color.White, background = Cream,
                surface = White, onBackground = Green, onSurface = Green,
                secondaryContainer = SoftGreen, onSecondaryContainer = Green,
                error = Rust, outline = OliveLine
            )) { Tiffin(vm) }
        }
    }
}

@Composable
private fun Tiffin(vm: TiffinViewModel) {
    val route by vm.route.collectAsStateWithLifecycle()
    val catalog by vm.catalog.collectAsStateWithLifecycle()
    val paid by vm.paid.collectAsStateWithLifecycle()
    val offer by vm.offerAt.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val notice by vm.notice.collectAsStateWithLifecycle()
    val kitchen = (catalog as? Catalog.Ready)?.kitchens?.firstOrNull { "kitchen/${it.id}" == route }
    BackHandler(route != "list") {
        if (route == "paywall") vm.closePaywall() else vm.goList()
    }
    Surface(color = Cream, modifier = Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("tiffin.", style = MaterialTheme.typography.headlineMedium,
                    fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, color = Green)
                Pill(if (paid) "DEMO PLAN ACTIVE" else "BENGALURU", SoftGreen, Green)
            }
            HorizontalDivider(color = OliveLine)
            when {
                route == "paywall" && !paid && offer > 0L ->
                    Paywall(PlanRules.renewalLabel(offer), busy, notice, vm::subscribe, vm::closePaywall)
                kitchen != null -> Detail(kitchen, paid, vm::goList) { vm.showPaywall() }
                route.startsWith("kitchen/") && catalog == Catalog.Loading ->
                    StatePanel("Opening kitchen", null) { CircularProgressIndicator() }
                route.startsWith("kitchen/") ->
                    StatePanel("Kitchen unavailable", "Return to the list to pick a kitchen.") {
                        Button(onClick = vm::goList) { Text("Back to kitchens") }
                    }
                else -> KitchenList(catalog, vm::reload, vm::showKitchen)
            }
        }
    }
}

@Composable
private fun KitchenList(catalog: Catalog, retry: () -> Unit, open: (String) -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 22.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(Modifier.fillMaxWidth().background(Green, Corners).padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("THE NEIGHBOURHOOD LUNCH CLUB", color = Color(0xFFFFD7AC),
                    style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                Text("Lunch, closer to home.", color = Cream, style = MaterialTheme.typography.headlineLarge,
                    fontFamily = FontFamily.Serif)
                Text("Explore weekly meals from independent home kitchens.", color = SoftGreen,
                    style = MaterialTheme.typography.bodyMedium)
            }
        }
        item {
            Text("Kitchens near you", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        when (catalog) {
            Catalog.Loading -> item { StatePanel("Loading kitchens", null) { CircularProgressIndicator() } }
            Catalog.Empty -> item { StatePanel("No kitchens to show", "Check again to reload the local list.") {
                OutlinedButton(onClick = retry) { Text("Reload") }
            } }
            Catalog.Error -> item { StatePanel("Could not load kitchens", "The local menu could not be read.") {
                Button(onClick = retry) { Text("Retry") }
            } }
            is Catalog.Ready -> items(catalog.kitchens, key = { it.id }) { k ->
                Surface(
                    color = White, shape = Corners,
                    modifier = Modifier.fillMaxWidth().border(1.dp, OliveLine, Corners)
                        .clickable(onClickLabel = "View weekly menu") { open(k.id) }
                ) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically) {
                            Text(k.name, Modifier.weight(1f).padding(end = 8.dp),
                                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(String.format(Locale.ENGLISH, "%.1f ★", k.rating), color = Green)
                        }
                        Text("${k.area}  •  ${k.cuisine}", color = GreenQuiet)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically) {
                            Diet(k)
                            Text("₹${k.price} / tiffin", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Detail(k: Kitchen, paid: Boolean, back: () -> Unit, subscribe: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        TextButton(onClick = back) { Text("←  All kitchens") }
        Diet(k)
        Text(k.name, fontFamily = FontFamily.Serif, style = MaterialTheme.typography.headlineLarge)
        Text("${k.area}  •  ${k.cuisine}  •  ₹${k.price} per tiffin", color = GreenQuiet)
        if (!paid) Button(onClick = subscribe, modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp)) {
            Text("Subscribe")
        } else Pill("DEMO SUBSCRIPTION ACTIVE", SoftGreen, Green)
        SectionMark("01 / THE MENU")
        Text("This week’s menu", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        val days = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
        Column(Modifier.fillMaxWidth().background(White, Corners).border(1.dp, OliveLine, Corners).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            k.menu.forEachIndexed { i, dish ->
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(days[i], color = Rust, fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.labelLarge)
                    Text(dish, style = MaterialTheme.typography.bodyLarge)
                }
                if (i < days.lastIndex) HorizontalDivider(color = OliveLine)
            }
        }
    }
}

@Composable
private fun Paywall(date: String, busy: Boolean, notice: String?, buy: () -> Unit, close: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(15.dp)) {
        TextButton(onClick = close, enabled = !busy) { Text("←  Continue browsing") }
        SectionMark("02 / THE TIFFIN PLAN")
        Text("Lunch, sorted.", fontFamily = FontFamily.Serif,
            style = MaterialTheme.typography.displaySmall)
        Text("A trial plan for regular tiffins from your neighbourhood.")
        Column(Modifier.fillMaxWidth().background(Green, Corners).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("₹1 today", style = MaterialTheme.typography.headlineMedium, color = Cream, fontWeight = FontWeight.Bold)
            HorizontalDivider(color = Color(0xFF608072))
            Text("₹1 is charged now. ₹249 is charged on $date, 24 hours later, then ₹249 each month.",
                color = Cream, style = MaterialTheme.typography.bodyLarge)
        }
        Pill("DEMO ONLY · NO MONEY WILL BE CHARGED", SoftRust, Rust)
        if (notice != null) Text(notice, color = Rust)
        Button(onClick = buy, enabled = !busy, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
            Text(if (busy) "Saving…" else "Start ₹1 demo trial")
        }
    }
}

@Composable
private fun SectionMark(text: String) = Text(text, color = Rust,
    style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)

@Composable
private fun Diet(k: Kitchen) = Pill(if (k.vegetarian) "VEGETARIAN" else "NON-VEG",
    if (k.vegetarian) SoftGreen else SoftRust, if (k.vegetarian) Green else Rust)

@Composable
private fun Pill(text: String, background: Color, ink: Color) {
    Text(text, Modifier.background(background, RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 5.dp),
        color = ink, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
}

@Composable
private fun StatePanel(title: String, message: String?, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        if (message != null) Text(message, color = GreenQuiet)
        content()
    }
}

