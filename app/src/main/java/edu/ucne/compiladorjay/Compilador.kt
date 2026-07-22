package edu.ucne.compiladorjay

import android.util.Log
import lexico.AnalizadorLexico
import lexico.TipoToken
import sintactico.AnalizadorSintactico
import java.io.File
import java.lang.Float

// ──────────────────────────────────────────────────────────────
// CAPA DE APLICACIÓN — orquesta las capas lexico -> sintactico
// y presenta el resultado por consola.
// ──────────────────────────────────────────────────────────────

fun compilar(
    nombre: String,
    codigo: String
) {
    Log.d("COMPILADOR","\n\n===========================================================")
    Log.d("COMPILADOR", "  PROGRAMA: $nombre")
    Log.d("COMPILADOR", "===========================================================")
    Log.d("COMPILADOR", "CODIGO FUENTE:\n$codigo")

    Log.d("COMPILADOR", "\n--- FASE 1: ANALISIS LEXICO --------------------------------")
    val lexico = AnalizadorLexico(codigo)
    val tokens = lexico.analizar()
    tokens.filter { it.tipo != TipoToken.FIN_ARCHIVO }.forEach { Log.d("COMPILADOR", "  $it") }
    if (lexico.errores.isNotEmpty()) { Log.d("COMPILADOR", "\nERRORES LEXICOS:"); lexico.errores.forEach { Log.d("COMPILADOR", "  !! $it") } }

    Log.d("COMPILADOR", "\n  -> Representacion interna de literales numericos:")
    tokens.filter { it.tipo == TipoToken.NUMERO_ENTERO }.forEach {
        Log.d("COMPILADOR", "     ${it.valor} -> binario (16 bits): ${it.valor.toInt().toString(2).padStart(16, '0')}")
    }
    tokens.filter { it.tipo == TipoToken.NUMERO_REAL }.forEach {
        Log.d("COMPILADOR", "     ${it.valor} -> IEEE-754 (32 bits): ${Float.floatToIntBits(it.valor.toFloat()).toString(2).padStart(32, '0')}")
    }

    Log.d("COMPILADOR", "\n--- FASE 2: SINTACTICO + FASE 3: SEMANTICO ----------------")
    val parser = AnalizadorSintactico(tokens)
    parser.analizar()
    parser.tablaSimbolos.imprimir()

    val todosErrores = lexico.errores + parser.errores
    if (todosErrores.isEmpty()) {
        Log.d("COMPILADOR", "\n  [OK] PROGRAMA ACEPTADO - Sin errores.")
    } else {
        Log.d("COMPILADOR", "\n  [XX] PROGRAMA RECHAZADO - Errores encontrados:")
        todosErrores.forEach { Log.d("COMPILADOR", "    >> $it") }
    }
}

/**
 * Lee un archivo fuente JayLang (.jay) desde disco y lo compila.
 * Cumple el requisito de "leer correctamente archivos fuente" de forma real,
 * ademas de las pruebas embebidas que ya trae el programa.
 */
fun compilarArchivo(ruta: String) {
    val archivo = File(ruta)
    if (!archivo.exists()) {
        Log.d("COMPILADOR", "ERROR: no se encontro el archivo fuente '$ruta'")
        return
    }
    val codigo = archivo.readText()
    compilar(archivo.name, codigo)
}
