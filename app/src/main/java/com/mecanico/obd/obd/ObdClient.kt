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

    // ---------- Diagnóstico profesional ----------

    /** Lee un solo dato del catálogo (por ejemplo 0x0C = RPM) ya convertido a número. */
    suspend fun leerValor(pid: Int): Double? {
        val def = Pids.catalogo.firstOrNull { it.pid == pid } ?: return null
        val bytes = leerPid(pid) ?: return null
        return def.decodificar(bytes)
    }

    /** Una lectura de todos los datos de la lista, como una foto de los sensores. */
    suspend fun instantanea(lista: List<PidDef>): List<ValorCongelado> {
        val salida = mutableListOf<ValorCongelado>()
        for (p in lista) {
            val bytes = (try { leerPid(p.pid) } catch (e: ObdException) { null }) ?: continue
            val v = p.decodificar(bytes) ?: continue
            salida.add(ValorCongelado(p.nombre, textoValor(v, p)))
        }
        return salida
    }

    /** Datos congelados (modo 02): lo que marcaban los sensores cuando se guardó la primera falla. */
    suspend fun leerDatosCongelados(): DatosCongelados? {
        val dtc = leerPidCongelado(0x02) ?: return null
        if (dtc.size < 2) return null
        val a = dtc[0].toInt() and 0xFF
        val b = dtc[1].toInt() and 0xFF
        if (a == 0 && b == 0) return null
        val codigo = textoDtc(a, b)

        val valores = mutableListOf<ValorCongelado>()
        val lazo = (try { leerPidCongelado(0x03) } catch (e: ObdException) { null })
        if (lazo != null && lazo.isNotEmpty()) {
            valores.add(ValorCongelado("Modo del sistema de combustible", textoLazo(lazo[0].toInt() and 0xFF)))
        }
        for (pid in ordenCongelado) {
            val def = Pids.catalogo.firstOrNull { it.pid == pid } ?: continue
            val bytes = (try { leerPidCongelado(pid) } catch (e: ObdException) { null }) ?: continue
            val v = def.decodificar(bytes) ?: continue
            valores.add(ValorCongelado(def.nombre, textoValor(v, def)))
        }
        return DatosCongelados(codigo, valores)
    }

    private val ordenCongelado = listOf(
        0x04, 0x05, 0x06, 0x07, 0x0B, 0x0C, 0x0D, 0x0E, 0x0F, 0x10, 0x11, 0x42, 0x46
    )

    private suspend fun leerPidCongelado(pid: Int): ByteArray? {
        val prefijo = "42" + hex2(pid) + "00"
        val r = enviar("02" + hex2(pid) + "00")
        verificarError(r)
        for (m in mensajes(r)) {
            val i = buscarPrefijo(m, prefijo)
            if (i >= 0) return hexABytes(m.substring(i + prefijo.length))
        }
        return null
    }

    /** Estado de los monitores de emisiones (los "autotest" de la computadora). */
    suspend fun leerMonitores(): Monitores? {
        val b = leerPid(0x01) ?: return null
        return DecodificadorMonitores.desde(b)
    }

    /** Contadores: distancia y tiempo desde que se borraron los códigos, etc. */
    suspend fun leerContadores(): List<DatoContador> {
        val salida = mutableListOf<DatoContador>()
        for (d in Contadores.lista) {
            if (d.pid !in soportados) continue
            val bytes = (try { leerPid(d.pid) } catch (e: ObdException) { null }) ?: continue
            val v = d.decodificar(bytes) ?: continue
            salida.add(DatoContador(d.pid, d.nombre, v, d.unidad))
        }
        return salida
    }

    /** Número de serie del carro (VIN), modo 09 PID 02. Devuelve null si el carro no lo entrega. */
    suspend fun leerVin(): String? {
        val r = enviar("0902", 6000)
        verificarError(r)
        for (datos in cargasModo09(r, "4902")) {
            val texto = StringBuilder()
            for (x in datos) {
                val ch = (x.toInt() and 0xFF).toChar()
                if ((ch in '0'..'9') || (ch in 'A'..'Z')) texto.append(ch)
            }
            val vin = texto.toString()
            if (vin.length >= 17) {
                val candidato = vin.substring(vin.length - 17)
                if (DecodificadorVin.esValido(candidato)) return candidato
            }
        }
        return null
    }

    /** Identificación de la calibración de la computadora, modo 09 PID 04. */
    suspend fun leerCalibracion(): String? {
        val r = enviar("0904", 6000)
        verificarError(r)
        val ids = mutableListOf<String>()
        for (datos in cargasModo09(r, "4904")) {
            var i = 0
            while (i < datos.size) {
                val fin = minOf(i + 16, datos.size)
                val texto = StringBuilder()
                for (k in i until fin) {
                    val v = datos[k].toInt() and 0xFF
                    if (v in 0x20..0x7E) texto.append(v.toChar())
                }
                val limpio = texto.toString().trim()
                if (limpio.isNotEmpty() && limpio !in ids) ids.add(limpio)
                i += 16
            }
        }
        return if (ids.isEmpty()) null else ids.joinToString(", ")
    }

    /** Voltaje que el adaptador mide en el conector del carro (batería / alternador). */
    suspend fun voltajeBateria(): Double? {
        val r = enviar("ATRV")
        val m = Regex("([0-9]{1,2}\\.[0-9]{1,2})").find(r) ?: return null
        val v = m.groupValues[1].toDoubleOrNull() ?: return null
        return if (v in 4.0..30.0) v else null
    }

    /**
     * Pregunta al carro qué pruebas estándar (modo 08) admite. Solo hace la pregunta: no activa nada.
     * Devuelve la lista de números de prueba; vacía si el carro no admite ninguna.
     */
    suspend fun pruebasEstandarAdmitidas(): List<Int> {
        val admitidas = mutableListOf<Int>()
        var base = 0x00
        while (base <= 0xE0) {
            val prefijo = "48" + hex2(base)
            val r = enviar("08" + hex2(base), 6000)
            verificarError(r)
            var bytes: ByteArray? = null
            for (m in mensajes(r)) {
                val i = buscarPrefijo(m, prefijo)
                if (i >= 0) {
                    bytes = hexABytes(m.substring(i + prefijo.length))
                    break
                }
            }
            if (bytes == null || bytes.size < 4) break
            for (i in 0 until 32) {
                val byte = bytes[i / 8].toInt() and 0xFF
                if (((byte shr (7 - i % 8)) and 1) == 1) admitidas.add(base + i + 1)
            }
            if (!admitidas.contains(base + 0x20)) break
            base += 0x20
        }
        return admitidas
    }

    /**
     * Consola de solo lectura: acepta únicamente preguntas (modos 01, 02, 03, 06, 07, 09, 0A) y
     * algunos AT de información. Nunca borra ni modifica nada en el carro.
     */
    suspend fun comandoLectura(texto: String): String {
        val c = texto.trim().uppercase().replace(" ", "")
        if (!COMANDO_PERMITIDO.matches(c)) {
            throw ObdException(
                "Ese comando no está permitido aquí. Solo se aceptan preguntas de lectura, " +
                    "por ejemplo 010C, 0105, 0902, 03, 07 o ATRV."
            )
        }
        val r = enviar(c, 6000)
        val lineas = lineas(r)
        return if (lineas.isEmpty()) "(sin respuesta)" else lineas.joinToString("\n")
    }

    // ---------- Utilidades ----------

    /** Si se asigna, recibe una línea por cada comando enviado y cada respuesta (para el registro). */
    var registro: ((String) -> Unit)? = null

    private suspend fun enviar(comando: String, timeoutMs: Long = 4000): String {
        registro?.invoke(">> $comando")
        try {
            val r = lock.withLock { transport.send(comando, timeoutMs) }
            registro?.invoke("<< " + lineas(r).joinToString(" | "))
            return r
        } catch (e: ObdException) {
            registro?.invoke("!! " + (e.message ?: "error"))
            throw e
        }
    }

    private fun textoValor(v: Double, p: PidDef): String =
        "%.${p.decimales}f".format(v) + " " + p.unidad

    private fun textoLazo(a: Int): String = when {
        (a and 0x02) != 0 -> "Lazo cerrado (normal: usa el sensor de oxígeno)"
        (a and 0x10) != 0 -> "Lazo cerrado, pero con falla en un sensor"
        (a and 0x01) != 0 -> "Lazo abierto (motor frío)"
        (a and 0x04) != 0 -> "Lazo abierto (por carga o desaceleración)"
        (a and 0x08) != 0 -> "Lazo abierto (por falla del sistema)"
        else -> "Sin dato"
    }

    /** Busca "prefijo" en una posición par del mensaje (alineado a bytes). Devuelve -1 si no está. */
    private fun buscarPrefijo(mensaje: String, prefijo: String): Int {
        var i = 0
        while (i + prefijo.length <= mensaje.length) {
            if (mensaje.startsWith(prefijo, i)) return i
            i += 2
        }
        return -1
    }

    /**
     * Respuestas del modo 09 (VIN, calibración). Quita el encabezado y el contador y devuelve los datos.
     * En CAN llega un mensaje largo; en carros viejos llegan líneas cortas que se unen.
     */
    private fun cargasModo09(raw: String, prefijo: String): List<ByteArray> {
        val largos = mutableListOf<ByteArray>()
        val cortos = ArrayList<Byte>()
        for (m in mensajes(raw)) {
            if (!m.startsWith(prefijo) || m.length < prefijo.length + 2) continue
            val datos = hexABytes(m.substring(prefijo.length + 2))
            if (m.length > 24) {
                largos.add(datos)
            } else {
                for (x in datos) cortos.add(x)
            }
        }
        if (cortos.isNotEmpty()) largos.add(cortos.toByteArray())
        return largos
    }

    private val COMANDO_PERMITIDO = Regex(
        "^(01[0-9A-F]{2}|02[0-9A-F]{4}|06[0-9A-F]{2}|09[0-9A-F]{2}|03|07|0A|ATRV|ATI|ATDP|ATDPN|AT@1|ATIGN)$"
    )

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
