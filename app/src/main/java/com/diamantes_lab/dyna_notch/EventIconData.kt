package com.diamantes_lab.dyna_notch

/**
 * Platform-neutral icon data: every activity icon as SVG-style path strings on a 24x24 grid.
 * The same data is rendered by Compose (EventIcon, in the app) and by Android Views (the real
 * overlay), so the preview and the island always use identical icons.
 */
internal class IconPart(val d: String, val filled: Boolean)

internal object EventIconData {
    const val GRID = 24f
    const val STROKE_WIDTH = 1.9f

    private fun stroke(d: String) = IconPart(d, false)
    private fun fill(d: String) = IconPart(d, true)
    private fun line(x1: Float, y1: Float, x2: Float, y2: Float) = IconPart("M $x1 $y1 L $x2 $y2", false)
    private fun circlePath(cx: Float, cy: Float, r: Float) =
        "M ${cx - r} $cy A $r $r 0 1 0 ${cx + r} $cy A $r $r 0 1 0 ${cx - r} $cy Z"
    private fun ring(cx: Float, cy: Float, r: Float) = IconPart(circlePath(cx, cy, r), false)
    private fun dot(cx: Float, cy: Float, r: Float) = IconPart(circlePath(cx, cy, r), true)
    private fun boxPath(x: Float, y: Float, w: Float, h: Float, r: Float) =
        "M ${x + r} $y H ${x + w - r} A $r $r 0 0 1 ${x + w} ${y + r} V ${y + h - r} " +
            "A $r $r 0 0 1 ${x + w - r} ${y + h} H ${x + r} A $r $r 0 0 1 $x ${y + h - r} " +
            "V ${y + r} A $r $r 0 0 1 ${x + r} $y Z"
    private fun box(x: Float, y: Float, w: Float, h: Float, r: Float) = IconPart(boxPath(x, y, w, h, r), false)
    private fun boxFill(x: Float, y: Float, w: Float, h: Float, r: Float) = IconPart(boxPath(x, y, w, h, r), true)

