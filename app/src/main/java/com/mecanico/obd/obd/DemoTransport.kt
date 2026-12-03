package com.mecanico.obd.obd

import kotlinx.coroutines.delay
import kotlin.math.sin
import kotlin.random.Random

/**
 * Carro simulado para probar la app sin adaptador.
 * Empieza con 2 fallas (P0171 y P0301). Al borrar los códigos el carro queda "reparado":
 * la luz se apaga, desaparecen los datos congelados y los monitores quedan "no listos",
 * igual que en un carro de verdad.
 */
class DemoTransport : ObdTransport {
    private var abierto = false
    private var reparado = false
    private var momentoBorrado = 0L
    private val inicio = System.currentTimeMillis()

    override suspend fun open() {
        delay(700)
        abierto = true
    }

    override fun close() {
        abierto = false
    }

    private fun h(v: Int): String = "%02X".format(v and 0xFF)

    /** Datos congelados del P0171 (se guardaron a 60 km/h, motor caliente, mezcla pobre). */
    private fun congelado(pid: String): String = when (pid) {
        "02" -> "42 02 00 01 71 \r\r"
        "03" -> "42 03 00 02 00 \r\r"
        "04" -> "42 04 00 5A \r\r"
        "05" -> "42 05 00 85 \r\r"
        "06" -> "42 06 00 8C \r\r"
        "07" -> "42 07 00 97 \r\r"
        "0B" -> "42 0B 00 2D \r\r"
        "0C" -> "42 0C 00 1B 58 \r\r"
        "0D" -> "42 0D 00 3C \r\r"
        "0F" -> "42 0F 00 48 \r\r"
        "11" -> "42 11 00 40 \r\r"
        else -> "NO DATA\r\r"
    }

    override suspend fun send(command: String, timeoutMs: Long): String {
        if (!abierto) throw ObdException("No hay conexión con el adaptador")
        delay(60)
        val c = command.trim().uppercase().replace(" ", "")
        val t = (System.currentTimeMillis() - inicio) / 1000.0
        val minutosDesdeBorrado = ((System.currentTimeMillis() - momentoBorrado) / 60000).toInt()

        return when {
            c == "ATZ" -> "\r\rELM327 v1.5\r\r"
            c == "ATDPN" -> "A6\r\r"
            c == "ATRV" -> "14.1V\r\r"
            c.startsWith("AT") -> "OK\r\r"

            c == "0100" -> "41 00 BE 3E A8 13 \r\r"
            c == "0120" -> "41 20 80 03 80 01 \r\r"
            c == "0140" -> "41 40 40 0C 00 00 \r\r"

            c == "0101" -> if (reparado) "41 01 00 77 E5 E5 \r\r" else "41 01 82 07 E5 00 \r\r"
            c == "0104" -> "41 04 ${h(56 + (4 * sin(t)).toInt())} \r\r"
            c == "0105" -> "41 05 ${h(128)} \r\r"
            c == "0106" -> "41 06 ${h(if (reparado) 129 else 140)} \r\r"
            c == "0107" -> "41 07 ${h(if (reparado) 128 else 151)} \r\r"
            c == "010B" -> "41 0B ${h(34)} \r\r"
            c == "010C" -> {
                val jitter = if (reparado) Random.nextInt(-15, 16) else Random.nextInt(-90, 91)
                val rpm = 820 + (30 * sin(t * 1.7)).toInt() + jitter
                val raw = rpm * 4
                "41 0C ${h(raw shr 8)} ${h(raw)} \r\r"
            }
            c == "010D" -> "41 0D ${h(0)} \r\r"
            c == "010E" -> "41 0E ${h(152)} \r\r"
            c == "010F" -> "41 0F ${h(71)} \r\r"
            c == "0111" -> "41 11 ${h(38)} \r\r"
            c == "0121" -> if (reparado) "41 21 00 00 \r\r" else "41 21 04 DB \r\r"
            c == "012F" -> "41 2F ${h(158)} \r\r"
            c == "0130" -> if (reparado) "41 30 00 \r\r" else "41 30 26 \r\r"
            c == "0131" -> if (reparado) "41 31 00 00 \r\r" else "41 31 19 14 \r\r"
            c == "0142" -> "41 42 37 14 \r\r"
            c == "014D" -> if (reparado) "41 4D 00 00 \r\r" else "41 4D 14 BE \r\r"
            c == "014E" ->
                if (reparado) "41 4E ${h(minutosDesdeBorrado shr 8)} ${h(minutosDesdeBorrado)} \r\r"
                else "41 4E 26 20 \r\r"

            // Datos congelados (modo 02, cuadro 00)
            c.length == 6 && c.startsWith("02") && c.endsWith("00") ->
                if (reparado) "NO DATA\r\r" else congelado(c.substring(2, 4))

            c == "03" -> if (reparado) "43 00 \r\r" else "43 02 01 71 03 01 00 \r\r"
            c == "07" -> if (reparado) "47 00 \r\r" else "47 01 01 71 00 00 00 \r\r"
            c == "0A" -> "4A 00 \r\r"
            c == "04" -> {
                reparado = true
                momentoBorrado = System.currentTimeMillis()
                "44 \r\r"
            }

            // Modo 08: este carro de demostración, como casi todos, no admite pruebas estándar
            c == "0800" -> "NO DATA\r\r"

            // Modo 09: VIN (17 caracteres, inventado) e identificación de calibración
            c == "0902" -> "014\r0: 49 02 01 4B 4E 41\r1: 44 45 34 41 31 35 48\r2: 36 30 30 30 30 30 31\r\r"
            c == "0904" -> "013\r0: 49 04 01 44 45 4D\r1: 4F 2D 43 41 4C 2D 30\r2: 30 30 31 00 00 00\r\r"

            else -> "?\r\r"
        }
    }
}
