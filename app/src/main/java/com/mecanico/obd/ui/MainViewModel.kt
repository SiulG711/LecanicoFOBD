package com.mecanico.obd.ui

import android.annotation.SuppressLint
import android.app.Application
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mecanico.obd.obd.BleTransport
import com.mecanico.obd.obd.BluetoothTransport
import com.mecanico.obd.obd.CodigosLeidos
import com.mecanico.obd.obd.DemoTransport
import com.mecanico.obd.obd.EstadoMil
import com.mecanico.obd.obd.ObdClient
import com.mecanico.obd.obd.ObdException
import com.mecanico.obd.obd.ObdTransport
import com.mecanico.obd.obd.PidDef
import com.mecanico.obd.obd.Pids
import com.mecanico.obd.obd.WifiTransport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class Conexion { DESCONECTADO, CONECTANDO, CONECTADO }

/** Un dispositivo Bluetooth BLE encontrado al buscar. */
data class DispositivoBle(val dispositivo: BluetoothDevice, val nombre: String)

private fun esProbableObd(nombre: String): Boolean =
    Regex("OBD|ELM|LINK|VGATE|ICAR|VEEPEAK|SCAN|KONNWEI|CAR", RegexOption.IGNORE_CASE).containsMatchIn(nombre)

class MainViewModel(app: Application) : AndroidViewModel(app) {

    var conexion by mutableStateOf(Conexion.DESCONECTADO)
    var adaptador by mutableStateOf("")
    var modoDemo by mutableStateOf(false)

    /** Errores (se muestran en rojo) */
    var mensaje by mutableStateOf("")

    /** Información normal (se muestra en una tarjeta) */
    var aviso by mutableStateOf("")

    var cargando by mutableStateOf(false)
    var codigos by mutableStateOf<CodigosLeidos?>(null)
    var mil by mutableStateOf<EstadoMil?>(null)

    var enVivo by mutableStateOf(false)
    var pidsMostrar by mutableStateOf<List<PidDef>>(emptyList())
    val vivos = mutableStateMapOf<Int, Double?>()

    private var cliente: ObdClient? = null
    private var trabajoVivo: Job? = null

    // ---------- Conexión ----------

    @SuppressLint("MissingPermission")
    fun emparejados(): List<BluetoothDevice> {
        val bm = getApplication<Application>().getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        return try {
            bm?.adapter?.bondedDevices?.toList() ?: emptyList()
        } catch (e: SecurityException) {
            emptyList()
        }
    }

    @SuppressLint("MissingPermission")
    fun nombreDe(d: BluetoothDevice): String {
        return try {
            d.name ?: d.address
        } catch (e: SecurityException) {
            d.address
        }
    }

    fun conectarBluetooth(d: BluetoothDevice) = conectarCon(BluetoothTransport(d), false)

    fun conectarWifi(host: String, puerto: Int) =
        conectarCon(WifiTransport(getApplication<Application>(), host.trim(), puerto), false)

    // ---------- Bluetooth BLE (adaptadores Bluetooth 4.0) ----------

    var bleEncontrados by mutableStateOf<List<DispositivoBle>>(emptyList())
    var buscandoBle by mutableStateOf(false)
    private var escaner: BluetoothLeScanner? = null
    private var callbackEscaneo: ScanCallback? = null

    @SuppressLint("MissingPermission")
    fun buscarBle() {
        if (buscandoBle) return
        val bm = getApplication<Application>().getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val esc = try {
            bm?.adapter?.bluetoothLeScanner
        } catch (e: SecurityException) {
            null
        }
        if (esc == null) {
            mensaje = "Activa el Bluetooth del teléfono para buscar adaptadores."
            return
        }
        bleEncontrados = emptyList()
        mensaje = ""
        val cb = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val nombre = result.scanRecord?.deviceName ?: return
                val d = result.device
                if (bleEncontrados.none { it.dispositivo.address == d.address }) {
                    bleEncontrados = (bleEncontrados + DispositivoBle(d, nombre))
                        .sortedBy { if (esProbableObd(it.nombre)) 0 else 1 }
                }
            }