    fun parts(eventId: String): List<IconPart> = when (eventId) {
        IslandEventContract.EVENT_MEDIA -> listOf(
            stroke("M 9 18 L 9 5.5 L 19 3.5 L 19 16"),
            dot(7.6f, 17.6f, 2.6f),
            dot(17.6f, 16.0f, 2.6f)
        )
        IslandEventContract.EVENT_CALLS -> listOf(
            fill("M 6.6 3.2 C 7.3 2.9 8.1 3.2 8.4 3.9 L 9.8 7.1 C 10.0 7.7 9.9 8.3 9.5 8.7 L 8.3 9.9 C 9.4 12.1 11.9 14.6 14.1 15.7 L 15.3 14.5 C 15.7 14.1 16.3 14.0 16.9 14.2 L 20.1 15.6 C 20.8 15.9 21.1 16.7 20.8 17.4 C 20.2 19.0 18.8 20.5 17.0 20.4 C 10.0 20.0 4.0 14.0 3.6 7.0 C 3.5 5.2 5.0 3.8 6.6 3.2 Z")
        )
        IslandEventContract.EVENT_NOTIFICATIONS -> listOf(
            stroke("M 6 16.5 C 6.9 15.6 7.2 14.6 7.2 12.6 L 7.2 10.6 C 7.2 8.0 9.3 6.0 12 6.0 C 14.7 6.0 16.8 8.0 16.8 10.6 L 16.8 12.6 C 16.8 14.6 17.1 15.6 18 16.5 Z"),
            line(12.0f, 3.4f, 12.0f, 6.0f),
            stroke("M 10 19.2 C 10.4 20.2 11.1 20.7 12 20.7 C 12.9 20.7 13.6 20.2 14 19.2")
        )
        IslandEventContract.EVENT_CHARGING -> listOf(
            fill("M 13.6 2.6 L 5.6 13.2 L 11.0 13.2 L 10.0 21.4 L 18.4 10.4 L 12.9 10.4 Z")
        )
        IslandEventContract.EVENT_BATTERY -> listOf(
            box(2.6f, 7.2f, 16.4f, 9.6f, 2.6f),
            line(21.2f, 10.6f, 21.2f, 13.4f),
            boxFill(5.2f, 9.8f, 8.6f, 4.4f, 1.2f)
        )
        IslandEventContract.EVENT_AUDIO -> listOf(
            stroke("M 4.5 14 L 4.5 12 C 4.5 7.6 7.8 4.5 12 4.5 C 16.2 4.5 19.5 7.6 19.5 12 L 19.5 14"),
            boxFill(3.2f, 13.2f, 4.6f, 7.0f, 2.1f),
            boxFill(16.2f, 13.2f, 4.6f, 7.0f, 2.1f)
        )
        IslandEventContract.EVENT_TIMER -> listOf(
            ring(12.0f, 13.6f, 7.6f),
            line(12.0f, 13.6f, 12.0f, 9.6f),
            line(9.6f, 3.2f, 14.4f, 3.2f),
            line(17.6f, 7.2f, 19.0f, 5.8f)
        )
        IslandEventContract.EVENT_STOPWATCH -> listOf(
            ring(12.0f, 13.4f, 7.4f),
            line(12.0f, 13.4f, 15.2f, 10.4f),
            line(10.0f, 2.8f, 14.0f, 2.8f),
            line(12.0f, 2.8f, 12.0f, 6.0f),
            dot(12.0f, 13.4f, 1.2f)
        )
        IslandEventContract.EVENT_NAVIGATION -> listOf(
            fill("M 20.4 3.6 L 12.4 20.8 L 10.8 13.2 L 3.2 11.6 Z")
        )
        IslandEventContract.EVENT_DOWNLOAD -> listOf(
            line(12.0f, 3.6f, 12.0f, 14.6f),
            stroke("M 7.4 10.4 L 12 15 L 16.6 10.4"),
            stroke("M 4.6 16.4 L 4.6 18.2 C 4.6 19.4 5.4 20.2 6.6 20.2 L 17.4 20.2 C 18.6 20.2 19.4 19.4 19.4 18.2 L 19.4 16.4")
        )
        IslandEventContract.EVENT_DELIVERY -> listOf(
            stroke("M 12 3.2 L 20.2 7.4 L 20.2 16.6 L 12 20.8 L 3.8 16.6 L 3.8 7.4 Z"),
            stroke("M 3.8 7.4 L 12 11.6 L 20.2 7.4"),
            line(12.0f, 11.6f, 12.0f, 20.8f)
        )
        IslandEventContract.EVENT_RIDE -> listOf(
            stroke("M 3.2 14.6 L 4.8 9.6 C 5.1 8.7 5.9 8.2 6.8 8.2 L 17.2 8.2 C 18.1 8.2 18.9 8.7 19.2 9.6 L 20.8 14.6"),
            box(2.8f, 14.0f, 18.4f, 4.4f, 1.8f),
            dot(7.2f, 16.2f, 1.2f),
            dot(16.8f, 16.2f, 1.2f),
            line(5.4f, 18.4f, 5.4f, 20.2f),
            line(18.6f, 18.4f, 18.6f, 20.2f)
        )
        IslandEventContract.EVENT_SCREEN_RECORDING -> listOf(
            ring(12.0f, 12.0f, 8.6f),
            dot(12.0f, 12.0f, 4.4f)
        )
        IslandEventContract.EVENT_SCREEN_CAST -> listOf(
            stroke("M 3.4 8.6 L 3.4 7 C 3.4 5.6 4.4 4.6 5.8 4.6 L 18.2 4.6 C 19.6 4.6 20.6 5.6 20.6 7 L 20.6 17 C 20.6 18.4 19.6 19.4 18.2 19.4 L 14 19.4"),
            stroke("M 3.4 13.4 C 6.9 13.4 9.6 16.1 9.6 19.4"),
            stroke("M 3.4 17.2 C 5 17.2 5.8 18 5.8 19.4"),
            dot(3.9f, 19.0f, 1.1f)
        )
        IslandEventContract.EVENT_SPORTS -> listOf(
            ring(12.0f, 12.0f, 8.6f),
            fill("M 12 8 L 15.6 10.6 L 14.2 14.8 L 9.8 14.8 L 8.4 10.6 Z"),
            line(12.0f, 3.4f, 12.0f, 8.0f),
            line(15.6f, 10.6f, 20.2f, 9.2f),
            line(14.2f, 14.8f, 17.0f, 18.8f),
            line(9.8f, 14.8f, 7.0f, 18.8f),
            line(8.4f, 10.6f, 3.8f, 9.2f)
        )
        IslandEventContract.EVENT_FILE_TRANSFER -> listOf(
            line(4.2f, 8.2f, 19.4f, 8.2f),
            stroke("M 15.6 4.4 L 19.8 8.2 L 15.6 12"),
            line(19.8f, 15.8f, 4.6f, 15.8f),
            stroke("M 8.4 12 L 4.2 15.8 L 8.4 19.6")
        )
        IslandEventContract.EVENT_TRANSIT -> listOf(
            box(5.0f, 3.6f, 14.0f, 13.6f, 3.4f),
            line(5.0f, 11.0f, 19.0f, 11.0f),
            dot(9.0f, 14.2f, 1.1f),
            dot(15.0f, 14.2f, 1.1f),
            line(8.4f, 17.2f, 6.2f, 20.6f),
            line(15.6f, 17.2f, 17.8f, 20.6f),
            line(9.4f, 7.2f, 14.6f, 7.2f)
        )
        IslandEventContract.EVENT_FLIGHT -> listOf(
            fill("M 21.2 3.2 C 21.9 3.9 21.8 5.0 21.0 5.8 L 17.6 9.2 L 19.4 18.6 L 17.6 20.4 L 13.2 13.4 L 9.4 17.2 L 9.8 20.2 L 8.4 21.4 L 6.4 17.6 L 2.6 15.6 L 3.8 14.2 L 6.8 14.6 L 10.6 10.8 L 3.6 6.4 L 5.4 4.6 L 14.8 6.4 L 18.2 3.0 C 19.0 2.2 20.3 2.3 21.2 3.2 Z")
        )
        IslandEventContract.EVENT_BOOKING -> listOf(
            line(3.6f, 5.0f, 3.6f, 19.4f),
            line(3.6f, 16.0f, 20.4f, 16.0f),
            line(20.4f, 16.0f, 20.4f, 19.4f),
            stroke("M 3.6 12.4 L 20.4 12.4 L 20.4 16"),
            box(6.2f, 8.4f, 5.0f, 4.0f, 1.6f),
            stroke("M 13.4 12.4 L 13.4 10.6 C 13.4 9.4 14.2 8.6 15.4 8.6 L 17.2 8.6 C 19 8.6 20.4 10 20.4 11.8 L 20.4 12.4")
        )
        IslandEventContract.EVENT_SHAZAM -> listOf(
            ring(12.0f, 12.0f, 8.8f),
            stroke("M 15.6 8.2 C 14.6 6.8 11.2 6.8 9.8 8.4 C 8.6 9.8 9.4 11.4 12 12 C 14.6 12.6 15.4 14.2 14.2 15.6 C 12.8 17.2 9.4 17.2 8.4 15.8")
        )
        IslandEventContract.EVENT_PAYMENT -> listOf(
            box(2.8f, 5.4f, 18.4f, 13.2f, 3.0f),
            line(2.8f, 9.8f, 21.2f, 9.8f),
            line(6.2f, 14.6f, 10.2f, 14.6f),
            stroke("M 15 12.6 C 15.9 13.5 15.9 15.1 15 16"),
            stroke("M 17.4 11.8 C 19 13.4 19 15.2 17.4 16.8")
        )
        IslandEventContract.EVENT_UNLOCK -> listOf(
            box(5.6f, 10.6f, 12.8f, 9.8f, 2.6f),
            stroke("M 8.6 10.6 L 8.6 8 C 8.6 5.8 10.1 4.2 12 4.2 C 13.9 4.2 15.4 5.8 15.4 8 L 15.4 10.6"),
            dot(12.0f, 15.4f, 1.3f)
        )
        // Hotspot: a broadcasting dot with two arcs on each side, "(( • ))".
        IslandEventContract.EVENT_HOTSPOT -> listOf(
            dot(12.0f, 12.0f, 2.2f),
            stroke("M 8.6 8.6 C 6.9 10.3 6.9 13.7 8.6 15.4"),
            stroke("M 15.4 8.6 C 17.1 10.3 17.1 13.7 15.4 15.4"),
            stroke("M 6.0 5.8 C 2.6 9.2 2.6 14.8 6.0 18.2"),
            stroke("M 18.0 5.8 C 21.4 9.2 21.4 14.8 18.0 18.2")
        )
        IslandEventContract.EVENT_FLIPPER -> listOf(
            box(4.0f, 3.6f, 16.0f, 16.8f, 4.2f),
            box(7.0f, 6.4f, 10.0f, 5.0f, 1.4f),
            dot(9.4f, 16.0f, 1.1f),
            dot(12.2f, 16.0f, 1.1f),
            dot(9.4f, 16.0f, 1.1f),
            dot(16.0f, 15.2f, 1.7f)
        )
        else -> listOf(
            fill("M 12 3.4 C 12.6 8.4 15.6 11.4 20.6 12 C 15.6 12.6 12.6 15.6 12 20.6 C 11.4 15.6 8.4 12.6 3.4 12 C 8.4 11.4 11.4 8.4 12 3.4 Z")
        )
    }
}
