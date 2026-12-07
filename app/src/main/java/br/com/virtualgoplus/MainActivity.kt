package br.com.virtualgoplus

import android.Manifest
import android.app.Activity
import android.bluetooth.*
import android.bluetooth.le.*
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.ParcelUuid
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.nio.charset.Charset
import java.util.UUID

class MainActivity : Activity() {
    private val serviceUuid = UUID.fromString("7f510001-1b15-11e5-8418-0002a5d5c51b")
    private val commandUuid = UUID.fromString("7f510002-1b15-11e5-8418-0002a5d5c51b")
    private val statusUuid = UUID.fromString("7f510003-1b15-11e5-8418-0002a5d5c51b")
    private val cccdUuid = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
    private lateinit var statusView: TextView
    private lateinit var messageView: TextView
    private var advertiserCallback: AdvertiseCallback? = null
    private var gattServer: BluetoothGattServer? = null
    private var statusCharacteristic: BluetoothGattCharacteristic? = null
    private var connectedDevice: BluetoothDevice? = null
    private var notificationsEnabled = false
    private val permissionRequest = 410
    private val requiredPermissions: Array<String>
        get() = if (Build.VERSION.SDK_INT >= 31) arrayOf(
            Manifest.permission.BLUETOOTH_ADVERTISE,
            Manifest.permission.BLUETOOTH_CONNECT
        ) else emptyArray()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 48, 40, 40)
        }
        layout.addView(TextView(this).apply { text = "Virtual GO Plus"; textSize = 26f })
        statusView = TextView(this).apply {
            text = "Versão 0.2.0 — servidor BLE pronto."
            textSize = 16f
            setPadding(0, 24, 0, 20)
        }
        layout.addView(statusView)
        layout.addView(Button(this).apply {
            text = "Iniciar BLE + GATT"
            setOnClickListener { checkPermissionsAndStart() }
        })
        layout.addView(Button(this).apply {
            text = "Parar BLE + GATT"
            setOnClickListener { stopBle() }
        })
        layout.addView(TextView(this).apply {
            text = "Mensagens recebidas:"
            textSize = 16f
            setPadding(0, 24, 0, 8)
        })
        messageView = TextView(this).apply {
            text = "Nenhuma mensagem recebida."
            textSize = 14f
        }
        layout.addView(messageView)
        layout.addView(TextView(this).apply {
            text = "Teste experimental BLE. Ainda não implementa o protocolo/autenticação de um acessório Pokémon GO."
            textSize = 13f
            setPadding(0, 24, 0, 0)
        })
        setContentView(layout)
    }

    private fun checkPermissionsAndStart() {
        val missing = requiredPermissions.filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isNotEmpty()) requestPermissions(missing.toTypedArray(), permissionRequest) else startBle()
    }

    private fun adapter(): BluetoothAdapter? =
        (getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager).adapter

    private fun startBle() {
        val bt = adapter()
        if (bt == null || !bt.isEnabled) {
            statusView.text = "Bluetooth indisponível ou desligado."
            return
        }
        if (bt.bluetoothLeAdvertiser == null) {
            statusView.text = "Publicidade BLE indisponível neste aparelho."
            return
        }
        startGattServer()
        startAdvertising(bt)
    }

    private fun startGattServer() {
        if (gattServer != null) {
            statusView.text = "Servidor GATT já está ativo."
            return
        }
        try {
            val manager = getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
            val server = manager.openGattServer(this, gattCallback)
            if (server == null) {
                statusView.text = "Não foi possível abrir o servidor GATT."
                return
            }
            val service = BluetoothGattService(serviceUuid, BluetoothGattService.SERVICE_TYPE_PRIMARY)
            val command = BluetoothGattCharacteristic(
                commandUuid,
                BluetoothGattCharacteristic.PROPERTY_WRITE or BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE,
                BluetoothGattCharacteristic.PERMISSION_WRITE
            )
            val status = BluetoothGattCharacteristic(
                statusUuid,
                BluetoothGattCharacteristic.PROPERTY_READ or BluetoothGattCharacteristic.PROPERTY_NOTIFY,
                BluetoothGattCharacteristic.PERMISSION_READ
            )
            status.addDescriptor(BluetoothGattDescriptor(
                cccdUuid,
                BluetoothGattDescriptor.PERMISSION_READ or BluetoothGattDescriptor.PERMISSION_WRITE
            ))
            service.addCharacteristic(command)
            service.addCharacteristic(status)
            if (!server.addService(service)) {
                server.close()
                statusView.text = "Falha ao registrar o serviço GATT."
                return
            }
            gattServer = server
            statusCharacteristic = status
            status.value = "Virtual GO Plus 0.2.0 — GATT OK".toByteArray(Charset.forName("UTF-8"))
            statusView.text = "Servidor GATT ativo. Anúncio BLE iniciado."
        } catch (e: SecurityException) {
            statusView.text = "Permissão Bluetooth negada: ${e.message}"
        } catch (e: Exception) {
            statusView.text = "Erro ao iniciar GATT: ${e.message}"
        }
    }

    private fun startAdvertising(bt: BluetoothAdapter) {
        val advertiser = bt.bluetoothLeAdvertiser ?: return
        val settings = AdvertiseSettings.Builder()
            .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_LOW_LATENCY)
            .setConnectable(true)
            .setTimeout(0)
            .setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_LOW)
            .build()
        val data = AdvertiseData.Builder()
            .setIncludeDeviceName(false)
            .addServiceUuid(ParcelUuid(serviceUuid))
            .build()
        val callback = object : AdvertiseCallback() {
            override fun onStartSuccess(settingsInEffect: AdvertiseSettings) {
                runOnUiThread { statusView.text = "BLE anunciado e GATT ativo. Conecte pelo nRF Connect." }
            }
            override fun onStartFailure(errorCode: Int) {
                runOnUiThread { statusView.text = "Falha na publicidade BLE. Código: $errorCode" }
            }
        }
        advertiserCallback = callback
        try {
            advertiser.startAdvertising(settings, data, callback)
        } catch (e: SecurityException) {
            statusView.text = "Sem permissão para anunciar BLE: ${e.message}"
        }
    }

    private val gattCallback = object : BluetoothGattServerCallback() {
        override fun onConnectionStateChange(device: BluetoothDevice, status: Int, newState: Int) {
            runOnUiThread {
                if (newState == BluetoothProfile.STATE_CONNECTED) {
                    connectedDevice = device
                    statusView.text = "Conectado pelo GATT: ${device.address}"
                } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                    if (connectedDevice?.address == device.address) {
                        connectedDevice = null
                        notificationsEnabled = false
                    }
                    statusView.text = "Dispositivo desconectado do GATT."
                }
            }
        }

        override fun onCharacteristicReadRequest(
            device: BluetoothDevice, requestId: Int, offset: Int,
            characteristic: BluetoothGattCharacteristic
        ) {
            val bytes = if (characteristic.uuid == statusUuid) {
                "Virtual GO Plus 0.2.0 — GATT OK".toByteArray(Charset.forName("UTF-8"))
            } else byteArrayOf()
            val valid = offset >= 0 && offset <= bytes.size
            try {
                gattServer?.sendResponse(
                    device, requestId,
                    if (valid) BluetoothGatt.GATT_SUCCESS else BluetoothGatt.GATT_INVALID_OFFSET,
                    offset, if (valid) bytes.copyOfRange(offset, bytes.size) else null
                )
            } catch (_: SecurityException) { }
        }

        override fun onCharacteristicWriteRequest(
            device: BluetoothDevice, requestId: Int,
            characteristic: BluetoothGattCharacteristic, preparedWrite: Boolean,
            responseNeeded: Boolean, offset: Int, value: ByteArray
        ) {
            if (characteristic.uuid != commandUuid || offset != 0 || preparedWrite) {
                if (responseNeeded) try {
                    gattServer?.sendResponse(device, requestId, BluetoothGatt.GATT_REQUEST_NOT_SUPPORTED, offset, null)
                } catch (_: SecurityException) { }
                return
            }
            val message = value.toString(Charset.forName("UTF-8"))
            runOnUiThread {
                messageView.text = message.ifBlank { "(mensagem vazia)" }
                statusView.text = "Mensagem recebida via GATT."
            }
            if (responseNeeded) try {
                gattServer?.sendResponse(device, requestId, BluetoothGatt.GATT_SUCCESS, offset, value)
            } catch (_: SecurityException) { }
            updateStatusValue("ACK: $message")
        }

        override fun onDescriptorWriteRequest(
            device: BluetoothDevice, requestId: Int, descriptor: BluetoothGattDescriptor,
            preparedWrite: Boolean, responseNeeded: Boolean, offset: Int, value: ByteArray
        ) {
            if (descriptor.uuid != cccdUuid || offset != 0) {
                if (responseNeeded) try {
                    gattServer?.sendResponse(device, requestId, BluetoothGatt.GATT_REQUEST_NOT_SUPPORTED, offset, null)
                } catch (_: SecurityException) { }
                return
            }
            notificationsEnabled = value.contentEquals(BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
            if (responseNeeded) try {
                gattServer?.sendResponse(device, requestId, BluetoothGatt.GATT_SUCCESS, offset, value)
            } catch (_: SecurityException) { }
        }
    }

    private fun updateStatusValue(message: String) {
        val characteristic = statusCharacteristic ?: return
        characteristic.value = message.toByteArray(Charset.forName("UTF-8"))
        val device = connectedDevice
        if (device != null && notificationsEnabled) try {
            gattServer?.notifyCharacteristicChanged(device, characteristic, false)
        } catch (_: SecurityException) { }
    }

    private fun stopBle() {
        try {
            advertiserCallback?.let { adapter()?.bluetoothLeAdvertiser?.stopAdvertising(it) }
            advertiserCallback = null
            gattServer?.close()
            gattServer = null
            statusCharacteristic = null
            connectedDevice = null
            notificationsEnabled = false
            if (::statusView.isInitialized) statusView.text = "BLE e servidor GATT parados."
        } catch (_: SecurityException) {
            if (::statusView.isInitialized) statusView.text = "Sem permissão para encerrar BLE."
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == permissionRequest && grantResults.isNotEmpty() &&
            grantResults.all { it == PackageManager.PERMISSION_GRANTED }) startBle()
        else if (requestCode == permissionRequest) {
            Toast.makeText(this, "Permissões Bluetooth necessárias.", Toast.LENGTH_LONG).show()
        }
    }

    override fun onDestroy() {
        stopBle()
        super.onDestroy()
    }
}
