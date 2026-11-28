package com.coolclock.app.data.ble

import android.annotation.SuppressLint
import android.bluetooth.*
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.Build
import android.os.ParcelUuid
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.util.UUID

object BleProvisioningUuids {
    val SERVICE: UUID     = UUID.fromString("4fafc201-1fb5-459e-8fcc-c5c9c331914b")
    val CHAR_SSID: UUID   = UUID.fromString("4fafc201-1fb5-459e-8fcc-c5c9c3310001")
    val CHAR_PASS: UUID   = UUID.fromString("4fafc201-1fb5-459e-8fcc-c5c9c3310002")
    val CHAR_TZ: UUID     = UUID.fromString("4fafc201-1fb5-459e-8fcc-c5c9c3310003")
    val CHAR_APPLY: UUID  = UUID.fromString("4fafc201-1fb5-459e-8fcc-c5c9c3310004")
    val CHAR_STATUS: UUID = UUID.fromString("4fafc201-1fb5-459e-8fcc-c5c9c3310005")
}

data class ScannedBleDevice(
    val name: String,
    val address: String,
    val rssi: Int,
    val device: BluetoothDevice
)

class BleProvisioningManager(private val context: Context) {
    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
    private val adapter: BluetoothAdapter? get() = bluetoothManager.adapter

    fun isBluetoothEnabled(): Boolean = adapter?.isEnabled == true

    @SuppressLint("MissingPermission")
    fun scanForCoolClock(): Flow<List<ScannedBleDevice>> = callbackFlow {
        val scanner = adapter?.bluetoothLeScanner
        if (scanner == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }

        val found = LinkedHashMap<String, ScannedBleDevice>()
        val filter = ScanFilter.Builder()
            .setServiceUuid(ParcelUuid(BleProvisioningUuids.SERVICE))
            .build()
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val dev = result.device ?: return
                val name = dev.name ?: "CoolClock-Setup"
                found[dev.address] = ScannedBleDevice(name, dev.address, result.rssi, dev)
                trySend(found.values.toList())
            }
        }

        scanner.startScan(listOf(filter), settings, callback)
        awaitClose {
            try {
                scanner.stopScan(callback)
            } catch (_: Exception) {}
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun provisionDevice(
        device: BluetoothDevice,
        ssid: String,
        password: String,
        timezone: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val servicesReady = CompletableDeferred<BluetoothGatt>()
        var writeDeferred = CompletableDeferred<Boolean>()
        var gattRef: BluetoothGatt? = null

        val gattCallback = object : BluetoothGattCallback() {
            override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
                if (newState == BluetoothProfile.STATE_CONNECTED) {
                    gatt.discoverServices()
                } else if (newState == BluetoothProfile.STATE_DISCONNECTED && !servicesReady.isCompleted) {
                    servicesReady.completeExceptionally(IllegalStateException("BLE disconnected ($status)"))
                }
            }

            override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
                if (status == BluetoothGatt.GATT_SUCCESS) {
                    servicesReady.complete(gatt)
                } else {
                    servicesReady.completeExceptionally(IllegalStateException("Service discovery failed ($status)"))
                }
            }

            override fun onCharacteristicWrite(
                gatt: BluetoothGatt,
                characteristic: BluetoothGattCharacteristic,
                status: Int
            ) {
                if (!writeDeferred.isCompleted) {
                    writeDeferred.complete(status == BluetoothGatt.GATT_SUCCESS)
                }
            }
        }

        try {
            gattRef = device.connectGatt(context, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
            val gatt = withTimeout(15_000) { servicesReady.await() }
            val service = gatt.getService(BleProvisioningUuids.SERVICE)
                ?: return@withContext Result.failure(IllegalStateException("CoolClock BLE service not found"))

            suspend fun writeChar(uuid: UUID, text: String) {
                val ch = service.getCharacteristic(uuid)
                    ?: throw IllegalStateException("Characteristic $uuid missing")
                writeDeferred = CompletableDeferred()
                val bytes = text.toByteArray(Charsets.UTF_8)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    gatt.writeCharacteristic(ch, bytes, BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT)
                } else {
                    @Suppress("DEPRECATION")
                    ch.value = bytes
                    @Suppress("DEPRECATION")
                    gatt.writeCharacteristic(ch)
                }
                val ok = withTimeout(5_000) { writeDeferred.await() }
                if (!ok) throw IllegalStateException("BLE write failed for $uuid")
                delay(150)
            }

            writeChar(BleProvisioningUuids.CHAR_SSID, ssid)
            writeChar(BleProvisioningUuids.CHAR_PASS, password)
            writeChar(BleProvisioningUuids.CHAR_TZ, timezone)
            writeChar(BleProvisioningUuids.CHAR_APPLY, "1")
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            try {
                gattRef?.disconnect()
                gattRef?.close()
            } catch (_: Exception) {}
        }
    }
}
