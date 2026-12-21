package com.diamantes_lab.dyna_notch.overlay.activities.map

import com.diamantes_lab.dyna_notch.overlay.activities.IslandActivity
import com.diamantes_lab.dyna_notch.overlay.components.NavDirection
import java.util.Locale

internal data class ParsedNavInfo(
    val direction: NavDirection,
    val stepDistance: String,
    val instruction: String,
    val tripSummary: String,
    /** True for non-step notifications (traffic alerts, "route active"): no distance, no turn. */
    val isAlert: Boolean = false
)

/**
 * Parses a navigation notification into display fields. Moved unchanged.
 * Distance now comes only from the notification text (invented progress*10km removed).
 */
internal fun parseNavigationInfo(activity: IslandActivity): ParsedNavInfo {
    val combined = listOf(activity.title, activity.subtitle, activity.description)
        .filter { it.isNotBlank() }
        .joinToString(" • ")

    val lower = combined.lowercase(Locale.getDefault())
    val direction = when {
        "u-turn" in lower || "u turn" in lower || "uturn" in lower -> NavDirection.U_TURN
        "slight left" in lower || "bear left" in lower || "keep left" in lower -> NavDirection.SLIGHT_LEFT
        "slight right" in lower || "bear right" in lower || "keep right" in lower -> NavDirection.SLIGHT_RIGHT
        "left" in lower -> NavDirection.LEFT
        "right" in lower -> NavDirection.RIGHT
        else -> NavDirection.STRAIGHT
    }

    // Maps/Waze may use km, m, mi, ft or yd. Distances are only taken from real text;
    // nothing is invented from progress any more.
    val distanceRegex = Regex(
        """\b(\d+(?:[.,]\d+)?\s*(?:km|mi|ft|yd|m))\b""",
        RegexOption.IGNORE_CASE
    )
    val explicitDistance = distanceRegex.find(activity.subtitle)?.value
        ?: distanceRegex.find(activity.title)?.value
        ?: distanceRegex.find(activity.description)?.value

    val stepDistance = explicitDistance?.replace(Regex("""\s+"""), " ").orEmpty()

    val hasTurnWord = Regex(
        """\b(turn|head|continue|straight|keep|bear|merge|exit|roundabout|u-turn|take|follow|slight|left|right)\b""",
        RegexOption.IGNORE_CASE
    ).containsMatchIn(lower)
    val isAlert = explicitDistance == null && !hasTurnWord

    // Trip summary: prefer the notification sub-text; accept both "•" and "·" separators.
    val tripSummary = when {
        activity.description.isNotBlank() -> activity.description
        "•" in activity.subtitle -> activity.subtitle.substringAfter("•").trim()
        "·" in activity.subtitle -> activity.subtitle.substringAfter("·").trim()
        else -> "Route active"
    }

    // If the title is only a distance ("250 m"), the instruction is the text line.
    val titleIsOnlyDistance = explicitDistance != null &&
            activity.title.replace(distanceRegex, "").isBlank()
    val instruction = when {
        titleIsOnlyDistance && activity.subtitle.isNotBlank() ->
            activity.subtitle.replace(distanceRegex, "").trim(' ', '•', '·', '-')
                .ifBlank { activity.subtitle }
        activity.title.isNotBlank() -> activity.title
        activity.subtitle.isNotBlank() && explicitDistance == null -> activity.subtitle
        else -> "Continue on route"
    }

    return ParsedNavInfo(
        direction = direction,
        stepDistance = stepDistance,
        instruction = instruction,
        tripSummary = tripSummary,
        isAlert = isAlert
    )
}

/** Sample used by previews so the real renderer is shown, not a mock. */
internal object MapSamples {
    fun navigation(now: Long = System.currentTimeMillis()) = IslandActivity(
        id = "sample:navigation",
        type = com.diamantes_lab.dyna_notch.IslandEventContract.EVENT_NAVIGATION,
        title = "Turn right onto Rizal Ave",
        subtitle = "250 m",
        description = "12 min • 4.2 km",
        progress = 0f,
        indeterminate = true,
        artworkUri = null,
        startedAt = 0L,
        updatedAt = now,
        priority = 95,
        ongoing = true
    )
}
