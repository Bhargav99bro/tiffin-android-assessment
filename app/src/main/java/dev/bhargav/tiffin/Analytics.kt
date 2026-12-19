package dev.bhargav.tiffin

import android.util.Log

enum class Event { CatalogLoaded, KitchenViewed, PaywallShown, DemoSubscriptionStarted }

fun interface Analytics {
    fun track(event: Event, detail: String)
}

object LogcatAnalytics : Analytics {
    override fun track(event: Event, detail: String) {
        Log.i("TiffinAnalytics", "${event.name} detail=$detail")
    }
}

