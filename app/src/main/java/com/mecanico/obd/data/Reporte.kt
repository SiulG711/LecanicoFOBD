package com.mecanico.obd.data

import com.mecanico.obd.obd.CodigosLeidos
import com.mecanico.obd.obd.DecodificadorVin
import com.mecanico.obd.obd.DiagnosticoPro
import com.mecanico.obd.obd.EstadoMil
import com.mecanico.obd.obd.Interpretar

/** Arma el texto del reporte de diagnóstico y el del historial, listos para compartir o guardar. */
object Reporte {
    private const val RAYA = "----------------------------------------"

    fun construir(
        pro: DiagnosticoPro,
        codigos: CodigosLeidos?,
        mil: EstadoMil?,
        adaptador: String,
        demo: Boolean,
        carro: Carro?,
        registrosCarro: List<Registro>
    ): String {
        val sb = StringBuilder()
        val fecha = if (pro.fecha > 0L) pro.fecha else System.currentTimeMillis()

        sb.append("LeFanicOBD - Reporte de diagnóstico\n")
        sb.append(RAYA).append('\n')
        sb.append("Fecha: ").append(formatoFecha(fecha)).append('\n')
        if (carro != null) sb.append("Carro: ").append(carro.nombre).append('\n')
        if (pro.vin != null) {
            sb.append("VIN: ").append(pro.vin).append('\n')
            val info = DecodificadorVin.decodificar(pro.vin)
            val partes = listOfNotNull(info.marca, info.anio?.toString(), info.pais)
            if (partes.isNotEmpty()) sb.append("Según el VIN: ").append(partes.joinToString(", ")).append('\n')
        }
        if (pro.calibracion != null) sb.append("Calibración de la computadora: ").append(pro.calibracion).append('\n')
        sb.append("Adaptador: ").append(if (demo) "carro de demostración (datos simulados)" else adaptador).append('\n')
        if (pro.voltaje != null) {
            val i = Interpretar.voltaje(pro.voltaje, pro.motorEncendido)
            val estado = when (pro.motorEncendido) {
                true -> "motor encendido"
                false -> "motor apagado"
                null -> "motor sin confirmar"
            }
            sb.append("Voltaje: ").append("%.1f".format(pro.voltaje)).append(" V (").append(estado)
                .append("). ").append(i.texto).append('\n')
        }

        sb.append('\n').append("LUZ CHECK ENGINE\n")
        if (mil == null) {
            sb.append("  No se pudo leer.\n")
        } else if (mil.encendida) {
            sb.append("  ENCENDIDA (").append(mil.cantidad).append(" código(s) confirmados)\n")
        } else {
            sb.append("  Apagada\n")
        }

        sb.append('\n').append("CÓDIGOS DE FALLA\n")
        if (codigos == null) {
            sb.append("  No se han leído en esta sesión.\n")
        } else if (codigos.total == 0) {
            sb.append("  Sin códigos de falla.\n")
        } else {
            seccionCodigos(sb, "Almacenados (confirmados)", codigos.almacenados)
            seccionCodigos(sb, "Pendientes (detectados una vez)", codigos.pendientes)
            seccionCodigos(sb, "Permanentes", codigos.permanentes)
        }

        sb.append('\n').append("DATOS CONGELADOS\n")
        val cong = pro.congelado
        if (cong == null) {
            sb.append("  No hay datos congelados guardados (o este carro no los entrega).\n")
        } else {
            sb.append("  Foto de los sensores cuando se guardó ").append(cong.codigo).append(":\n")
            for (v in cong.valores) sb.append("  - ").append(v.nombre).append(": ").append(v.texto).append('\n')
        }

        sb.append('\n').append("MONITORES DE EMISIONES\n")
        val mon = pro.monitores
        if (mon == null) {
            sb.append("  No se pudieron leer.\n")
        } else {
            sb.append("  ").append(mon.listos).append(" de ").append(mon.aplicables.size).append(" listos\n")
            for (m in mon.aplicables) {
                sb.append("  [").append(if (m.listo) "listo" else "NO LISTO").append("] ").append(m.nombre).append('\n')
            }
        }

        sb.append('\n').append("CONTADORES\n")
        if (pro.contadores.isEmpty()) {
            sb.append("  Este carro no entrega contadores.\n")
        } else {
            for (c in pro.contadores) {
                sb.append("  - ").append(c.nombre).append(": ").append(c.valor).append(' ').append(c.unidad).append('\n')
            }
            if (Interpretar.borradoReciente(pro.contadores)) {
                sb.append("  AVISO: los códigos se borraron hace poco (menos de 100 km). ")
                    .append("Una falla borrada puede regresar y los monitores aún pueden estar sin completar.\n")
            }
        }

        if (pro.sensores.isNotEmpty()) {
            sb.append('\n').append("SENSORES EN EL MOMENTO DE LA LECTURA\n")
            for (v in pro.sensores) sb.append("  - ").append(v.nombre).append(": ").append(v.texto).append('\n')
        }

        if (registrosCarro.isNotEmpty()) {
            sb.append('\n').append("HISTORIAL DE ESTE CARRO\n")
            agregarResumenHistorial(sb, registrosCarro, 6)
        }

        sb.append('\n').append(RAYA).append('\n')
        sb.append("Generado por LeFanicOBD. Es una guía de diagnóstico: ante la duda, consulta a un mecánico.\n")
        return sb.toString()
    }

