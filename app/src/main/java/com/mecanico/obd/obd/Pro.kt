package com.mecanico.obd.obd

import java.util.Calendar

// ---------------------------------------------------------------------------
// Datos del "Diagnóstico profesional": datos congelados, monitores, contadores, VIN.
// Todo es Kotlin puro (sin Android) para poder probarlo en cualquier computadora.
// ---------------------------------------------------------------------------

/** Un valor ya traducido a texto, por ejemplo "Carga del motor" = "35 %". */
data class ValorCongelado(val nombre: String, val texto: String)

/** Foto de los sensores en el instante en que la computadora guardó una falla. */
data class DatosCongelados(val codigo: String, val valores: List<ValorCongelado>)

data class MonitorEstado(val nombre: String, val soportado: Boolean, val listo: Boolean)

data class Monitores(val diesel: Boolean, val lista: List<MonitorEstado>) {
    val aplicables: List<MonitorEstado> get() = lista.filter { it.soportado }
    val listos: Int get() = aplicables.count { it.listo }
    val incompletos: List<MonitorEstado> get() = aplicables.filter { !it.listo }
}

data class DatoContador(val pid: Int, val nombre: String, val valor: Int, val unidad: String)

data class InfoVin(val vin: String, val marca: String?, val pais: String?, val anio: Int?)

/** Todo lo que se lee con el botón "Leer todo" de la pestaña Pro. */
data class DiagnosticoPro(
    val fecha: Long = 0L,
    val vin: String? = null,
    val calibracion: String? = null,
    val voltaje: Double? = null,
    val motorEncendido: Boolean? = null,
    val congelado: DatosCongelados? = null,
    val monitores: Monitores? = null,
    val contadores: List<DatoContador> = emptyList(),
    val sensores: List<ValorCongelado> = emptyList(),
    val leido: Boolean = false
)

// ---------------------------------------------------------------------------
// Monitores de emisiones (modo 01, PID 01)
// ---------------------------------------------------------------------------

object DecodificadorMonitores {
    private val GASOLINA: List<String?> = listOf(
        "Catalizador",
        "Catalizador calefactado",
        "Sistema EVAP (vapores de gasolina)",
        "Aire secundario",
        "Aire acondicionado (refrigerante)",
        "Sensor de oxígeno",
        "Calentador del sensor de oxígeno",
        "Sistema EGR / VVT"
    )

    private val DIESEL: List<String?> = listOf(
        "Catalizador NMHC",
        "Postratamiento de NOx / SCR",
        null,
        "Presión del turbo",
        null,
        "Sensor de gases de escape",
        "Filtro de partículas (DPF)",
        "Sistema EGR / VVT"
    )

    /** Recibe los 4 bytes de la respuesta al PID 01 (A, B, C, D). */
    fun desde(b: ByteArray): Monitores? {
        if (b.size < 4) return null
        val bb = b[1].toInt() and 0xFF
        val c = b[2].toInt() and 0xFF
        val d = b[3].toInt() and 0xFF
        val diesel = (bb and 0x08) != 0

        val lista = mutableListOf<MonitorEstado>()
        // Monitores continuos: bits 0-2 = existe, bits 4-6 = "aún no completo"
        lista.add(MonitorEstado("Fallas de encendido (misfire)", (bb and 0x01) != 0, (bb and 0x10) == 0))
        lista.add(MonitorEstado("Sistema de combustible", (bb and 0x02) != 0, (bb and 0x20) == 0))
        lista.add(MonitorEstado("Componentes del motor", (bb and 0x04) != 0, (bb and 0x40) == 0))

        // Los demás: byte C = existe, byte D = "aún no completo"
        val nombres = if (diesel) DIESEL else GASOLINA
        for (i in 0 until 8) {
            val nombre = nombres[i] ?: continue
            val bit = 1 shl i
            lista.add(MonitorEstado(nombre, (c and bit) != 0, (d and bit) == 0))
        }
        return Monitores(diesel, lista)
    }
}

// ---------------------------------------------------------------------------
// Contadores (cuánto se ha manejado desde que se borraron los códigos, etc.)
// ---------------------------------------------------------------------------

private fun dosBytes(b: ByteArray): Int? =
    if (b.size >= 2) (b[0].toInt() and 0xFF) * 256 + (b[1].toInt() and 0xFF) else null

private fun unByte(b: ByteArray): Int? =
    if (b.isNotEmpty()) b[0].toInt() and 0xFF else null

