package com.mecanico.obd.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.mecanico.obd.R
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import android.bluetooth.BluetoothDevice
import androidx.core.content.ContextCompat

@Composable
fun AppRaiz(vm: MainViewModel) {
    var tab by rememberSaveable { mutableStateOf(0) }

    Scaffold(
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = tab == 0,
                    onClick = { tab = 0 },
                    icon = { Icon(Icons.Default.Settings, contentDescription = "Conectar") },
                    label = { Text("Conectar") }
                )
                NavigationBarItem(
                    selected = tab == 1,
                    onClick = { tab = 1 },
                    icon = { Icon(Icons.Default.Warning, contentDescription = "Códigos") },
                    label = { Text("Códigos") }
                )
                NavigationBarItem(
                    selected = tab == 2,
                    onClick = { tab = 2 },
                    icon = { Icon(Icons.Default.PlayArrow, contentDescription = "En vivo") },
                    label = { Text("En vivo") }
                )
                NavigationBarItem(
                    selected = tab == 3,
                    onClick = { tab = 3 },
                    icon = { Icon(Icons.Default.Build, contentDescription = "Pro") },
                    label = { Text("Pro") }
                )
                NavigationBarItem(
                    selected = tab == 4,
                    onClick = { tab = 4 },
                    icon = { Icon(Icons.Default.Menu, contentDescription = "Más") },
                    label = { Text("Más") }
                )
            }
        }
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            EstadoBarra(vm)
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (tab) {
                    0 -> ConectarScreen(vm)
                    1 -> CodigosScreen(vm)
                    2 -> EnVivoScreen(vm)
                    3 -> ProScreen(vm)
                    else -> MasScreen(vm)
                }
            }
        }
    }
}

