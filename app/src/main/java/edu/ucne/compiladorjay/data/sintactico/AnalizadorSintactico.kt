package sintactico

import android.util.Log
import lexico.OPERADORES_RELACIONALES
import lexico.Token
import lexico.TipoToken
import modelo.Simbolo
import modelo.TipoDato
import simbolos.TablaSimbolos

// ──────────────────────────────────────────────────────────────
// CAPA SINTÁCTICA — FASE 2 (sintáctico) + FASE 3 (semántico embebido)
// ──────────────────────────────────────────────────────────────
class AnalizadorSintactico(
    private val tokens: List<Token>,
    // Callback de salida: por defecto manda a Logcat, pero quien construya
    // el analizador puede pasar otro (p.ej. uno que acumule el texto en un
    // StringBuilder para mostrarlo en pantalla).
    private val log: (String) -> Unit = { Log.d("COMPILADOR", it) }
) {
    private var pos = 0
    val errores = mutableListOf<String>()
    val tablaSimbolos = TablaSimbolos()

    // Limite de seguridad para evitar que un whilejay/forjay con una condicion
    // mal escrita (que nunca se vuelva falsa) cuelgue el programa para siempre.
    private val LIMITE_ITERACIONES = 100_000

    // Limite de seguridad para llamadas a funciones (evita que una recursion
    // sin caso base cuelgue el programa para siempre).
    private val LIMITE_PROFUNDIDAD_LLAMADAS = 500

    // Controla si las declaraciones/sentencias que se estan parseando en este
    // momento deben producir efectos visibles de verdad (imprimir con printjay,
    // actualizar valores de variables) o no. Se pone en "false" temporalmente
    // cuando se recorre una rama de ifjay que NO se tomo, o el cuerpo de un
    // whilejay/forjay que ya no debe volver a correr, para poder seguir
    // parseando esos tokens (y seguir reportando sus errores semanticos reales)
    // sin que ademas se comporten como si hubieran corrido.
    private var ejecutando = true

    // ── Soporte de breakjay ────────────────────────────────────
    // profundidadCiclo cuenta cuantos whilejay/forjay estan activos en la
    // rama de ejecucion actual (se resetea a 0 al entrar a una funcion, ya
    // que un breakjay solo es valido si esta dentro de un ciclo de la MISMA
    // funcion, no heredado del contexto de quien la llamo).
    private var profundidadCiclo = 0

    // Cuando un breakjay real se ejecuta, se activa esta bandera. Cada nivel
    // de parsearBloque() dejar de parsear/ejecutar mas sentencias en cuanto
    // la ve activa (y salta el resto de tokens del bloque sin efectos), lo
    // que hace que la bandera "burbujee" hacia arriba hasta el whilejay o
    // forjay que la debe consumir y detenerse.
    private var breakSolicitado = false

    // ── Soporte de funjay / returnjay ──────────────────────────
    // profundidadFuncion cuenta cuantos cuerpos de funcion estan activos
    // ahora mismo (para poder rechazar un returnjay que aparezca fuera de
    // cualquier funcion).
    private var profundidadFuncion = 0
    private var profundidadLlamadas = 0

    // Igual que breakSolicitado, pero para returnjay: al activarse, corta la
    // ejecucion de todos los bloques anidados hasta llegar de vuelta al
    // punto donde se invoco la funcion.
    private var retornoSolicitado = false
    private var valorRetorno: Any? = null
    private var tipoRetorno: TipoDato = TipoDato.NULLJAY

    // Definicion de una funcion: nombre, nombres de sus parametros (sin tipo
    // declarado; toman el tipo real del argumento en cada llamada) y la
    // posicion del token '{' donde arranca su cuerpo, para poder "saltar"
    // ahi cada vez que se invoca de verdad.
    private data class FuncionDef(val nombre: String, val parametros: List<String>, val posCuerpo: Int)
    private val funciones = mutableMapOf<String, FuncionDef>()

    private fun actual() = tokens[pos]
    private fun siguiente() = tokens[if (pos + 1 < tokens.size) pos + 1 else tokens.size - 1]
    private fun avanzar() { if (pos < tokens.size - 1) pos++ }

    private fun consumir(tipo: TipoToken, esperado: String = ""): Token? {
        val t = actual()
        return if (t.tipo == tipo) { avanzar(); t }
        else {
            val msg = if (esperado.isNotEmpty()) esperado else tipo.toString()
            errores.add("ERROR SINTACTICO [linea ${t.linea}, columna ${t.columna}]: se esperaba $msg pero se encontro '${t.valor}'")
            null
        }
    }

    private fun consumirReservada(palabra: String): Token? {
        val t = actual()
        return if (t.tipo == TipoToken.RESERVADA && t.valor == palabra) { avanzar(); t }
        else { errores.add("ERROR SINTACTICO [linea ${t.linea}, columna ${t.columna}]: se esperaba '$palabra' pero se encontro '${t.valor}'"); null }
    }

    // Un valor de condicion cuenta como verdadero solo si es literalmente el
    // booleano true. Cualquier otra cosa (false, null por error previo, etc.)
    // se trata como falso.
    private fun esVerdadero(valor: Any?): Boolean = valor == true

    fun analizar() {
        tablaSimbolos.entrarAmbito()
        while (actual().tipo != TipoToken.FIN_ARCHIVO) parsearDeclaracion()
        // No cerramos el ambito global aqui: se deja abierto a proposito para que
        // Compilador.kt pueda imprimir la tabla de simbolos con las variables del
        // programa despues de terminar el analisis.
    }

    private fun parsearDeclaracion() {
        val t = actual()
        when {
            t.tipo == TipoToken.RESERVADA && t.valor == "varjay"    -> parsearVar(false)
            t.tipo == TipoToken.RESERVADA && t.valor == "constjay"  -> parsearVar(true)
            t.tipo == TipoToken.RESERVADA && t.valor == "ifjay"     -> parsearIf()
            t.tipo == TipoToken.RESERVADA && t.valor == "whilejay"  -> parsearWhile()
            t.tipo == TipoToken.RESERVADA && t.valor == "forjay"    -> parsearFor()
            t.tipo == TipoToken.RESERVADA && t.valor == "funjay"    -> parsearFun()
            t.tipo == TipoToken.RESERVADA && t.valor == "printjay"  -> parsearPrint()
            t.tipo == TipoToken.RESERVADA && t.valor == "breakjay"  -> parsearBreak()
            t.tipo == TipoToken.RESERVADA && t.valor == "returnjay" -> parsearReturn()
            t.tipo == TipoToken.IDENTIFICADOR && siguiente().tipo == TipoToken.PARENTESIS_A -> parsearLlamadaComoSentencia()
            t.tipo == TipoToken.IDENTIFICADOR -> parsearAsignacion()
            t.tipo == TipoToken.LLAVE_A       -> parsearBloque()
            else -> { errores.add("ERROR SINTACTICO [linea ${t.linea}, columna ${t.columna}]: declaracion inesperada '${t.valor}'"); avanzar() }
        }
    }

    // varjay | constjay  tipo  id := expresion ;
    private fun parsearVar(esConst: Boolean) {
        val lineaDecl = actual().linea
        avanzar()
        val tipoTok = actual()
        val tipoDato = when (tipoTok.valor) {
            "intjay"    -> TipoDato.INTJAY
            "floatjay"  -> TipoDato.FLOATJAY
            "stringjay" -> TipoDato.STRINGJAY
            else -> { errores.add("ERROR SINTACTICO [linea ${tipoTok.linea}, columna ${tipoTok.columna}]: tipo desconocido '${tipoTok.valor}'"); TipoDato.DESCONOCIDO }
        }
        avanzar()
        val idTok = consumir(TipoToken.IDENTIFICADOR, "identificador") ?: return
        consumir(TipoToken.ASIGNACION, ":=") ?: return
        val (tipoExpr, valorExpr) = parsearExpresion()
        consumir(TipoToken.PUNTO_COMA, ";") ?: return
        var valorFinal = valorExpr
        if (tipoDato != TipoDato.DESCONOCIDO && tipoExpr != TipoDato.DESCONOCIDO && tipoExpr != TipoDato.NULLJAY && tipoDato != tipoExpr) {
            errores.add("ERROR SEMANTICO [linea $lineaDecl, columna ${idTok.columna}]: no se puede asignar un valor de tipo $tipoExpr a la variable '${idTok.valor}' declarada como $tipoDato")
            valorFinal = null
        }
        val ok = tablaSimbolos.declarar(Simbolo(idTok.valor, tipoDato, valorFinal, esConst, lineaDecl))
        if (!ok) errores.add("ERROR SEMANTICO [linea $lineaDecl, columna ${idTok.columna}]: '${idTok.valor}' ya fue declarado en este ambito")
    }

    private fun parsearAsignacion() {
        val idTok = consumir(TipoToken.IDENTIFICADOR, "identificador") ?: return
        val simb = tablaSimbolos.buscar(idTok.valor)
        if (simb == null) errores.add("ERROR SEMANTICO [linea ${idTok.linea}, columna ${idTok.columna}]: '${idTok.valor}' no fue declarado")
        else if (simb.esConstante) errores.add("ERROR SEMANTICO [linea ${idTok.linea}, columna ${idTok.columna}]: '${idTok.valor}' es constante y no puede reasignarse")
        consumir(TipoToken.ASIGNACION, ":=") ?: return
        val (tipoExpr, valorExpr) = parsearExpresion()
        consumir(TipoToken.PUNTO_COMA, ";") ?: return
        if (simb != null && !simb.esConstante) {
            if (simb.tipo != TipoDato.DESCONOCIDO && tipoExpr != TipoDato.DESCONOCIDO && tipoExpr != TipoDato.NULLJAY && simb.tipo != tipoExpr) {
                errores.add("ERROR SEMANTICO [linea ${idTok.linea}, columna ${idTok.columna}]: no se puede asignar un valor de tipo $tipoExpr a '${idTok.valor}' declarada como ${simb.tipo}")
            } else if (ejecutando) {
                tablaSimbolos.actualizar(idTok.valor, valorExpr)
            }
        }
    }

    // ifjay ( condicion ) { bloque } [ elsejay { bloque } ]
    // Ambas ramas se parsean siempre (para reportar sus errores reales), pero
    // solo la rama que corresponde al valor real de la condicion se ejecuta
    // con efectos visibles (prints, asignaciones). La otra se parsea con
    // "ejecutando = false".
    private fun parsearIf() {
        consumirReservada("ifjay")
        consumir(TipoToken.PARENTESIS_A, "(")
        val condTok = actual()
        val (tipoCond, valorCond) = parsearExpresion()
        if (tipoCond != TipoDato.BOOLEAN && tipoCond != TipoDato.DESCONOCIDO)
            errores.add("ERROR SEMANTICO [linea ${condTok.linea}, columna ${condTok.columna}]: la condicion de ifjay debe ser booleana, se recibio $tipoCond")
        consumir(TipoToken.PARENTESIS_C, ")")

        val esVerdadera = esVerdadero(valorCond)

        if (esVerdadera) {
            parsearBloque()
        } else {
            val previo = ejecutando
            ejecutando = false
            parsearBloque()
            ejecutando = previo
        }

        if (actual().tipo == TipoToken.RESERVADA && actual().valor == "elsejay") {
            avanzar()
            if (esVerdadera) {
                val previo = ejecutando
                ejecutando = false
                parsearBloque()
                ejecutando = previo
            } else {
                parsearBloque()
            }
        }
    }

    // whilejay ( condicion ) { bloque }
    // Tecnica usada para iterar de verdad sin tener un AST: se guarda la
    // posicion (indice de token) donde empieza la condicion, y cada vez que
    // hace falta volver a evaluarla, se "rebobina" pos hasta ahi y se vuelve a
    // parsear. Como parsear una expresion sin efectos secundarios es
    // determinista (misma lista de tokens, mismos valores en la tabla de
    // simbolos si nadie los cambio), esto es seguro y no duplica tokens.
    private fun parsearWhile() {
        consumirReservada("whilejay")
        consumir(TipoToken.PARENTESIS_A, "(")
        val posCondicion = pos
        var iteraciones = 0

        profundidadCiclo++
        while (true) {
            pos = posCondicion
            val condTok = actual()
            val (tipoCond, valorCond) = parsearExpresion()
            if (tipoCond != TipoDato.BOOLEAN && tipoCond != TipoDato.DESCONOCIDO)
                errores.add("ERROR SEMANTICO [linea ${condTok.linea}, columna ${condTok.columna}]: la condicion de whilejay debe ser booleana, se recibio $tipoCond")
            consumir(TipoToken.PARENTESIS_C, ")")
            val posCuerpo = pos

            if (esVerdadero(valorCond) && iteraciones < LIMITE_ITERACIONES) {
                pos = posCuerpo
                parsearBloque()
                iteraciones++
                // returnjay tiene prioridad: si la funcion contenedora pidio
                // retornar, este ciclo se detiene sin consumir la bandera
                // (debe seguir subiendo hasta la llamada de funcion).
                if (retornoSolicitado) break
                // breakjay real: si el cuerpo pidio salir del ciclo, se
                // detiene aqui mismo sin volver a evaluar la condicion. La
                // bandera SI se consume aqui: un break solo afecta al ciclo
                // mas cercano que lo contiene.
                if (breakSolicitado) { breakSolicitado = false; break }
            } else {
                if (iteraciones >= LIMITE_ITERACIONES)
                    errores.add("ERROR SEMANTICO [linea ${condTok.linea}, columna ${condTok.columna}]: whilejay supero el limite de $LIMITE_ITERACIONES iteraciones (posible ciclo infinito)")
                pos = posCuerpo
                val previo = ejecutando
                ejecutando = false
                parsearBloque()
                ejecutando = previo
                break
            }
        }
        profundidadCiclo--
    }

    // forjay ( inicializacion ; condicion ; incremento ) { bloque }
    // Misma tecnica de rebobinado de "pos" que whilejay, adaptada a las 3
    // clausulas del for: la inicializacion se ejecuta una sola vez, la
    // condicion y el incremento se re-parsean en cada vuelta.
    private fun parsearFor() {
        consumirReservada("forjay")
        consumir(TipoToken.PARENTESIS_A, "(")
        tablaSimbolos.entrarAmbito()

        if (actual().tipo == TipoToken.RESERVADA && actual().valor == "varjay") {
            parsearVar(false)
        } else if (actual().tipo == TipoToken.IDENTIFICADOR) {
            parsearAsignacion()
        } else {
            errores.add("ERROR SINTACTICO [linea ${actual().linea}, columna ${actual().columna}]: se esperaba inicializacion del for")
        }

        val posCondicion = pos
        var iteraciones = 0

        profundidadCiclo++
        while (true) {
            pos = posCondicion
            val condTok = actual()
            val (tipoCond, valorCond) = parsearExpresion()
            if (tipoCond != TipoDato.BOOLEAN && tipoCond != TipoDato.DESCONOCIDO)
                errores.add("ERROR SEMANTICO [linea ${condTok.linea}, columna ${condTok.columna}]: la condicion de forjay debe ser booleana, se recibio $tipoCond")
            consumir(TipoToken.PUNTO_COMA, ";")
            val posIncremento = pos

            // Primera pasada por el incremento: solo para saber donde termina
            // (llegar al ")"), sin aplicarlo todavia. Se aplica de verdad
            // despues de correr el cuerpo, mas abajo.
            val previoIncrementoDry = ejecutando
            ejecutando = false
            parsearAsignacionSinPuntoComa()
            ejecutando = previoIncrementoDry

            consumir(TipoToken.PARENTESIS_C, ")")
            val posCuerpo = pos

            if (esVerdadero(valorCond) && iteraciones < LIMITE_ITERACIONES) {
                pos = posCuerpo
                parsearBloque()
                if (retornoSolicitado) break
                if (breakSolicitado) { breakSolicitado = false; break }
                // Ahora si se aplica el incremento de verdad para la siguiente vuelta.
                pos = posIncremento
                parsearAsignacionSinPuntoComa()
                iteraciones++
            } else {
                if (iteraciones >= LIMITE_ITERACIONES)
                    errores.add("ERROR SEMANTICO [linea ${condTok.linea}, columna ${condTok.columna}]: forjay supero el limite de $LIMITE_ITERACIONES iteraciones (posible ciclo infinito)")
                pos = posCuerpo
                val previo = ejecutando
                ejecutando = false
                parsearBloque()
                ejecutando = previo
                break
            }
        }
        profundidadCiclo--

        tablaSimbolos.salirAmbito()
    }

    // Variante de asignacion usada en el encabezado del for: no consume ';'
    private fun parsearAsignacionSinPuntoComa() {
        val idTok = consumir(TipoToken.IDENTIFICADOR, "identificador") ?: return
        val simb = tablaSimbolos.buscar(idTok.valor)
        if (simb == null) errores.add("ERROR SEMANTICO [linea ${idTok.linea}, columna ${idTok.columna}]: '${idTok.valor}' no fue declarado")
        else if (simb.esConstante) errores.add("ERROR SEMANTICO [linea ${idTok.linea}, columna ${idTok.columna}]: '${idTok.valor}' es constante y no puede reasignarse")
        consumir(TipoToken.ASIGNACION, ":=") ?: return
        val (_, valor) = parsearExpresion()
        if (simb != null && !simb.esConstante && ejecutando) tablaSimbolos.actualizar(idTok.valor, valor)
    }

    // breakjay ;
    // Solo es valido dentro de un whilejay/forjay. Si de verdad se esta
    // ejecutando (no en una rama muerta), activa la bandera que hace que los
    // bloques que lo contienen dejen de parsear/ejecutar mas sentencias y
    // salten directo hasta el ciclo que lo debe detener.
    private fun parsearBreak() {
        val t = actual()
        consumirReservada("breakjay")
        consumir(TipoToken.PUNTO_COMA, ";")
        if (profundidadCiclo == 0) {
            errores.add("ERROR SEMANTICO [linea ${t.linea}, columna ${t.columna}]: 'breakjay' usado fuera de un ciclo (whilejay/forjay)")
        } else if (ejecutando) {
            breakSolicitado = true
        }
    }

    // returnjay [ expresion ] ;
    // Solo es valido dentro de una funcion. Guarda el valor/tipo a devolver y
    // activa la bandera que corta la ejecucion del resto del cuerpo (y de
    // cualquier ciclo que lo contenga) hasta volver al punto de la llamada.
    private fun parsearReturn() {
        val t = actual()
        consumirReservada("returnjay")
        var tipo: TipoDato = TipoDato.NULLJAY
        var valor: Any? = null
        if (actual().tipo != TipoToken.PUNTO_COMA) {
            val (tExpr, vExpr) = parsearExpresion()
            tipo = tExpr
            valor = vExpr
        }
        consumir(TipoToken.PUNTO_COMA, ";")
        if (profundidadFuncion == 0) {
            errores.add("ERROR SEMANTICO [linea ${t.linea}, columna ${t.columna}]: 'returnjay' usado fuera de una funcion")
        } else if (ejecutando) {
            tipoRetorno = tipo
            valorRetorno = valor
            retornoSolicitado = true
        }
    }

    // funjay nombre ( param1, param2, ... ) { bloque }
    // Los parametros no llevan tipo declarado: toman el tipo real del
    // argumento con el que se llame la funcion en cada invocacion (igual de
    // dinamico que como ya se comportaban los literales del lenguaje). Solo
    // se REGISTRA donde empieza el cuerpo; no se ejecuta aqui. Para seguir
    // reportando errores reales dentro del cuerpo aunque la funcion nunca
    // llegue a invocarse, se recorre una vez de forma "muerta"
    // (ejecutando = false) justo despues de declararla.
    private fun parsearFun() {
        consumirReservada("funjay")
        val nomTok = consumir(TipoToken.IDENTIFICADOR, "nombre de funcion") ?: return
        consumir(TipoToken.PARENTESIS_A, "(")
        val parametros = mutableListOf<String>()
        if (actual().tipo != TipoToken.PARENTESIS_C) {
            while (true) {
                val p = consumir(TipoToken.IDENTIFICADOR, "nombre de parametro")
                if (p != null) parametros.add(p.valor)
                if (actual().tipo == TipoToken.COMA) avanzar() else break
            }
        }
        consumir(TipoToken.PARENTESIS_C, ")")
        val posCuerpo = pos // posicion de la '{' que abre el cuerpo de la funcion

        if (funciones.containsKey(nomTok.valor)) {
            errores.add("ERROR SEMANTICO [linea ${nomTok.linea}, columna ${nomTok.columna}]: la funcion '${nomTok.valor}' ya fue declarada")
        } else {
            funciones[nomTok.valor] = FuncionDef(nomTok.valor, parametros, posCuerpo)
        }

        val previoEjecutando = ejecutando
        val previoProfundidadCiclo = profundidadCiclo
        ejecutando = false
        profundidadCiclo = 0
        profundidadFuncion++
        tablaSimbolos.entrarAmbito()
        for (p in parametros) tablaSimbolos.declarar(Simbolo(p, TipoDato.DESCONOCIDO, null, false, nomTok.linea))
        parsearBloque()
        tablaSimbolos.salirAmbito()
        profundidadFuncion--
        profundidadCiclo = previoProfundidadCiclo
        ejecutando = previoEjecutando
        retornoSolicitado = false // el "return" de esta pasada muerta no debe filtrarse hacia afuera
    }

    // Llamada a funcion usada como sentencia completa: nombre(args...) ;
    private fun parsearLlamadaComoSentencia() {
        val nombreTok = actual()
        avanzar()
        parsearLlamada(nombreTok)
        consumir(TipoToken.PUNTO_COMA, ";")
    }

    // Llamada a funcion usada dentro de una expresion: nombre(args...)
    // Se re-usa parsearBloque() sobre el cuerpo ya registrado en `funciones`,
    // "rebobinando" pos hasta ahi (misma tecnica que whilejay/forjay), con
    // cada parametro ligado a su argumento en un ambito nuevo. Al terminar,
    // se restaura pos al punto justo despues de los parentesis de la llamada
    // para que el resto del programa se siga parseando con normalidad.
    private fun parsearLlamada(nombreTok: Token): Pair<TipoDato, Any?> {
        consumir(TipoToken.PARENTESIS_A, "(")
        val argumentos = mutableListOf<Pair<TipoDato, Any?>>()
        if (actual().tipo != TipoToken.PARENTESIS_C) {
            while (true) {
                argumentos.add(parsearExpresion())
                if (actual().tipo == TipoToken.COMA) avanzar() else break
            }
        }
        consumir(TipoToken.PARENTESIS_C, ")")

        val funcion = funciones[nombreTok.valor]
        if (funcion == null) {
            errores.add("ERROR SEMANTICO [linea ${nombreTok.linea}, columna ${nombreTok.columna}]: la funcion '${nombreTok.valor}' no fue declarada")
            return Pair(TipoDato.DESCONOCIDO, null)
        }
        if (argumentos.size != funcion.parametros.size) {
            errores.add("ERROR SEMANTICO [linea ${nombreTok.linea}, columna ${nombreTok.columna}]: '${nombreTok.valor}' esperaba ${funcion.parametros.size} argumento(s) pero recibio ${argumentos.size}")
            return Pair(TipoDato.DESCONOCIDO, null)
        }

        // Si esta llamada esta dentro de una rama que no se debe ejecutar de
        // verdad (rama muerta de ifjay, cuerpo de ciclo que ya no vuelve a
        // correr, etc.), no se invoca de verdad: se devuelve un valor
        // desconocido sin efectos, igual que cualquier otra sentencia en una
        // rama muerta.
        if (!ejecutando) return Pair(TipoDato.DESCONOCIDO, null)

        if (profundidadLlamadas >= LIMITE_PROFUNDIDAD_LLAMADAS) {
            errores.add("ERROR SEMANTICO [linea ${nombreTok.linea}, columna ${nombreTok.columna}]: '${nombreTok.valor}' supero el limite de profundidad de llamadas (posible recursion infinita)")
            return Pair(TipoDato.DESCONOCIDO, null)
        }

        val posRetornoLlamada = pos
        tablaSimbolos.entrarAmbito()
        funcion.parametros.forEachIndexed { i, nombreParam ->
            val (tipoArg, valorArg) = argumentos[i]
            tablaSimbolos.declarar(Simbolo(nombreParam, tipoArg, valorArg, false, nombreTok.linea))
        }

        // Se guarda el estado de retorno/ciclo actual (por si esta llamada es
        // recursiva o esta anidada dentro de otra llamada) para restaurarlo
        // despues, y se arranca "fresco" para el cuerpo de esta invocacion.
        val previoRetornoSolicitado = retornoSolicitado
        val previoValorRetorno = valorRetorno
        val previoTipoRetorno = tipoRetorno
        val previoProfundidadCiclo = profundidadCiclo
        retornoSolicitado = false
        profundidadCiclo = 0

        pos = funcion.posCuerpo
        profundidadLlamadas++
        profundidadFuncion++
        parsearBloque()
        profundidadFuncion--
        profundidadLlamadas--

        val resultado: Pair<TipoDato, Any?> =
            if (retornoSolicitado) Pair(tipoRetorno, valorRetorno) else Pair(TipoDato.NULLJAY, null)

        retornoSolicitado = previoRetornoSolicitado
        valorRetorno = previoValorRetorno
        tipoRetorno = previoTipoRetorno
        profundidadCiclo = previoProfundidadCiclo

        tablaSimbolos.salirAmbito()
        pos = posRetornoLlamada
        return resultado
    }

    private fun parsearPrint() {
        consumirReservada("printjay")
        consumir(TipoToken.PARENTESIS_A, "(")
        val (_, valor) = parsearExpresion()
        consumir(TipoToken.PARENTESIS_C, ")")
        consumir(TipoToken.PUNTO_COMA, ";")
        if (ejecutando) log(">> ${valor ?: "null"}")
    }

    // Un bloque deja de parsear/ejecutar mas sentencias en cuanto se activa
    // breakSolicitado o retornoSolicitado (ademas de al llegar a su '}'
    // natural). En ese caso, los tokens que le faltaban por recorrer dentro
    // de ESTE bloque se saltan tal cual (respetando llaves anidadas) sin
    // volver a parsearlos, para no ejecutar nada mas alla del break/return
    // pero seguir dejando a "pos" en un estado correcto para lo que sigue.
    private fun parsearBloque() {
        consumir(TipoToken.LLAVE_A, "{") ?: return
        tablaSimbolos.entrarAmbito()
        while (actual().tipo != TipoToken.LLAVE_C && actual().tipo != TipoToken.FIN_ARCHIVO &&
            !breakSolicitado && !retornoSolicitado
        ) {
            parsearDeclaracion()
        }
        if (breakSolicitado || retornoSolicitado) saltarHastaCierreDeBloque()
        consumir(TipoToken.LLAVE_C, "}")
        tablaSimbolos.salirAmbito()
    }

    // Avanza tokens sin ejecutar nada hasta dejar "pos" justo en la '}' que
    // cierra el bloque actual (sin consumirla; eso lo hace el llamador),
    // respetando cualquier '{'/'}' anidada que aparezca en el camino.
    private fun saltarHastaCierreDeBloque() {
        var profundidad = 0
        while (actual().tipo != TipoToken.FIN_ARCHIVO) {
            when (actual().tipo) {
                TipoToken.LLAVE_A -> { profundidad++; avanzar() }
                TipoToken.LLAVE_C -> {
                    if (profundidad == 0) return
                    profundidad--; avanzar()
                }
                else -> avanzar()
            }
        }
    }

    // ────────────────────────────────────────────────────────────
    // Jerarquia de expresiones, de menor a mayor precedencia:
    //   expresion   := expresionOr
    //   expresionOr := expresionAnd ( "orjay"  expresionAnd )*
    //   expresionAnd:= relacional   ( "andjay" relacional   )*
    //   relacional  := suma ( ("==" | "!=" | "<" | ">" | "<=" | ">=") suma )*
    //   suma        := termino ( ("+" | "-") termino )*
    //   termino     := unario  ( ("*" | "/" | "%") unario )*
    //   unario      := ("-" | "notjay") unario | primario
    //   primario    := NUMERO | CADENA | truejay | falsejay | nulljay
    //                | identificador | identificador "(" args ")"
    //                | "(" expresion ")"
    // Ahora cada nivel calcula tanto el TIPO como el VALOR real de la
    // expresion (incluyendo booleanos reales en comparaciones, and/or/not),
    // para que ifjay/whilejay/forjay puedan decidir de verdad que rama tomar.
    // ────────────────────────────────────────────────────────────

    private fun parsearExpresion(): Pair<TipoDato, Any?> = parsearOr()

    private fun parsearOr(): Pair<TipoDato, Any?> {
        var (tipoIzq, valIzq) = parsearAnd()
        while (actual().tipo == TipoToken.RESERVADA && actual().valor == "orjay") {
            val opTok = actual(); avanzar()
            val (tipoDer, valDer) = parsearAnd()
            if (tipoIzq != TipoDato.BOOLEAN || tipoDer != TipoDato.BOOLEAN)
                errores.add("ERROR SEMANTICO [linea ${opTok.linea}, columna ${opTok.columna}]: 'orjay' requiere operandos booleanos, se recibio $tipoIzq y $tipoDer")
            valIzq = if (valIzq is Boolean && valDer is Boolean) (valIzq || valDer) else null
            tipoIzq = TipoDato.BOOLEAN
        }
        return Pair(tipoIzq, valIzq)
    }

    private fun parsearAnd(): Pair<TipoDato, Any?> {
        var (tipoIzq, valIzq) = parsearRelacional()
        while (actual().tipo == TipoToken.RESERVADA && actual().valor == "andjay") {
            val opTok = actual(); avanzar()
            val (tipoDer, valDer) = parsearRelacional()
            if (tipoIzq != TipoDato.BOOLEAN || tipoDer != TipoDato.BOOLEAN)
                errores.add("ERROR SEMANTICO [linea ${opTok.linea}, columna ${opTok.columna}]: 'andjay' requiere operandos booleanos, se recibio $tipoIzq y $tipoDer")
            valIzq = if (valIzq is Boolean && valDer is Boolean) (valIzq && valDer) else null
            tipoIzq = TipoDato.BOOLEAN
        }
        return Pair(tipoIzq, valIzq)
    }

    private fun parsearRelacional(): Pair<TipoDato, Any?> {
        var (tipoIzq, valIzq) = parsearSuma()
        while (actual().tipo == TipoToken.OPERADOR && actual().valor in OPERADORES_RELACIONALES) {
            val op = actual(); avanzar()
            val (tipoDer, valDer) = parsearSuma()
            val hayNull = tipoIzq == TipoDato.NULLJAY || tipoDer == TipoDato.NULLJAY
            if (!hayNull && tipoIzq != tipoDer && tipoIzq != TipoDato.DESCONOCIDO && tipoDer != TipoDato.DESCONOCIDO)
                errores.add("ERROR SEMANTICO [linea ${op.linea}, columna ${op.columna}]: operacion '${op.valor}' entre tipos incompatibles $tipoIzq y $tipoDer")
            valIzq = evaluarRelacional(op.valor, valIzq, valDer)
            tipoIzq = TipoDato.BOOLEAN
        }
        return Pair(tipoIzq, valIzq)
    }

    private fun parsearSuma(): Pair<TipoDato, Any?> {
        var (tipoIzq, valIzq) = parsearTermino()
        while (actual().tipo == TipoToken.OPERADOR && actual().valor in listOf("+", "-")) {
            val op = actual(); avanzar()
            val (tipoDer, valDer) = parsearTermino()
            // Concatenacion: si el operador es "+" y AL MENOS uno de los dos lados
            // es stringjay, se permite mezclar con cualquier otro tipo (el otro
            // lado se convierte automaticamente a texto). No es un error de tipos.
            val esConcatenacion = op.valor == "+" && (tipoIzq == TipoDato.STRINGJAY || tipoDer == TipoDato.STRINGJAY)
            val hayNull = tipoIzq == TipoDato.NULLJAY || tipoDer == TipoDato.NULLJAY
            if (!esConcatenacion && !hayNull && tipoIzq != tipoDer && tipoIzq != TipoDato.DESCONOCIDO && tipoDer != TipoDato.DESCONOCIDO)
                errores.add("ERROR SEMANTICO [linea ${op.linea}, columna ${op.columna}]: operacion '${op.valor}' entre tipos incompatibles $tipoIzq y $tipoDer")
            valIzq = evaluarBinaria(op.valor, valIzq, valDer)
            if (esConcatenacion) tipoIzq = TipoDato.STRINGJAY
        }
        return Pair(tipoIzq, valIzq)
    }

    private fun parsearTermino(): Pair<TipoDato, Any?> {
        var (tipoIzq, valIzq) = parsearUnario()
        while (actual().tipo == TipoToken.OPERADOR && actual().valor in listOf("*", "/", "%")) {
            val op = actual(); avanzar()
            val (tipoDer, valDer) = parsearUnario()
            val hayNull = tipoIzq == TipoDato.NULLJAY || tipoDer == TipoDato.NULLJAY
            if (!hayNull && tipoIzq != tipoDer && tipoIzq != TipoDato.DESCONOCIDO && tipoDer != TipoDato.DESCONOCIDO)
                errores.add("ERROR SEMANTICO [linea ${op.linea}, columna ${op.columna}]: operacion '${op.valor}' entre tipos incompatibles $tipoIzq y $tipoDer")
            valIzq = evaluarBinaria(op.valor, valIzq, valDer)
        }
        return Pair(tipoIzq, valIzq)
    }

    // Mini-evaluador de operaciones aritmeticas en tiempo de "compilacion/ejecucion".
    private fun evaluarBinaria(op: String, izq: Any?, der: Any?): Any? {
        if (izq == null || der == null) return null
        return when {
            izq is Int && der is Int -> when (op) {
                "+" -> izq + der
                "-" -> izq - der
                "*" -> izq * der
                "/" -> if (der != 0) izq / der else null
                "%" -> if (der != 0) izq % der else null
                else -> null
            }
            izq is Double && der is Double -> when (op) {
                "+" -> izq + der
                "-" -> izq - der
                "*" -> izq * der
                "/" -> izq / der
                "%" -> izq % der
                else -> null
            }
            // Concatenacion: si el operador es "+" y al menos un lado ya es String,
            // el otro se convierte a texto con toString() (funciona con Int,
            // Double, Boolean, o String de nuevo) y se concatenan.
            op == "+" && (izq is String || der is String) -> "${izq}${der}"
            else -> null
        }
    }

    // Evaluador de comparaciones relacionales, para poder saber de verdad si
    // una condicion de ifjay/whilejay/forjay es verdadera o falsa.
    private fun evaluarRelacional(op: String, izq: Any?, der: Any?): Any? {
        if (izq == null || der == null) {
            // nulljay es un valor real y comparable: "==" / "!=" contra null
            // se resuelven de verdad (true si ambos lados son null). El resto
            // de operadores relacionales no tiene sentido contra null.
            return when (op) {
                "==" -> izq == der
                "!=" -> izq != der
                else -> null
            }
        }
        return when {
            izq is Int && der is Int -> when (op) {
                "==" -> izq == der; "!=" -> izq != der
                "<"  -> izq < der;  ">"  -> izq > der
                "<=" -> izq <= der; ">=" -> izq >= der
                else -> null
            }
            izq is Double && der is Double -> when (op) {
                "==" -> izq == der; "!=" -> izq != der
                "<"  -> izq < der;  ">"  -> izq > der
                "<=" -> izq <= der; ">=" -> izq >= der
                else -> null
            }
            izq is String && der is String -> when (op) {
                "==" -> izq == der; "!=" -> izq != der
                else -> null
            }
            izq is Boolean && der is Boolean -> when (op) {
                "==" -> izq == der; "!=" -> izq != der
                else -> null
            }
            else -> null
        }
    }

    // Operadores unarios: negacion aritmetica "-" y negacion logica "notjay"
    private fun parsearUnario(): Pair<TipoDato, Any?> {
        val t = actual()
        if (t.tipo == TipoToken.OPERADOR && t.valor == "-") {
            avanzar()
            val (tipo, valor) = parsearUnario()
            if (tipo != TipoDato.INTJAY && tipo != TipoDato.FLOATJAY && tipo != TipoDato.DESCONOCIDO)
                errores.add("ERROR SEMANTICO [linea ${t.linea}, columna ${t.columna}]: el operador unario '-' requiere un tipo numerico, se recibio $tipo")
            val nuevoValor = when (valor) { is Int -> -valor; is Double -> -valor; else -> null }
            return Pair(tipo, nuevoValor)
        }
        if (t.tipo == TipoToken.RESERVADA && t.valor == "notjay") {
            avanzar()
            val (tipo, valor) = parsearUnario()
            if (tipo != TipoDato.BOOLEAN && tipo != TipoDato.DESCONOCIDO)
                errores.add("ERROR SEMANTICO [linea ${t.linea}, columna ${t.columna}]: 'notjay' requiere un operando booleano, se recibio $tipo")
            val nuevoValor = if (valor is Boolean) !valor else null
            return Pair(TipoDato.BOOLEAN, nuevoValor)
        }
        return parsearPrimario()
    }

    private fun parsearPrimario(): Pair<TipoDato, Any?> {
        val t = actual()
        return when {
            t.tipo == TipoToken.NUMERO_ENTERO -> { avanzar(); Pair(TipoDato.INTJAY, t.valor.toIntOrNull()) }
            t.tipo == TipoToken.NUMERO_REAL   -> { avanzar(); Pair(TipoDato.FLOATJAY, t.valor.toDoubleOrNull()) }
            t.tipo == TipoToken.CADENA        -> { avanzar(); Pair(TipoDato.STRINGJAY, t.valor) }
            t.tipo == TipoToken.RESERVADA && t.valor in listOf("truejay", "falsejay") -> { avanzar(); Pair(TipoDato.BOOLEAN, t.valor == "truejay") }
            t.tipo == TipoToken.RESERVADA && t.valor == "nulljay" -> { avanzar(); Pair(TipoDato.NULLJAY, null) }
            t.tipo == TipoToken.IDENTIFICADOR -> {
                val nombreTok = t
                avanzar()
                if (actual().tipo == TipoToken.PARENTESIS_A) {
                    parsearLlamada(nombreTok)
                } else {
                    val simb = tablaSimbolos.buscar(nombreTok.valor)
                    if (simb == null) errores.add("ERROR SEMANTICO [linea ${nombreTok.linea}, columna ${nombreTok.columna}]: '${nombreTok.valor}' no fue declarado")
                    Pair(simb?.tipo ?: TipoDato.DESCONOCIDO, simb?.valor)
                }
            }
            t.tipo == TipoToken.PARENTESIS_A -> { avanzar(); val r = parsearExpresion(); consumir(TipoToken.PARENTESIS_C, ")"); r }
            else -> { errores.add("ERROR SINTACTICO [linea ${t.linea}, columna ${t.columna}]: factor inesperado '${t.valor}'"); avanzar(); Pair(TipoDato.DESCONOCIDO, null) }
        }
    }
}