    /** Texto con todo el historial de un carro, para compartir. */
    fun historialTexto(carro: Carro?, registros: List<Registro>): String {
        val sb = StringBuilder()
        sb.append("LeFanicOBD - Historial de reparaciones\n")
        sb.append(RAYA).append('\n')
        if (carro != null) sb.append("Carro: ").append(carro.nombre).append('\n')
        sb.append("Generado: ").append(formatoFecha(System.currentTimeMillis())).append('\n')
        sb.append('\n')
        if (registros.isEmpty()) {
            sb.append("Todavía no hay registros.\n")
        } else {
            agregarResumenHistorial(sb, registros, registros.size)
        }
        return sb.toString()
    }

    private fun agregarResumenHistorial(sb: StringBuilder, registros: List<Registro>, maximo: Int) {
        val resumen = AnalisisHistorial.resumen(registros)
        for (r in resumen) {
            val estado = when {
                r.abiertoAhora && r.regreso -> "REGRESÓ (vez ${r.episodios})"
                r.abiertoAhora -> "sigue sin repararse"
                else -> "no ha vuelto a salir desde que se borró o reparó"
            }
            sb.append("  ").append(r.codigo).append(": ").append(estado).append('\n')
            val rep = r.reparacion
            if (rep != null && rep.nota.isNotBlank()) {
                sb.append("     Reparación anotada el ").append(formatoDia(rep.fecha)).append(": ").append(rep.nota).append('\n')
            }
        }
        if (resumen.isNotEmpty()) sb.append('\n')
        sb.append("  Registros (los más recientes primero):\n")
        for (r in registros.sortedByDescending { it.fecha }.take(maximo)) {
            sb.append("  - ").append(formatoFecha(r.fecha)).append("  ").append(r.tipo.etiqueta)
            if (r.codigos.isNotEmpty()) sb.append(": ").append(r.codigos.joinToString(", "))
            if (r.km != null) sb.append("  (").append(r.km).append(" km)")
            if (r.nota.isNotBlank()) sb.append("\n      ").append(r.nota)
            sb.append('\n')
        }
    }

    private fun seccionCodigos(sb: StringBuilder, titulo: String, lista: List<String>) {
        if (lista.isEmpty()) return
        sb.append("  ").append(titulo).append(":\n")
        for (codigo in lista) {
            val f = FaultDatabase.buscar(codigo)
            sb.append("  - ").append(codigo).append(": ").append(f.titulo)
                .append(" [").append(f.gravedad.etiqueta).append("]\n")
            sb.append("      ¿Se puede manejar? ").append(f.puedeManejar).append('\n')
            if (f.causas.isNotEmpty()) {
                sb.append("      Causas probables: ").append(f.causas.take(3).joinToString("; ")).append('\n')
            }
        }
    }
}
