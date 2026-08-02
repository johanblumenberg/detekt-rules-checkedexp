package nu.blumenberg.detekt.checkedexp.rules

import dev.detekt.api.Config
import dev.detekt.api.SourceLocation
import dev.detekt.test.junit.KotlinCoreEnvironmentTest
import dev.detekt.test.lintWithContext
import dev.detekt.test.utils.KotlinEnvironmentContainer
import org.hamcrest.MatcherAssert.assertThat
import org.hamcrest.Matchers.containsString
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

@KotlinCoreEnvironmentTest
class CheckedExpRuleTest(val env: KotlinEnvironmentContainer) {
    private val subject = CheckedExpRule(Config.empty)

    @Test
    fun `Error on using throws function without handling`() {
        val code =
            """
            class TestException : Exception()

            @Throws(TestException::class)
            fun throwingFunction() {}

            fun fn() {
              throwingFunction()
            }
            """.trimIndent()

        val findings = subject.lintWithContext(env, code)

        assertEquals(1, findings.size)
        assertThat(findings[0].message, containsString("Exception \"TestException\" not handled"))
        assertEquals(SourceLocation(7, 3), findings[0].entity.location.source)
    }

    @Test
    fun `Accept on using throws function with RuntimeException`() {
        val code =
            """
            class TestException : RuntimeException()

            @Throws(TestException::class)
            fun throwingFunction() {}

            fun fn() {
              throwingFunction()
            }
            """.trimIndent()

        val findings = subject.lintWithContext(env, code)
        assertEquals(0, findings.size)
    }

    @Test
    fun `Accept on using non-throws function`() {
        val code =
            """
            fun nonThrowingFunction() {}

            fun fn() {
              nonThrowingFunction()
            }
            """.trimIndent()

        val findings = subject.lintWithContext(env, code)
        assertEquals(0, findings.size)
    }

    @Test
    fun `Accept using throws function handled by catch`() {
        val code =
            """
            class TestException : Exception()

            @Throws(TestException::class)
            fun throwingFunction() {}

            fun fn() {
              try {
                throwingFunction()
              } catch (e: TestException) {
                // handled
              }
            }
            """.trimIndent()

        val findings = subject.lintWithContext(env, code)
        assertEquals(0, findings.size)
    }

    @Test
    fun `Error on using throws function handled by catching other exception`() {
        val code =
            """
            class TestException : Exception()

            @Throws(TestException::class)
            fun throwingFunction() {}

            fun fn() {
              try {
                throwingFunction()
              } catch (e: java.io.IOException) {
                // other handled
              }
            }
            """.trimIndent()

        val findings = subject.lintWithContext(env, code)

        assertEquals(1, findings.size)
        assertThat(findings[0].message, containsString("Exception \"TestException\" not handled"))
        assertEquals(SourceLocation(8, 5), findings[0].entity.location.source)
    }

    @Test
    fun `Accept using throws function handled by catch base class`() {
        val code =
            """
            class TestException : Exception()

            @Throws(TestException::class)
            fun throwingFunction() {}

            fun fn() {
              try {
                throwingFunction()
              } catch (e: Exception) {
                // handled
              }
            }
            """.trimIndent()

        val findings = subject.lintWithContext(env, code)
        assertEquals(0, findings.size)
    }

    @Test
    fun `Accept using throws function handled by throws declaration`() {
        val code =
            """
            package x.y

            class TestException : Exception()

            @Throws(TestException::class)
            fun throwingFunction() {}

            @Throws(TestException::class)
            fun fn() {
              throwingFunction()
            }
            """.trimIndent()

        val findings = subject.lintWithContext(env, code)
        assertEquals(0, findings.size)
    }

    @Test
    fun `Accept using throws function handled by throws base class declaration`() {
        val code =
            """
            class TestException : Exception()

            @Throws(TestException::class)
            fun throwingFunction() {}

            @Throws(Exception::class)
            fun fn() {
              throwingFunction()
            }
            """.trimIndent()

        val findings = subject.lintWithContext(env, code)
        assertEquals(0, findings.size)
    }

    // TODO: extend coverage
    // Throw expressions (not just calls)
    // Nested in for loops, if statements, ...
    // Calling Java functions
    // Lambda functions
    // Expression bodies: fun x(): String = "abc"
}
