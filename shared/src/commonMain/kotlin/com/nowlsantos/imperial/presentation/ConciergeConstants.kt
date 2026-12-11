package com.nowlsantos.imperial.presentation

/**
 * PRODUCTION METADATA CONSTANTS & DEFAULTS FOR ARIS-GEMINI
 */
internal enum class ActionStatus(val value: String) {
    CONFIRMED("CONFIRMED"),
    SCHEDULED("SCHEDULED"),
    RESERVED("RESERVED"),
    SPA_RESERVED("SPA_RESERVED"),
    PRIORITY_DISPATCH("PRIORITY_DISPATCH")
}

internal enum class SystemStateKey(val key: String) {
    SUBTITLE("subtitle"),
    SUBTITLE_TYPE("subtitleType"),
    SUBTITLE_ARG_1("subtitleArg1"),
    SUBTITLE_ARG_2("subtitleArg2"),
    STATUS("status"),
    STATUS_VEHICLE("statusVehicle"),
    SCENE("scene"),
    DND("dnd")
}

internal enum class ServiceSubtitleType(val value: String) {
    HOUSEKEEPING_DEFAULT("HOUSEKEEPING_DEFAULT"),
    VALET_BOX_PICKUP("VALET_BOX_PICKUP"),
    GUESTS_DATETIME("GUESTS_DATETIME"),
    TRANSPORT("TRANSPORT"),
    TABLE_RESERVATION("TABLE_RESERVATION")
}

internal enum class DevicePowerState(val value: String) {
    ON("ON"),
    OFF("OFF")
}

internal enum class SectionNodes(val value: String) {
    ROOM_CONTROLS("Room Controls"),
    TV("TV"),
    SPA_AND_WELLNESS("Spa and Wellness"),
    SPA_TREATMENTS("Menu"),
    PEN_ACADEMY("Imperial Academy"),
    TRANSPORTATION("Transportation"),
    RESTAURANTS("Restaurants and Bars")
}

internal enum class ActionDefaultText(val value: String) {
    SHOE_SHINE("Shoe Shine"),
    MAKEUP_ROOM("Makeup Room"),
    VALET_BOX_PICKUP("Valet Box Pickup"),
    ORDER_SUMMARY("Order Summary")
}

/**
 * PURE FACTUAL TOOL FEEDBACK FOR ARIS-GEMINI
 * Concise, factual status confirmations to prevent model repetition and latency.
 */
internal object ArisFeedback {
    fun navSuccess(name: String, content: String, prevName: String? = null) =
        "Status: SUCCESS. Displayed '$name'."
    fun navNotFound(target: String) =
        "Status: NOT_FOUND. Could not locate '$target'."
    fun selectionSuccess(group: String, option: String) =
        "Status: SUCCESS. Selected '$option' for '$group'."
    fun roomUpdate(cat: String, target: String, value: String) =
        "Status: SUCCESS. Adjusted $cat in $target to $value."
    fun mediaPlaying(value: String, category: String) =
        "Status: SUCCESS. Displayed $value on $category."
    fun mediaFilterOpened(category: String, filterCategories: List<String>) =
        "Status: SUCCESS. Opened $category filter menu. Available categories: ${filterCategories.joinToString(", ")}."
    fun mediaFilterClosed(category: String) =
        "Status: SUCCESS. Closed $category filter menu."
    fun orderSubmitted() =
        "Status: SUCCESS. Order summary ready."
    fun serviceInfo(topic: String, content: String) =
        "Status: SUCCESS. Displaying $topic."
    fun returningHome() =
        "Status: SUCCESS. Returned to Home screen."
    fun housekeepingDispatched(items: String) =
        "Status: SUCCESS. Housekeeping request for $items dispatched."
    fun dndUpdated(enabled: Boolean, untilTime: String) =
        "Status: SUCCESS. Do Not Disturb set to ${if (enabled) "ON" else "OFF"}."
    fun valetScheduled(type: String) =
        "Status: SUCCESS. Valet pickup for $type scheduled."
    fun experienceBooked(exp: String, party: Int, date: String) =
        "Status: SUCCESS. Booked $exp for $party guests on $date."
    fun spaBooked(treatment: String, party: Int, dateTime: String) =
        "Status: SUCCESS. Booked $treatment at $dateTime."
    fun transportBooked(dest: String, time: String, vehicle: String) =
        "Status: SUCCESS. Booked $vehicle to $dest at $time."
    fun tableReserved(rest: String, party: Int, time: String) =
        "Status: SUCCESS. Reserved table at $rest."
    fun sceneActivated(scene: String) =
        "Status: SUCCESS. Activated $scene scene."
    fun penChatSent(recipient: String) =
        "Status: SUCCESS. Message sent to $recipient."
    fun orderConfirmed() =
        "Status: SUCCESS. Order confirmed."
    fun weatherReport(weather: String) =
        "Status: SUCCESS. London weather: $weather."
    fun enteringStandby() =
        "Status: SUCCESS. Entering standby mode. MANDATORY: Speak a warm, brief British standby confirmation aloud right now (for example: 'Certainly, I am entering standby now. Simply tap whenever you require my assistance.') before concluding."
    fun selectionGroupToggled(groupTitle: String, expanded: Boolean, options: List<String> = emptyList()): String {
        val action = if (expanded) "Opened" else "Closed"
        val optionsHint = if (expanded && options.isNotEmpty()) {
            " Available options: ${options.joinToString(", ")}."
        } else ""
        return "Status: SUCCESS. $action '$groupTitle'.$optionsHint"
    }
    fun selectionGroupsExpandedAll() =
        "Status: SUCCESS. Opened all option groups on this screen."
    fun selectionGroupsCollapsedAll() =
        "Status: SUCCESS. Collapsed all option groups on this screen."
    fun modalClosed(closedName: String? = null, returnedTo: String? = null): String = when {
        !closedName.isNullOrBlank() && !returnedTo.isNullOrBlank() ->
            "Status: SUCCESS. Closed '$closedName' and returned to '$returnedTo'."
        !closedName.isNullOrBlank() ->
            "Status: SUCCESS. Closed '$closedName'."
        else ->
            "Status: SUCCESS. Closed modal."
    }
    fun noModalOpen() =
        "Status: NOT_APPLICABLE. No modal, menu, or detail sheet is currently open."
}

internal enum class MediaCategory(
    val nodeName: String,
    val sectionTitle: String,
    val filterCategories: List<String>
) {
    TV(
        nodeName = "TV",
        sectionTitle = "TV CHANNELS",
        filterCategories = listOf("All", "Local", "News", "Entertainment", "Family", "Sports")
    ),
    RADIO(
        nodeName = "Radio",
        sectionTitle = "RADIO STATIONS",
        filterCategories = listOf("All", "Top 40", "Pop", "News", "Dance & Electronic", "Relaxing")
    ),
    MOVIES(
        nodeName = "Movies",
        sectionTitle = "MOVIES & CINEMA",
        filterCategories = listOf("All", "Action", "Comedy", "Drama", "Family", "Sci-Fi")
    );

    companion object {
        fun from(name: String): MediaCategory {
            return entries.find { it.nodeName.equals(name.trim(), ignoreCase = true) } ?: TV
        }
    }
}
