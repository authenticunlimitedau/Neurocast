package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.system.spatial.SpatialPresenceEngine
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SpatialPresenceTest {

    private lateinit var context: Context
    private lateinit var spatialEngine: SpatialPresenceEngine

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        spatialEngine = SpatialPresenceEngine(context)
    }

    @Test
    fun testBluetoothRssiDistanceCalculation() {
        // At calibrated 1m TxPower (-59 dBm), distance should be exactly 1.0 meter
        val d1m = spatialEngine.calculateRssiDistance(rssiDbm = -59.0, txPower = -59.0, n = 2.4)
        assertEquals(1.0, d1m, 0.05)

        // Contact proximity (-45 dBm) should yield distance < 0.5m (Immediate zone)
        val dImmediate = spatialEngine.calculateRssiDistance(rssiDbm = -45.0, txPower = -59.0, n = 2.4)
        assertTrue(dImmediate < 0.5)

        // Far distance (-75 dBm) should yield distance > 3.0m
        val dFar = spatialEngine.calculateRssiDistance(rssiDbm = -75.0, txPower = -59.0, n = 2.4)
        assertTrue(dFar > 3.0)
    }

    @Test
    fun testWifiRttMillimeterRanging() {
        val distMm = 1500L
        val distMeters = spatialEngine.calculateWifiRttDistance(distMm)
        assertEquals(1.5, distMeters, 0.01)

        val telemetry = SpatialPresenceEngine.WifiRttTelemetry(
            distanceMm = 2400L,
            stdDevMm = 150L,
            channelBandwidthMhz = 80,
            packetSuccessRatio = 0.98,
        )
        assertEquals(2.4, telemetry.estimatedDistanceMeters, 0.01)
        assertTrue(telemetry.variance > 0.0)
    }

    @Test
    fun testAcousticUltrasoundRanging() {
        val speed20C = spatialEngine.calculateAcousticDistance(timeOfFlightMs = 5.828, temperatureCelsius = 20.0)
        // At 343.2 m/s, 5.828 ms roundtrip = ~1.0m one way
        assertEquals(1.0, speed20C, 0.05)

        val acousticTelemetry = SpatialPresenceEngine.AcousticRangingTelemetry(
            chirpFrequencyHz = 19200,
            timeOfFlightMs = 11.65,
            ambientTemperatureCelsius = 21.0,
        )
        // ~2.0m one-way
        assertEquals(2.0, acousticTelemetry.estimatedDistanceMeters, 0.1)
    }

    @Test
    fun testMultiModalInverseVarianceFusion() {
        val ble = SpatialPresenceEngine.BluetoothRssiTelemetry(rssiDbm = -60.0) // ~1.1m
        val rtt = SpatialPresenceEngine.WifiRttTelemetry(distanceMm = 1050L, stdDevMm = 120L) // 1.05m
        val acoustic = SpatialPresenceEngine.AcousticRangingTelemetry(timeOfFlightMs = 6.0) // ~1.03m

        val fused = spatialEngine.fuseSensors(ble, rtt, acoustic, bearingDegrees = 45.0)

        assertNotNull(fused)
        assertEquals(SpatialPresenceEngine.SpatialZone.NEAR, fused.activeZone)
        assertTrue(fused.distanceMeters in 0.9..1.3)
        assertTrue(fused.confidenceRadiusMeters < 0.5)
        assertTrue(fused.xMeters > 0.0)
        assertTrue(fused.yMeters > 0.0)
        assertEquals(0.0, fused.zMeters, 0.001)

        // Check sensor weights sum to ~1.0
        val sumWeights = fused.sensorWeights.values.sum()
        assertEquals(1.0, sumWeights, 0.02)
    }

    @Test
    fun testSpatialZoneClassification() {
        // Immediate: < 0.5m
        val bleImm = SpatialPresenceEngine.BluetoothRssiTelemetry(rssiDbm = -40.0)
        val rttImm = SpatialPresenceEngine.WifiRttTelemetry(distanceMm = 300L)
        val acousticImm = SpatialPresenceEngine.AcousticRangingTelemetry(timeOfFlightMs = 1.8)
        val fusedImm = spatialEngine.fuseSensors(bleImm, rttImm, acousticImm)
        assertEquals(SpatialPresenceEngine.SpatialZone.IMMEDIATE, fusedImm.activeZone)

        // Far: 2.0m - 5.0m
        val bleFar = SpatialPresenceEngine.BluetoothRssiTelemetry(rssiDbm = -75.0)
        val rttFar = SpatialPresenceEngine.WifiRttTelemetry(distanceMm = 3500L)
        val acousticFar = SpatialPresenceEngine.AcousticRangingTelemetry(timeOfFlightMs = 20.0)
        val fusedFar = spatialEngine.fuseSensors(bleFar, rttFar, acousticFar)
        assertEquals(SpatialPresenceEngine.SpatialZone.FAR, fusedFar.activeZone)

        // Out of Bounds: > 5.0m
        val bleOob = SpatialPresenceEngine.BluetoothRssiTelemetry(rssiDbm = -95.0)
        val rttOob = SpatialPresenceEngine.WifiRttTelemetry(distanceMm = 6500L)
        val acousticOob = SpatialPresenceEngine.AcousticRangingTelemetry(timeOfFlightMs = 40.0)
        val fusedOob = spatialEngine.fuseSensors(bleOob, rttOob, acousticOob)
        assertEquals(SpatialPresenceEngine.SpatialZone.OUT_OF_BOUNDS, fusedOob.activeZone)
    }

    @Test
    fun testSpatialTriggerExecutionAndCooldown() = runBlocking {
        val rules = spatialEngine.getTriggerRules()
        assertTrue(rules.isNotEmpty())

        val bleImm = SpatialPresenceEngine.BluetoothRssiTelemetry(rssiDbm = -40.0)
        val rttImm = SpatialPresenceEngine.WifiRttTelemetry(distanceMm = 300L)
        val acousticImm = SpatialPresenceEngine.AcousticRangingTelemetry(timeOfFlightMs = 1.8)
        val fusedImm = spatialEngine.fuseSensors(bleImm, rttImm, acousticImm)

        // Evaluate triggers with operator attestation = true
        val messages = spatialEngine.evaluateSpatialTriggers(fusedImm, operatorAttested = true)
        assertTrue(messages.isNotEmpty())

        // Immediate subsequent evaluation must be debounced by cooldown
        val immediateDebounced = spatialEngine.evaluateSpatialTriggers(fusedImm, operatorAttested = true)
        assertTrue("Expected empty but was: $immediateDebounced", immediateDebounced.isEmpty())
    }

    @Test
    fun testSnapshotAndRollback() {
        val ble = SpatialPresenceEngine.BluetoothRssiTelemetry()
        val rtt = SpatialPresenceEngine.WifiRttTelemetry()
        val acoustic = SpatialPresenceEngine.AcousticRangingTelemetry()
        val nfc = SpatialPresenceEngine.NfcBeamSettings()

        val initialRulesCount = spatialEngine.getTriggerRules().size
        spatialEngine.takeSnapshot(nfc, ble, rtt, acoustic)

        // Add valid experimental rule
        val validRule = SpatialPresenceEngine.SpatialTriggerRule(
            id = "test_custom_rule",
            name = "Test Custom Ranging Rule",
            description = "Custom test rule",
            targetZone = SpatialPresenceEngine.SpatialZone.IMMEDIATE,
            actionType = SpatialPresenceEngine.SpatialActionType.AUDIT_LOG_ONLY,
            cooldownSeconds = 5L,
        )
        val applyResult = spatialEngine.applyExperimentalRuleSafely(validRule)
        assertTrue(applyResult.isSuccess)
        assertEquals(initialRulesCount + 1, spatialEngine.getTriggerRules().size)

        // Try applying invalid rule (cooldown < 1s)
        val invalidRule = validRule.copy(id = "invalid_rule", cooldownSeconds = 0L)
        val failResult = spatialEngine.applyExperimentalRuleSafely(invalidRule)
        assertFalse(failResult.isSuccess)

        // Revert to snapshot
        val reverted = spatialEngine.revertToLastSnapshot()
        assertTrue(reverted)
        assertEquals(initialRulesCount, spatialEngine.getTriggerRules().size)
    }

    @Test
    fun testCryptographicChainedAuditLog() {
        val log = spatialEngine.getAuditLog()
        assertTrue(log.isNotEmpty())

        // Genesis entry index 0
        val genesis = log[0]
        assertEquals(0L, genesis.index)
        assertEquals("0000000000000000000000000000000000000000000000000000000000000000", genesis.previousHash)
        assertEquals(64, genesis.currentHash.length) // SHA-256 hex string

        // Verify hash chain if multiple entries exist
        if (log.size > 1) {
            for (i in 1 until log.size) {
                assertEquals(log[i - 1].currentHash, log[i].previousHash)
                assertEquals(64, log[i].currentHash.length)
            }
        }
    }

    @Test
    fun testNfcBeamSensitivityValidation() {
        val validSettings = SpatialPresenceEngine.NfcBeamSettings(
            contactSensitivityDbm = -62,
            operatorAttestationAccepted = true,
        )
        val validPayload = spatialEngine.validateAndBuildNfcPayload(validSettings)
        assertTrue(validPayload.isSuccess)
        assertTrue(validPayload.getOrNull()!!.isNotEmpty())

        // Reject out-of-range sensitivity (< -75 or > -50)
        val tooWeak = validSettings.copy(contactSensitivityDbm = -85)
        assertFalse(spatialEngine.validateAndBuildNfcPayload(tooWeak).isSuccess)

        val tooStrong = validSettings.copy(contactSensitivityDbm = -40)
        assertFalse(spatialEngine.validateAndBuildNfcPayload(tooStrong).isSuccess)

        // Reject when operator attestation is missing
        val unattested = validSettings.copy(operatorAttestationAccepted = false)
        assertFalse(spatialEngine.validateAndBuildNfcPayload(unattested).isSuccess)
    }
}
