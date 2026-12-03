package com.mecanico.obd.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** Pestaña "Más": Síntomas, Historial, Pruebas activas y Registro de comunicación. */
@Composable
fun MasScreen(vm: MainViewModel) {
    var destino by rememberSaveable { mutableStateOf("menu") }
    BackHandler(enabled = destino != "menu") { destino = "menu" }

    if (destino == "menu") {
        MenuMas { elegido -> destino = elegido }
    } else {
        Column(Modifier.fillMaxSize()) {
            TextButton(
                onClick = { destino = "menu" },
                modifier = Modifier.padding(start = 8.dp)
            ) { Text("← Más opciones") }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (destino) {
                    "sintomas" -> SintomasScreen()
                    "historial" -> HistorialScreen(vm)
                    "pruebas" -> PruebasActivasScreen(vm)
                    else -> RegistroScreen(vm)
                }
            }
        }
    }
}

@Composable
private fun MenuMas(onElegir: (String) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Titulo("Más opciones")
        OpcionMenu(
            "¿Qué le pasa al carro?",
            "Ruidos, vibraciones, humo, olores o fugas que no encienden ninguna luz ni generan código."
        ) { onElegir("sintomas") }
        OpcionMenu(
            "Historial de reparaciones",
            "Los códigos, las fechas y lo que reparaste en cada carro. Avisa si una falla regresa."
        ) { onElegir("historial") }
        OpcionMenu(
            "Pruebas activas",
            "Pruebas que le piden al carro activar una pieza (bidireccionales). Lee primero cómo está esto."
        ) { onElegir("pruebas") }
        OpcionMenu(
            "Registro de comunicación",
            "Lo que la app y el adaptador se dicen. Sirve para resolver problemas de conexión."
        ) { onElegir("registro") }
    }
}

@Composable
private fun OpcionMenu(titulo: String, detalle: String, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(titulo, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                detalle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Pruebas activas (bidireccionales)
// ---------------------------------------------------------------------------

@Composable
fun PruebasActivasScreen(vm: MainViewModel) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Titulo("Pruebas activas")

        TarjetaSeccion {
            Text("¿Qué son?", fontWeight = FontWeight.Bold)
            Text(
                "Son pruebas en las que la app le ordena a la computadora del carro que active una pieza " +
                    "(el ventilador del radiador, la válvula EVAP, la bomba de gasolina, un inyector) para " +
                    "comprobar si responde. Es lo que hacen los escáneres profesionales.",
                style = MaterialTheme.typography.bodyMedium
            )
        }

        TarjetaSeccion {
            Text("Cómo está esto en la versión 1.2", fontWeight = FontWeight.Bold)
            Text(
                "Cada marca y cada modelo usa órdenes distintas, y una orden equivocada puede activar algo " +
                    "que no debe o dejar un módulo en un estado raro. Por eso esta versión todavía no trae " +
                    "órdenes para tu Kia: no voy a mandarle al carro ninguna orden que no haya sido probada " +
                    "en un carro real. Se arman juntos cuando tengas el adaptador.",
                style = MaterialTheme.typography.bodyMedium
            )
        }

        TarjetaSeccion {
            Text("Lo que sí puedes hacer ya", fontWeight = FontWeight.Bold)
            Text(
                "Preguntarle al carro qué pruebas estándar admite. Solo pregunta: no activa nada.",
                style = MaterialTheme.typography.bodyMedium
            )
            Button(
                onClick = { vm.buscarPruebasEstandar() },
                enabled = vm.conexion == Conexion.CONECTADO && !vm.buscandoPruebas
            ) { Text("Ver qué pruebas admite este carro") }
            if (vm.conexion != Conexion.CONECTADO) {
                Text(
                    "Primero conecta el adaptador (o el carro de demostración).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (vm.buscandoPruebas) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (vm.resultadoPruebas.isNotEmpty()) {
                Text(vm.resultadoPruebas, style = MaterialTheme.typography.bodyMedium)
            }
        }

        TarjetaSeccion {
            Text("Cómo seguimos cuando tengas el adaptador", fontWeight = FontWeight.Bold)
            Text(
                "1. Conecta el adaptador al Kia con la llave en ON y abre la app.",
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                "2. Entra a Más, luego a Registro de comunicación, toca Compartir registro y mándamelo.",
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                "3. Con eso veo qué protocolo y qué módulos tiene tu carro, y preparo las pruebas " +
                    "(ventilador, válvula EVAP, etc.).",
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                "4. Las probamos juntos, con el carro detenido y el freno de mano puesto. Solo entonces " +
                    "quedan activas en la app.",
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Registro de comunicación + consola de solo lectura
// ---------------------------------------------------------------------------

@Composable
fun RegistroScreen(vm: MainViewModel) {
    val ctx = LocalContext.current
    var comando by rememberSaveable { mutableStateOf("") }
    val lineas = vm.registroCom

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item { Titulo("Registro de comunicación") }
        item {
            Aviso(
                "Aquí queda anotado todo lo que la app le dice al adaptador (>>) y lo que él responde (<<). " +
                    "Si algo no conecta o sale raro, toca Compartir registro y mándamelo: con eso puedo ver qué pasó."
            )
        }
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = { compartirTexto(ctx, "Registro LeFanicOBD", vm.textoRegistro()) },
                    enabled = lineas.isNotEmpty(),
                    modifier = Modifier.weight(1f)
                ) { Text("Compartir registro") }
                OutlinedButton(
                    onClick = { vm.limpiarLog() },
                    enabled = lineas.isNotEmpty(),
                    modifier = Modifier.weight(1f)
                ) { Text("Limpiar") }
            }
        }
        item {
            TarjetaSeccion {
                Text("Consola de solo lectura", fontWeight = FontWeight.Bold)
                Text(
                    "Escribe una pregunta para el carro, por ejemplo 010C (RPM), 0105 (temperatura), " +
                        "0902 (VIN), 03 (códigos) o ATRV (voltaje). Solo se aceptan comandos de lectura.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = comando,
                    onValueChange = { comando = it },
                    label = { Text("Comando") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = { vm.enviarConsola(comando) },
                    enabled = vm.conexion == Conexion.CONECTADO && comando.isNotBlank()
                ) { Text("Enviar") }
                if (vm.respuestaConsola.isNotEmpty()) {
                    Text(vm.respuestaConsola, fontFamily = FontFamily.Monospace)
                }
            }
        }
        if (lineas.isEmpty()) {
            item {
                Text(
                    "Todavía no hay nada. Conecta el adaptador y aquí aparecerá todo lo que se digan.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(lineas) { linea ->
                Text(
                    linea,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = if (linea.startsWith("!!")) {
                        MaterialTheme.colorScheme.error
                    } else if (linea.startsWith(">>")) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                )
            }
        }
    }
}