            override fun onScanFailed(errorCode: Int) {
                buscandoBle = false
                mensaje = "No se pudo buscar por Bluetooth (código $errorCode)."
            }
        }
        try {
            esc.startScan(cb)
        } catch (e: SecurityException) {
            mensaje = "Falta el permiso de Bluetooth."
            return
        }
        escaner = esc
        callbackEscaneo = cb
        buscandoBle = true
        viewModelScope.launch {
            delay(10000)
            detenerBusquedaBle()
        }
    }

    @SuppressLint("MissingPermission")
    fun detenerBusquedaBle() {
        val cb = callbackEscaneo
        if (cb != null) {
            try {
                escaner?.stopScan(cb)
            } catch (e: Exception) {
            }
        }
        callbackEscaneo = null
        escaner = null
        buscandoBle = false
    }

    fun conectarBle(d: BluetoothDevice) {
        detenerBusquedaBle()
        conectarCon(BleTransport(getApplication<Application>(), d), false)
    }

    fun conectarDemo() = conectarCon(DemoTransport(), true)

    private fun conectarCon(transporte: ObdTransport, demo: Boolean) {
        if (conexion == Conexion.CONECTANDO) return
        desconectar()
        conexion = Conexion.CONECTANDO
        mensaje = ""
        aviso = ""
        modoDemo = demo
        val c = ObdClient(transporte)
        viewModelScope.launch {
            try {
                val nombre = c.conectar()
                cliente = c
                adaptador = nombre
                pidsMostrar = Pids.catalogo.filter { it.pid in c.soportados }.take(12)
                conexion = Conexion.CONECTADO
                aviso = if (demo) {
                    "Estás usando un carro de demostración con 2 fallas (P0171 y P0301). " +
                        "Ve a Códigos y toca Leer."
                } else {
                    "Conectado. Ve a Códigos para leer las fallas o a En vivo para ver los sensores."
                }
                try {
                    mil = c.estadoMil()
                } catch (e: ObdException) {
                    mil = null
                }
            } catch (e: Exception) {
                val texto = if (e is ObdException) {
                    e.message ?: "No se pudo conectar"
                } else {
                    "Error inesperado al conectar: ${e.javaClass.simpleName}"
                }
                conexion = Conexion.DESCONECTADO
                viewModelScope.launch(Dispatchers.IO) { c.cerrar() }
                mensaje = texto
            }
        }
    }

    fun desconectar() {
        detenerVivo()
        val c = cliente
        cliente = null
        if (c != null) {
            viewModelScope.launch(Dispatchers.IO) { c.cerrar() }
        }
        conexion = Conexion.DESCONECTADO
        adaptador = ""
        codigos = null
        mil = null
        vivos.clear()
        pidsMostrar = emptyList()
    }

    private fun fallo(e: Exception) {
        val texto = if (e is ObdException) {
            e.message ?: "Error de comunicación"
        } else {
            "Error inesperado: ${e.javaClass.simpleName}"
        }
        desconectar()
        mensaje = texto
    }

    // ---------- Códigos ----------

    fun leerCodigos() {
        val c = cliente ?: return
        if (cargando) return
        cargando = true
        mensaje = ""
        aviso = ""
        viewModelScope.launch {
            try {
                codigos = c.leerCodigos()
                mil = c.estadoMil()
            } catch (e: Exception) {
                fallo(e)
            } finally {
                cargando = false
            }
        }
    }

    fun borrarCodigos() {
        val c = cliente ?: return
        if (cargando) return
        cargando = true
        mensaje = ""
        aviso = ""
        viewModelScope.launch {
            try {
                val ok = c.borrarCodigos()
                if (ok) {
                    codigos = null
                    mil = c.estadoMil()
                    aviso = "Códigos borrados. Maneja 20 a 30 minutos y toca Leer / verificar otra vez. " +
                        "Si no regresan, la reparación funcionó."
                } else {
                    mensaje = "El carro no aceptó borrar los códigos. Prueba con el motor apagado y la llave en ON."
                }
            } catch (e: Exception) {
                fallo(e)
            } finally {
                cargando = false
            }
        }
    }

    // ---------- Datos en vivo ----------

    fun iniciarVivo() {
        val c = cliente ?: return
        if (trabajoVivo?.isActive == true) return
        if (pidsMostrar.isEmpty()) return
        enVivo = true
        trabajoVivo = viewModelScope.launch {
            try {
                while (isActive) {
                    for (p in pidsMostrar) {
                        if (!isActive) break
                        val bytes = c.leerPid(p.pid)
                        vivos[p.pid] = if (bytes != null) p.decodificar(bytes) else null
                    }
                    delay(150)
                }
            } catch (e: ObdException) {
                fallo(e)
            } finally {
                enVivo = false
            }
        }
    }

    fun detenerVivo() {
        trabajoVivo?.cancel()
        trabajoVivo = null
        enVivo = false
    }

    override fun onCleared() {
        detenerBusquedaBle()
        cliente?.cerrar()
        super.onCleared()
    }
}
