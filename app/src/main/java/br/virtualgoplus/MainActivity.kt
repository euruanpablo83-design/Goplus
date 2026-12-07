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
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.nio.charset.Charset
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class MainActivity : Activity() {
    private val serviceUuid = UUID.fromString("7f510001-1b15-11e5-8418-0002a5d5c51b")
    private val commandUuid = UUID.fromString("7f510002-1b15-11e5-8418-0002a5d5c51b")
    private val statusUuid = UUID.fromString("7f510003-1b15-11e5-8418-0002a5d5c51b")
    private val cccdUuid = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
    private val utf8 = Charset.forName("UTF-8")
    private val permissionRequest = 410
    private lateinit var statusView: TextView
    private lateinit var connectionView: TextView
    private lateinit var messageView: TextView
    private lateinit var historyView: TextView
    private lateinit var packetView: TextView
    private lateinit var hexInput: EditText
    private var advertiserCallback: AdvertiseCallback? = null
    private var gattServer: BluetoothGattServer? = null
    private var statusCharacteristic: BluetoothGattCharacteristic? = null
    private var connectedDevice: BluetoothDevice? = null
    private var notificationsEnabled = false
    private var advertising = false
    private var serviceReady = false
    private val history = ArrayDeque<String>()

    private val requiredPermissions: Array<String>
        get() = if (Build.VERSION.SDK_INT >= 31) arrayOf(
            Manifest.permission.BLUETOOTH_ADVERTISE,
            Manifest.permission.BLUETOOTH_CONNECT
        ) else emptyArray()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 28, 24, 28)
        }
        root.addView(TextView(this).apply {
            text = "Virtual GO Plus"
            textSize = 28f
        })
        root.addView(TextView(this).apply {
            text = "VERSÃO 0.4.0  •  PROTOCOL LAB"
            textSize = 12f
            setPadding(0, 4, 0, 18)
        })
        statusView = TextView(this).apply {
            text = "Servidor parado."
            textSize = 16f
            setPadding(0, 8, 0, 4)
        }
        root.addView(statusView)
        connectionView = TextView(this).apply {
            text = "Central: não conectada"
            textSize = 14f
            setPadding(0, 0, 0, 14)
        }
        root.addView(connectionView)
        root.addView(Button(this).apply {
            text = "INICIAR BLE + GATT"
            setOnClickListener { checkPermissionsAndStart() }
        })
        root.addView(Button(this).apply {
            text = "PARAR BLE + GATT"
            setOnClickListener { stopBle() }
        })
        root.addView(Button(this).apply {
            text = "ENVIAR NOTIFICAÇÃO DE TESTE"
            setOnClickListener { sendTestNotification() }
        })
        root.addView(TextView(this).apply { text = "ENVIAR PACOTE HEXADECIMAL (TESTE)"; textSize = 14f; setPadding(0, 18, 0, 4) })
        hexInput = EditText(this).apply { hint = "Ex.: 01 02 A0 FF"; singleLine = true; textSize = 14f }
        root.addView(hexInput)
        root.addView(Button(this).apply { text = "ENVIAR BYTES POR NOTIFY"; setOnClickListener { sendCustomHexNotification() } })
        root.addView(Button(this).apply {
            text = "LIMPAR HISTÓRICO"
            setOnClickListener {
                history.clear()
                renderHistory()
            }
        })
        root.addView(TextView(this).apply {
            text = "ÚLTIMA MENSAGEM RECEBIDA"
            textSize = 14f
            setPadding(0, 18, 0, 4)
        })
        messageView = TextView(this).apply {
            text = "Nenhuma mensagem recebida."
            textSize = 16f
        }
        root.addView(messageView)
        root.addView(TextView(this).apply { text = "DETALHES DO ÚLTIMO PACOTE RECEBIDO"; textSize = 14f; setPadding(0, 18, 0, 4) })
        packetView = TextView(this).apply { text = "Nenhum pacote recebido."; textSize = 13f }
        root.addView(packetView)
        root.addView(TextView(this).apply {
            text = "HISTÓRICO (ATÉ 40 EVENTOS)"
            textSize = 14f
            setPadding(0, 18, 0, 4)
        })
        historyView = TextView(this).apply {
            text = "Sem eventos."
            textSize = 13f
        }
        root.addView(historyView)
        root.addView(TextView(this).apply {
            text = "Serviço: $serviceUuid\nWRITE: $commandUuid\nREAD / NOTIFY: $statusUuid\n\nLaboratório BLE experimental. O GO Plus original usa serviços SFIDA e autenticação AES com material exclusivo de cada dispositivo. Esta versão inspeciona pacotes e testa Notify, mas ainda não autentica nem substitui o acessório original."
            textSize = 12f
            setPadding(0, 20, 0, 12)
        })
        val scroll = ScrollView(this).apply {
            addView(root, ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ))
        }
        setContentView(scroll)
        addHistory("Aplicativo iniciado — versão 0.4.0")
    }

    private fun addHistory(event: String) {
        val time = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
        history.addFirst("$time  $event")
        while (history.size > 40) history.removeLast()
        if (::historyView.isInitialized) renderHistory()
    }

    private fun renderHistory() {
        historyView.text = if (history.isEmpty()) "Sem eventos."
        else history.joinToString("\n")
    }

    private fun checkPermissionsAndStart() {
        val missing = requiredPermissions.filter {
            checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) requestPermissions(missing.toTypedArray(), permissionRequest)
        else startBle()
    }

    private fun adapter(): BluetoothAdapter? =
        (getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager).adapter

    private fun startBle() {
        val bt = adapter()
        if (bt == null || !bt.isEnabled) {
            statusView.text = "Bluetooth indisponível ou desligado."
            addHistory("Bluetooth indisponível/desligado")
            return
        }
        if (bt.bluetoothLeAdvertiser == null) {
            statusView.text = "Publicidade BLE indisponível neste aparelho."
            addHistory("Publicidade BLE não suportada")
            return
        }
        if (gattServer != null && advertising) {
            statusView.text = "BLE + GATT já estão ativos."
            return
        }
        if (gattServer == null) startGattServer()
        else if (serviceReady) startAdvertising(bt)
    }

    private fun startGattServer() {
        try {
            val manager = getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
            val server = manager.openGattServer(this, gattCallback)
            if (server == null) {
                statusView.text = "Não foi possível abrir o servidor GATT."
                addHistory("Falha ao abrir GATT server")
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
            gattServer = server
            statusCharacteristic = status
            status.value = "Virtual GO Plus 0.4.0 — BLE LAB".toByteArray(utf8)
            serviceReady = false
            statusView.text = "Registrando serviço GATT..."
            if (!server.addService(service)) {
                statusView.text = "Falha ao solicitar registro do serviço GATT."
                addHistory("Falha ao adicionar serviço")
                server.close()
                gattServer = null
            }
        } catch (e: SecurityException) {
            statusView.text = "Permissão Bluetooth negada."
            addHistory("Permissão Bluetooth negada")
        } catch (e: Exception) {
            statusView.text = "Erro GATT: ${e.message}"
            addHistory("Erro GATT: ${e.message}")
        }
    }

    private fun startAdvertising(bt: BluetoothAdapter) {
        if (advertising) return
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
                advertising = true
                runOnUiThread {
                    statusView.text = "Anunciando BLE — aguardando conexão."
                    addHistory("Anúncio BLE iniciado")
                }
            }
            override fun onStartFailure(errorCode: Int) {
                advertising = false
                runOnUiThread {
                    statusView.text = "Falha no anúncio BLE. Código: $errorCode"
                    addHistory("Falha anúncio BLE: $errorCode")
                }
            }
        }
        advertiserCallback = callback
        try {
            advertiser.startAdvertising(settings, data, callback)
        } catch (e: SecurityException) {
            statusView.text = "Sem permissão para anunciar BLE."
            addHistory("Permissão de anúncio negada")
        }
    }

    private val gattCallback = object : BluetoothGattServerCallback() {
        override fun onServiceAdded(status: Int, service: BluetoothGattService) {
            if (service.uuid != serviceUuid) return
            runOnUiThread {
                if (status == BluetoothGatt.GATT_SUCCESS) {
                    serviceReady = true
                    addHistory("Serviço GATT registrado")
                    statusView.text = "GATT pronto. Iniciando anúncio BLE..."
                    startAdvertising(adapter() ?: return@runOnUiThread)
                } else {
                    statusView.text = "Falha ao registrar serviço GATT: $status"
                    addHistory("Registro GATT falhou: $status")
                }
            }
        }

        override fun onConnectionStateChange(device: BluetoothDevice, status: Int, newState: Int) {
            runOnUiThread {
                if (newState == BluetoothProfile.STATE_CONNECTED && status == BluetoothGatt.GATT_SUCCESS) {
                    connectedDevice = device
                    notificationsEnabled = false
                    connectionView.text = "Central conectada: ${device.address}"
                    statusView.text = "Conectado pelo GATT."
                    addHistory("Central conectada: ${device.address}")
                } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                    if (connectedDevice?.address == device.address) {
                        connectedDevice = null
                        notificationsEnabled = false
                    }
                    connectionView.text = "Central: desconectada"
                    statusView.text = if (advertising) "Desconectado — anúncio ativo, aguardando reconexão." else "Central desconectada."
                    addHistory("Central desconectada (código $status)")
                }
            }
        }

        override fun onCharacteristicReadRequest(
            device: BluetoothDevice, requestId: Int, offset: Int,
            characteristic: BluetoothGattCharacteristic
        ) {
            val bytes = if (characteristic.uuid == statusUuid) {
                (characteristic.value ?: "Virtual GO Plus 0.4.0 — BLE LAB".toByteArray(utf8))
            } else byteArrayOf()
            val valid = offset >= 0 && offset <= bytes.size
            try {
                gattServer?.sendResponse(
                    device, requestId,
                    if (valid) BluetoothGatt.GATT_SUCCESS else BluetoothGatt.GATT_INVALID_OFFSET,
                    offset, if (valid) bytes.copyOfRange(offset, bytes.size) else null
                )
                if (valid) runOnUiThread { addHistory("Leitura de status solicitada") }
            } catch (_: SecurityException) {
                runOnUiThread { addHistory("Falha de permissão na leitura") }
            }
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
            val message = value.toString(utf8)
            val hex = value.joinToString(" ") { "%02X".format(it.toInt() and 0xFF) }
            val ascii = value.map { b -> val n = b.toInt() and 0xFF; if (n in 32..126) n.toChar() else '.' }.joinToString("")
            val protocolHint = describeKnownPacket(value)
            runOnUiThread {
                messageView.text = message.ifBlank { "(conteúdo não textual)" }
                packetView.text = "Tamanho: " + value.size + " bytes\\nHEX: " + (hex.ifBlank { "(vazio)" }) + "\\nASCII: " + ascii + "\\nAnálise: " + protocolHint
                statusView.text = "Pacote recebido via GATT."
                addHistory("RX " + value.size + " bytes: " + hex.take(120))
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
            notificationsEnabled = value.contentEquals(BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE) ||
                value.contentEquals(BluetoothGattDescriptor.ENABLE_INDICATION_VALUE)
            if (responseNeeded) try {
                gattServer?.sendResponse(device, requestId, BluetoothGatt.GATT_SUCCESS, offset, value)
            } catch (_: SecurityException) { }
            runOnUiThread {
                addHistory(if (notificationsEnabled) "Central ativou notificações" else "Central desativou notificações")
            }
        }
    }

    private fun updateStatusValue(message: String) {
        val characteristic = statusCharacteristic ?: return
        characteristic.value = message.toByteArray(utf8)
        val device = connectedDevice
        if (device != null && notificationsEnabled) {
            try {
                val result = gattServer?.notifyCharacteristicChanged(device, characteristic, false) ?: false
                addHistory(if (result) "Notificação enviada" else "Falha ao enfileirar notificação")
            } catch (_: SecurityException) {
                addHistory("Permissão negada ao enviar notificação")
            }
        }
    }

    private fun describeKnownPacket(value: ByteArray): String {
        if (value.isEmpty()) return "Pacote vazio."
        val hex = value.joinToString(" ") { "%02X".format(it.toInt() and 0xFF) }
        return when {
            value.size >= 4 && value[0] == 0x04.toByte() && value[1] == 0x00.toByte() -> "Prefixo 04 00 observado em referências públicas SFIDA; significado depende do estado e do tamanho completo."
            value.size >= 4 && value[0] == 0x00.toByte() && value[1] == 0x00.toByte() -> "Prefixo 00 00: pode integrar uma resposta/desafio de autenticação; não é validável sem sessão e chaves."
            else -> "Pacote bruto sem interpretação automática segura. HEX: " + hex
        }
    }

    private fun parseHexBytes(input: String): ByteArray? {
        val cleaned = input.trim()
        if (cleaned.isEmpty()) return null
        val normalized = cleaned.replace(",", " ").replace("0x", "", ignoreCase = true)
        val tokens = normalized.split(Regex("\\\\s+")).filter { it.isNotBlank() }
        if (tokens.isEmpty() || tokens.any { !it.matches(Regex("[0-9A-Fa-f]{2}")) }) return null
        return try { tokens.map { it.toInt(16).toByte() }.toByteArray() } catch (_: Exception) { null }
    }

    private fun sendCustomHexNotification() {
        val bytes = parseHexBytes(hexInput.text.toString())
        if (bytes == null) { Toast.makeText(this, "Use HEX separado. Ex.: 01 02 A0 FF", Toast.LENGTH_LONG).show(); return }
        if (bytes.size > 20) { Toast.makeText(this, "Limite de teste: 20 bytes por pacote.", Toast.LENGTH_LONG).show(); return }
        val device = connectedDevice
        val characteristic = statusCharacteristic
        if (device == null || characteristic == null || !notificationsEnabled) { Toast.makeText(this, "Conecte um central BLE e ative Notify.", Toast.LENGTH_LONG).show(); return }
        characteristic.value = bytes
        try {
            val queued = gattServer?.notifyCharacteristicChanged(device, characteristic, false) ?: false
            val hex = bytes.joinToString(" ") { "%02X".format(it.toInt() and 0xFF) }
            addHistory(if (queued) "TX Notify " + bytes.size + " bytes: " + hex else "Falha ao enfileirar TX: " + hex)
            statusView.text = if (queued) "Pacote de teste enfileirado." else "Falha ao enviar pacote."
        } catch (_: SecurityException) { addHistory("Permissão negada ao enviar pacote de teste") }
    }
    private fun sendTestNotification() {
        if (connectedDevice == null) {
            Toast.makeText(this, "Conecte um central BLE primeiro.", Toast.LENGTH_SHORT).show()
            addHistory("Teste de notificação: sem central conectada")
            return
        }
        if (!notificationsEnabled) {
            Toast.makeText(this, "Ative Notify no nRF Connect primeiro.", Toast.LENGTH_LONG).show()
            addHistory("Teste de notificação: Notify não ativado")
            return
        }
        updateStatusValue("NOTIFICACAO TESTE — Virtual GO Plus 0.4.0")
    }

    private fun stopBle() {
        try {
            advertiserCallback?.let { adapter()?.bluetoothLeAdvertiser?.stopAdvertising(it) }
            advertiserCallback = null
            advertising = false
            gattServer?.close()
            gattServer = null
            statusCharacteristic = null
            connectedDevice = null
            notificationsEnabled = false
            serviceReady = false
            if (::statusView.isInitialized) {
                statusView.text = "BLE + GATT parados."
                connectionView.text = "Central: não conectada"
                addHistory("BLE e servidor GATT encerrados")
            }
        } catch (_: SecurityException) {
            if (::statusView.isInitialized) statusView.text = "Sem permissão para encerrar BLE."
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<out String>, grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == permissionRequest && grantResults.isNotEmpty() &&
            grantResults.all { it == PackageManager.PERMISSION_GRANTED }) startBle()
        else if (requestCode == permissionRequest) {
            Toast.makeText(this, "Permissões Bluetooth necessárias.", Toast.LENGTH_LONG).show()
            addHistory("Permissões Bluetooth recusadas")
        }
    }

    override fun onDestroy() {
        stopBle()
        super.onDestroy()
    }
}
