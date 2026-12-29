package com.slabs.cardcircle.navigation

import com.slabs.cardcircle.R

internal enum class Destination(val label: Int) {
    Home(R.string.home), Cards(R.string.cards), Circles(R.string.circles),
    Requests(R.string.requests),
    AddCard(R.string.add_card), Shared(R.string.shared_cards),
    AddCircle(R.string.add_circle), Joined(R.string.joined_circles),
    Pending(R.string.pending_filter), Expired(R.string.expired_filter),
    Profile(R.string.profile), Theme(R.string.theme);

    val section: Destination get() = when (this) {
        AddCard, Shared -> Cards
        AddCircle, Joined -> Circles
        Pending, Expired -> Requests
        else -> this
    }

    val options: List<Destination> get() = when (section) {
        Cards -> listOf(Cards, AddCard, Shared)
        Circles -> listOf(Circles, AddCircle, Joined)
        Requests -> listOf(Requests, Pending, Expired)
        else -> tabs.drop(1)
    }

    val parent: Destination? get() = when (this) {
        Home -> null
        Theme -> Profile
        else -> if (section == this) Home else section
    }

    companion object {
        val tabs = listOf(Home, Cards, Circles, Requests)
    }
}

internal fun matchingDestinations(query: String, labels: Map<Destination, String>) =
    labels.filterValues { it.contains(query.trim(), ignoreCase = true) }.keys.toList()
