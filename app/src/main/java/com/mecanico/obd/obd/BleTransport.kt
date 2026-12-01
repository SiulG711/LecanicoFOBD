package com.mecanico.obd.obd

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothProfile
import android.content.Context
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

/**
 * Adaptador Bluetooth de bajo consumo (BLE / Bluetooth 4.0).
 * No hace falta emparejarlo en Ajustes. Detecta solo las características de escritura y de notificación.
 */
@SuppressLint("MissingPermission")
@Suppress("DEPRECATION")
class BleTransport(
    private val context: Context,
    private val device: BluetoothDevice
) : ObdTransport {

    private var gatt: BluetoothGatt? = null
    private var escritura: BluetoothGattCharacteristic? = null
    private var tipoEscritura = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT

    private val buffer = StringBuilder()

    @Volatile
    private var respuesta: CompletableDeferred<String>? = null

    @Volatile
    private var dConexion = CompletableDeferred<Boolean>()

    @Volatile
    private var dServicios = CompletableDeferred<Boolean>()

    @Volatile
    private var dDescriptor = CompletableDeferred<Boolean>()

    private val callback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
            if (newState == BluetoothProfile.STATE_CONNECTED && status == BluetoothGatt.GATT_SUCCESS) {
                dConexion.complete(true)
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED || status != BluetoothGatt.GATT_SUCCESS) {
                dConexion.complete(false)
                dServicios.complete(false)
                dDescriptor.complete(false)
                respuesta?.completeExceptionally(ObdException("Se perdió la conexión con el adaptador"))
            }
        }

        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
            dServicios.complete(status == BluetoothGatt.GATT_SUCCESS)
        }

        override fun onDescriptorWrite(g: BluetoothGatt, descriptor: BluetoothGattDescriptor, status: Int) {
            dDescriptor.complete(status == BluetoothGatt.GATT_SUCCESS)
        }

        override fun onCharacteristicChanged(g: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
            val bytes = characteristic.value ?: return
            synchronized(buffer) {
                buffer.append(String(bytes, Charsets.ISO_8859_1))
                val i = buffer.indexOf(">")
                if (i >= 0) {
                    val texto = buffer.substring(0, i)
                    buffer.setLength(0)
                    respuesta?.complete(texto)
                }
            }
        }
    }

    override suspend fun open() {
        var intento = 0
        while (true) {
            intento++
            dConexion = CompletableDeferred()
            dServicios = CompletableDeferred()
            dDescriptor = CompletableDeferred()
            val nuevo = device.connectGatt(context, false, callback, BluetoothDevice.TRANSPORT_LE)
                ?: throw ObdException("Este teléfono no pudo iniciar la conexión Bluetooth")
            gatt = nuevo
            val ok = withTimeoutOrNull(12000) { dConexion.await() } ?: false
            if (ok) break
            cerrarGatt()
            if (intento >= 2) {
                throw ObdException(
                    "No se pudo conectar al adaptador BLE. Revisa que esté enchufado, " +
                        "el carro en contacto y que ninguna otra app lo esté usando."
                )
            }
            delay(500)
        }

        val g = gatt ?: throw ObdException("No hay conexión con el adaptador")
        if (!g.discoverServices()) {
            cerrarGatt()
            throw ObdException("No se pudieron leer los servicios del adaptador")
        }
        val servicios = withTimeoutOrNull(10000) { dServicios.await() } ?: false
        if (!servicios) {
            cerrarGatt()
            throw ObdException("No se pudieron leer los servicios del adaptador")
        }

        val notificar = elegirCaracteristicas(g)
        if (notificar == null || escritura == null) {
            cerrarGatt()
            throw ObdException("Este dispositivo no parece un adaptador OBD2 compatible")
        }

        g.setCharacteristicNotification(notificar, true)
        val cccd = notificar.getDescriptor(CCCD)
        if (cccd != null) {
            val esNotify = (notificar.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0
            cccd.value = if (esNotify) {
                BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
            } else {
                BluetoothGattDescriptor.ENABLE_INDICATION_VALUE
            }
            g.writeDescriptor(cccd)
            val activado = withTimeoutOrNull(5000) { dDescriptor.await() } ?: false
            if (!activado) {
                cerrarGatt()
                throw ObdException("No se pudo activar la comunicación con el adaptador")
            }
        }
        delay(300)
    }

    /** Busca un servicio que tenga una característica para escribir y otra para recibir. */
    private fun elegirCaracteristicas(g: BluetoothGatt): BluetoothGattCharacteristic? {
        for (s in g.services) {
            val id = s.uuid.toString().lowercase()
            if (id.startsWith("00001800") || id.startsWith("00001801")) continue

            var n: BluetoothGattCharacteristic? = null
            var w: BluetoothGattCharacteristic? = null
            for (c in s.characteristics) {
                val p = c.properties
                val puedeNotificar = (p and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0 ||
                    (p and BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0
                val puedeEscribir = (p and BluetoothGattCharacteristic.PROPERTY_WRITE) != 0 ||
                    (p and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0
                if (puedeNotificar && puedeEscribir) {
                    n = c
                    w = c
                    break
                }
                if (puedeNotificar && n == null) n = c
                if (puedeEscribir && w == null) w = c
            }

            if (n != null && w != null) {
                escritura = w
                val props = w.properties
                val soloSinRespuesta = (props and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0 &&
                    (props and BluetoothGattCharacteristic.PROPERTY_WRITE) == 0
                tipoEscritura = if (soloSinRespuesta) {
                    BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
                } else {
                    BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
                }
                return n
            }
        }
        return null
    }

    override suspend fun send(command: String, timeoutMs: Long): String {
        val g = gatt ?: throw ObdException("No hay conexión con el adaptador")
        val c = escritura ?: throw ObdException("No hay conexión con el adaptador")
        val esperar = CompletableDeferred<String>()
        synchronized(buffer) {
            buffer.setLength(0)
            respuesta = esperar
        }
        c.writeType = tipoEscritura
        c.value = (command + "\r").toByteArray()
        if (!g.writeCharacteristic(c)) {
            respuesta = null
            throw ObdException("No se pudo enviar el comando al adaptador")
        }
        val r = withTimeoutOrNull(timeoutMs) { esperar.await() }
        respuesta = null
        return r ?: throw ObdException("El adaptador no respondió a tiempo")
    }

    private fun cerrarGatt() {
        try {
            gatt?.disconnect()
        } catch (e: Exception) {
        }
        try {
            gatt?.close()
        } catch (e: Exception) {
        }
        gatt = null
    }

    override fun close() {
        cerrarGatt()
        escritura = null
    }

    companion object {
        private val CCCD: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
    }
}
