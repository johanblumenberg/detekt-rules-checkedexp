package nu.blumenberg.detekt.checkedexp.rules

import io.gitlab.arturbosch.detekt.api.Config
import io.gitlab.arturbosch.detekt.api.SeverityLevel
import io.gitlab.arturbosch.detekt.rules.KotlinCoreEnvironmentTest
import io.gitlab.arturbosch.detekt.test.compileAndLintWithContext
import org.hamcrest.MatcherAssert.assertThat
import org.hamcrest.Matchers.containsString
import org.jetbrains.kotlin.cli.jvm.compiler.KotlinCoreEnvironment
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

@KotlinCoreEnvironmentTest
class CheckedExpRuleTest(val env: KotlinCoreEnvironment) {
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

        val findings = subject.compileAndLintWithContext(env, code)

        assertEquals(1, findings.size)
        assertEquals(SeverityLevel.ERROR, findings[0].severity)
        assertThat(findings[0].message, containsString("main.kt:8:5 Exception \"TestException\" not handled"))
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

        val findings = subject.compileAndLintWithContext(env, code)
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

        val findings = subject.compileAndLintWithContext(env, code)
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

        val findings = subject.compileAndLintWithContext(env, code)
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

        val findings = subject.compileAndLintWithContext(env, code)

        assertEquals(1, findings.size)
        assertEquals(SeverityLevel.ERROR, findings[0].severity)
        assertThat(findings[0].message, containsString("main.kt:8:5 Exception \"TestException\" not handled"))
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

        val findings = subject.compileAndLintWithContext(env, code)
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

        val findings = subject.compileAndLintWithContext(env, code)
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

        val findings = subject.compileAndLintWithContext(env, code)
        assertEquals(0, findings.size)
    }

    // Throw exceptions
    // Nested in for loops, if statements, ...
    // Calling java functions
    // Lambda functions
    // body expressions: fun x(): String = "abc"
}
