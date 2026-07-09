package com.example.cellularchecker

import com.example.cellularchecker.data.network.classifyProbe
import com.example.cellularchecker.data.repository.AirNetworkState
import org.junit.Assert.assertEquals
import org.junit.Test

class AirProbeClassifierTest {

    @Test
    fun subscriberJsonIsAir() {
        val body = """{"imsi":"440101234567890","apn":"soracom.io","status":"active"}"""
        assertEquals(AirNetworkState.AIR, classifyProbe(200, body))
    }

    @Test
    fun metadataDisabledErrorIsStillAir() {
        // The platform answers even when the metadata service is off for the SIM group
        val body = "Subscriber is not configured to route request to /v1/subscriber"
        assertEquals(AirNetworkState.AIR, classifyProbe(400, body))
    }

    @Test
    fun captivePortal200IsNotAir() {
        val body = "<html><body><h1>Sign in to the network</h1></body></html>"
        assertEquals(AirNetworkState.NOT_AIR, classifyProbe(200, body))
    }

    @Test
    fun genericErrorIsNotAir() {
        assertEquals(AirNetworkState.NOT_AIR, classifyProbe(404, "Not Found"))
    }

    @Test
    fun emptyBodyIsNotAir() {
        assertEquals(AirNetworkState.NOT_AIR, classifyProbe(200, ""))
    }
}
