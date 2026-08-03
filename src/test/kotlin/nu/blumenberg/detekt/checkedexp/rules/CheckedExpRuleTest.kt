package nu.blumenberg.detekt.checkedexp.rules

import dev.detekt.api.Config
import dev.detekt.api.SourceLocation
import dev.detekt.test.junit.KotlinCoreEnvironmentTest
import dev.detekt.test.lintWithContext
import dev.detekt.test.utils.KotlinEnvironmentContainer
import org.hamcrest.MatcherAssert.assertThat
import org.hamcrest.Matchers.containsString
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Disabled
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test

@KotlinCoreEnvironmentTest
class CheckedExpRuleTest(val env: KotlinEnvironmentContainer) {
    private val subject = CheckedExpRule(Config.empty)

    @Nested
    inner class `Throwing exceptions directly from a regular function` {
        @Test
        fun `Error on throwing checked exception without handling`() {
            val code =
                """
                class TestException : Exception()

                fun fn() {
                  throw TestException()
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)

            assertEquals(1, findings.size)
            assertThat(findings[0].message, containsString("Exception \"TestException\" not handled"))
        }

        @Test
        fun `Accept on throwing runtime exception`() {
            val code =
                """
                class RuntimeTestException : RuntimeException()

                fun fn() {
                  throw RuntimeTestException()
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)
            assertEquals(0, findings.size)
        }

        @Test
        fun `Accept on throwing checked exception handled by catch`() {
            val code =
                """
                class TestException : Exception()

                fun fn() {
                  try {
                    throw TestException()
                  } catch (e: TestException) {
                    // handled
                  }
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)
            assertEquals(0, findings.size)
        }

        @Test
        fun `Accept on throwing checked exception handled by catch base class`() {
            val code =
                """
                class TestException : Exception()

                fun fn() {
                  try {
                    throw TestException()
                  } catch (e: Exception) {
                    // handled
                  }
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)
            assertEquals(0, findings.size)
        }

        @Test
        fun `Error on throwing checked exception and catching other exception`() {
            val code =
                """
                class TestException : Exception()

                fun fn() {
                  try {
                    throw TestException()
                  } catch (e: java.io.IOException) {
                    // other handled
                  }
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)

            assertEquals(1, findings.size)
            assertThat(findings[0].message, containsString("Exception \"TestException\" not handled"))
        }

        @Test
        fun `Accept on throwing checked exception declared with throws`() {
            val code =
                """
                class TestException : Exception()

                @Throws(TestException::class)
                fun fn() {
                  throw TestException()
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)
            assertEquals(0, findings.size)
        }
    }

