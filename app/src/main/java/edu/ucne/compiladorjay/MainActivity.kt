package edu.ucne.compiladorjay

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Notes
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import edu.ucne.compiladorjay.ui.theme.AzulPastel
import edu.ucne.compiladorjay.ui.theme.AzulPastelOscuro
import edu.ucne.compiladorjay.ui.theme.CompiladorJayTheme
import edu.ucne.compiladorjay.ui.theme.ErrorFondo
import edu.ucne.compiladorjay.ui.theme.ErrorTexto
import edu.ucne.compiladorjay.ui.theme.ExitoFondo
import edu.ucne.compiladorjay.ui.theme.ExitoTexto
import edu.ucne.compiladorjay.ui.theme.FondoApp
import edu.ucne.compiladorjay.ui.theme.FondoAppFin
import edu.ucne.compiladorjay.ui.theme.LavandaPastel
import edu.ucne.compiladorjay.ui.theme.LavandaPastelOscuro
import edu.ucne.compiladorjay.ui.theme.MentaPastel
import edu.ucne.compiladorjay.ui.theme.MentaPastelOscuro
import edu.ucne.compiladorjay.ui.theme.SuperficieTarjeta
import edu.ucne.compiladorjay.ui.theme.SuperficieTarjetaAlterna
import edu.ucne.compiladorjay.ui.theme.TextoPrincipal
import edu.ucne.compiladorjay.ui.theme.TextoSecundario
import modelo.Simbolo

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()

        // Codigo de partida: se lee "programa.jay" de los assets solo para
        // precargar el editor con un ejemplo. A partir de ahi, el usuario
        // puede escribir/editar libremente dentro de la app.
        val codigoInicial = try {
            assets.open("programa.jay").bufferedReader().use { it.readText() }
        } catch (e: Exception) {
            "// Escribe aqui tu programa JayLang\n"
        }

        setContent {
            CompiladorJayTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { padding ->
                    PantallaCompilador(
                        modifier = Modifier.padding(padding),
                        codigoInicial = codigoInicial
                    )
                }
            }
        }
    }
}

