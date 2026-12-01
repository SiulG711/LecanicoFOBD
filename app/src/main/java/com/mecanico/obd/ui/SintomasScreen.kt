package com.mecanico.obd.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mecanico.obd.data.Sintoma
import com.mecanico.obd.data.Sintomas

@Composable
fun SintomasScreen() {
    var abierto by remember { mutableStateOf<String?>(null) }
    BackHandler(enabled = abierto != null) { abierto = null }

    val id = abierto
    val elegido = if (id != null) Sintomas.lista.firstOrNull { it.id == id } else null

    if (elegido != null) {
        DetalleSintoma(elegido) { abierto = null }
    } else {
        ListaSintomas { abierto = it }
    }
}

@Composable
private fun ListaSintomas(onAbrir: (String) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Titulo("¿Qué le pasa al carro?")
        Aviso(
            "Para daños que no encienden ninguna luz ni generan código: ruidos, vibraciones, humo, " +
                "olores, fugas, que no arranca... Elige lo que más se parezca y te digo qué revisar primero."
        )
        Sintomas.lista.forEach { s ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onAbrir(s.id) },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(s.titulo, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        s.detalle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun DetalleSintoma(s: Sintoma, onVolver: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TextButton(onClick = onVolver) { Text("← Volver a la lista") }

        Text(s.titulo, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(s.detalle, style = MaterialTheme.typography.bodyMedium)

        if (s.seguridad != null) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color(0x33FF5252))
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("⚠ Seguridad", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                    Text(s.seguridad, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        Text(
            "Causas probables, de la más común a la menos común",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )

        s.causas.forEachIndexed { i, c ->
            TarjetaSeccion {
                Text("${i + 1}. ${c.nombre}", fontWeight = FontWeight.Bold)
                Text(
                    "Frecuencia: ${c.frecuencia}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                Text(c.revisar, style = MaterialTheme.typography.bodyMedium)
                Text(
                    "Dificultad: ${estrellas(c.dificultad)} ${textoDificultad(c.dificultad)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Aviso(
            "Si tienes la luz Check Engine encendida, conecta el adaptador y lee los códigos primero: " +
                "suelen decirte exactamente dónde está el problema."
        )
    }
}
