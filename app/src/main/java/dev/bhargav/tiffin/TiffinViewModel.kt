package dev.bhargav.tiffin

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class TiffinViewModel(app: Application, private val saved: SavedStateHandle) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("tiffin-v1", Context.MODE_PRIVATE)
    private val analytics: Analytics = LogcatAnalytics
    private val _catalog = MutableStateFlow<Catalog>(Catalog.Loading)
    val catalog = _catalog.asStateFlow()
    val route = saved.getStateFlow("route", "list")
    val offerAt = saved.getStateFlow("offerAt", 0L)
    private val _paid = MutableStateFlow(prefs.getLong("trialAt", 0L) > 0)
    val paid = _paid.asStateFlow()
    private val _busy = MutableStateFlow(false)
    val busy = _busy.asStateFlow()
    private val _notice = MutableStateFlow<String?>(null)
    val notice = _notice.asStateFlow()
    private var loadJob: Job? = null
    private var startupJob: Job? = null

    init { reload() }

    fun start(newLaunch: Boolean) {
        if (_paid.value && route.value == "paywall") closePaywall()
        if (!newLaunch || startupJob != null) return
        startupJob = viewModelScope.launch {
            val due = withContext(Dispatchers.IO) {
                val old = prefs.getInt("launches", 0)
                val count = (old + 1).coerceAtMost(999)
                val prompted = prefs.getBoolean("autoPrompted", false)
                prefs.edit().putInt("launches", count).commit() &&
                    PlanRules.showOnLaunch(count, prefs.getLong("trialAt", 0L) > 0, prompted)
            }
            if (due && route.value == "list" && !_paid.value) {
                showPaywall("third_launch")
                withContext(Dispatchers.IO) { prefs.edit().putBoolean("autoPrompted", true).commit() }
            }
        }
    }

    fun reload() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _catalog.value = Catalog.Loading
            try {
                val kitchens = withContext(Dispatchers.IO) {
                    getApplication<Application>().assets.open("kitchens.json").bufferedReader().use {
                        parseKitchens(it.readText())
                    }
                }
                _catalog.value = if (kitchens.isEmpty()) Catalog.Empty else Catalog.Ready(kitchens)
                analytics.track(Event.CatalogLoaded, kitchens.size.toString())
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                _catalog.value = Catalog.Error
            }
        }
    }

    fun showKitchen(id: String) {
        saved["route"] = "kitchen/$id"
        analytics.track(Event.KitchenViewed, id)
    }

    fun showPaywall(trigger: String = "subscribe") {
        if (_paid.value || _busy.value || route.value == "paywall") return
        saved["returnTo"] = route.value
        saved["offerAt"] = System.currentTimeMillis()
        saved["route"] = "paywall"
        _notice.value = null
        analytics.track(Event.PaywallShown, trigger)
    }

    fun closePaywall() {
        if (_busy.value) return
        saved["route"] = saved.get<String>("returnTo") ?: "list"
        _notice.value = null
    }

    fun goList() { saved["route"] = "list" }

    fun subscribe() {
        if (_paid.value || _busy.value || route.value != "paywall") return
        val confirmedAt = System.currentTimeMillis()
        val shownAt = offerAt.value.takeIf { it != 0L } ?: confirmedAt
        // If the displayed renewal minute went stale, show the new terms before accepting.
        if (PlanRules.renewalLabel(shownAt) != PlanRules.renewalLabel(confirmedAt)) {
            saved["offerAt"] = confirmedAt
            _notice.value = "The renewal time changed while this screen was open. Review the updated date and tap again."
            return
        }
        _busy.value = true
        _notice.value = null
        viewModelScope.launch {
            try {
                val stored = withContext(Dispatchers.IO) {
                    prefs.edit().putLong("trialAt", confirmedAt)
                        .putLong("demoRenewalAt", PlanRules.renewalAt(confirmedAt)).commit()
                }
                if (!stored) {
                    _notice.value = "Could not save the demo subscription. Please try again."
                    return@launch
                }
                _paid.value = true
                analytics.track(Event.DemoSubscriptionStarted, "mock")
            } finally {
                _busy.value = false
            }
            if (_paid.value) closePaywall()
        }
    }
}

