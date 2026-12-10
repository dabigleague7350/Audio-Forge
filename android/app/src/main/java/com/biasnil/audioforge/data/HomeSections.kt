package com.biasnil.audioforge.data

import kotlin.random.Random

/** What the Home screen shows: lists of albums (and songs) picked from your listening history. */
data class HomeSections(
    val lastPlayed: List<TrackGroup> = emptyList(),
    /** Albums you started and haven't played all the way through. */
    val continueListening: List<TrackGroup> = emptyList(),
    val recentlyAdded: List<TrackGroup> = emptyList(),
    /** Albums you used to play and haven't for a while. */
    val rediscover: List<TrackGroup> = emptyList(),
    val random: List<TrackGroup> = emptyList(),
    val mostPlayedAlbums: List<TrackGroup> = emptyList(),
    val mostPlayedSongs: List<Track> = emptyList(),
)

private const val DAY_MS = 24L * 60 * 60 * 1000
private const val STALE_AFTER_DAYS = 30L
private const val CONTINUE_WITHIN_DAYS = 30L

private class AlbumInfo(
    val group: TrackGroup,
    val plays: Int,
    val lastPlayedMs: Long,
    val addedMs: Long,
    val tracksPlayed: Int,
)

/**
 * Works the Home lists out of the library and the play counts. Pure (no Android types), so it
 * can run on a background thread and be unit tested. [seed] fixes the random picks, so they
 * don't reshuffle every time something recomposes.
 */
fun homeSections(
    albums: List<TrackGroup>,
    tracks: List<Track>,
    stats: Map<String, SongStats>,
    nowMs: Long,
    seed: Long,
    limit: Int = 16,
): HomeSections {
    val infos = albums.filter { it.name.isNotEmpty() && it.tracks.isNotEmpty() }.map { album ->
        var plays = 0
        var last = 0L
        var added = 0L
        var played = 0
        for (track in album.tracks) {
            val s = stats[track.uri]
            if (s != null && s.playCount > 0) {
                plays += s.playCount
                played++
            }
            if (s != null && s.lastPlayedMs > last) last = s.lastPlayedMs
            if (track.dateAddedMs > added) added = track.dateAddedMs
        }
        AlbumInfo(album, plays, last, added, played)
    }

    val staleBefore = nowMs - STALE_AFTER_DAYS * DAY_MS
    val continueAfter = nowMs - CONTINUE_WITHIN_DAYS * DAY_MS

    val rediscoverOld = infos.filter { it.plays > 0 && it.lastPlayedMs < staleBefore }.shuffled(Random(seed))
    val rediscover = if (rediscoverOld.size >= limit) rediscoverOld
    else rediscoverOld + infos.filter { it.plays == 0 }.shuffled(Random(seed + 2))

    return HomeSections(
        lastPlayed = infos.filter { it.lastPlayedMs > 0 }.sortedByDescending { it.lastPlayedMs }.take(limit).map { it.group },
        continueListening = infos
            .filter { it.tracksPlayed in 1 until it.group.tracks.size && it.lastPlayedMs >= continueAfter }
            .sortedByDescending { it.lastPlayedMs }.take(limit).map { it.group },
        recentlyAdded = infos.filter { it.addedMs > 0 }.sortedByDescending { it.addedMs }.take(limit).map { it.group },
        rediscover = rediscover.take(limit).map { it.group },
        random = infos.shuffled(Random(seed + 1)).take(limit).map { it.group },
        mostPlayedAlbums = infos.filter { it.plays > 0 }.sortedByDescending { it.plays }.take(limit).map { it.group },
        mostPlayedSongs = tracks
            .filter { !it.isRadio && (stats[it.uri]?.playCount ?: 0) > 0 }
            .sortedByDescending { stats[it.uri]?.playCount ?: 0 }
            .take(10),
    )
}
