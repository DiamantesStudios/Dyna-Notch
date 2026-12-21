package com.diamantes_lab.dyna_notch.overlay.activities

/**
 * Package-name fragments for ride-hailing and delivery apps (Philippines + worldwide).
 * Matching is by lower-case fragment, not exact id, because exact ids differ per region/build.
 * Fragments without a verified package id (e.g. GreenGSM) match by name only.
 */
internal object RideDeliveryApps {
    /** Ride apps. The older built-in set (grab, uber, angkas, joyride) stays in the listener. */
    val RIDE = listOf(
        "greengsm", "green.gsm", "indriver", "sinet.startup", "lyft", "gojek", "careem", "cabify",
        "mtakso", "taxsee", "olacabs", "didiglobal", "yandex.taxi", "freenow", "taxi.android",
        "moveit", "maxim", "bykea", "pathao", "grabtaxi", "ridewithvia", "hailo",
        "blablacar", "heetch", "kapten", "wingz"
    )

    /** Delivery apps. The older built-in set (foodpanda, lalamove, grabfood) stays in the listener. */
    val DELIVERY = listOf(
        "ubercab.eats", "ubereats", "doordash", "deliveroo", "glovoapp", "wolt", "foodfox",
        "yandex.eda", "justeat", "takeaway", "zomato", "swiggy", "talabat", "hungerstation",
        "shopeefood", "foody", "grubhub", "postmates", "instacart", "pickaroo", "toktok",
        "mrspeedy", "borzo", "jollibee", "mcdonalds", "mangoo", "gofood", "grabfood",
        "boltfood", "bolt.food", "menulog", "skipthedishes", "rappi", "ifood", "pedidosya", "dominos"
    )

    /** Extra notification phrases (lower-case). */
    val RIDE_TEXT = listOf(
        "driver has arrived", "driver arrived", "driver is nearby", "your driver is",
        "heading to pickup", "arriving at pickup", "rider is arriving", "driver is waiting"
    )

    val DELIVERY_TEXT = listOf(
        "rider is on the way", "rider has picked up", "your food is on the way",
        "preparing your order", "courier is on the way", "courier on the way",
        "order is on the way", "driver is bringing your", "your order has been picked up",
        "rider is nearby", "order is being prepared"
    )

    fun isRidePackage(pkg: String) = RIDE.any { pkg.contains(it) }
    fun isDeliveryPackage(pkg: String) = DELIVERY.any { pkg.contains(it) }
    fun matchesRideText(text: String) = RIDE_TEXT.any { text.contains(it) }
    fun matchesDeliveryText(text: String) = DELIVERY_TEXT.any { text.contains(it) }
}
