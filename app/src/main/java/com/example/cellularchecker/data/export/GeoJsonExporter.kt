package com.example.cellularchecker.data.export

import com.example.cellularchecker.data.model.CellularDataPoint
import org.json.JSONArray
import org.json.JSONObject

object GeoJsonExporter {

    fun export(points: List<CellularDataPoint>): String {
        val located = points.filter { it.latitude != null && it.longitude != null }
        val features = JSONArray()

        if (located.size >= 2) {
            val coordinates = JSONArray()
            located.forEach { p ->
                coordinates.put(JSONArray().put(p.longitude).put(p.latitude))
            }
            features.put(
                JSONObject()
                    .put("type", "Feature")
                    .put(
                        "geometry", JSONObject()
                            .put("type", "LineString")
                            .put("coordinates", coordinates)
                    )
                    .put("properties", JSONObject().put("name", "track"))
            )
        }

        located.forEach { p ->
            features.put(
                JSONObject()
                    .put("type", "Feature")
                    .put(
                        "geometry", JSONObject()
                            .put("type", "Point")
                            .put("coordinates", JSONArray().put(p.longitude).put(p.latitude))
                    )
                    .put(
                        "properties", JSONObject()
                            .put("timestamp", p.timestamp)
                            .put("rsrp", p.rsrp ?: JSONObject.NULL)
                            .put("rsrq", p.rsrq ?: JSONObject.NULL)
                            .put("snr", p.snr ?: JSONObject.NULL)
                            .put("ci", p.ci ?: JSONObject.NULL)
                            .put("status", p.status)
                    )
            )
        }

        return JSONObject()
            .put("type", "FeatureCollection")
            .put("features", features)
            .toString()
    }
}
