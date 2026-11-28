package de.asdfghasdfgh.ie.data

import java.util.Locale

/**
 * The demo build's world: a fixed set of entities and one media library, so the screens can be
 * photographed without a Home Assistant and without a network. Nothing here is read or stored.
 */
object Demo {

    const val USER_NAME = "Sample User"

    /** A connection that is never dialled; it only tells the screens they are signed in. */
    val connection = Connection("http://demo.invalid:8123", "demo")

    val devices: List<Device> = listOf(
        Device("light.hallway", "Hallway light", DeviceKind.LIGHT, "on"),
        Device("light.desk", "Desk lamp", DeviceKind.LIGHT, "off"),
        Device("switch.kettle", "Kettle", DeviceKind.SWITCH, "off"),
        Device("switch.radio", "Radio socket", DeviceKind.SWITCH, "on"),
        Device(
            entityId = "fan.bedroom",
            name = "Bedroom fan",
            kind = DeviceKind.SWITCH,
            state = "off",
        ),
        Device(
            entityId = "media_player.living_room",
            name = "Living room",
            kind = DeviceKind.MEDIA,
            state = "playing",
            volume = 0.35f,
            mediaTitle = "The Quiet Hour",
            mediaArtist = "Sample Artist",
        ),
        Device(
            entityId = "media_player.kitchen",
            name = "Kitchen speaker",
            kind = DeviceKind.MEDIA,
            state = "paused",
            volume = 0.6f,
        ),
    ).sortedBy { it.name.lowercase(Locale.GERMAN) }

    private val roots = listOf(
        MediaItem("demo://music", "Music", "music", canPlay = false, canExpand = true),
        MediaItem("demo://radio", "Radio", "radio", canPlay = false, canExpand = true),
    )

    private val children = mapOf(
        "demo://music" to listOf(
            MediaItem("demo://music/one", "The Quiet Hour", "music", canPlay = true, canExpand = false),
            MediaItem("demo://music/two", "Morning Train", "music", canPlay = true, canExpand = false),
            MediaItem("demo://music/three", "Paper Lanterns", "music", canPlay = true, canExpand = false),
        ),
        "demo://radio" to listOf(
            MediaItem("demo://radio/one", "Sample Radio One", "radio", canPlay = true, canExpand = false),
            MediaItem("demo://radio/two", "Sample Radio Two", "radio", canPlay = true, canExpand = false),
        ),
    )

    /** One level of the invented media browser; an unknown parent shows the top. */
    fun browse(parent: String?): List<MediaItem> = children[parent] ?: roots
}
