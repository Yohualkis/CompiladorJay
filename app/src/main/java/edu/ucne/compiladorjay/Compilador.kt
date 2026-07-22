package edu.ucne.compiladorjay

import android.util.Log
import lexico.AnalizadorLexico
import lexico.TipoToken
import modelo.Simbolo
import sintactico.AnalizadorSintactico
import java.io.File
import java.lang.Float

// ──────────────────────────────────────────────────────────────
// CAPA DE APLICACIÓN — orquesta las capas lexico -> sintactico.
//
// El detalle interno completo (fases, tokens, representacion binaria,
// etc.) se sigue mandando a Logcat con el tag "COMPILADOR" como antes,
// para quien quiera revisarlo con adb logcat.
//
// A la PANTALLA solo le devolvemos lo que de verdad le importa al
// usuario del emulador: la salida real del programa (lo que imprime
// printjay, p.ej. el resultado de una suma) y la tabla de simbolos
// final, ademas de si hubo errores o no.
// ──────────────────────────────────────────────────────────────

data class ResultadoCompilacion(
    val exitoso: Boolean,
    val salidaPrograma: List<String>,
    val simbolos: List<Simbolo>,
    val errores: List<String>
)

fun compilar(
    nombre: String,
    codigo: String
): ResultadoCompilacion {

    fun log(msg: String) = Log.d("COMPILADOR", msg)

    log("===========================================================")
    log("  PROGRAMA: $nombre")
    log("===========================================================")
    log("CODIGO FUENTE:")
    log(codigo)

    log("")
    log("--- FASE 1: ANALISIS LEXICO --------------------------------")
    val lexico = AnalizadorLexico(codigo)
    val tokens = lexico.analizar()
    tokens.filter { it.tipo != TipoToken.FIN_ARCHIVO }.forEach { log("  $it") }
    if (lexico.errores.isNotEmpty()) {
        log("")
        log("ERRORES LEXICOS:")
        lexico.errores.forEach { log("  !! $it") }
    }

    log("")
    log("  -> Representacion interna de literales numericos:")
    tokens.filter { it.tipo == TipoToken.NUMERO_ENTERO }.forEach {
        log("     ${it.valor} -> binario (16 bits): ${it.valor.toInt().toString(2).padStart(16, '0')}")
    }
    tokens.filter { it.tipo == TipoToken.NUMERO_REAL }.forEach {
        log("     ${it.valor} -> IEEE-754 (32 bits): ${Float.floatToIntBits(it.valor.toFloat()).toString(2).padStart(32, '0')}")
    }

    log("")
    log("--- FASE 2: SINTACTICO + FASE 3: SEMANTICO ----------------")

    // La salida real del programa (lo que produce printjay: sumas, restas,
    // concatenaciones, etc.) es justo lo que el analizador sintactico manda
    // por este callback. La guardamos aparte para mostrarla limpia en la UI.
    val salidaPrograma = mutableListOf<String>()
    val parser = AnalizadorSintactico(tokens) { linea ->
        salidaPrograma.add(linea)
        Log.d("COMPILADOR", linea)
    }
    parser.analizar()
    log(parser.tablaSimbolos.imprimir())

    val todosErrores = lexico.errores + parser.errores
    val exitoso = todosErrores.isEmpty()

    // Todo-o-nada: si el programa tiene aunque sea un error (lexico,
    // sintactico o semantico), se considera RECHAZADO por completo. En ese
    // caso no se le muestra al usuario ni la salida que llego a producirse
    // ni la tabla de simbolos parcial, porque esa "salida" no corresponde a
    // un programa valido: mostrarla daria la impresion de que algo se
    // ejecuto correctamente cuando en realidad la compilacion fallo. El
    // detalle interno completo (con la salida parcial y la tabla parcial)
    // se sigue mandando a Logcat arriba, para quien quiera depurar.
    if (exitoso) {
        log("")
        log("  [OK] PROGRAMA ACEPTADO - Sin errores.")
    } else {
        log("")
        log("  [XX] PROGRAMA RECHAZADO - Errores encontrados:")
        todosErrores.forEach { log("    >> $it") }
        log("  (la salida y la tabla de simbolos no se muestran en pantalla porque el programa fue rechazado)")
    }

    return ResultadoCompilacion(
        exitoso = exitoso,
        salidaPrograma = if (exitoso) salidaPrograma else emptyList(),
        simbolos = if (exitoso) parser.tablaSimbolos.listar() else emptyList(),
        errores = todosErrores
    )
}

/**
 * Lee un archivo fuente JayLang (.jay) desde disco y lo compila.
 * Cumple el requisito de "leer correctamente archivos fuente" de forma real,
 * ademas de las pruebas embebidas que ya trae el programa.
 */
fun compilarArchivo(ruta: String): ResultadoCompilacion {
    val archivo = File(ruta)
    if (!archivo.exists()) {
        val msg = "ERROR: no se encontro el archivo fuente '$ruta'"
        Log.d("COMPILADOR", msg)
        return ResultadoCompilacion(
            exitoso = false,
            salidaPrograma = emptyList(),
            simbolos = emptyList(),
            errores = listOf(msg)
        )
    }
    val codigo = archivo.readText()
    return compilar(archivo.name, codigo)
}