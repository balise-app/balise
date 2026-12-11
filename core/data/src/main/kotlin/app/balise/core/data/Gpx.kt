package app.balise.core.data

import java.time.Instant
import java.time.LocalDate

/**
 * GPX 1.1: one <trk> per day, one <trkseg> per run or lift.
 * GPX 1.1 has no name on <trkseg>, so the piste label or lift name goes in a namespaced extension.
 */
internal object Gpx {
    const val NS = "http://www.topografix.com/GPX/1/1"
    const val BALISE_NS = "urn:balise:gpx:1"

    fun write(day: DayEntity, segments: List<SegmentEntity>, samples: List<SampleEntity>): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8"?>""").append('\n')
        append("""<gpx version="1.1" creator="Balise" xmlns="$NS" xmlns:balise="$BALISE_NS" """)
        append("""xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance" """)
        append("""xsi:schemaLocation="$NS http://www.topografix.com/GPX/1/1/gpx.xsd">""").append('\n')
        append("<metadata><time>").append(Instant.ofEpochMilli(day.startMs)).append("</time></metadata>\n")
        val title = listOfNotNull(day.resortName, LocalDate.ofEpochDay(day.dateEpochDay).toString()).joinToString(" ")
        append("<trk><name>").append(esc(title)).append("</name><type>").append(day.sport.name).append("</type>\n")
        for (seg in segments) {
            val name = if (seg.type == SegmentEntity.TYPE_LIFT) seg.liftName ?: "Lift" else seg.pisteLabel ?: "Run"
            append("<trkseg>\n")
            // Samples are sorted by time; a binary search would beat this filter only for very long days.
            for (s in samples) {
                if (s.timeMs < seg.startMs || s.timeMs > seg.endMs) continue
                append("""<trkpt lat="${s.lat}" lon="${s.lon}">""")
                (s.baroAltM ?: s.gpsAltM)?.let { append("<ele>").append(it).append("</ele>") }
                append("<time>").append(Instant.ofEpochMilli(s.timeMs)).append("</time></trkpt>\n")
            }
            append("<extensions><balise:name>").append(esc(name)).append("</balise:name>")
            append("<balise:type>").append(seg.type).append("</balise:type></extensions>\n")
            append("</trkseg>\n")
        }
        append("</trk>\n</gpx>\n")
    }

    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
}
