package dev.bhargav.tiffin

import org.json.JSONArray

data class Kitchen(
    val id: String, val name: String, val area: String, val cuisine: String, val price: Int,
    val vegetarian: Boolean, val rating: Double, val menu: List<String>
)

sealed interface Catalog {
    data object Loading : Catalog
    data object Empty : Catalog
    data object Error : Catalog
    data class Ready(val kitchens: List<Kitchen>) : Catalog
}

fun parseKitchens(input: String): List<Kitchen> {
    val root = JSONArray(input)
    return List(root.length()) { idx ->
        val j = root.getJSONObject(idx)
        val menu = j.getJSONArray("menu")
        val price = j.getInt("price")
        val rating = j.getDouble("rating")
        require(price > 0 && rating in 0.0..5.0 && menu.length() == 7)
        Kitchen(j.getString("id"), j.getString("name"), j.getString("area"), j.getString("cuisine"),
            price, j.getBoolean("vegetarian"), rating,
            List(menu.length()) { menu.getString(it) })
    }.also { require(it.map(Kitchen::id).toSet().size == it.size) }
}

