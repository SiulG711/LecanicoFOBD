package com.mecanico.obd.obd

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.util.UUID

class ObdException(message: String) : Exception(message)

/** Canal de comunicación con el adaptador ELM327 (Bluetooth, WiFi o simulado). */
interface ObdTransport {
    suspend fun open()
    suspend fun send(command: String, timeoutMs: Long = 4000): String
    fun close()
}

/** Base para los canales que usan un flujo de bytes (Bluetooth y WiFi). */
abstract class StreamTransport : ObdTransport {
    protected var input: InputStream? = null
    protected var output: OutputStream? = null

    override suspend fun send(command: String, timeoutMs: Long): String = withContext(Dispatchers.IO) {
        val inp = input ?: throw ObdException("No hay conexión con el adaptador")
        val out = output ?: throw ObdException("No hay conexión con el adaptador")
        try {
            while (inp.available() > 0) inp.read()
            out.write((command + "\r").toByteArray())
            out.flush()
            leerHastaPrompt(inp, timeoutMs)
        } catch (e: IOException) {
            throw ObdException("Se perdió la conexión con el adaptador")
        }
    }

    private suspend fun leerHastaPrompt(inp: InputStream, timeoutMs: Long): String {
        val sb = StringBuilder()
        val inicio = System.currentTimeMillis()
        while (System.currentTimeMillis() - inicio < timeoutMs) {
            if (inp.available() > 0) {
                val c = inp.read()
                if (c < 0) throw IOException("fin de flujo")
                if (c.toChar() == '>') return sb.toString()
                sb.append(c.toChar())
            } else {
                delay(10)
            }
        }
        throw ObdException("El adaptador no respondió a tiempo")
    }

    override fun close() {
        try {
            input?.close()
        } catch (e: IOException) {
        }
        try {
            output?.close()
        } catch (e: IOException) {
        }
        input = null
        output = null
    }
}

/** Adaptador Bluetooth clásico (SPP), el más común y barato. Debe estar emparejado en Ajustes. */
@SuppressLint("MissingPermission")
class BluetoothTransport(private val device: BluetoothDevice) : StreamTransport() {
    private var socket: BluetoothSocket? = null

    override suspend fun open() {
        withContext(Dispatchers.IO) { abrir() }
    }

    private fun abrir() {
        try {
            val s = conectar()
            socket = s
            input = s.inputStream
            output = s.outputStream
        } catch (e: SecurityException) {
            throw ObdException("Falta el permiso de Bluetooth")
        } catch (e: IOException) {
            throw ObdException(
                "No se pudo conectar. Revisa que el adaptador esté enchufado, " +
                    "el carro en contacto y el adaptador emparejado en Ajustes de Bluetooth."
            )
        }
    }

    private fun conectar(): BluetoothSocket {
        var primero: BluetoothSocket? = null
        try {
            val s = device.createRfcommSocketToServiceRecord(SPP)
            primero = s
            s.connect()
            return s
        } catch (e: IOException) {
            try {
                primero?.close()
            } catch (e2: IOException) {
            }
            // Método alterno que necesitan muchos adaptadores baratos
            val m = device.javaClass.getMethod("createRfcommSocket", Int::class.javaPrimitiveType)
            val s2 = m.invoke(device, 1) as BluetoothSocket
            s2.connect()
            return s2
        }
    }

    override fun close() {
        super.close()
        try {
            socket?.close()
        } catch (e: IOException) {
        }
        socket = null
    }

    companion object {
        private val SPP: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    }
}

/** Adaptador WiFi (normalmente 192.168.0.10 puerto 35000). */
class WifiTransport(
    private val context: Context,
    private val host: String,
    private val port: Int
) : StreamTransport() {
    private var socket: Socket? = null

    override suspend fun open() {
        withContext(Dispatchers.IO) { abrir() }
    }

    @Suppress("DEPRECATION")
    private fun abrir() {
        try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            // Forzar la red WiFi aunque no tenga internet (los adaptadores no dan internet)
            val wifi = cm.allNetworks.firstOrNull {
                cm.getNetworkCapabilities(it)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
            }
            val s: Socket = wifi?.socketFactory?.createSocket() ?: Socket()
            s.connect(InetSocketAddress(host, port), 6000)
            socket = s
            input = s.getInputStream()
            output = s.getOutputStream()
        } catch (e: IOException) {
            throw ObdException(
                "No se pudo conectar al adaptador WiFi. Conecta primero el teléfono a la red " +
                    "WiFi del adaptador y acepta mantener la conexión aunque no tenga internet."
            )
        }
    }

    override fun close() {
        super.close()
        try {
            socket?.close()
        } catch (e: IOException) {
        }
        socket = null
    }
}
