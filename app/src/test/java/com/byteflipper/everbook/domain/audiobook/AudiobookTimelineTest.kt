package com.byteflipper.everbook.domain.audiobook

import org.junit.Assert.assertEquals
import org.junit.Test

class AudiobookTimelineTest {

    private val tracks = listOf(
        AudiobookTrack(
            trackIndex = 0,
            title = "Part 1",
            uri = "file:///part1.mp3",
            filePath = "/part1.mp3",
            durationMs = 60_000L,
            startOffsetMs = 0L
        ),
        AudiobookTrack(
            trackIndex = 1,
            title = "Part 2",
            uri = "file:///part2.mp3",
            filePath = "/part2.mp3",
            durationMs = 90_000L,
            startOffsetMs = 60_000L
        ),
        AudiobookTrack(
            trackIndex = 2,
            title = "Part 3",
            uri = "file:///part3.mp3",
            filePath = "/part3.mp3",
            durationMs = 50_000L,
            startOffsetMs = 150_000L
        )
    )

    private val chapters = listOf(
        AudiobookChapter(
            chapterIndex = 0, trackIndex = 0, title = "Ch 1",
            startMs = 0L, endMs = 60_000L, bookStartMs = 0L, bookEndMs = 60_000L
        ),
        AudiobookChapter(
            chapterIndex = 1, trackIndex = 1, title = "Ch 2",
            startMs = 0L, endMs = 45_000L, bookStartMs = 60_000L, bookEndMs = 105_000L
        ),
        AudiobookChapter(
            chapterIndex = 2, trackIndex = 1, title = "Ch 3",
            startMs = 45_000L, endMs = 90_000L, bookStartMs = 105_000L, bookEndMs = 150_000L
        ),
        AudiobookChapter(
            chapterIndex = 3, trackIndex = 2, title = "Ch 4",
            startMs = 0L, endMs = 50_000L, bookStartMs = 150_000L, bookEndMs = 200_000L
        )
    )

    @Test
    fun mapsBetweenTrackAndBookPositionsAccurately() {
        assertEquals(200_000L, AudiobookTimeline.totalDurationMs(tracks))
        assertEquals(85_000L, AudiobookTimeline.trackToBookPosition(tracks, 1, 25_000L))
        assertEquals(1 to 25_000L, AudiobookTimeline.bookPositionToTrack(tracks, 85_000L))
        assertEquals(2 to 10_000L, AudiobookTimeline.bookPositionToTrack(tracks, 160_000L))
        assertEquals(0 to 0L, AudiobookTimeline.bookPositionToTrack(tracks, -500L))
        assertEquals(2 to 50_000L, AudiobookTimeline.bookPositionToTrack(tracks, 999_999L))
    }

    @Test
    fun resolvesChapterIndexUsingBinarySearch() {
        assertEquals(0, AudiobookTimeline.chapterIndexAt(chapters, 0L))
        assertEquals(0, AudiobookTimeline.chapterIndexAt(chapters, 59_999L))
        assertEquals(1, AudiobookTimeline.chapterIndexAt(chapters, 60_000L))
        assertEquals(2, AudiobookTimeline.chapterIndexAt(chapters, 105_000L))
        assertEquals(3, AudiobookTimeline.chapterIndexAt(chapters, 180_000L))
    }

    @Test
    fun calculatesSmartRewindProgressively() {
        assertEquals(0L, AudiobookTimeline.smartRewindMs(10_000L))
        assertEquals(3_000L, AudiobookTimeline.smartRewindMs(60_000L))
        assertEquals(5_000L, AudiobookTimeline.smartRewindMs(10 * 60_000L))
        assertEquals(10_000L, AudiobookTimeline.smartRewindMs(45 * 60_000L))
    }

