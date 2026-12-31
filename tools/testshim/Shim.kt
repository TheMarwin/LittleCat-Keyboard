// Minimal stand-in for JUnit so CoreTest runs where Maven Central is unreachable. Not used by Gradle.
package org.junit

@Retention(AnnotationRetention.RUNTIME) @Target(AnnotationTarget.FUNCTION) annotation class Test
object Assert {
    @JvmStatic fun assertTrue(m: String, c: Boolean) { if (!c) throw AssertionError(m) }
    @JvmStatic fun assertTrue(c: Boolean) = assertTrue("expected true", c)
    @JvmStatic fun assertNull(v: Any?) = assertTrue("expected null, got $v", v == null)
    @JvmStatic fun assertEquals(a: Any?, b: Any?) = assertTrue("expected $a, got $b", a == b)
    @JvmStatic fun assertEquals(a: Float, b: Float, delta: Float) = assertTrue("expected $a, got $b", kotlin.math.abs(a - b) <= delta)
}
