package fitai.backend


fun main() {
    val s = readln()
    var block = ""
    val seen = hashSetOf<String>()
    val result = mutableListOf<String>()

    for (i in s.indices) {
        block += s[i]
        if (seen.add(block)) {
            result.add(block)
            block = ""
            continue
        }
    }
    if (block.isNotEmpty()) {
        result.add(block)
    }

    println(result.joinToString(separator = " "))
}