    @Test
    fun computesBoundedProgress() {
        assertEquals(0f, AudiobookTimeline.progress(0L, 0L), 0.0001f)
        assertEquals(0.5f, AudiobookTimeline.progress(100_000L, 200_000L), 0.0001f)
        assertEquals(1f, AudiobookTimeline.progress(250_000L, 200_000L), 0.0001f)
    }

    @Test
    fun adjustsRemainingTimeAndFormatsSpeedSteps() {
        assertEquals(60_000L, AudiobookTimeline.adjustedDurationMs(60_000L, 1.0f))
        assertEquals(40_000L, AudiobookTimeline.adjustedDurationMs(60_000L, 1.5f))
        assertEquals(20_000L, AudiobookTimeline.adjustedDurationMs(60_000L, 3.0f))

        assertEquals("1.0", AudiobookTimeline.formatSpeed(1.0f))
        assertEquals("1.25", AudiobookTimeline.formatSpeed(1.25f))
        assertEquals("1.5", AudiobookTimeline.formatSpeed(1.5f))
        assertEquals("2.05", AudiobookTimeline.formatSpeed(2.05f))
        assertEquals("3.0", AudiobookTimeline.formatSpeed(3.0f))
    }

    @Test
    fun convertsSemitonesAndVinylPitchAccurately() {
        assertEquals(1.0f, AudiobookTimeline.semitonesToPitchFactor(0), 0.0001f)
        assertEquals(2.0f, AudiobookTimeline.semitonesToPitchFactor(12), 0.0001f)
        assertEquals(0.5f, AudiobookTimeline.semitonesToPitchFactor(-12), 0.0001f)

        assertEquals(0, AudiobookTimeline.speedToSemitones(1.0f))
        assertEquals(12, AudiobookTimeline.speedToSemitones(2.0f))
        assertEquals(-12, AudiobookTimeline.speedToSemitones(0.5f))

        for (st in -12..12) {
            val factor = AudiobookTimeline.semitonesToPitchFactor(st)
            assertEquals(st, AudiobookTimeline.pitchFactorToSemitones(factor))
        }

        assertEquals(1.5f, AudiobookTimeline.effectivePitchFactor(1.5f, 0, linkPitchToSpeed = true), 0.0001f)
        assertEquals(1.0f, AudiobookTimeline.effectivePitchFactor(1.5f, 0, linkPitchToSpeed = false), 0.0001f)

        assertEquals("0 st", AudiobookTimeline.formatSemitones(0))
        assertEquals("+5 st", AudiobookTimeline.formatSemitones(5))
        assertEquals("\u22123 st", AudiobookTimeline.formatSemitones(-3))
    }

    @Test
    fun resolvingMissingDurationMovesLaterChaptersWithoutLosingTheirLocalTimes() {
        val missing = AudiobookSessionState(
            tracks = tracks.mapIndexed { i, track ->
                if (i == 0) track.copy(durationMs = 0)
                else track.copy(startOffsetMs = track.startOffsetMs - 60_000)
            },
            chapters = chapters.mapIndexed { i, chapter ->
                if (i == 0) chapter.copy(endMs = 0, bookEndMs = 0)
                else chapter.copy(
                    bookStartMs = chapter.bookStartMs - 60_000,
                    bookEndMs = chapter.bookEndMs - 60_000
                )
            }
        )
        val resolved = AudiobookTimeline.withKnownDuration(missing, 0, 60_000)
        assertEquals(tracks, resolved.tracks)
        assertEquals(chapters, resolved.chapters)
        assertEquals(200_000L, resolved.totalDurationMs)
        assertEquals(resolved, AudiobookTimeline.withKnownDuration(resolved, 0, 60_000))
    }

    @Test
    fun ignoresInvalidDurationsAndMissingTracks() {
        val session = AudiobookSessionState(tracks = listOf(tracks.first().copy(durationMs = 0)))
        assertEquals(session, AudiobookTimeline.withKnownDuration(session, 0, -1))
        assertEquals(session, AudiobookTimeline.withKnownDuration(session, 5, 1000))
    }
}