data class DefContador(
    val pid: Int,
    val nombre: String,
    val unidad: String,
    val decodificar: (ByteArray) -> Int?
)

object Contadores {
    const val PID_KM_DESDE_BORRADO = 0x31

    val lista: List<DefContador> = listOf(
        DefContador(0x31, "Distancia recorrida desde que se borraron los códigos", "km") { b -> dosBytes(b) },
        DefContador(0x4E, "Tiempo de motor desde que se borraron los códigos", "min") { b -> dosBytes(b) },
        DefContador(0x30, "Calentamientos del motor desde que se borraron los códigos", "veces") { b -> unByte(b) },
        DefContador(0x21, "Distancia recorrida con la luz Check Engine encendida", "km") { b -> dosBytes(b) },
        DefContador(0x4D, "Tiempo de motor con la luz Check Engine encendida", "min") { b -> dosBytes(b) }
    )
}

// ---------------------------------------------------------------------------
// Interpretaciones en español sencillo
// ---------------------------------------------------------------------------

enum class Nivel { BIEN, ATENCION, MAL }

data class Interpretacion(val texto: String, val nivel: Nivel)

object Interpretar {

    /** motorEncendido = null significa que no se sabe. */
    fun voltaje(v: Double, motorEncendido: Boolean?): Interpretacion {
        return when (motorEncendido) {
            true -> when {
                v < 12.8 -> Interpretacion("Bajo con el motor encendido: el alternador no está cargando bien.", Nivel.MAL)
                v < 13.2 -> Interpretacion("Carga algo baja: revisa el alternador, la correa y los cables de la batería.", Nivel.ATENCION)
                v <= 14.9 -> Interpretacion("Carga normal.", Nivel.BIEN)
                v <= 15.2 -> Interpretacion("Algo alto: vigila el regulador del alternador.", Nivel.ATENCION)
                else -> Interpretacion("Muy alto: posible falla del regulador; puede dañar la batería.", Nivel.MAL)
            }
            false -> when {
                v < 11.8 -> Interpretacion("Batería descargada: cárgala o cámbiala.", Nivel.MAL)
                v < 12.4 -> Interpretacion("Batería baja: conviene cargarla y probarla.", Nivel.ATENCION)
                v <= 13.2 -> Interpretacion("Batería bien (motor apagado).", Nivel.BIEN)
                else -> Interpretacion("Algo alto con el motor apagado; suele ser carga reciente.", Nivel.ATENCION)
            }
            null -> when {
                v < 11.8 -> Interpretacion("Voltaje muy bajo: revisa la batería y el alternador.", Nivel.MAL)
                v < 12.4 -> Interpretacion("Voltaje algo bajo.", Nivel.ATENCION)
                v <= 14.9 -> Interpretacion("Voltaje normal.", Nivel.BIEN)
                else -> Interpretacion("Voltaje alto: revisa el regulador del alternador.", Nivel.ATENCION)
            }
        }
    }

    /** true si el carro lleva menos de 100 km desde que alguien borró los códigos. */
    fun borradoReciente(c: List<DatoContador>): Boolean {
        val km = c.firstOrNull { it.pid == Contadores.PID_KM_DESDE_BORRADO }?.valor ?: return false
        return km < 100
    }
}

// ---------------------------------------------------------------------------
// VIN: marca, país y año aproximados (según el número de serie)
// ---------------------------------------------------------------------------

object DecodificadorVin {
    private const val CLAVE_ANIOS = "ABCDEFGHJKLMNPRSTVWXY123456789"

