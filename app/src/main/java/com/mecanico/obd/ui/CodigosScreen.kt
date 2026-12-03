package com.mecanico.obd.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mecanico.obd.data.AnalisisHistorial
import com.mecanico.obd.data.FaultDatabase
import com.mecanico.obd.data.Falla
import com.mecanico.obd.data.ResumenCodigo
import com.mecanico.obd.data.formatoDia

@Composable
fun CodigosScreen(vm: MainViewModel) {
    var abierto by remember { mutableStateOf<String?>(null) }
    var confirmar by remember { mutableStateOf(false) }
    var anotando by remember { mutableStateOf<String?>(null) }
    BackHandler(enabled = abierto != null) { abierto = null }

    val seleccionado = abierto

    if (vm.conexion != Conexion.CONECTADO) {
        Box(Modifier.fillMaxSize().padding(16.dp)) {
            Aviso("Primero conecta el adaptador (o el carro de demostración) en la pestaña Conectar.")
        }
    } else if (seleccionado != null) {
        DetalleFalla(
            f = FaultDatabase.buscar(seleccionado),
            resumen = vm.resumenDeCodigo(seleccionado),
            onVolver = { abierto = null },
            onReparado = { if (vm.carroActual != null) anotando = seleccionado }
        )
    } else {
        ListaCodigos(vm, onAbrir = { abierto = it }, onBorrar = { confirmar = true })
    }

    if (confirmar) {
        AlertDialog(
            onDismissRequest = { confirmar = false },
            title = { Text("¿Borrar los códigos?") },
            text = {
                Text(
                    "Se apaga la luz Check Engine y se borran los datos de la falla (también los datos " +
                        "congelados y el estado de los monitores). Los códigos quedan anotados en el historial. " +
                        "Si el problema no estaba arreglado, los códigos volverán a aparecer."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmar = false
                    vm.borrarCodigos()
                }) { Text("Borrar") }
            },
            dismissButton = {
                TextButton(onClick = { confirmar = false }) { Text("Cancelar") }
            }
        )
    }

    val porAnotar = anotando
    val idCarro = vm.carroActual?.id
    if (porAnotar != null && idCarro != null) {
        DialogoReparacion(vm, idCarro, listOf(porAnotar)) { anotando = null }
    }
}

@Composable
private fun ListaCodigos(vm: MainViewModel, onAbrir: (String) -> Unit, onBorrar: () -> Unit) {
    val cod = vm.codigos
    val mil = vm.mil

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Titulo("Códigos de falla")

        if (mil != null) {
            TarjetaSeccion {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(12.dp)
                            .background(if (mil.encendida) Color(0xFFFF5252) else Color(0xFF4CAF50), CircleShape)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Luz Check Engine: " + (if (mil.encendida) "ENCENDIDA" else "apagada"),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = { vm.leerCodigos() },
                enabled = !vm.cargando,
                modifier = Modifier.weight(1f)
            ) { Text("Leer / verificar") }
            OutlinedButton(
                onClick = onBorrar,
                enabled = !vm.cargando && cod != null && cod.total > 0,
                modifier = Modifier.weight(1f)
            ) { Text("Borrar códigos") }
        }

        if (vm.cargando) LinearProgressIndicator(Modifier.fillMaxWidth())

        if (vm.aviso.isNotEmpty()) Aviso(vm.aviso)
        if (vm.mensaje.isNotEmpty()) Text(vm.mensaje, color = MaterialTheme.colorScheme.error)

        if (cod == null) {
            Aviso("Toca Leer / verificar para consultar los códigos de falla guardados en la computadora del carro.")
        } else if (cod.total == 0) {
            Aviso(
                "No hay códigos de falla. Si el carro todavía tiene un problema (ruidos, vibración, humo, " +
                    "olores), mira la pestaña Síntomas."
            )
        } else {
            SeccionCodigos("Almacenados (fallas confirmadas)", cod.almacenados, vm, onAbrir)
            SeccionCodigos("Pendientes (se detectaron una vez, aún sin confirmar)", cod.pendientes, vm, onAbrir)
            SeccionCodigos("Permanentes (se quitan solos cuando se repara de verdad)", cod.permanentes, vm, onAbrir)
        }
    }
}

@Composable
private fun SeccionCodigos(titulo: String, codigos: List<String>, vm: MainViewModel, onAbrir: (String) -> Unit) {
    if (codigos.isEmpty()) return
    Text(titulo, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    codigos.forEach { codigo ->
        val f = FaultDatabase.buscar(codigo)
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onAbrir(codigo) },
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        codigo,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    EtiquetaGravedad(f.gravedad)
                }
                Text(f.titulo, style = MaterialTheme.typography.bodyMedium)
                val regreso = AnalisisHistorial.avisoDeRegreso(vm.resumenDeCodigo(codigo))
                if (regreso != null) {
                    Text(
                        "⚠ $regreso",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                Text(
                    "Toca para ver causas y cómo repararlo",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun DetalleFalla(f: Falla, resumen: ResumenCodigo?, onVolver: () -> Unit, onReparado: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TextButton(onClick = onVolver) { Text("← Volver a la lista") }

        Text(
            f.codigo,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Text(f.titulo, style = MaterialTheme.typography.titleMedium)
        EtiquetaGravedad(f.gravedad)

        if (resumen != null) {
            TarjetaSeccion {
                Text("Historial de este código en tu carro", fontWeight = FontWeight.Bold)
                Text(
                    "Ha salido ${resumen.episodios} ${if (resumen.episodios == 1) "vez" else "veces"}. " +
                        "Primera lectura: ${formatoDia(resumen.primera)}.",
                    style = MaterialTheme.typography.bodyMedium
                )
                val regreso = AnalisisHistorial.avisoDeRegreso(resumen)
                if (regreso != null) {
                    Text(regreso, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                }
                val rep = resumen.reparacion
                if (rep != null && rep.nota.isNotBlank()) {
                    Text(
                        "Última reparación anotada (${formatoDia(rep.fecha)}): ${rep.nota}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }

        if (f.generico) {
            Aviso(
                "Este código no está en mi lista detallada, así que te doy una guía general. " +
                    "Busca el código con la marca, modelo y año de tu carro para una solución más exacta."
            )
        }

        TarjetaSeccion {
            Text("¿Puedo seguir manejando?", fontWeight = FontWeight.Bold)
            Text(f.puedeManejar, style = MaterialTheme.typography.bodyMedium)
        }

        TarjetaSeccion {
            Text("Causas probables", fontWeight = FontWeight.Bold)
            f.causas.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
        }

        Text(
            "Qué hacer, paso a paso",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Text(
            "Empieza por los primeros pasos: son los más fáciles y baratos.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        f.pasos.forEachIndexed { i, p -> PasoItem(i + 1, p) }

        OutlinedButton(onClick = onReparado, modifier = Modifier.fillMaxWidth()) {
            Text("Ya lo reparé: anotarlo en el historial")
        }

        Aviso(
            "Cuando termines: vuelve a Códigos y toca Borrar códigos. Luego maneja 20 a 30 minutos y " +
                "toca Leer / verificar. Si el código no regresa, quedó reparado."
        )
    }
}
