package io.github.michelelopsdev.openmutantrebirth.engine

// Portato da metal-mutant-web, engine/ops_io.js, _glob_tokens, _glob_set, _glob_one, match_file_pattern (MIT).
// I modelli dei nomi di file della ricerca di DOS, come li confronta il riferimento (distingue le maiuscole):
// `*` qualsiasi sequenza, `?` un carattere, `[...]` / `[!...]` un insieme (intervalli a-z; `]` come primo è un
// membro; una `[` non chiusa vale se stessa); tutto il resto vale se stesso.
object FilePattern {
    // Un elemento del modello: un carattere, un carattere qualsiasi o un insieme di intervalli (eventualmente negato).
    private sealed interface Token
    private object Star : Token
    private object AnyChar : Token
    private class Literal(val char: Char) : Token
    private class CharSet(val negate: Boolean, val ranges: List<IntRange>) : Token

    fun matches(name: String, pattern: String): Boolean {
        val tokens = tokens(pattern)
        // Confronto con ritorno all'ultimo asterisco.
        var t = 0
        var s = 0
        var star = -1
        var mark = 0
        while (s < name.length) {
            if (t < tokens.size && tokens[t] != Star && matchesOne(tokens[t], name[s])) {
                t += 1
                s += 1
            } else if (t < tokens.size && tokens[t] == Star) {
                star = t
                mark = s
                t += 1
            } else if (star >= 0) {
                t = star + 1
                mark += 1
                s = mark
            } else {
                return false
            }
        }
        while (t < tokens.size && tokens[t] == Star) t += 1
        return t == tokens.size
    }

    private fun matchesOne(token: Token, char: Char): Boolean = when (token) {
        AnyChar -> true
        is Literal -> token.char == char
        is CharSet -> token.ranges.any { char.code in it } != token.negate
        Star -> false
    }

    private fun tokens(pattern: String): List<Token> {
        val tokens = mutableListOf<Token>()
        var i = 0
        val n = pattern.length
        while (i < n) {
            val c = pattern[i]
            i += 1
            when (c) {
                '*' -> if (tokens.lastOrNull() != Star) tokens += Star
                '?' -> tokens += AnyChar
                '[' -> {
                    var j = i
                    if (j < n && pattern[j] == '!') j += 1
                    if (j < n && pattern[j] == ']') j += 1
                    while (j < n && pattern[j] != ']') j += 1
                    if (j >= n) {
                        tokens += Literal('[')
                    } else {
                        tokens += charSet(pattern, i, j)
                        i = j + 1
                    }
                }
                else -> tokens += Literal(c)
            }
        }
        return tokens
    }

    // L'insieme tra le parentesi (pattern[i] .. pattern[j - 1]). Un insieme che contiene `--` si taglia ai trattini,
    // cercati dal secondo carattere (dopo un `!` iniziale), ogni ricerca tre caratteri dopo l'ultimo taglio: i
    // trattini ai tagli uniscono intervalli, gli altri sono membri.
    private fun charSet(pattern: String, i: Int, j: Int): CharSet {
        val items = mutableListOf<Pair<Char, Boolean>>() // carattere, trattino che vale se stesso
        val negate = pattern[i] == '!'
        val first = if (negate) i + 1 else i
        if (!pattern.substring(i, j).contains("--")) {
            for (k in first until j) items += Pair(pattern[k], false)
        } else {
            val chunks = mutableListOf<Pair<Int, Int>>()
            var start = i
            var k = if (negate) i + 2 else i + 1
            while (true) {
                k = pattern.indexOf('-', k)
                if (k < 0 || k >= j) break
                chunks += Pair(start, k)
                start = k + 1
                k += 3
            }
            chunks += Pair(start, j)
            chunks.forEachIndexed { index, (from, to) ->
                if (index > 0) items += Pair('-', false)
                for (m in from until to) {
                    if (from == i && m == i && negate) continue
                    items += Pair(pattern[m], pattern[m] == '-')
                }
            }
        }
        // X-Y è un intervallo, a meno che il trattino sia un membro.
        val ranges = mutableListOf<IntRange>()
        var m = 0
        while (m < items.size) {
            val low = items[m].first
            if (m + 2 < items.size && items[m + 1].first == '-' && !items[m + 1].second) {
                val high = items[m + 2].first
                require(high >= low) { "bad character range $low-$high in a file-name pattern" }
                ranges += low.code..high.code
                m += 3
            } else {
                ranges += low.code..low.code
                m += 1
            }
        }
        return CharSet(negate, ranges)
    }
}
