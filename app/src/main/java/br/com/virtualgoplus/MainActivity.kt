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
import android.widget.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class MainActivity : Activity() {
    // UUIDs reconstruídos da descoberta GATT do Pokémon GO Plus original.
    private val serviceA = UUID.fromString("21c50462-67cb-63a3-5c4c-82b5b9939aeb")
    private val writeA = UUID.fromString("21c50462-67cb-63a3-5c4c-82b5b9939aec")
    private val notifyA = UUID.fromString("21c50462-67cb-63a3-5c4c-82b5b9939aed")
    private val serviceB = UUID.fromString("bbe87709-5b89-4433-ab7f-8b8eef0d8e37")
    private val writeB = UUID.fromString("bbe87709-5b89-4433-ab7f-8b8eef0d8e38")
    private val notifyB = UUID.fromString("bbe87709-5b89-4433-ab7f-8b8eef0d8e39")
    // UUIDs adicionais vistos na descoberta GATT do acessório original.
    // Propriedades e permissões ainda não foram confirmadas: permanecem opacas.
    private val extraA = listOf(
        UUID.fromString("21c50462-67cb-63a3-5c4c-82b5b9939aee"),
        UUID.fromString("21c50462-67cb-63a3-5c4c-82b5b9939aef"),
        UUID.fromString("21c50462-67cb-63a3-5c4c-82b5b9939af0")
    )
    private val extraB = listOf(
        UUID.fromString("bbe87709-5b89-4433-ab7f-8b8eef0d8e3a")
    )
    private val cccdUuid = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
    private val permissionRequest = 410
    private lateinit var statusView: TextView
    private lateinit var connectionView: TextView
    private lateinit var statsView: TextView
    private lateinit var packetView: TextView
    private lateinit var historyView: TextView
    private lateinit var hexInput: EditText
    private lateinit var targetSpinner: Spinner
    private var advertiserCallback: AdvertiseCallback? = null
    private var gattServer: BluetoothGattServer? = null
    private var connectedDevice: BluetoothDevice? = null
    private var advertising = false
    private var servicesReady = 0
    private var negotiatedMtu = 23
    private var rxPackets = 0
    private var rxBytes = 0L
    private var lastRxElapsed = 0L
    private var rxSequence = 0
    private var txQueued = 0
    private var txConfirmed = 0
    private var txFailed = 0
    private val cccdValues = mutableMapOf<UUID, ByteArray>()
    private val notifyCharacteristics = linkedMapOf<UUID, BluetoothGattCharacteristic>()
    private val enabledNotifications = mutableSetOf<UUID>()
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
        root.addView(TextView(this).apply { text = "Virtual GO Plus"; textSize = 28f })
        root.addView(TextView(this).apply {
            text = "VERSÃO 0.7.0 • PERFIL GATT EXPANDIDO"
            textSize = 12f
            setPadding(0, 4, 0, 16)
        })
        statusView = TextView(this).apply { text = "Servidor parado."; textSize = 16f }
        root.addView(statusView)
        connectionView = TextView(this).apply { text = "Central: não conectada"; textSize = 13f; setPadding(0, 6, 0, 12) }
        root.addView(connectionView)
        statsView = TextView(this).apply { textSize = 13f; setPadding(0, 4, 0, 12) }
        root.addView(statsView)
        renderStats()
        root.addView(Button(this).apply { text = "ZERAR CONTADORES"; setOnClickListener { rxPackets = 0; rxBytes = 0; lastRxElapsed = 0; rxSequence = 0; txQueued = 0; txConfirmed = 0; txFailed = 0; renderStats(); addHistory("Contadores zerados") } })
        root.addView(Button(this).apply { text = "INICIAR BLE + GATT"; setOnClickListener { checkPermissionsAndStart() } })
        root.addView(Button(this).apply { text = "PARAR BLE + GATT"; setOnClickListener { stopBle() } })
        root.addView(TextView(this).apply {
            text = "PERFIL CAPTURADO"
            textSize = 14f
            setPadding(0, 18, 0, 4)
        })
        root.addView(TextView(this).apply {
            text = "Serviço A: $serviceA\nWRITE: $writeA\nNOTIFY: $notifyA\nExtras opacas: ${extraA.joinToString()}\n\nServiço B: $serviceB\nWRITE: $writeB\nNOTIFY: $notifyB\nExtra opaca: ${extraB.joinToString()}"
            textSize = 11f
        })
        root.addView(TextView(this).apply {
            text = "ENVIO MANUAL DE NOTIFY (DIAGNÓSTICO)"
            textSize = 14f
            setPadding(0, 18, 0, 4)
        })
        targetSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item,
                listOf("Canal A — característica 9aed", "Canal B — característica e839"))
        }
        root.addView(targetSpinner)
        hexInput = EditText(this).apply { hint = "HEX: 01 02 A0 FF"; setSingleLine(true); textSize = 14f }
        root.addView(hexInput)
        root.addView(Button(this).apply { text = "ENVIAR NOTIFY DE TESTE"; setOnClickListener { sendCustomNotification() } })
        root.addView(TextView(this).apply { text = "ÚLTIMO PACOTE RECEBIDO"; textSize = 14f; setPadding(0, 18, 0, 4) })
        packetView = TextView(this).apply { text = "Nenhum pacote recebido."; textSize = 13f }
        root.addView(packetView)
        root.addView(Button(this).apply {
            text = "LIMPAR HISTÓRICO"
            setOnClickListener { history.clear(); renderHistory() }
        })
        root.addView(TextView(this).apply { text = "HISTÓRICO (ATÉ 100 EVENTOS)"; textSize = 14f; setPadding(0, 18, 0, 4) })
        historyView = TextView(this).apply { text = "Sem eventos."; textSize = 12f }
        root.addView(historyView)
        root.addView(TextView(this).apply {
            text = "IMPORTANTE: UUIDs extras foram adicionados como características opacas (sem propriedades/permissões inventadas). Ainda não há implementação SFIDA/autenticação nem chave individual do acessório. Isso não comprova compatibilidade com Pokémon GO."
            textSize = 12f
            setPadding(0, 18, 0, 12)
        })
        val scroll = ScrollView(this).apply {
            addView(root, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }
        setContentView(scroll)
        addHistory("Virtual GO Plus 0.7.0 iniciado")
    }

    private fun renderStats() {
        if (!::statsView.isInitialized) return
        statsView.text = "MTU: $negotiatedMtu • RX: $rxPackets pacotes / $rxBytes bytes\\n" +
            "Notify: $txQueued enfileiradas • $txConfirmed confirmadas • $txFailed falhas"
    }

    private fun addHistory(event: String) {
        val time = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
        history.addFirst("$time  $event")
        while (history.size > 100) history.removeLast()
        if (::historyView.isInitialized) renderHistory()
    }

    private fun renderHistory() {
        historyView.text = if (history.isEmpty()) "Sem eventos." else history.joinToString("\n")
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
            addHistory("Bluetooth indisponível/desligado")
            return
        }
        if (bt.bluetoothLeAdvertiser == null) {
            statusView.text = "Publicidade BLE indisponível neste aparelho."
            addHistory("Publicidade BLE não suportada")
            return
        }
        if (gattServer != null) {
            statusView.text = if (advertising) "BLE + GATT já estão ativos." else "Servidor GATT em inicialização."
            return
        }
        startGattServer()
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
            gattServer = server
            notifyCharacteristics.clear()
            enabledNotifications.clear()
            cccdValues.clear()
            servicesReady = 0
            addObservedService(server, serviceA, writeA, notifyA, extraA, "A")
            addObservedService(server, serviceB, writeB, notifyB, extraB, "B")
            statusView.text = "Registrando os dois serviços observados..."
        } catch (e: SecurityException) {
            statusView.text = "Permissão Bluetooth negada."
            addHistory("Permissão Bluetooth negada")
        } catch (e: Exception) {
            statusView.text = "Erro GATT: ${e.message}"
            addHistory("Erro GATT: ${e.message}")
        }
    }

    private fun addObservedService(
        server: BluetoothGattServer, serviceId: UUID, writeId: UUID, notifyId: UUID, extraIds: List<UUID>, label: String
    ) {
        val service = BluetoothGattService(serviceId, BluetoothGattService.SERVICE_TYPE_PRIMARY)
        val write = BluetoothGattCharacteristic(
            writeId,
            BluetoothGattCharacteristic.PROPERTY_WRITE or BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE,
            BluetoothGattCharacteristic.PERMISSION_WRITE
        )
        val notify = BluetoothGattCharacteristic(
            notifyId,
            BluetoothGattCharacteristic.PROPERTY_NOTIFY,
            BluetoothGattCharacteristic.PERMISSION_READ
        )
        notify.addDescriptor(BluetoothGattDescriptor(
            cccdUuid, BluetoothGattDescriptor.PERMISSION_READ or BluetoothGattDescriptor.PERMISSION_WRITE
        ))
        service.addCharacteristic(write)
        service.addCharacteristic(notify)
        // UUIDs observados; capacidades desconhecidas ficam deliberadamente desabilitadas.
        extraIds.forEach { extraId ->
            service.addCharacteristic(BluetoothGattCharacteristic(extraId, 0, 0))
        }
        notifyCharacteristics[notifyId] = notify
        cccdValues[notifyId] = BluetoothGattDescriptor.DISABLE_NOTIFICATION_VALUE.clone()
        if (!server.addService(service)) {
            statusView.text = "Falha ao registrar serviço $label."
            addHistory("Falha ao adicionar serviço $label")
        } else addHistory("Registro do serviço $label solicitado")
    }

    private fun startAdvertising(bt: BluetoothAdapter) {
        if (advertising) return
        val advertiser = bt.bluetoothLeAdvertiser ?: return
        // Anúncio mínimo: dois UUIDs de 128 bits não cabem juntos no pacote legacy de 31 bytes.
        val settings = AdvertiseSettings.Builder()
            .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_LOW_LATENCY)
            .setConnectable(true)
            .setTimeout(0)
            .setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_LOW)
            .build()
        val data = AdvertiseData.Builder().setIncludeDeviceName(false).addServiceUuid(ParcelUuid(serviceA)).build()
        val callback = object : AdvertiseCallback() {
            override fun onStartSuccess(settingsInEffect: AdvertiseSettings) {
                advertising = true
                runOnUiThread { statusView.text = "Anúncio BLE ativo — aguardando conexão."; addHistory("Anúncio BLE iniciado") }
            }
            override fun onStartFailure(errorCode: Int) {
                advertising = false
                runOnUiThread { statusView.text = "Falha no anúncio BLE: $errorCode"; addHistory("Falha anúncio: $errorCode") }
            }
        }
        advertiserCallback = callback
        try { advertiser.startAdvertising(settings, data, callback) }
        catch (_: SecurityException) { statusView.text = "Sem permissão para anunciar BLE."; addHistory("Permissão de anúncio negada") }
    }

    private val gattCallback = object : BluetoothGattServerCallback() {
        override fun onServiceAdded(status: Int, service: BluetoothGattService) {
            runOnUiThread {
                if (status != BluetoothGatt.GATT_SUCCESS) {
                    statusView.text = "Falha ao registrar serviço: $status"
                    addHistory("Registro de serviço falhou: $status")
                    return@runOnUiThread
                }
                servicesReady++
                addHistory("Serviço registrado: ${if (service.uuid == serviceA) "A" else "B"}")
                if (servicesReady == 2) {
                    statusView.text = "Dois serviços GATT registrados. Iniciando anúncio..."
                    startAdvertising(adapter() ?: return@runOnUiThread)
                }
            }
        }

        override fun onConnectionStateChange(device: BluetoothDevice, status: Int, newState: Int) {
            runOnUiThread {
                if (newState == BluetoothProfile.STATE_CONNECTED && status == BluetoothGatt.GATT_SUCCESS) {
                    connectedDevice = device
                    enabledNotifications.clear()
                    negotiatedMtu = 23
                    connectionView.text = "Central conectada: ${device.address}"
                    renderStats()
                    statusView.text = "Central conectada ao perfil experimental."
                    addHistory("Central conectada")
                } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                    if (connectedDevice?.address == device.address) {
                        connectedDevice = null
                        enabledNotifications.clear()
                        negotiatedMtu = 23
                    }
                    connectionView.text = "Central: desconectada"
                    renderStats()
                    statusView.text = if (advertising) "Desconectado — aguardando reconexão." else "Central desconectada."
                    addHistory("Central desconectada (código $status)")
                }
            }
        }

        override fun onMtuChanged(device: BluetoothDevice, mtu: Int) {
            runOnUiThread {
                if (connectedDevice?.address == device.address) {
                    negotiatedMtu = mtu
                    renderStats()
                    addHistory("MTU negociado: $mtu (payload ATT até ${mtu - 3} bytes)")
                }
            }
        }

        override fun onCharacteristicWriteRequest(
            device: BluetoothDevice, requestId: Int, characteristic: BluetoothGattCharacteristic,
            preparedWrite: Boolean, responseNeeded: Boolean, offset: Int, value: ByteArray
        ) {
            if (characteristic.uuid != writeA && characteristic.uuid != writeB || offset != 0 || preparedWrite) {
                if (responseNeeded) safeResponse(device, requestId, BluetoothGatt.GATT_REQUEST_NOT_SUPPORTED, offset, null)
                return
            }
            if (responseNeeded) safeResponse(device, requestId, BluetoothGatt.GATT_SUCCESS, offset, null)
            val channel = if (characteristic.uuid == writeA) "A" else "B"
            val hex = value.joinToString(" ") { "%02X".format(it.toInt() and 0xFF) }
            val ascii = value.map { b -> val n = b.toInt() and 0xFF; if (n in 32..126) n.toChar() else '.' }.joinToString("")
            runOnUiThread {
                val now = android.os.SystemClock.elapsedRealtime()
                val delta = if (lastRxElapsed == 0L) null else now - lastRxElapsed
                lastRxElapsed = now
                rxSequence++
                packetView.text = "Pacote #$rxSequence • Canal $channel • ${value.size} bytes" +
                    (delta?.let { " • intervalo RX: ${it} ms" } ?: " • primeiro pacote") +
                    "\\nHEX: ${hex.ifBlank { "(vazio)" }}\\nASCII: $ascii\\nInterpretação: pacote bruto; significado ainda não confirmado."
                rxPackets++
                rxBytes += value.size
                statusView.text = "Escrita recebida no canal $channel."
                renderStats()
                addHistory("RX canal $channel • ${value.size} bytes • ${hex.take(100)}")
            }
            // Não fabricamos ACK de protocolo: só respondemos ao Write Request ATT.
        }

        override fun onDescriptorReadRequest(device: BluetoothDevice, requestId: Int, offset: Int, descriptor: BluetoothGattDescriptor) {
            if (descriptor.uuid != cccdUuid || offset < 0) {
                safeResponse(device, requestId, BluetoothGatt.GATT_REQUEST_NOT_SUPPORTED, offset, null); return
            }
            val current = cccdValues[descriptor.characteristic.uuid]
            if (current == null) { safeResponse(device, requestId, BluetoothGatt.GATT_REQUEST_NOT_SUPPORTED, offset, null); return }
            if (offset > current.size) { safeResponse(device, requestId, BluetoothGatt.GATT_INVALID_OFFSET, offset, null); return }
            safeResponse(device, requestId, BluetoothGatt.GATT_SUCCESS, offset, current.copyOfRange(offset, current.size))
            runOnUiThread { addHistory("Leitura de descritor CCCD") }
        }

        override fun onDescriptorWriteRequest(
            device: BluetoothDevice, requestId: Int, descriptor: BluetoothGattDescriptor,
            preparedWrite: Boolean, responseNeeded: Boolean, offset: Int, value: ByteArray
        ) {
            if (descriptor.uuid != cccdUuid || offset != 0 || preparedWrite) {
                if (responseNeeded) safeResponse(device, requestId, BluetoothGatt.GATT_REQUEST_NOT_SUPPORTED, offset, null)
                return
            }
            val parentUuid = descriptor.characteristic.uuid
            if (parentUuid !in notifyCharacteristics.keys) {
                if (responseNeeded) safeResponse(device, requestId, BluetoothGatt.GATT_REQUEST_NOT_SUPPORTED, offset, null)
                return
            }
            val enabled = value.contentEquals(BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
            val disabled = value.contentEquals(BluetoothGattDescriptor.DISABLE_NOTIFICATION_VALUE)
            if (!enabled && !disabled) { if (responseNeeded) safeResponse(device, requestId, BluetoothGatt.GATT_FAILURE, offset, null); return }
            cccdValues[parentUuid] = value.clone()
            if (enabled) enabledNotifications.add(parentUuid) else enabledNotifications.remove(parentUuid)
            if (responseNeeded) safeResponse(device, requestId, BluetoothGatt.GATT_SUCCESS, offset, value)
            runOnUiThread { addHistory("Notify canal ${if (parentUuid == notifyA) "A" else "B"}: ${if (enabled) "ativado" else "desativado"}") }
        }

        override fun onNotificationSent(device: BluetoothDevice, status: Int) {
            runOnUiThread {
                if (status == BluetoothGatt.GATT_SUCCESS) { txConfirmed++; addHistory("Notificação confirmada pelo stack BLE") }
                else { txFailed++; addHistory("Falha na notificação (status $status)") }
                renderStats()
            }
        }
    }

    private fun safeResponse(device: BluetoothDevice, requestId: Int, status: Int, offset: Int, value: ByteArray?) {
        try { gattServer?.sendResponse(device, requestId, status, offset, value) }
        catch (_: SecurityException) { addHistory("Permissão negada ao responder ATT") }
    }

    private fun parseHex(input: String): ByteArray? {
        val normalized = input.trim().replace(",", " ").replace("0x", "", ignoreCase = true)
        if (normalized.isEmpty()) return null
        val tokens = normalized.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (tokens.isEmpty() || tokens.any { !it.matches(Regex("[0-9A-Fa-f]{2}")) }) return null
        return try { tokens.map { it.toInt(16).toByte() }.toByteArray() } catch (_: Exception) { null }
    }

    private fun sendCustomNotification() {
        val bytes = parseHex(hexInput.text.toString())
        if (bytes == null) { Toast.makeText(this, "Informe HEX válido. Ex.: 01 02 A0 FF", Toast.LENGTH_LONG).show(); return }
        if (bytes.size > negotiatedMtu - 3) { Toast.makeText(this, "Limite atual: ${negotiatedMtu - 3} bytes (MTU $negotiatedMtu).", Toast.LENGTH_LONG).show(); return }
        val device = connectedDevice
        val characteristicId = if (targetSpinner.selectedItemPosition == 0) notifyA else notifyB
        val characteristic = notifyCharacteristics[characteristicId]
        if (device == null || characteristic == null || characteristicId !in enabledNotifications) {
            Toast.makeText(this, "Conecte um central BLE e ative Notify no canal escolhido.", Toast.LENGTH_LONG).show()
            return
        }
        characteristic.value = bytes
        try {
            val queued = gattServer?.notifyCharacteristicChanged(device, characteristic, false) ?: false
            val hex = bytes.joinToString(" ") { "%02X".format(it.toInt() and 0xFF) }
            if (queued) txQueued++ else txFailed++
            renderStats()
            addHistory(if (queued) "TX Notify ${if (characteristicId == notifyA) "A" else "B"} enfileirada: $hex" else "Falha ao enfileirar Notify: $hex")
            statusView.text = if (queued) "Notify de teste enfileirado." else "Falha ao enviar Notify."
        } catch (_: SecurityException) { addHistory("Permissão negada ao enviar Notify") }
    }

    private fun stopBle() {
        try {
            advertiserCallback?.let { adapter()?.bluetoothLeAdvertiser?.stopAdvertising(it) }
            advertiserCallback = null
            advertising = false
            gattServer?.close()
            gattServer = null
            connectedDevice = null
            notifyCharacteristics.clear()
            enabledNotifications.clear()
            servicesReady = 0
            negotiatedMtu = 23
            if (::statusView.isInitialized) {
                renderStats()
                statusView.text = "BLE + GATT parados."
                connectionView.text = "Central: não conectada"
                addHistory("BLE e servidor GATT encerrados")
            }
        } catch (_: SecurityException) { if (::statusView.isInitialized) statusView.text = "Sem permissão para encerrar BLE." }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == permissionRequest && grantResults.isNotEmpty() && grantResults.all { it == PackageManager.PERMISSION_GRANTED }) startBle()
        else if (requestCode == permissionRequest) {
            Toast.makeText(this, "Permissões Bluetooth necessárias.", Toast.LENGTH_LONG).show()
            addHistory("Permissões Bluetooth recusadas")
        }
    }

    override fun onDestroy() { stopBle(); super.onDestroy() }
}
