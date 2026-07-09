package com.example.cellularchecker.data.export

import com.example.cellularchecker.data.model.CellularDataPoint

object KmlExporter {

    // KML colors are aabbggrr; values match the dashboard RSRP palette.
    private val styles = listOf(
        "rsrp_excellent" to "ff50af4c",
        "rsrp_good" to "ff4ac38b",
        "rsrp_mid" to "ff07c1ff",
        "rsrp_poor" to "ff0098ff",
        "rsrp_verypoor" to "ff3643f4",
        "rsrp_unknown" to "ff888888"
    )

    fun styleIdFor(rsrp: Int?): String = when {
        rsrp == null -> "rsrp_unknown"
        rsrp >= -80 -> "rsrp_excellent"
        rsrp >= -90 -> "rsrp_good"
        rsrp >= -100 -> "rsrp_mid"
        rsrp >= -110 -> "rsrp_poor"
        else -> "rsrp_verypoor"
    }

    fun export(points: List<CellularDataPoint>): String {
        val located = points.filter { it.latitude != null && it.longitude != null }
        val sb = StringBuilder()
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
        sb.append("<kml xmlns=\"http://www.opengis.net/kml/2.2\">\n")
        sb.append("<Document>\n")
        sb.append("<name>CellularChecker Logs</name>\n")

        styles.forEach { (id, color) ->
            sb.append("<Style id=\"").append(id).append("\">")
            sb.append("<IconStyle><color>").append(color).append("</color><scale>0.8</scale>")
            sb.append("<Icon><href>http://maps.google.com/mapfiles/kml/shapes/placemark_circle.png</href></Icon>")
            sb.append("</IconStyle></Style>\n")
        }
        sb.append("<Style id=\"track\"><LineStyle><color>ffb5513f</color><width>3</width></LineStyle></Style>\n")

        if (located.size >= 2) {
            sb.append("<Placemark><name>Track</name><styleUrl>#track</styleUrl>")
            sb.append("<LineString><tessellate>1</tessellate><coordinates>")
            sb.append(located.joinToString(" ") { "${it.longitude},${it.latitude}" })
            sb.append("</coordinates></LineString></Placemark>\n")
        }

        located.forEach { p ->
            sb.append("<Placemark>\n")
            sb.append("<name>").append(escapeXml(p.timestamp)).append("</name>\n")
            sb.append("<styleUrl>#").append(styleIdFor(p.rsrp)).append("</styleUrl>\n")
            sb.append("<ExtendedData>\n")
            sb.append(dataElement("timestamp", p.timestamp))
            sb.append(dataElement("rsrp", p.rsrp?.toString()))
            sb.append(dataElement("rsrq", p.rsrq?.toString()))
            sb.append(dataElement("snr", p.snr?.toString()))
            sb.append(dataElement("ci", p.ci?.toString()))
            sb.append(dataElement("status", p.status))
            sb.append("</ExtendedData>\n")
            sb.append("<Point><coordinates>").append(p.longitude).append(",").append(p.latitude)
            sb.append("</coordinates></Point>\n")
            sb.append("</Placemark>\n")
        }

        sb.append("</Document>\n")
        sb.append("</kml>\n")
        return sb.toString()
    }

    private fun dataElement(name: String, value: String?): String {
        return "<Data name=\"$name\"><value>${escapeXml(value ?: "")}</value></Data>\n"
    }

    private fun escapeXml(value: String): String {
        return value
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
    }
}
