package com.mecanico.obd.ui

import android.annotation.SuppressLint
import android.app.Application
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mecanico.obd.data.AnalisisHistorial
import com.mecanico.obd.data.Carro
import com.mecanico.obd.data.HistorialStore
import com.mecanico.obd.data.Registro
import com.mecanico.obd.data.Reporte
import com.mecanico.obd.data.ResumenCodigo
import com.mecanico.obd.data.TipoRegistro
import com.mecanico.obd.obd.BleTransport
import com.mecanico.obd.obd.BluetoothTransport
import com.mecanico.obd.obd.CodigosLeidos
import com.mecanico.obd.obd.DecodificadorVin
import com.mecanico.obd.obd.DemoTransport
import com.mecanico.obd.obd.DiagnosticoPro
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
import java.io.File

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

    // ---------- Historial de reparaciones (se guarda en el teléfono) ----------

    private val almacen = HistorialStore(
        File(app.filesDir, "historial.tsv"),
        File(app.filesDir, "carros.tsv")
    )

    var carros by mutableStateOf(almacen.cargarCarros())
    var historial by mutableStateOf(almacen.cargarRegistros())

    /** El carro al que están conectados los registros nuevos (se identifica por el VIN). */
    var carroActual by mutableStateOf<Carro?>(null)

    // ---------- Diagnóstico profesional ----------

    var pro by mutableStateOf(DiagnosticoPro())
    var proCargando by mutableStateOf(false)
    var proPaso by mutableStateOf("")

    // ---------- Pruebas activas y registro de comunicación ----------

    var buscandoPruebas by mutableStateOf(false)
    var resultadoPruebas by mutableStateOf("")
    var registroCom by mutableStateOf<List<String>>(emptyList())
    var respuestaConsola by mutableStateOf("")
    private val logInicio = mutableListOf<String>()
    private var logReciente: List<String> = emptyList()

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
        limpiarLog()
        carroActual = null
        conexion = Conexion.CONECTANDO
        mensaje = ""
        aviso = ""
        modoDemo = demo
        val c = ObdClient(transporte)
        c.registro = { linea -> agregarLog(linea) }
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
                val vin = try {
                    c.leerVin()
                } catch (e: ObdException) {
                    null
                }
                identificarCarro(vin)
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
        pro = DiagnosticoPro()
        resultadoPruebas = ""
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
                val leidos = c.leerCodigos()
                codigos = leidos
                mil = c.estadoMil()
                registrarLectura(leidos)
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
                val antes = codigos
                val ok = c.borrarCodigos()
                if (ok) {
                    if (antes != null) registrarBorrado(antes)
                    codigos = null
                    pro = DiagnosticoPro()
                    mil = c.estadoMil()
                    aviso = "Códigos borrados (quedó anotado en el historial). Maneja 20 a 30 minutos y toca " +
                        "Leer / verificar otra vez. Si no regresan, la reparación funcionó."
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

    // ---------- Diagnóstico profesional ----------

    private suspend fun <T> intentar(bloque: suspend () -> T): T? =
        try {
            bloque()
        } catch (e: ObdException) {
            null
        }

    /** Lee todo lo que la computadora ofrece y lo deja listo para el reporte. */
    fun leerProfesional() {
        val c = cliente ?: return
        if (proCargando || cargando) return
        proCargando = true
        mensaje = ""
        aviso = ""
        viewModelScope.launch {
            try {
                proPaso = "Comprobando la comunicación..."
                mil = c.estadoMil()

                proPaso = "Leyendo la identificación del carro..."
                val vin = intentar { c.leerVin() }
                val calibracion = intentar { c.leerCalibracion() }
                val voltaje = intentar { c.voltajeBateria() }

                proPaso = "Leyendo los códigos de falla..."
                val leidos = c.leerCodigos()
                codigos = leidos

                proPaso = "Leyendo los datos congelados..."
                val congelado = intentar { c.leerDatosCongelados() }

                proPaso = "Leyendo los monitores de emisiones..."
                val monitores = intentar { c.leerMonitores() }

                proPaso = "Leyendo los contadores..."
                val contadores = intentar { c.leerContadores() } ?: emptyList()

                proPaso = "Tomando una foto de los sensores..."
                val rpm = intentar { c.leerValor(0x0C) }
                val sensores = intentar { c.instantanea(pidsMostrar) } ?: emptyList()

                if (vin != null) identificarCarro(vin)
                pro = DiagnosticoPro(
                    fecha = System.currentTimeMillis(),
                    vin = vin,
                    calibracion = calibracion,
                    voltaje = voltaje,
                    motorEncendido = if (rpm != null) rpm > 400.0 else null,
                    congelado = congelado,
                    monitores = monitores,
                    contadores = contadores,
                    sensores = sensores,
                    leido = true
                )
                registrarLectura(leidos)
            } catch (e: Exception) {
                fallo(e)
            } finally {
                proCargando = false
                proPaso = ""
            }
        }
    }

    /** Reporte listo para compartir o guardar. */
    fun textoReporte(): String {
        val carro = carroActual
        val registros = if (carro != null) historial.filter { it.carroId == carro.id } else emptyList()
        return Reporte.construir(pro, codigos, mil, adaptador, modoDemo, carro, registros)
    }

    /** Guarda un texto en el archivo que el usuario eligió. */
    fun guardarArchivo(uri: Uri, texto: String): Boolean {
        return try {
            getApplication<Application>().contentResolver.openOutputStream(uri)?.use { salida ->
                salida.write(texto.toByteArray(Charsets.UTF_8))
            }
            true
        } catch (e: Exception) {
            false
        }
    }

    // ---------- Historial de reparaciones ----------

    private fun identificarCarro(vin: String?) {
        val id = vin ?: "sin-vin"
        var carro = carros.firstOrNull { it.id == id }
        if (carro == null) {
            val nombre = when {
                modoDemo -> "Carro de demostración"
                vin == null -> "Carro sin identificar"
                else -> DecodificadorVin.resumen(DecodificadorVin.decodificar(vin)) ?: ("Carro " + vin.takeLast(6))
            }
            carro = Carro(id, nombre)
            carros = carros + carro
            almacen.guardarCarros(carros)
        }
        carroActual = carro
    }

    private fun nuevoId(): Long {
        val ahora = System.currentTimeMillis()
        val maximo = historial.maxOfOrNull { it.id } ?: 0L
        return if (ahora > maximo) ahora else maximo + 1
    }

    private fun agregarRegistro(r: Registro) {
        historial = historial + r
        almacen.guardarRegistros(historial)
    }

    private fun todosLosCodigos(c: CodigosLeidos): List<String> =
        (c.almacenados + c.pendientes + c.permanentes).distinct()

    /** Guarda una lectura con códigos (no repite la misma lectura si no cambió en las últimas 6 horas). */
    private fun registrarLectura(c: CodigosLeidos) {
        val carro = carroActual ?: return
        val lista = todosLosCodigos(c)
        if (lista.isEmpty()) return
        val ahora = System.currentTimeMillis()
        val ultimo = historial.filter { it.carroId == carro.id }.maxByOrNull { it.fecha }
        if (ultimo != null && ultimo.tipo == TipoRegistro.LECTURA &&
            ultimo.codigos.toSet() == lista.toSet() && ahora - ultimo.fecha < 6 * 3600 * 1000L
        ) return
        agregarRegistro(Registro(nuevoId(), ahora, carro.id, TipoRegistro.LECTURA, lista, "", null))
    }

    private fun registrarBorrado(c: CodigosLeidos) {
        val carro = carroActual ?: return
        val lista = todosLosCodigos(c)
        if (lista.isEmpty()) return
        agregarRegistro(
            Registro(nuevoId(), System.currentTimeMillis(), carro.id, TipoRegistro.BORRADO, lista, "", null)
        )
    }

    /** Anota una reparación (o una nota si no se indican códigos). */
    fun anotarReparacion(carroId: String, codigosTexto: String, nota: String, kmTexto: String) {
        if (carroId.isEmpty()) return
        val formato = Regex("^[PCBU][0-9A-F]{4}$")
        val lista = codigosTexto.uppercase()
            .split(Regex("[^A-Z0-9]+"))
            .filter { formato.matches(it) }
            .distinct()
        val km = kmTexto.filter { it.isDigit() }.toIntOrNull()
        val tipo = if (lista.isEmpty()) TipoRegistro.NOTA else TipoRegistro.REPARACION
        agregarRegistro(Registro(nuevoId(), System.currentTimeMillis(), carroId, tipo, lista, nota.trim(), km))
    }

    fun borrarRegistro(id: Long) {
        historial = historial.filterNot { it.id == id }
        almacen.guardarRegistros(historial)
    }

    /** Borra el historial de un carro (y el carro de la lista, salvo que esté conectado ahora). */
    fun borrarHistorialDe(carroId: String) {
        historial = historial.filterNot { it.carroId == carroId }
        almacen.guardarRegistros(historial)
        val conectadoAhora = conexion == Conexion.CONECTADO && carroActual?.id == carroId
        if (!conectadoAhora) {
            carros = carros.filterNot { it.id == carroId }
            almacen.guardarCarros(carros)
            if (carroActual?.id == carroId) carroActual = null
        }
    }

    fun renombrarCarro(id: String, nombre: String) {
        val limpio = nombre.trim()
        if (limpio.isEmpty()) return
        carros = carros.map { if (it.id == id) it.copy(nombre = limpio) else it }
        almacen.guardarCarros(carros)
        if (carroActual?.id == id) carroActual = carros.firstOrNull { it.id == id }
    }

    fun registrosDe(carroId: String?): List<Registro> {
        if (carroId == null) return emptyList()
        return historial.filter { it.carroId == carroId }.sortedByDescending { it.fecha }
    }

    /** Resumen de un código en el carro conectado: cuántas veces salió y si regresó. */
    fun resumenDeCodigo(codigo: String): ResumenCodigo? {
        val id = carroActual?.id ?: return null
        return AnalisisHistorial.resumenDe(codigo, historial.filter { it.carroId == id })
    }

    fun textoHistorial(carroId: String?): String {
        val carro = carros.firstOrNull { it.id == carroId }
        return Reporte.historialTexto(carro, registrosDe(carroId))
    }

    // ---------- Pruebas activas ----------

    /** Solo pregunta qué pruebas estándar admite el carro; no activa nada. */
    fun buscarPruebasEstandar() {
        val c = cliente ?: return
        if (buscandoPruebas || cargando || proCargando) return
        buscandoPruebas = true
        resultadoPruebas = ""
        viewModelScope.launch {
            try {
                val lista = c.pruebasEstandarAdmitidas()
                resultadoPruebas = if (lista.isEmpty()) {
                    "Este carro no admite pruebas por el modo estándar (modo 08). Es lo normal: " +
                        "casi todos los carros necesitan órdenes propias de la marca."
                } else {
                    "Este carro admite estas pruebas estándar: " +
                        lista.joinToString(", ") { "%02X".format(it) } +
                        ". Anota los números y mándamelos: con ellos puedo preparar la prueba."
                }
            } catch (e: ObdException) {
                resultadoPruebas = "No se pudo consultar: " + (e.message ?: "error de comunicación")
            } finally {
                buscandoPruebas = false
            }
        }
    }

    // ---------- Registro de comunicación ----------

    private fun agregarLog(linea: String) {
        if (logInicio.size < 120) {
            logInicio.add(linea)
        } else {
            logReciente = (logReciente + linea).takeLast(180)
        }
        registroCom = if (logReciente.isEmpty()) {
            logInicio.toList()
        } else {
            logInicio + "... (se omiten líneas intermedias) ..." + logReciente
        }
    }

    fun limpiarLog() {
        logInicio.clear()
        logReciente = emptyList()
        registroCom = emptyList()
    }

    fun textoRegistro(): String =
        "LeFanicOBD - registro de comunicación\n" + registroCom.joinToString("\n")

    /** Consola de solo lectura (el cliente rechaza cualquier comando que modifique algo). */
    fun enviarConsola(texto: String) {
        val c = cliente
        if (c == null) {
            respuestaConsola = "Primero conecta el adaptador."
            return
        }
        viewModelScope.launch {
            respuestaConsola = try {
                c.comandoLectura(texto)
            } catch (e: ObdException) {
                e.message ?: "Error"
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
