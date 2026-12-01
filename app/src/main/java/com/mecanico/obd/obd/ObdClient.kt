package com.mecanico.obd.obd

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class CodigosLeidos(
    val almacenados: List<String>,
    val pendientes: List<String>,
    val permanentes: List<String>
) {
    val total: Int get() = almacenados.size + pendientes.size + permanentes.size
}

data class EstadoMil(val encendida: Boolean, val cantidad: Int)

/** Habla el protocolo ELM327 / OBD2 sobre cualquier canal (Bluetooth, WiFi o demo). */
class ObdClient(private val transport: ObdTransport) {
    private val lock = Mutex()
    private var esCan = true

    var soportados: Set<Int> = emptySet()
        private set

    // ---------- Conexión ----------

    /** Abre el canal, inicializa el adaptador y comprueba que el carro responde. Devuelve el nombre del adaptador. */
    suspend fun conectar(): String {
        transport.open()
        var nombre = "Adaptador OBD2"

        val respuestaReset = enviar("ATZ", 9000)
        val linea = lineas(respuestaReset).lastOrNull { it.contains("ELM") || it.contains("OBD") }
        if (linea != null) nombre = linea

        for (cmd in listOf("ATE0", "ATL0", "ATS0", "ATH0", "ATSP0")) {
            enviar(cmd)
        }

        val r0 = enviar("0100", 15000)
        val plano = r0.uppercase().replace(" ", "")
        if (!mensajes(r0).any { it.contains("4100") }) {
            val texto = if (plano.contains("UNABLETOCONNECT")) {
                "El adaptador no logra hablar con el carro. Pon la llave en ON (contacto) y vuelve a intentar."
            } else {
                "El carro no respondió. Pon la llave en ON y revisa que el adaptador esté bien enchufado."
            }
            throw ObdException(texto)
        }

        val protocolo = lineas(enviar("ATDPN")).lastOrNull() ?: ""
        val ultimo = protocolo.lastOrNull()
        esCan = if (ultimo != null) ultimo in '6'..'9' else true

        cargarSoportados()
        return nombre
    }

    fun cerrar() {
        transport.close()
    }

    // ---------- Datos en vivo ----------

    suspend fun cargarSoportados() {
        val conjunto = mutableSetOf<Int>()
        var base = 0x00
        while (base <= 0x80) {
            val bytes = leerPid(base) ?: break
            if (bytes.size < 4) break
            for (i in 0 until 32) {
                val byte = bytes[i / 8].toInt() and 0xFF
                if (((byte shr (7 - i % 8)) and 1) == 1) conjunto.add(base + i + 1)
            }
            if (!conjunto.contains(base + 0x20)) break
            base += 0x20
        }
        soportados = conjunto
    }

    /** Devuelve los bytes de datos del PID (sin el encabezado), o null si el carro no lo soporta. */
    suspend fun leerPid(pid: Int): ByteArray? {
        val prefijo = "41" + hex2(pid)
        val r = enviar("01" + hex2(pid))
        verificarError(r)
        for (m in mensajes(r)) {
            val i = m.indexOf(prefijo)
            if (i >= 0) return hexABytes(m.substring(i + 4))
        }
        return null
    }

    suspend fun estadoMil(): EstadoMil? {
        val b = leerPid(0x01) ?: return null
        if (b.isEmpty()) return null
        val a = b[0].toInt() and 0xFF
        return EstadoMil((a and 0x80) != 0, a and 0x7F)
    }

    // ---------- Códigos de falla ----------

    suspend fun leerCodigos(): CodigosLeidos {
        val almacenados = leerModoDtc("03", "43")
        val pendientes = leerModoDtc("07", "47")
        val permanentes = leerModoDtc("0A", "4A")
        return CodigosLeidos(almacenados, pendientes, permanentes)
    }

    private suspend fun leerModoDtc(comando: String, respuesta: String): List<String> {
        val r = enviar(comando, 8000)
        verificarError(r)
        val resultado = LinkedHashSet<String>()
        for (m in mensajes(r)) {
            if (!m.startsWith(respuesta)) continue
            val bytes = hexABytes(m.substring(2))
            var i = if (esCan) 1 else 0
            while (i + 1 < bytes.size) {
                val a = bytes[i].toInt() and 0xFF
                val b = bytes[i + 1].toInt() and 0xFF
                i += 2
                if (a == 0 && b == 0) continue
                resultado.add(textoDtc(a, b))
            }
        }
        return resultado.toList()
    }

    /** Borra los códigos y apaga la luz Check Engine. */
    suspend fun borrarCodigos(): Boolean {
        val r = enviar("04", 8000)
        return r.replace(" ", "").uppercase().contains("44")
    }

    // ---------- Utilidades ----------

    private suspend fun enviar(comando: String, timeoutMs: Long = 4000): String =
        lock.withLock { transport.send(comando, timeoutMs) }

    private fun verificarError(raw: String) {
        val f = raw.uppercase().replace(" ", "")
        if (f.contains("UNABLETOCONNECT") || f.contains("CANERROR") ||
            f.contains("BUSERROR") || f.contains("STOPPED")
        ) {
            throw ObdException("Se perdió la comunicación con el carro. ¿Sigue la llave en ON?")
        }
    }

    private fun lineas(raw: String): List<String> =
        raw.replace("\n", "\r").split("\r").map { it.trim().uppercase() }.filter { it.isNotEmpty() }

    /** Convierte la respuesta cruda en mensajes hexadecimales (une las respuestas de varias líneas). */
    private fun mensajes(raw: String): List<String> {
        val hex = Regex("^[0-9A-F]+$")
        val multi = Regex("^[0-9A-F]:([0-9A-F]+)$")
        val ls = raw.replace("\n", "\r").split("\r")
            .map { it.replace(" ", "").trim().uppercase() }
            .filter { it.isNotEmpty() }

        val salida = mutableListOf<String>()
        var actual: StringBuilder? = null
        for (l in ls) {
            val mm = multi.matchEntire(l)
            if (mm != null) {
                if (l[0] == '0' && actual != null) {
                    salida.add(actual.toString())
                    actual = null
                }
                var sb = actual
                if (sb == null) {
                    sb = StringBuilder()
                    actual = sb
                }
                sb.append(mm.groupValues[1])
            } else {
                if (actual != null) {
                    salida.add(actual.toString())
                    actual = null
                }
                // Una línea de 3 caracteres es el largo del mensaje multi-línea, se ignora
                if (hex.matches(l) && l.length != 3) salida.add(l)
            }
        }
        if (actual != null) salida.add(actual.toString())
        return salida
    }

    private fun hex2(v: Int): String = "%02X".format(v and 0xFF)

    private fun hexABytes(s: String): ByteArray {
        val n = s.length / 2
        val out = ByteArray(n)
        for (i in 0 until n) {
            out[i] = s.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
        return out
    }

    private fun textoDtc(a: Int, b: Int): String {
        val letra = "PCBU"[(a shr 6) and 0x03]
        val d1 = (a shr 4) and 0x03
        val d2 = (a and 0x0F).toString(16).uppercase()
        val resto = "%02X".format(b)
        return "$letra$d1$d2$resto"
    }
}
