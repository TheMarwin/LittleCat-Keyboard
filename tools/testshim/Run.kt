fun main() {
    val cls = Class.forName("com.marwin.littlecatkeyboard.CoreTest")
    var bad = 0
    val tests = cls.declaredMethods.filter { it.isAnnotationPresent(org.junit.Test::class.java) }
    for (m in tests) runCatching { m.invoke(cls.getDeclaredConstructor().newInstance()) }
        .onFailure { bad++; println("FAIL ${m.name}: ${it.cause ?: it}") }
    println("${tests.size - bad}/${tests.size} passed")
}
