package com.music.audioly.data.stats

import java.time.LocalDate
import java.time.YearMonth

data class ReplayReceiptMonth(val month: YearMonth, val ms: Long, val plays: Int = 0)

data class ReplayReceipt(val title: String, val months: List<ReplayReceiptMonth>)

data class ReplayDetails(
    val song: ReplayReceipt? = null,
    val artist: ReplayReceipt? = null,
    val album: ReplayReceipt? = null,
    val peakMonth: ReplayReceiptMonth? = null,
)

/** Use the same charts that pick the year's winners, including older and synced buckets. */
internal fun replayDetails(
    year: ReplaySummary,
    months: Map<YearMonth, ReplaySummary>,
): ReplayDetails {
    val ordered = months.toSortedMap()

    fun receipt(title: String, totals: (ReplaySummary) -> Pair<Long, Int>?): ReplayReceipt? {
        val breakdown = ordered.mapNotNull { (month, summary) ->
            totals(summary)?.let { (ms, plays) ->
                ReplayReceiptMonth(month, ms, plays).takeIf { ms > 0 || plays > 0 }
            }
        }
        return if (breakdown.isEmpty()) null else ReplayReceipt(title, breakdown)
    }
    fun songKey(song: RankedSong): String = ListeningStats.mergeKey(
        TrackEntry(id = song.song.videoId, title = song.song.title, artist = song.song.artist),
    )

    return ReplayDetails(
        song = year.songs.firstOrNull()?.let { top ->
            val key = songKey(top)
            receipt(top.song.title) { month ->
                month.songs.firstOrNull { songKey(it) == key }?.let { it.ms to it.plays }
            }
        },
        artist = year.artists.firstOrNull()?.let { top ->
            receipt(top.title) { month ->
                month.artists.firstOrNull { it.title.equals(top.title, ignoreCase = true) }
                    ?.let { it.ms to it.plays }
            }
        },
        album = year.albums.firstOrNull()?.let { top ->
            receipt(top.title) { month ->
                val matches = month.albums.filter {
                    (top.browseId != null && it.browseId == top.browseId) ||
                        (it.title.equals(top.title, ignoreCase = true) &&
                            it.subtitle.orEmpty().equals(top.subtitle.orEmpty(), ignoreCase = true))
                }
                if (matches.isEmpty()) null else matches.sumOf { it.ms } to matches.sumOf { it.plays }
            }
        },
        peakMonth = ordered.entries.maxByOrNull { it.value.totalMs }
            ?.takeIf { it.value.totalMs > 0 }
            ?.let { ReplayReceiptMonth(it.key, it.value.totalMs, it.value.totalPlays) },
    )
}

data class ReplayStreak(val days: Int, val longest: Int)

internal fun listeningStreak(year: Int, dayMs: Map<String, Long>): ReplayStreak {
    val dates = dayMs.entries.mapNotNull { (key, ms) ->
        if (ms <= 0) null else runCatching { LocalDate.parse(key) }.getOrNull()?.takeIf { it.year == year }
    }.sorted()
    var previous: LocalDate? = null
    var run = 0
    var best = 0
    for (date in dates) {
        run = if (previous?.plusDays(1) == date) run + 1 else 1
        best = maxOf(best, run)
        previous = date
    }
    return ReplayStreak(dates.size, best)
}
