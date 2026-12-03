package com.mecanico.obd.data

import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ---------------------------------------------------------------------------
// Historial de reparaciones: por cada carro se guardan lecturas, borrados y reparaciones.
// Kotlin puro (sin Android) para poder probarlo en cualquier computadora.
// ---------------------------------------------------------------------------

enum class TipoRegistro(val etiqueta: String) {
    LECTURA("Lectura"),
    BORRADO("Códigos borrados"),
    REPARACION("Reparación"),
    NOTA("Nota")
}

/** Un carro conocido. El id es el VIN cuando el carro lo entrega. */
data class Carro(val id: String, val nombre: String)

data class Registro(
    val id: Long,
    val fecha: Long,
    val carroId: String,
    val tipo: TipoRegistro,
    val codigos: List<String>,
    val nota: String,
    val km: Int?
)

fun formatoFecha(ms: Long): String =
    SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date(ms))

fun formatoDia(ms: Long): String =
    SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date(ms))

// ---------------------------------------------------------------------------
// Guardado en archivos de texto dentro de la app (una línea por registro, separada con tabuladores)
// ---------------------------------------------------------------------------

class HistorialStore(private val archivoRegistros: File, private val archivoCarros: File) {

    fun cargarRegistros(): List<Registro> {
        val salida = mutableListOf<Registro>()
        for (linea in leerLineas(archivoRegistros)) {
            val p = linea.split("\t")
            if (p.size < 7) continue
            val id = p[0].toLongOrNull() ?: continue
            val fecha = p[1].toLongOrNull() ?: continue
            val tipo = TipoRegistro.values().firstOrNull { it.name == p[3] } ?: continue
            val codigos = if (p[4].isEmpty()) emptyList() else p[4].split(",")
            salida.add(Registro(id, fecha, desescapar(p[2]), tipo, codigos, desescapar(p[6]), p[5].toIntOrNull()))
        }
        return salida
    }

    fun guardarRegistros(lista: List<Registro>) {
        val sb = StringBuilder()
        for (r in lista) {
            sb.append(r.id).append('\t')
            sb.append(r.fecha).append('\t')
            sb.append(escapar(r.carroId)).append('\t')
            sb.append(r.tipo.name).append('\t')
            sb.append(r.codigos.joinToString(",")).append('\t')
            sb.append(r.km?.toString() ?: "").append('\t')
            sb.append(escapar(r.nota)).append('\n')
        }
        escribir(archivoRegistros, sb.toString())
    }

    fun cargarCarros(): List<Carro> {
        val salida = mutableListOf<Carro>()
        for (linea in leerLineas(archivoCarros)) {
            val p = linea.split("\t")
            if (p.size < 2) continue
            salida.add(Carro(desescapar(p[0]), desescapar(p[1])))
        }
        return salida
    }

    fun guardarCarros(lista: List<Carro>) {
        val sb = StringBuilder()
        for (c in lista) {
            sb.append(escapar(c.id)).append('\t').append(escapar(c.nombre)).append('\n')
        }
        escribir(archivoCarros, sb.toString())
    }

    private fun leerLineas(archivo: File): List<String> {
        return try {
            if (!archivo.exists()) emptyList()
            else archivo.readText(Charsets.UTF_8).split("\n").filter { it.isNotEmpty() }
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun escribir(archivo: File, texto: String) {
        try {
            val temporal = File(archivo.parentFile, archivo.name + ".tmp")
            temporal.writeText(texto, Charsets.UTF_8)
            if (!temporal.renameTo(archivo)) {
                archivo.writeText(texto, Charsets.UTF_8)
                temporal.delete()
            }
        } catch (e: Exception) {
            // Si no se puede guardar, la app sigue funcionando con lo que tiene en memoria.
        }
    }

    private fun escapar(s: String): String {
        val sb = StringBuilder()
        for (ch in s) {
            when (ch) {
                '\\' -> sb.append("\\\\")
                '\t' -> sb.append("\\t")
                '\n' -> sb.append("\\n")
                '\r' -> {}
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun desescapar(s: String): String {
        val sb = StringBuilder()
        var i = 0
        while (i < s.length) {
            val ch = s[i]
            if (ch == '\\' && i + 1 < s.length) {
                when (val sig = s[i + 1]) {
                    't' -> sb.append('\t')
                    'n' -> sb.append('\n')
                    else -> sb.append(sig)
                }
                i += 2
            } else {
                sb.append(ch)
                i++
            }
        }
        return sb.toString()
    }
}

// ---------------------------------------------------------------------------
// Análisis: ¿una falla regresó después de borrarla o repararla?
// ---------------------------------------------------------------------------

data class ResumenCodigo(
    val codigo: String,
    /** Cuántas veces apareció: cada vez que sale de nuevo después de haberla borrado o reparado cuenta otra vez. */
    val episodios: Int,
    /** true si lo último que se supo del código es una lectura (sigue ahí o volvió a salir). */
    val abiertoAhora: Boolean,
    val primera: Long,
    val ultima: Long,
    val ultimaLimpieza: Registro?,
    val reparacion: Registro?
) {
    val regreso: Boolean get() = episodios >= 2
}

object AnalisisHistorial {

    /** Los registros deben ser de un solo carro. Devuelve null si el código nunca se leyó. */
    fun resumenDe(codigo: String, registros: List<Registro>): ResumenCodigo? {
        var episodios = 0
        var abierto = false
        var primera = 0L
        var ultima = 0L
        var limpieza: Registro? = null
        var reparacion: Registro? = null
        for (r in registros.sortedBy { it.fecha }) {
            if (codigo !in r.codigos) continue
            when (r.tipo) {
                TipoRegistro.LECTURA -> {
                    if (!abierto) {
                        episodios++
                        abierto = true
                    }
                    if (primera == 0L) primera = r.fecha
                    ultima = r.fecha
                }
                TipoRegistro.BORRADO -> {
                    abierto = false
                    limpieza = r
                }
                TipoRegistro.REPARACION -> {
                    abierto = false
                    limpieza = r
                    reparacion = r
                }
                TipoRegistro.NOTA -> {
                }
            }
        }
        if (episodios == 0) return null
        return ResumenCodigo(codigo, episodios, abierto, primera, ultima, limpieza, reparacion)
    }

    /** Un resumen por cada código que alguna vez se leyó: primero los que regresaron, luego los activos. */
    fun resumen(registros: List<Registro>): List<ResumenCodigo> {
        val codigos = LinkedHashSet<String>()
        for (r in registros) {
            if (r.tipo == TipoRegistro.LECTURA) codigos.addAll(r.codigos)
        }
        val lista = codigos.mapNotNull { resumenDe(it, registros) }
        return lista.sortedWith(
            compareByDescending<ResumenCodigo> { it.regreso && it.abiertoAhora }
                .thenByDescending { it.abiertoAhora }
                .thenByDescending { it.ultima }
        )
    }

    /** Frase corta para mostrar bajo un código en la lista, o null si no hay nada que avisar. */
    fun avisoDeRegreso(r: ResumenCodigo?): String? {
        if (r == null || !r.abiertoAhora || !r.regreso) return null
        val cuando = if (r.ultimaLimpieza != null) " (se borró o reparó el " + formatoDia(r.ultimaLimpieza.fecha) + ")" else ""
        return "Regresó: es la vez ${r.episodios} que sale este código$cuando. Lo que se hizo antes no resolvió la causa."
    }
}