    @Nested
    inner class `Calling a function that declares checked exceptions` {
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

        @Test
        fun `Error calling throws function with only some exceptions handled`() {
            val code =
                """
                class TestException : Exception()
                class OtherException : Exception()

                @Throws(TestException::class, OtherException::class)
                fun throwingFunction() {}

                fun fn() {
                  try {
                    throwingFunction()
                  } catch (e: TestException) {
                    // only one handled
                  }
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)

            assertEquals(1, findings.size)
            assertThat(findings[0].message, containsString("Exception \"OtherException\" not handled"))
            assertEquals(SourceLocation(9, 5), findings[0].entity.location.source)
        }

        @Test
        fun `Error calling throws member function`() {
            val code =
                """
                class TestException : Exception()

                class Foo {
                  @Throws(TestException::class)
                  fun throwingMethod() {}
                }

                fun fn(foo: Foo) {
                  foo.throwingMethod()
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)

            assertEquals(1, findings.size)
            assertEquals(SourceLocation(9, 7), findings[0].entity.location.source)
        }

        @Test
        fun `Error calling throws constructor`() {
            val code =
                """
                class TestException : Exception()

                class Foo @Throws(TestException::class) constructor()

                fun fn() {
                  Foo()
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)

            assertEquals(1, findings.size)
            assertEquals(SourceLocation(6, 3), findings[0].entity.location.source)
        }
    }

    @Nested
    inner class `Throwing from inside nested statements` {
        @Test
        fun `Error calling throws function nested in if statement`() {
            val code =
                """
                class TestException : Exception()

                @Throws(TestException::class)
                fun throwingFunction() {}

                fun fn() {
                  if (true) {
                    throwingFunction()
                  }
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)

            assertEquals(1, findings.size)
            assertThat(findings[0].message, containsString("Exception \"TestException\" not handled"))
            assertEquals(SourceLocation(8, 5), findings[0].entity.location.source)
        }

        @Test
        fun `Error calling throws function nested in for loop`() {
            val code =
                """
                class TestException : Exception()

                @Throws(TestException::class)
                fun throwingFunction() {}

                fun fn() {
                  for (i in 0..10) {
                    throwingFunction()
                  }
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)

            assertEquals(1, findings.size)
            assertEquals(SourceLocation(8, 5), findings[0].entity.location.source)
        }

        @Test
        fun `Error calling throws function in when branch`() {
            val code =
                """
                class TestException : Exception()

                @Throws(TestException::class)
                fun throwingFunction() {}

                fun fn() {
                  when (1) {
                    else -> throwingFunction()
                  }
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)

            assertEquals(1, findings.size)
            assertEquals(SourceLocation(8, 13), findings[0].entity.location.source)
        }

        @Test
        fun `Error calling throws function in finally block`() {
            val code =
                """
                class TestException : Exception()

                @Throws(TestException::class)
                fun throwingFunction() {}

                fun fn() {
                  try {
                    // nothing
                  } catch (e: TestException) {
                    // guards the try block, not the finally block
                  } finally {
                    throwingFunction()
                  }
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)

            assertEquals(1, findings.size)
            assertThat(findings[0].message, containsString("Exception \"TestException\" not handled"))
        }

        @Test
        fun `Error calling throws function in catch block`() {
            val code =
                """
                class TestException : Exception()

                @Throws(TestException::class)
                fun throwingFunction() {}

                fun fn() {
                  try {
                    // nothing
                  } catch (e: TestException) {
                    throwingFunction()
                  }
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)

            assertEquals(1, findings.size)
            assertThat(findings[0].message, containsString("Exception \"TestException\" not handled"))
        }

        @Test
        fun `Accept calling throws function handled by outer nested try`() {
            val code =
                """
                class TestException : Exception()

                @Throws(TestException::class)
                fun throwingFunction() {}

                fun fn() {
                  try {
                    try {
                      throwingFunction()
                    } catch (e: java.io.IOException) {
                      // unrelated
                    }
                  } catch (e: TestException) {
                    // handled by the outer try
                  }
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)
            assertEquals(0, findings.size)
        }
    }

    @Nested
    inner class `Throwing from function expressions` {
        @Test
        fun `Error calling throws function in expression body`() {
            val code =
                """
                class TestException : Exception()

                @Throws(TestException::class)
                fun throwingFunction() {}

                fun fn() = throwingFunction()
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)

            assertEquals(1, findings.size)
            assertEquals(SourceLocation(6, 12), findings[0].entity.location.source)
        }

        @Test
        fun `Accept calling throws function in expression body handled by throws`() {
            val code =
                """
                class TestException : Exception()

                @Throws(TestException::class)
                fun throwingFunction() {}

                @Throws(TestException::class)
                fun fn() = throwingFunction()
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)
            assertEquals(0, findings.size)
        }
    }

    @Nested
    @Disabled("Lambda functions not yet implemented")
    inner class `Throwing from inside a lambda function` {
        @Test
        fun `Error calling throws function inside lambda`() {
            val code =
                """
                class TestException : Exception()

                @Throws(TestException::class)
                fun throwingFunction() {}

                fun runBlock(block: () -> Unit) = block()

                fun fn() {
                  runBlock {
                    throwingFunction()
                  }
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)

            assertEquals(1, findings.size)
            assertEquals(SourceLocation(10, 5), findings[0].entity.location.source)
        }
    }

    @Nested
    @Disabled("Local functions not yet implemented")
    inner class `Throwing from inside a local function` {
        @Test
        fun `Error calling throws function inside local function defined in an outer try`() {
            val code =
                """
                class TestException : Exception()

                @Throws(TestException::class)
                fun throwingFunction() {}

                fun fn() {
                  try {
                    fun local() {
                      throwingFunction()
                    }
                  } catch (e: TestException) {
                    // does not guard the body of local()
                  }
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)

            assertEquals(1, findings.size)
            assertThat(findings[0].message, containsString("Exception \"TestException\" not handled"))
        }
    }

    // Calling Java functions (@Throws sourced from Java bytecode / throws clauses)
    // Rethrowing a caught exception
    // suspend functions and inline lambdas
}