@Composable
fun EstadoBarra(vm: MainViewModel) {
    val color = when (vm.conexion) {
        Conexion.CONECTADO -> Color(0xFF4CAF50)
        Conexion.CONECTANDO -> Color(0xFFFFC107)
        Conexion.DESCONECTADO -> Color(0xFF9E9E9E)
    }
    val texto = when (vm.conexion) {
        Conexion.CONECTADO ->
            if (vm.modoDemo) "Conectado (carro de demostración)" else "Conectado: ${vm.adaptador}"
        Conexion.CONECTANDO -> "Conectando..."
        Conexion.DESCONECTADO -> "Sin conexión"
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(10.dp).background(color, CircleShape))
        Spacer(Modifier.width(8.dp))
        Text(texto, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun ConectarScreen(vm: MainViewModel) {
    val ctx = LocalContext.current
    var dispositivos by remember { mutableStateOf(listOf<BluetoothDevice>()) }
    var host by rememberSaveable { mutableStateOf("192.168.0.10") }
    var puerto by rememberSaveable { mutableStateOf("35000") }

    val lanzador = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) {
            dispositivos = vm.emparejados()
        } else {
            vm.mensaje = "Sin el permiso de Bluetooth no puedo ver tus adaptadores emparejados."
        }
    }

    val permisosBle = if (Build.VERSION.SDK_INT >= 31) {
        arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
    } else {
        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
    }
    val lanzadorBle = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        if (res.values.all { it }) {
            vm.buscarBle()
        } else {
            vm.mensaje = "Sin ese permiso no puedo buscar adaptadores Bluetooth BLE."
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp)
                .clip(RoundedCornerShape(16.dp))
        ) {
            Image(
                painter = painterResource(R.drawable.auto_banner),
                contentDescription = "Mi carro",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000))))
            )
            Text(
                "LeFanicOBD",
                color = Color.White,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(14.dp)
            )
        }

        Titulo("Conectar al carro")

        if (vm.conexion == Conexion.CONECTADO) {
            TarjetaSeccion {
                Text("Conectado", fontWeight = FontWeight.Bold)
                Text(
                    if (vm.modoDemo) "Carro de demostración" else vm.adaptador,
                    style = MaterialTheme.typography.bodyMedium
                )
                Button(onClick = { vm.desconectar() }) { Text("Desconectar") }
            }
        } else if (vm.conexion == Conexion.CONECTANDO) {
            TarjetaSeccion {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(24.dp))
                    Spacer(Modifier.width(12.dp))
                    Text("Conectando con el carro... puede tardar unos segundos.")
                }
            }
        } else {
            TarjetaSeccion {
                Text("Cómo conectar", fontWeight = FontWeight.Bold)
                Text(
                    "1. Enchufa el adaptador OBD2 en el puerto que está debajo del volante.\n" +
                        "2. Pon la llave en ON (contacto, sin arrancar el motor).\n" +
                        "3. Si es Bluetooth clásico, empareja el adaptador en Ajustes de Bluetooth (clave 1234 o 0000). Si es BLE no hace falta.\n" +
                        "4. Vuelve aquí y toca Buscar mis adaptadores (clásico) o Buscar adaptadores BLE.",
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            TarjetaSeccion {
                Text("Probar sin carro", fontWeight = FontWeight.Bold)
                Text(
                    "Usa un carro simulado con fallas para ver cómo funciona la app.",
                    style = MaterialTheme.typography.bodyMedium
                )
                OutlinedButton(onClick = { vm.conectarDemo() }) { Text("Usar carro de demostración") }
            }

            TarjetaSeccion {
                Text("Adaptador Bluetooth", fontWeight = FontWeight.Bold)
                Button(onClick = {
                    vm.mensaje = ""
                    if (Build.VERSION.SDK_INT >= 31) {
                        val permiso = ContextCompat.checkSelfPermission(ctx, Manifest.permission.BLUETOOTH_CONNECT)
                        if (permiso == PackageManager.PERMISSION_GRANTED) {
                            dispositivos = vm.emparejados()
                        } else {
                            lanzador.launch(Manifest.permission.BLUETOOTH_CONNECT)
                        }
                    } else {
                        dispositivos = vm.emparejados()
                    }
                }) { Text("Buscar mis adaptadores") }

                dispositivos.forEach { d ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(vm.nombreDe(d), fontWeight = FontWeight.Bold)
                            Text(
                                d.address,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(onClick = { vm.conectarBluetooth(d) }) { Text("Conectar") }
                    }
                }
            }

            TarjetaSeccion {
                Text("Adaptador Bluetooth BLE (4.0)", fontWeight = FontWeight.Bold)
                Text(
                    "Para adaptadores que dicen BLE o Bluetooth 4.0. No se emparejan en Ajustes: " +
                        "búscalos aquí y elige el tuyo (suele llamarse OBDII, V-LINK, VEEPEAK o iCar).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = {
                        vm.mensaje = ""
                        val faltan = permisosBle.any {
                            ContextCompat.checkSelfPermission(ctx, it) != PackageManager.PERMISSION_GRANTED
                        }
                        if (faltan) {
                            lanzadorBle.launch(permisosBle)
                        } else {
                            vm.buscarBle()
                        }
                    },
                    enabled = !vm.buscandoBle
                ) { Text(if (vm.buscandoBle) "Buscando..." else "Buscar adaptadores BLE") }

                vm.bleEncontrados.forEach { b ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(b.nombre, fontWeight = FontWeight.Bold)
                            Text(
                                b.dispositivo.address,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(onClick = { vm.conectarBle(b.dispositivo) }) { Text("Conectar") }
                    }
                }
            }

            TarjetaSeccion {
                Text("Adaptador WiFi", fontWeight = FontWeight.Bold)
                Text(
                    "Conecta primero el teléfono a la red WiFi del adaptador. Normalmente es 192.168.0.10 y puerto 35000.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = host,
                    onValueChange = { host = it },
                    label = { Text("Dirección") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = puerto,
                    onValueChange = { puerto = it },
                    label = { Text("Puerto") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(onClick = {
                    val p = puerto.trim().toIntOrNull()
                    if (p == null) {
                        vm.mensaje = "El puerto debe ser un número."
                    } else {
                        vm.conectarWifi(host, p)
                    }
                }) { Text("Conectar por WiFi") }
            }
        }

        if (vm.aviso.isNotEmpty()) Aviso(vm.aviso)
        if (vm.mensaje.isNotEmpty()) {
            Text(vm.mensaje, color = MaterialTheme.colorScheme.error)
        }
    }
}
