package simbolos

import modelo.Simbolo

// ──────────────────────────────────────────────────────────────
// CAPA DE TABLA DE SÍMBOLOS
// ──────────────────────────────────────────────────────────────
class TablaSimbolos {
    private val pilaAmbitos: java.util.ArrayDeque<MutableMap<String, Simbolo>> = java.util.ArrayDeque()

    fun entrarAmbito() = pilaAmbitos.push(mutableMapOf<String, Simbolo>())
    fun salirAmbito()  = pilaAmbitos.poll()

    fun declarar(s: Simbolo): Boolean {
        val ambito = pilaAmbitos.peek() ?: return false
        if (ambito.containsKey(s.nombre)) return false
        ambito[s.nombre] = s
        return true
    }

    fun buscar(nombre: String): Simbolo? {
        for (ambito in pilaAmbitos.toList()) {
            if (ambito.containsKey(nombre)) return ambito[nombre]
        }
        return null
    }

    fun actualizar(nombre: String, valor: Any?) {
        for (ambito in pilaAmbitos.toList()) {
            if (ambito.containsKey(nombre)) { ambito[nombre]!!.valor = valor; return }
        }
    }

    // Devuelve todos los simbolos declarados (de todos los ambitos activos)
    // como una lista de datos, para poder pintarlos en una tabla bonita en
    // la UI en vez de un bloque de texto plano. Se ordenan por linea de
    // declaracion para que se vean en el mismo orden en que aparecen en el
    // codigo fuente.
    fun listar(): List<Simbolo> {
        val vistos = LinkedHashMap<String, Simbolo>()
        for (ambito in pilaAmbitos.toList().asReversed()) {
            for ((nombre, s) in ambito) vistos[nombre] = s
        }
        return vistos.values.sortedBy { it.linea }
    }

    // Devuelve la tabla de simbolos como texto (para mandarla a Logcat como
    // detalle interno). Ya no imprime por si misma.
    fun imprimir(): String {
        val sb = StringBuilder()
        sb.appendLine("+----------------+----------+-----------+-------------+")
        sb.appendLine("|  TABLA DE SIMBOLOS                                   |")
        sb.appendLine("+----------------+----------+-----------+-------------+")
        sb.appendLine("| Nombre         | Tipo     | Constante | Valor       |")
        sb.appendLine("+----------------+----------+-----------+-------------+")
        var haySimbolos = false
        for (ambito in pilaAmbitos.toList()) {
            for ((_, s) in ambito) {
                haySimbolos = true
                sb.appendLine("| ${s.nombre.padEnd(14)} | ${s.tipo.toString().padEnd(8)} | ${if (s.esConstante) "Si ".padEnd(9) else "No ".padEnd(9)} | ${s.valor.toString().padEnd(11)} |")
            }
        }
        if (!haySimbolos) sb.appendLine("|  (tabla vacia)                                       |")
        sb.appendLine("+----------------+----------+-----------+-------------+")
        return sb.toString()
    }
}