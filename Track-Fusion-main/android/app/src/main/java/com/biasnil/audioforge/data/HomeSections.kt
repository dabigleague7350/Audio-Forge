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
    /** Songs you played most recently ("Play it again"). */
    val recentSongs: List<Track> = emptyList(),
    /** Your Loved songs, in a random order that stays put until you tap refresh. */
    val lovedSongs: List<Track> = emptyList(),
    /** Songs you own but never played (short ones only, so long mixes and books stay out). */
    val neverPlayed: List<Track> = emptyList(),
    /** Artists by how much you play them (or by size, before you have played anything). */
    val topArtists: List<TrackGroup> = emptyList(),
    /** The biggest genres, as quick chips. */
    val topGenres: List<TrackGroup> = emptyList(),
)

private const val DAY_MS = 24L * 60 * 60 * 1000
private const val STALE_AFTER_DAYS = 30L
private const val CONTINUE_WITHIN_DAYS = 30L
private const val NEVER_PLAYED_MAX_MS = 20L * 60 * 1000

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
    artists: List<TrackGroup> = emptyList(),
    genres: List<TrackGroup> = emptyList(),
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
        recentSongs = tracks
            .filter { !it.isRadio && (stats[it.uri]?.lastPlayedMs ?: 0L) > 0L }
            .sortedByDescending { stats[it.uri]?.lastPlayedMs ?: 0L }
            .take(limit),
        lovedSongs = tracks
            .filter { !it.isRadio && stats[it.uri]?.favorite == true }
            .shuffled(Random(seed + 3))
            .take(limit),
        neverPlayed = tracks
            .filter { !it.isRadio && (stats[it.uri]?.playCount ?: 0) == 0 && it.durationMs in 1..NEVER_PLAYED_MAX_MS }
            .shuffled(Random(seed + 4))
            .take(limit),
        topArtists = topArtists(artists, stats, limit),
        topGenres = genres.filter { it.name.isNotBlank() && it.tracks.isNotEmpty() }
            .sortedByDescending { it.tracks.size }
            .take(14),
    )
}

/** Artists ordered by their total play count; before any plays, the ones with the most songs. */
private fun topArtists(artists: List<TrackGroup>, stats: Map<String, SongStats>, limit: Int): List<TrackGroup> {
    val named = artists.filter { it.name.isNotBlank() && it.tracks.isNotEmpty() }
    fun plays(g: TrackGroup) = g.tracks.sumOf { stats[it.uri]?.playCount ?: 0 }
    val played = named.filter { plays(it) > 0 }.sortedByDescending { plays(it) }
    return (if (played.size >= 4) played else named.sortedByDescending { it.tracks.size }).take(limit)
}
