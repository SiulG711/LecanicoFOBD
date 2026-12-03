package com.mecanico.obd.ui

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mecanico.obd.data.FaultDatabase
import com.mecanico.obd.obd.DecodificadorVin
import com.mecanico.obd.obd.DiagnosticoPro
import com.mecanico.obd.obd.Interpretar
import com.mecanico.obd.obd.Nivel

private val VerdeOk = Color(0xFF4CAF50)
private val Ambar = Color(0xFFFFB300)
private val RojoMal = Color(0xFFFF5252)

private fun colorNivel(n: Nivel): Color = when (n) {
    Nivel.BIEN -> VerdeOk
    Nivel.ATENCION -> Ambar
    Nivel.MAL -> RojoMal
}

@Composable
fun ProScreen(vm: MainViewModel) {
    val ctx = LocalContext.current
    val guardar = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri: Uri? ->
        if (uri != null) {
            val ok = vm.guardarArchivo(uri, vm.textoReporte())
            Toast.makeText(
                ctx,
                if (ok) "Reporte guardado" else "No se pudo guardar el reporte",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    if (vm.conexion != Conexion.CONECTADO) {
        Box(Modifier.fillMaxSize().padding(16.dp)) {
            Aviso("Primero conecta el adaptador (o el carro de demostración) en la pestaña Conectar.")
        }
    } else {
        val pro = vm.pro
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Titulo("Diagnóstico profesional")
            Aviso(
                "Un solo toque lee todo lo que la computadora del carro ofrece: identificación, códigos, " +
                    "datos congelados, monitores de emisiones y contadores. Después puedes compartir el " +
                    "reporte con tu mecánico."
            )

            Button(
                onClick = { vm.leerProfesional() },
                enabled = !vm.proCargando && !vm.cargando,
                modifier = Modifier.fillMaxWidth()
            ) { Text(if (pro.leido) "Volver a leer todo" else "Leer todo") }

            if (vm.proCargando) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Text(
                    vm.proPaso,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (vm.mensaje.isNotEmpty()) Text(vm.mensaje, color = MaterialTheme.colorScheme.error)

            if (pro.leido) {
                SeccionIdentificacion(pro)
                SeccionCongelados(pro)
                SeccionMonitores(pro)
                SeccionContadores(pro)
                SeccionReporte(
                    onCompartir = { compartirTexto(ctx, "Reporte LeFanicOBD", vm.textoReporte()) },
                    onGuardar = { guardar.launch("reporte-lefanicobd.txt") }
                )
            }
        }
    }
}

@Composable
private fun FilaDato(nombre: String, valor: String, color: Color? = null) {
    val colorValor = color ?: MaterialTheme.colorScheme.onSurface
    if (valor.length > 20) {
        // Valor largo (por ejemplo el estado del sistema de combustible): va debajo del nombre,
        // para que el nombre no quede aplastado en una columna angosta.
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(nombre, style = MaterialTheme.typography.bodyMedium)
            Text(
                valor,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = colorValor
            )
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(nombre, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Text(
                valor,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = colorValor,
                modifier = Modifier.padding(start = 12.dp)
            )
        }
    }
}

@Composable
private fun NotaPequena(texto: String) {
    Text(
        texto,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun SeccionIdentificacion(pro: DiagnosticoPro) {
    TarjetaSeccion {
        Text("Identificación del carro", fontWeight = FontWeight.Bold)
        val vin = pro.vin
        if (vin == null) {
            NotaPequena("Este carro no entregó el VIN (los carros más viejos suelen no hacerlo).")
        } else {
            val info = DecodificadorVin.decodificar(vin)
            FilaDato("VIN", vin)
            if (info.marca != null) FilaDato("Marca (según el VIN)", info.marca)
            if (info.anio != null) FilaDato("Año del modelo (según el VIN)", info.anio.toString())
            if (info.pais != null) FilaDato("Fabricado en", info.pais)
        }
        if (pro.calibracion != null) FilaDato("Calibración de la computadora", pro.calibracion)
        val voltaje = pro.voltaje
        if (voltaje != null) {
            val i = Interpretar.voltaje(voltaje, pro.motorEncendido)
            FilaDato("Voltaje (batería / alternador)", "%.1f V".format(voltaje), colorNivel(i.nivel))
            Text(i.texto, style = MaterialTheme.typography.bodySmall, color = colorNivel(i.nivel))
        }
    }
}

@Composable
private fun SeccionCongelados(pro: DiagnosticoPro) {
    val cong = pro.congelado
    TarjetaSeccion {
        Text("Datos congelados", fontWeight = FontWeight.Bold)
        if (cong == null) {
            NotaPequena(
                "No hay datos congelados guardados (o este carro no los entrega). Aparecen cuando la " +
                    "computadora guarda una falla; si borraste los códigos, también se borran."
            )
        } else {
            val f = FaultDatabase.buscar(cong.codigo)
            Text(
                "Foto de los sensores en el momento en que se guardó ${cong.codigo}: ${f.titulo}",
                style = MaterialTheme.typography.bodyMedium
            )
            cong.valores.forEach { v -> FilaDato(v.nombre, v.texto) }
            NotaPequena(
                "Sirve para saber en qué condiciones falló: motor frío o caliente, a qué velocidad y a " +
                    "cuántas RPM. Una falla que solo aparece en ciertas condiciones suele indicar por dónde buscar."
            )
        }
    }
}

@Composable
private fun SeccionMonitores(pro: DiagnosticoPro) {
    val mon = pro.monitores
    TarjetaSeccion {
        Text("Monitores de emisiones", fontWeight = FontWeight.Bold)
        if (mon == null) {
            NotaPequena("No se pudieron leer.")
        } else {
            Text(
                "${mon.listos} de ${mon.aplicables.size} listos",
                fontWeight = FontWeight.Bold,
                color = if (mon.incompletos.isEmpty()) VerdeOk else Ambar
            )
            mon.aplicables.forEach { m ->
                FilaDato(
                    m.nombre,
                    if (m.listo) "✓ Listo" else "✗ No listo",
                    if (m.listo) VerdeOk else Ambar
                )
            }
            NotaPequena(
                "Son los autotest de la computadora. Para una inspección de emisiones normalmente " +
                    "deben estar listos. Si borraste los códigos o desconectaste la batería, es normal que " +
                    "salgan \"No listo\": maneja varios días con trayectos variados (ciudad y carretera) " +
                    "y se van completando."
            )
        }
    }
}

@Composable
private fun SeccionContadores(pro: DiagnosticoPro) {
    TarjetaSeccion {
        Text("Contadores", fontWeight = FontWeight.Bold)
        if (pro.contadores.isEmpty()) {
            NotaPequena("Este carro no entrega contadores.")
        } else {
            pro.contadores.forEach { c -> FilaDato(c.nombre, "${c.valor} ${c.unidad}") }
            if (Interpretar.borradoReciente(pro.contadores)) {
                Text(
                    "⚠ Los códigos se borraron hace poco (menos de 100 km). Una falla borrada puede " +
                        "regresar y los monitores todavía pueden estar sin completar. Si estás comprando " +
                        "este carro, pregunta por qué se borraron.",
                    style = MaterialTheme.typography.bodySmall,
                    color = RojoMal
                )
            } else {
                NotaPequena(
                    "Muestran cuánto se ha manejado desde que se borraron los códigos por última vez. " +
                        "Si el número es muy bajo, alguien los borró hace poco."
                )
            }
        }
    }
}

@Composable
private fun SeccionReporte(onCompartir: () -> Unit, onGuardar: () -> Unit) {
    TarjetaSeccion {
        Text("Reporte", fontWeight = FontWeight.Bold)
        NotaPequena(
            "Incluye todo lo anterior, los códigos con su explicación y el historial del carro. " +
                "Compártelo por WhatsApp o correo, o guárdalo como archivo de texto."
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Button(onClick = onCompartir, modifier = Modifier.weight(1f)) { Text("Compartir") }
            OutlinedButton(onClick = onGuardar, modifier = Modifier.weight(1f)) { Text("Guardar archivo") }
        }
    }
}
