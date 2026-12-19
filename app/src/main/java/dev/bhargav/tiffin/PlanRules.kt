package dev.bhargav.tiffin

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object PlanRules {
    const val DAY_MS = 86_400_000L
    fun showOnLaunch(count: Int, paid: Boolean, prompted: Boolean) =
        count >= 3 && !paid && !prompted

    fun renewalAt(offerAt: Long) = offerAt + DAY_MS
    fun renewalLabel(offerAt: Long, zone: TimeZone = TimeZone.getDefault()): String {
        val fmt = SimpleDateFormat("EEEE, d MMMM yyyy 'at' h:mm a z", Locale.ENGLISH)
        fmt.timeZone = zone
        return fmt.format(Date(renewalAt(offerAt)))
    }
}

