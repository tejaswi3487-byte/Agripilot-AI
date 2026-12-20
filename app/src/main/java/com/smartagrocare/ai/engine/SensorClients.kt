package com.smartagrocare.ai.engine

import com.smartagrocare.ai.data.db.SensorReading

/**
 * Sensor client interface for future Bluetooth and USB soil probes.
 * The app works fully with manual entry only.
 */
interface SensorClient {
    val name: String
    val isConnected: Boolean
    suspend fun connect(): Boolean
    suspend fun read(): SensorReading?
    fun disconnect()
}

/** Placeholder BLE client. No hardware is used in this build. */
class StubBleSensorClient : SensorClient {
    override val name: String = "BLE sensor (demo)"
    override val isConnected: Boolean = false
    override fun disconnect() {}
    override suspend fun connect(): Boolean = false
    override suspend fun read(): SensorReading? = null
}

/** Placeholder USB client. No hardware is used in this build. */
class StubUsbSensorClient : SensorClient {
    override val name: String = "USB sensor (demo)"
    override val isConnected: Boolean = false
    override fun disconnect() {}
    override suspend fun connect(): Boolean = false
    override suspend fun read(): SensorReading? = null
}
