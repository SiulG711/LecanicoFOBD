package com.mecanico.obd.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.mecanico.obd.data.AnalisisHistorial
import com.mecanico.obd.data.FaultDatabase
import com.mecanico.obd.data.Registro
import com.mecanico.obd.data.ResumenCodigo
import com.mecanico.obd.data.TipoRegistro
import com.mecanico.obd.data.formatoDia
import com.mecanico.obd.data.formatoFecha

private val ColorRegreso = Color(0xFFFF5252)
private val ColorPendiente = Color(0xFFFFB300)
private val ColorBien = Color(0xFF4CAF50)

@Composable
fun HistorialScreen(vm: MainViewModel) {
    val ctx = LocalContext.current
    var seleccion by rememberSaveable { mutableStateOf<String?>(null) }
    var anotando by remember { mutableStateOf(false) }
    var renombrando by remember { mutableStateOf(false) }
    var borrandoTodo by remember { mutableStateOf(false) }
    var borrandoId by remember { mutableStateOf<Long?>(null) }

    val carroId = seleccion ?: vm.carroActual?.id ?: vm.carros.firstOrNull()?.id
    val carro = vm.carros.firstOrNull { it.id == carroId }
    val registros = vm.registrosDe(carroId)
    val resumen = AnalisisHistorial.resumen(registros)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Titulo("Historial de reparaciones")

        if (carro == null || carroId == null) {
            Aviso(
                "Todavía no hay nada guardado. Conecta el adaptador (o el carro de demostración) y toca " +
                    "Leer en la pestaña Códigos: las lecturas y los borrados se guardan solos. Cuando repares " +
                    "algo, anótalo aquí para saber si la falla regresa."
            )
        } else {
            if (vm.carros.size > 1) {
                Text(
                    "Carros guardados",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                vm.carros.forEach { c ->
                    val activo = c.id == carroId
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { seleccion = c.id },
                        colors = CardDefaults.cardColors(
                            containerColor = if (activo) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            }
                        )
                    ) {
                        Text(
                            if (activo) "✓ " + c.nombre else c.nombre,
                            modifier = Modifier.padding(14.dp),
                            fontWeight = if (activo) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }

            TarjetaSeccion {
                Text(
                    "Carro",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(carro.nombre, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (carro.id.length == 17) {
                    Text(
                        "VIN ${carro.id}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (carro.id == "sin-vin") {
                    Text(
                        "Este carro no entrega el VIN, así que todos los carros sin VIN se guardan juntos aquí.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = { renombrando = true }) { Text("Cambiar nombre") }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(onClick = { anotando = true }, modifier = Modifier.weight(1f)) {
                    Text("Anotar reparación")
                }
                OutlinedButton(
                    onClick = { compartirTexto(ctx, "Historial LeFanicOBD", vm.textoHistorial(carroId)) },
                    enabled = registros.isNotEmpty(),
                    modifier = Modifier.weight(1f)
                ) { Text("Compartir") }
            }

            if (resumen.isEmpty()) {
                Aviso("Todavía no hay lecturas con códigos de este carro.")
            } else {
                Text(
                    "Estado de cada falla",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                resumen.forEach { r -> TarjetaResumen(r) }
            }

            Text(
                "Registros",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            if (registros.isEmpty()) {
                Aviso("No hay registros todavía.")
            } else {
                registros.forEach { r -> TarjetaRegistro(r) { borrandoId = r.id } }
            }

            TextButton(onClick = { borrandoTodo = true }) {
                Text("Borrar el historial de este carro", color = MaterialTheme.colorScheme.error)
            }
        }
    }

    if (anotando && carroId != null) {
        DialogoReparacion(vm, carroId, emptyList()) { anotando = false }
    }

    if (renombrando && carro != null) {
        DialogoNombre(
            actual = carro.nombre,
            onGuardar = { nuevo ->
                vm.renombrarCarro(carro.id, nuevo)
                renombrando = false
            },
            onCerrar = { renombrando = false }
        )
    }

    val idBorrar = borrandoId
    if (idBorrar != null) {
        AlertDialog(
            onDismissRequest = { borrandoId = null },
            title = { Text("¿Borrar este registro?") },
            text = { Text("Solo se quita este renglón del historial.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.borrarRegistro(idBorrar)
                    borrandoId = null
                }) { Text("Borrar") }
            },
            dismissButton = {
                TextButton(onClick = { borrandoId = null }) { Text("Cancelar") }
            }
        )
    }

    if (borrandoTodo && carroId != null) {
        AlertDialog(
            onDismissRequest = { borrandoTodo = false },
            title = { Text("¿Borrar todo el historial de este carro?") },
            text = { Text("Se pierden las lecturas, los borrados y las reparaciones anotadas. No se puede deshacer.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.borrarHistorialDe(carroId)
                    seleccion = null
                    borrandoTodo = false
                }) { Text("Borrar todo") }
            },
            dismissButton = {
                TextButton(onClick = { borrandoTodo = false }) { Text("Cancelar") }
            }
        )
    }
}

@Composable
private fun TarjetaResumen(r: ResumenCodigo) {
    val f = FaultDatabase.buscar(r.codigo)
    val estado = when {
        r.abiertoAhora && r.regreso -> Pair("REGRESÓ (vez ${r.episodios})", ColorRegreso)
        r.abiertoAhora -> Pair("Sigue sin repararse", ColorPendiente)
        else -> Pair("No ha vuelto a salir", ColorBien)
    }
    TarjetaSeccion {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                r.codigo,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(estado.first, color = estado.second, fontWeight = FontWeight.Bold)
        }
        Text(f.titulo, style = MaterialTheme.typography.bodyMedium)
        Text(
            "Primera vez: ${formatoDia(r.primera)}  ·  Última lectura: ${formatoDia(r.ultima)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        val rep = r.reparacion
        if (rep != null && rep.nota.isNotBlank()) {
            Text(
                "Reparación anotada el ${formatoDia(rep.fecha)}: ${rep.nota}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary
            )
        }
    }
}

private fun colorTipo(t: TipoRegistro): Color = when (t) {
    TipoRegistro.LECTURA -> Color(0xFF4FC3F7)
    TipoRegistro.BORRADO -> Color(0xFFFFB300)
    TipoRegistro.REPARACION -> Color(0xFF4CAF50)
    TipoRegistro.NOTA -> Color(0xFFB0BEC5)
}

@Composable
private fun TarjetaRegistro(r: Registro, onBorrar: () -> Unit) {
    TarjetaSeccion {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(r.tipo.etiqueta, fontWeight = FontWeight.Bold, color = colorTipo(r.tipo))
            Text(
                formatoFecha(r.fecha),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (r.codigos.isNotEmpty()) {
            Text(
                r.codigos.joinToString(", "),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
        if (r.nota.isNotBlank()) Text(r.nota, style = MaterialTheme.typography.bodyMedium)
        if (r.km != null) {
            Text(
                "${r.km} km",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        TextButton(onClick = onBorrar) { Text("Borrar este registro") }
    }
}

/** Ventana para anotar qué se reparó. Se usa en el historial y en el detalle de cada código. */
@Composable
fun DialogoReparacion(
    vm: MainViewModel,
    carroId: String,
    codigosIniciales: List<String>,
    onCerrar: () -> Unit
) {
    var nota by remember { mutableStateOf("") }
    var codigosTexto by remember { mutableStateOf(codigosIniciales.joinToString(", ")) }
    var km by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text("Anotar reparación") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = nota,
                    onValueChange = { nota = it },
                    label = { Text("¿Qué reparaste o cambiaste?") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = codigosTexto,
                    onValueChange = { codigosTexto = it },
                    label = { Text("Códigos que quieres arreglar") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = km,
                    onValueChange = { km = it },
                    label = { Text("Kilometraje (opcional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    vm.anotarReparacion(carroId, codigosTexto, nota, km)
                    onCerrar()
                },
                enabled = nota.isNotBlank()
            ) { Text("Guardar") }
        },
        dismissButton = {
            TextButton(onClick = onCerrar) { Text("Cancelar") }
        }
    )
}

@Composable
private fun DialogoNombre(actual: String, onGuardar: (String) -> Unit, onCerrar: () -> Unit) {
    var texto by remember { mutableStateOf(actual) }
    AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text("Nombre del carro") },
        text = {
            OutlinedTextField(
                value = texto,
                onValueChange = { texto = it },
                label = { Text("Nombre") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(onClick = { onGuardar(texto) }, enabled = texto.isNotBlank()) { Text("Guardar") }
        },
        dismissButton = {
            TextButton(onClick = onCerrar) { Text("Cancelar") }
        }
    )
}
