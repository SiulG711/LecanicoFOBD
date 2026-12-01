package com.mecanico.obd.obd

import kotlinx.coroutines.delay
import kotlin.math.sin
import kotlin.random.Random

/**
 * Carro simulado para probar la app sin adaptador.
 * Empieza con 2 fallas (P0171 y P0301). Al borrar los códigos el carro queda "reparado".
 */
class DemoTransport : ObdTransport {
    private var abierto = false
    private var reparado = false
    private val inicio = System.currentTimeMillis()

    override suspend fun open() {
        delay(700)
        abierto = true
    }

    override fun close() {
        abierto = false
    }

    private fun h(v: Int): String = "%02X".format(v and 0xFF)

    override suspend fun send(command: String, timeoutMs: Long): String {
        if (!abierto) throw ObdException("No hay conexión con el adaptador")
        delay(60)
        val c = command.trim().uppercase().replace(" ", "")
        val t = (System.currentTimeMillis() - inicio) / 1000.0

        return when {
            c == "ATZ" -> "\r\rELM327 v1.5\r\r"
            c == "ATDPN" -> "A6\r\r"
            c.startsWith("AT") -> "OK\r\r"

            c == "0100" -> "41 00 BE 3E A8 13 \r\r"
            c == "0120" -> "41 20 00 02 00 01 \r\r"
            c == "0140" -> "41 40 40 00 00 00 \r\r"

            c == "0101" -> if (reparado) "41 01 00 07 E5 00 \r\r" else "41 01 82 07 E5 00 \r\r"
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
            c == "012F" -> "41 2F ${h(158)} \r\r"
            c == "0142" -> "41 42 37 14 \r\r"

            c == "03" -> if (reparado) "43 00 \r\r" else "43 02 01 71 03 01 00 \r\r"
            c == "07" -> if (reparado) "47 00 \r\r" else "47 01 01 71 00 00 00 \r\r"
            c == "0A" -> "4A 00 \r\r"
            c == "04" -> {
                reparado = true
                "44 \r\r"
            }

            else -> "?\r\r"
        }
    }
}