@Composable
fun PantallaCompilador(modifier: Modifier = Modifier, codigoInicial: String) {
    var codigoFuente by remember { mutableStateOf(codigoInicial) }
    var resultado by remember { mutableStateOf<ResultadoCompilacion?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(FondoApp, FondoAppFin))
            )
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        EncabezadoApp()

        TarjetaEditor(
            codigo = codigoFuente,
            onCodigoChange = { codigoFuente = it },
            onCompilar = { resultado = compilar("programa.jay", codigoFuente) }
        )

        resultado?.let { r ->
            TarjetaEstado(exitoso = r.exitoso, cantidadErrores = r.errores.size)

            if (r.errores.isNotEmpty()) {
                TarjetaErrores(errores = r.errores)
            }

            TarjetaSalidaPrograma(lineas = r.salidaPrograma, exitoso = r.exitoso)

            TarjetaTablaSimbolos(simbolos = r.simbolos, exitoso = r.exitoso)

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun EncabezadoApp() {
    Column {
        Text(
            text = "🪄 Compilador JayLang",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = TextoPrincipal
        )
        Text(
            text = "Escribe tu código y presiona Compilar",
            style = MaterialTheme.typography.bodyMedium,
            color = TextoSecundario
        )
    }
}

@Composable
private fun TarjetaEditor(
    codigo: String,
    onCodigoChange: (String) -> Unit,
    onCompilar: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = SuperficieTarjeta),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            EncabezadoDeSeccion(
                icono = Icons.Filled.Code,
                colorIcono = LavandaPastelOscuro,
                colorFondoIcono = LavandaPastel,
                titulo = "Editor de código (.jay)"
            )

            Spacer(modifier = Modifier.height(10.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 200.dp, max = 260.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(
                    value = codigo,
                    onValueChange = onCodigoChange,
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 13.sp),
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = LavandaPastelOscuro,
                        unfocusedBorderColor = LavandaPastel,
                        cursorColor = LavandaPastelOscuro
                    )
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Button(
                onClick = onCompilar,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = LavandaPastelOscuro,
                    contentColor = Color.White
                )
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Compilar", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun TarjetaEstado(exitoso: Boolean, cantidadErrores: Int) {
    val fondo = if (exitoso) ExitoFondo else ErrorFondo
    val texto = if (exitoso) ExitoTexto else ErrorTexto
    val mensaje = if (exitoso)
        "Programa aceptado, sin errores"
    else
        "Se encontraron $cantidadErrores error(es)"

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = fondo)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (exitoso) Icons.Filled.CheckCircle else Icons.Filled.ErrorOutline,
                contentDescription = null,
                tint = texto
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(text = mensaje, color = texto, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun TarjetaErrores(errores: List<String>) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = SuperficieTarjeta),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            EncabezadoDeSeccion(
                icono = Icons.Filled.ErrorOutline,
                colorIcono = ErrorTexto,
                colorFondoIcono = ErrorFondo,
                titulo = "Errores"
            )
            Spacer(modifier = Modifier.height(10.dp))
            errores.forEach { error ->
                Row(modifier = Modifier.padding(vertical = 4.dp)) {
                    Text(text = "•  ", color = ErrorTexto, fontWeight = FontWeight.Bold)
                    Text(
                        text = error,
                        color = TextoPrincipal,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }
    }
}

@Composable
private fun TarjetaSalidaPrograma(lineas: List<String>, exitoso: Boolean) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = SuperficieTarjeta),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            EncabezadoDeSeccion(
                icono = Icons.Filled.Notes,
                colorIcono = AzulPastelOscuro,
                colorFondoIcono = AzulPastel,
                titulo = "Salida del programa"
            )
            Spacer(modifier = Modifier.height(10.dp))

            if (lineas.isEmpty()) {
                Text(
                    text = if (exitoso)
                        "Este programa no generó salida (no se usó printjay)."
                    else
                        "No se muestra salida: el programa tiene errores y fue rechazado por completo.",
                    color = TextoSecundario,
                    style = MaterialTheme.typography.bodySmall
                )
            } else {
                Column {
                    lineas.forEach { linea ->
                        Text(
                            text = linea,
                            color = TextoPrincipal,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TarjetaTablaSimbolos(simbolos: List<Simbolo>, exitoso: Boolean) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = SuperficieTarjeta),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            EncabezadoDeSeccion(
                icono = Icons.Filled.TableChart,
                colorIcono = MentaPastelOscuro,
                colorFondoIcono = MentaPastel,
                titulo = "Tabla de símbolos"
            )
            Spacer(modifier = Modifier.height(10.dp))

            if (simbolos.isEmpty()) {
                Text(
                    text = if (exitoso)
                        "No hay variables declaradas todavía."
                    else
                        "No se muestra la tabla: el programa tiene errores y fue rechazado por completo.",
                    color = TextoSecundario,
                    style = MaterialTheme.typography.bodySmall
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                ) {
                    FilaTabla(
                        nombre = "Nombre",
                        tipo = "Tipo",
                        constante = "Const.",
                        valor = "Valor",
                        fondo = LavandaPastel,
                        colorTexto = TextoPrincipal,
                        negrita = true
                    )
                    simbolos.forEachIndexed { i, s ->
                        FilaTabla(
                            nombre = s.nombre,
                            tipo = s.tipo.toString(),
                            constante = if (s.esConstante) "Sí" else "No",
                            valor = s.valor?.toString() ?: "—",
                            fondo = if (i % 2 == 0) SuperficieTarjeta else SuperficieTarjetaAlterna,
                            colorTexto = TextoPrincipal,
                            negrita = false
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FilaTabla(
    nombre: String,
    tipo: String,
    constante: String,
    valor: String,
    fondo: Color,
    colorTexto: Color,
    negrita: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(fondo)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Text(
            text = nombre,
            modifier = Modifier.weight(1.6f),
            color = colorTexto,
            fontSize = 13.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = if (negrita) FontWeight.Bold else FontWeight.Normal
        )
        Text(
            text = tipo,
            modifier = Modifier.weight(1.4f),
            color = colorTexto,
            fontSize = 13.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = if (negrita) FontWeight.Bold else FontWeight.Normal
        )
        Text(
            text = constante,
            modifier = Modifier.weight(1f),
            color = colorTexto,
            fontSize = 13.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = if (negrita) FontWeight.Bold else FontWeight.Normal
        )
        Text(
            text = valor,
            modifier = Modifier.weight(1.8f),
            color = colorTexto,
            fontSize = 13.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = if (negrita) FontWeight.Bold else FontWeight.Normal
        )
    }
}

@Composable
private fun EncabezadoDeSeccion(
    icono: androidx.compose.ui.graphics.vector.ImageVector,
    colorIcono: Color,
    colorFondoIcono: Color,
    titulo: String
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .height(32.dp)
                .width(32.dp)
                .background(colorFondoIcono, shape = CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icono,
                contentDescription = null,
                tint = colorIcono,
                modifier = Modifier.height(18.dp).width(18.dp)
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = titulo,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = TextoPrincipal
        )
    }
}