    private val MARCAS: List<Pair<String, List<String>>> = listOf(
        "Kia" to listOf("KNA", "KNB", "KNC", "KND", "3KP", "5XX", "5XY", "U5Y"),
        "Hyundai" to listOf("KMH", "KMF", "KMC", "5NP", "5NM", "5NT", "TMA", "NLH", "MAL"),
        "Toyota" to listOf("JTD", "JTM", "JTN", "JT2", "JT3", "JT4", "4T1", "2T1", "5YF", "3TM", "MR0", "MHF"),
        "Lexus" to listOf("JTH", "JTJ"),
        "Honda" to listOf("JHM", "JHL", "1HG", "2HG", "2HK", "3HG", "19X", "5J6", "5FN", "SHH", "MRH", "93H"),
        "Nissan" to listOf("JN1", "JN8", "1N4", "1N6", "3N1", "3N6", "5N1", "SJN", "MNT"),
        "Mazda" to listOf("JM1", "JM3", "JMZ", "3MZ", "3MD", "4F2", "4F4"),
        "Mitsubishi" to listOf("JA3", "JA4", "JMB", "JMY", "4A3", "4A4", "MMB", "MMC"),
        "Suzuki" to listOf("JS2", "JS3", "JS4", "TSM", "MA3", "MBH"),
        "Subaru" to listOf("JF1", "JF2", "4S3", "4S4"),
        "Chevrolet" to listOf("1G1", "1GC", "1GN", "3G1", "3GN", "3GC", "KL1", "KL7", "KL8", "9BG"),
        "Ford" to listOf("1FA", "1FB", "1FC", "1FD", "1FM", "1FT", "3FA", "3FM", "3FT", "MAJ", "NM0", "WF0", "9BF", "8AF"),
        "Volkswagen" to listOf("WVW", "WVG", "3VW", "3VV", "9BW", "1VW", "AAV", "VWV", "WV1", "WV2"),
        "BMW" to listOf("WBA", "WBS", "WBY", "WBX", "4US", "5UX"),
        "Mercedes-Benz" to listOf("WDB", "WDC", "WDD", "WDF", "W1K", "W1N", "W1V", "4JG"),
        "Renault" to listOf("VF1", "93Y", "UU1"),
        "Peugeot" to listOf("VF3"),
        "Citroën" to listOf("VF7"),
        "Fiat" to listOf("ZFA", "9BD")
    )

    /** Un VIN válido tiene 17 caracteres, letras y números, y nunca usa I, O ni Q. */
    fun esValido(vin: String): Boolean {
        if (vin.length != 17) return false
        for (ch in vin) {
            val ok = (ch in '0'..'9') || (ch in 'A'..'Z')
            if (!ok || ch == 'I' || ch == 'O' || ch == 'Q') return false
        }
        return true
    }

    fun decodificar(vin: String, anioActual: Int = Calendar.getInstance().get(Calendar.YEAR)): InfoVin {
        val v = vin.trim().uppercase()
        if (!esValido(v)) return InfoVin(v, null, null, null)
        val marca = MARCAS.firstOrNull { par -> par.second.any { v.startsWith(it) } }?.first
        return InfoVin(v, marca, pais(v), anio(v, anioActual))
    }

    private fun anio(v: String, anioActual: Int): Int? {
        val idx = CLAVE_ANIOS.indexOf(v[9])
        if (idx < 0) return null
        return when {
            idx <= 15 -> 2010 + idx
            idx >= 21 -> 1980 + idx
            else -> {
                // T, V, W, X, Y: pueden ser 1996-2000 o 2026-2030. La letra en la posición 7 ayuda a decidir.
                val nuevo = 2010 + idx
                if (v[6].isLetter() && nuevo <= anioActual + 1) nuevo else 1980 + idx
            }
        }
    }

    private fun pais(v: String): String? {
        val a = v[0]
        val b = v[1]
        return when (a) {
            '1', '4', '5' -> "Estados Unidos"
            '2' -> "Canadá"
            '3' -> if (b in 'A'..'W') "México" else null
            '6' -> if (b in 'A'..'W') "Australia" else null
            '9' -> "Brasil"
            'J' -> "Japón"
            'K' -> if (b in 'L'..'R') "Corea del Sur" else null
            'L' -> "China"
            'W' -> "Alemania"
            'Z' -> "Italia"
            'S' -> if (b in 'A'..'M') "Reino Unido" else null
            'N' -> if (b in 'L'..'R') "Turquía" else null
            'A' -> if (b in 'A'..'H') "Sudáfrica" else null
            'V' -> when (b) {
                in 'F'..'R' -> "Francia"
                in 'S'..'W' -> "España"
                else -> null
            }
            'M' -> when (b) {
                in 'A'..'E' -> "India"
                in 'F'..'K' -> "Indonesia"
                in 'L'..'R' -> "Tailandia"
                else -> null
            }
            else -> null
        }
    }

    /** Por ejemplo "Kia 2017". Devuelve null si no se pudo reconocer nada. */
    fun resumen(info: InfoVin): String? {
        val partes = mutableListOf<String>()
        if (info.marca != null) partes.add(info.marca)
        if (info.anio != null) partes.add(info.anio.toString())
        return if (partes.isEmpty()) null else partes.joinToString(" ")
    }
}
