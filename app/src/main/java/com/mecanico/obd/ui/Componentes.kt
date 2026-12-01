package com.mecanico.obd.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mecanico.obd.data.Gravedad
import com.mecanico.obd.data.Paso

fun colorGravedad(g: Gravedad): Color = when (g) {
    Gravedad.BAJA -> Color(0xFF4CAF50)
    Gravedad.MEDIA -> Color(0xFFFFB300)
    Gravedad.ALTA -> Color(0xFFFF5252)
}

fun estrellas(n: Int): String {
    val v = n.coerceIn(1, 3)
    return "★".repeat(v) + "☆".repeat(3 - v)
}

fun textoDificultad(n: Int): String = when (n) {
    1 -> "Fácil"
    2 -> "Media (herramientas básicas)"
    else -> "Difícil (mejor en taller)"
}

@Composable
fun Titulo(texto: String) {
    Text(
        texto,
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold
    )
}

@Composable
fun TarjetaSeccion(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            content = content
        )
    }
}

@Composable
fun Aviso(texto: String, modifier: Modifier = Modifier) {
    TarjetaSeccion(modifier = modifier) {
        Text(texto, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun EtiquetaGravedad(g: Gravedad) {
    val c = colorGravedad(g)
    Surface(shape = RoundedCornerShape(50), color = c.copy(alpha = 0.18f)) {
        Text(
            g.etiqueta,
            color = c,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun PasoItem(numero: Int, paso: Paso) {
    TarjetaSeccion {
        Row(verticalAlignment = Alignment.Top) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .background(MaterialTheme.colorScheme.primary, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "$numero",
                    color = MaterialTheme.colorScheme.onPrimary,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(paso.texto, style = MaterialTheme.typography.bodyMedium)
                if (paso.herramientas.isNotEmpty()) {
                    Text(
                        "Necesitas: ${paso.herramientas}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    "Dificultad: ${estrellas(paso.dificultad)} ${textoDificultad(paso.dificultad)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }
    }
}
