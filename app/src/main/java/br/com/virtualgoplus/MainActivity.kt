package br.com.virtualgoplus

import android.Manifest
import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.le.AdvertiseCallback
import android.bluetooth.le.AdvertiseData
import android.bluetooth.le.AdvertiseSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.ParcelUuid
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.util.UUID

class MainActivity : Activity() {
    private val serviceUuid = UUID.fromString("7f510001-1b15-11e5-8418-0002a5d5c51b")
    private lateinit var status: TextView
    private var advertiserCallback: AdvertiseCallback? = null
    private val permissionRequest = 410
    private val requiredPermissions: Array<String>
        get() = if (Build.VERSION.SDK_INT >= 31) arrayOf(Manifest.permission.BLUETOOTH_ADVERTISE, Manifest.permission.BLUETOOTH_CONNECT) else emptyArray()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val layout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(40, 56, 40, 40) }
        layout.addView(TextView(this).apply { text = "Virtual GO Plus"; textSize = 26f })
        status = TextView(this).apply { text = "Diagnóstico BLE pronto. Ainda não conectado ao Pokémon GO."; textSize = 16f; setPadding(0, 28, 0, 28) }
        layout.addView(status)
        layout.addView(Button(this).apply { text = "Iniciar teste BLE"; setOnClickListener { checkPermissionsAndStart() } })
        layout.addView(Button(this).apply { text = "Parar teste BLE"; setOnClickListener { stopAdvertising() } })
        layout.addView(TextView(this).apply { text = "Esta versão testa apenas a publicidade BLE do Android. Ainda não implementa o protocolo ou a autenticação de um GO Plus+."; textSize = 14f; setPadding(0, 24, 0, 0) })
        setContentView(layout)
    }

    private fun checkPermissionsAndStart() {
        val missing = requiredPermissions.filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isNotEmpty()) requestPermissions(missing.toTypedArray(), permissionRequest) else startAdvertising()
    }

    private fun startAdvertising() {
        val manager = getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
        val adapter: BluetoothAdapter? = manager.adapter
        if (adapter == null || !adapter.isEnabled) { status.text = "Bluetooth indisponível ou desligado."; return }
        val advertiser = adapter.bluetoothLeAdvertiser
        if (advertiser == null) { status.text = "BLE Peripheral Advertising indisponível neste aparelho."; return }
        val settings = AdvertiseSettings.Builder().setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_LOW_LATENCY).setConnectable(true).setTimeout(0).setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_LOW).build()
        val data = AdvertiseData.Builder().setIncludeDeviceName(false).addServiceUuid(ParcelUuid(serviceUuid)).build()
        val callback = object : AdvertiseCallback() {
            override fun onStartSuccess(settingsInEffect: AdvertiseSettings) { runOnUiThread { status.text = "Publicidade BLE de teste iniciada. UUID experimental ativo." } }
            override fun onStartFailure(errorCode: Int) { runOnUiThread { status.text = "Falha ao iniciar BLE. Código: $errorCode" } }
        }
        advertiserCallback = callback
        try { advertiser.startAdvertising(settings, data, callback); status.text = "Solicitando início do teste BLE..." }
        catch (e: SecurityException) { status.text = "Permissão Bluetooth negada: " + e.message }
    }

    private fun stopAdvertising() {
        val manager = getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
        val advertiser = manager.adapter?.bluetoothLeAdvertiser
        val callback = advertiserCallback
        if (advertiser != null && callback != null) try { advertiser.stopAdvertising(callback); status.text = "Teste BLE parado." } catch (_: SecurityException) { status.text = "Sem permissão para parar o teste BLE." }
        advertiserCallback = null
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == permissionRequest && grantResults.all { it == PackageManager.PERMISSION_GRANTED }) startAdvertising()
        else if (requestCode == permissionRequest) Toast.makeText(this, "Permissões Bluetooth necessárias.", Toast.LENGTH_LONG).show()
    }

    override fun onDestroy() { stopAdvertising(); super.onDestroy() }
}
