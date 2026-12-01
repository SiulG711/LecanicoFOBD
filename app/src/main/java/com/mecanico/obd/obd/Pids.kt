package com.mecanico.obd.obd

/** Un dato en vivo del motor (PID del modo 01). */
data class PidDef(
    val pid: Int,
    val nombre: String,
    val unidad: String,
    val decimales: Int,
    val ayuda: String,
    val decodificar: (ByteArray) -> Double?,
    val alerta: (Double) -> String? = { null }
)

private fun u(b: ByteArray, i: Int): Int = b[i].toInt() and 0xFF

object Pids {
    val catalogo: List<PidDef> = listOf(
        PidDef(
            pid = 0x0C, nombre = "RPM", unidad = "rpm", decimales = 0,
            ayuda = "Vueltas del motor. En ralentí normal: 600 a 900.",
            decodificar = { b -> if (b.size >= 2) (u(b, 0) * 256 + u(b, 1)) / 4.0 else null },
            alerta = { v -> if (v > 6000) "Motor muy revolucionado" else null }
        ),
        PidDef(
            pid = 0x0D, nombre = "Velocidad", unidad = "km/h", decimales = 0,
            ayuda = "Velocidad que ve la computadora.",
            decodificar = { b -> if (b.isNotEmpty()) u(b, 0).toDouble() else null }
        ),
        PidDef(
            pid = 0x05, nombre = "Temp. refrigerante", unidad = "°C", decimales = 0,
            ayuda = "Normal con el motor caliente: 80 a 100 °C.",
            decodificar = { b -> if (b.isNotEmpty()) u(b, 0) - 40.0 else null },
            alerta = { v ->
                if (v >= 106) "Temperatura alta: apaga el motor si sigue subiendo."
                else null
            }
        ),
        PidDef(
            pid = 0x5C, nombre = "Temp. aceite", unidad = "°C", decimales = 0,
            ayuda = "Normal: 80 a 110 °C.",
            decodificar = { b -> if (b.isNotEmpty()) u(b, 0) - 40.0 else null },
            alerta = { v -> if (v >= 130) "Aceite muy caliente" else null }
        ),
        PidDef(
            pid = 0x04, nombre = "Carga del motor", unidad = "%", decimales = 0,
            ayuda = "En ralentí suele estar entre 15 y 35 %.",
            decodificar = { b -> if (b.isNotEmpty()) u(b, 0) * 100.0 / 255.0 else null }
        ),
        PidDef(
            pid = 0x11, nombre = "Acelerador", unidad = "%", decimales = 0,
            ayuda = "Posición del pedal/mariposa. En ralentí: 10 a 20 %.",
            decodificar = { b -> if (b.isNotEmpty()) u(b, 0) * 100.0 / 255.0 else null }
        ),
        PidDef(
            pid = 0x0B, nombre = "Presión de admisión", unidad = "kPa", decimales = 0,
            ayuda = "En ralentí: 25 a 45 kPa. Si es alta, puede haber fuga de vacío.",
            decodificar = { b -> if (b.isNotEmpty()) u(b, 0).toDouble() else null }
        ),
        PidDef(
            pid = 0x10, nombre = "Flujo de aire (MAF)", unidad = "g/s", decimales = 1,
            ayuda = "En ralentí: 2 a 6 g/s en motores de 1.4 a 2.0 L.",
            decodificar = { b -> if (b.size >= 2) (u(b, 0) * 256 + u(b, 1)) / 100.0 else null }
        ),
        PidDef(
            pid = 0x0F, nombre = "Temp. aire admisión", unidad = "°C", decimales = 0,
            ayuda = "Parecida a la temperatura ambiente más 10 a 30 °C.",
            decodificar = { b -> if (b.isNotEmpty()) u(b, 0) - 40.0 else null }
        ),
        PidDef(
            pid = 0x06, nombre = "Ajuste comb. corto", unidad = "%", decimales = 1,
            ayuda = "Debe oscilar cerca de 0 %. Más de ±10 % indica mezcla mal.",
            decodificar = { b -> if (b.isNotEmpty()) u(b, 0) * 100.0 / 128.0 - 100.0 else null },
            alerta = { v ->
                if (v > 10) "Mezcla pobre: posible fuga de aire o poco combustible."
                else if (v < -10) "Mezcla rica: posible exceso de combustible."
                else null
            }
        ),
        PidDef(
            pid = 0x07, nombre = "Ajuste comb. largo", unidad = "%", decimales = 1,
            ayuda = "Debe estar entre -8 y +8 %. Si pasa de +10 %, la computadora está compensando una falla.",
            decodificar = { b -> if (b.isNotEmpty()) u(b, 0) * 100.0 / 128.0 - 100.0 else null },
            alerta = { v ->
                if (v > 10) "Muy alto: revisa fugas de vacío, sensor MAF y presión de combustible."
                else if (v < -10) "Muy bajo: revisa inyectores y filtro de aire."
                else null
            }
        ),
        PidDef(
            pid = 0x0E, nombre = "Avance de encendido", unidad = "°", decimales = 0,
            ayuda = "Normal: 5 a 20 ° en ralentí.",
            decodificar = { b -> if (b.isNotEmpty()) u(b, 0) / 2.0 - 64.0 else null }
        ),
        PidDef(
            pid = 0x42, nombre = "Voltaje del sistema", unidad = "V", decimales = 1,
            ayuda = "Motor apagado: 12.4 a 12.8 V. Motor encendido: 13.8 a 14.7 V.",
            decodificar = { b -> if (b.size >= 2) (u(b, 0) * 256 + u(b, 1)) / 1000.0 else null },
            alerta = { v ->
                if (v < 11.8) "Voltaje bajo: revisa batería y alternador."
                else if (v > 15.0) "Voltaje muy alto: posible falla del regulador."
                else null
            }
        ),
        PidDef(
            pid = 0x2F, nombre = "Nivel de combustible", unidad = "%", decimales = 0,
            ayuda = "Nivel del tanque.",
            decodificar = { b -> if (b.isNotEmpty()) u(b, 0) * 100.0 / 255.0 else null }
        ),
        PidDef(
            pid = 0x46, nombre = "Temp. ambiente", unidad = "°C", decimales = 0,
            ayuda = "Temperatura del aire exterior.",
            decodificar = { b -> if (b.isNotEmpty()) u(b, 0) - 40.0 else null }
        )
    )
}
