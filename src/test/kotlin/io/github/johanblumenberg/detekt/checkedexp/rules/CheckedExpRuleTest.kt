package io.github.johanblumenberg.detekt.checkedexp.rules

import dev.detekt.api.Config
import dev.detekt.api.SourceLocation
import dev.detekt.test.junit.KotlinCoreEnvironmentTest
import dev.detekt.test.lintWithContext
import dev.detekt.test.utils.KotlinEnvironmentContainer
import org.hamcrest.MatcherAssert.assertThat
import org.hamcrest.Matchers.containsString
import org.junit.jupiter.api.Assertions.assertEquals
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
            assertEquals(SourceLocation(4, 3), findings[0].entity.location.source)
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
        fun `Error on rethrowing checked exception`() {
            val code =
                """
                class TestException : Exception()

                fun fn() {
                  try {
                    throw TestException()
                  } catch (e: TestException) {
                    throw e
                  }
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)
            assertEquals(1, findings.size)
            assertThat(findings[0].message, containsString("Exception \"TestException\" not handled"))
            assertEquals(SourceLocation(7, 5), findings[0].entity.location.source)
        }

        @Test
        fun `Accept on rethrowing checked exception handled by @Throws`() {
            val code =
                """
                class TestException : Exception()

                @Throws(TestException::class)
                fun fn() {
                  try {
                    throw TestException()
                  } catch (e: TestException) {
                    throw e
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
            assertEquals(SourceLocation(5, 5), findings[0].entity.location.source)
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

        @Test
        fun `Accept on throwing checked exception inside catch other exception declared with throws`() {
            val code =
                """
                class TestException : Exception()

                @Throws(TestException::class)
                fun fn() {
                  try {
                    throw TestException()
                  } catch (e: java.io.IOException) {
                    // unrelated exception
                  }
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
            assertThat(findings[0].message, containsString("Exception \"TestException\" not handled"))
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
            assertThat(findings[0].message, containsString("Exception \"TestException\" not handled"))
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
            assertThat(findings[0].message, containsString("Exception \"TestException\" not handled"))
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
            assertThat(findings[0].message, containsString("Exception \"TestException\" not handled"))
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
            assertEquals(SourceLocation(12, 5), findings[0].entity.location.source)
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
            assertEquals(SourceLocation(10, 5), findings[0].entity.location.source)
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
            assertThat(findings[0].message, containsString("Exception \"TestException\" not handled"))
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
    inner class `Throwing from inside an inline lambda function` {
        // Lambdas passed to inline functions are inlined into the caller, so a checked exception
        // propagates lexically to the enclosing function - the lambda is transparent.

        @Test
        fun `Error calling throws function inside inline lambda without handling`() {
            val code =
                """
                class TestException : Exception()

                @Throws(TestException::class)
                fun throwingFunction() {}

                fun fn() {
                  run {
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
        fun `Error calling throws function inside inline collection lambda without handling`() {
            val code =
                """
                class TestException : Exception()

                @Throws(TestException::class)
                fun throwingFunction() {}

                fun fn() {
                  listOf(1, 2).forEach {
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
        fun `Accept calling throws function inside inline lambda handled by surrounding catch`() {
            val code =
                """
                class TestException : Exception()

                @Throws(TestException::class)
                fun throwingFunction() {}

                fun fn() {
                  try {
                    run {
                      throwingFunction()
                    }
                  } catch (e: TestException) {
                    // handled
                  }
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)
            assertEquals(0, findings.size)
        }

        @Test
        fun `Accept calling throws function inside inline lambda handled by enclosing throws`() {
            val code =
                """
                class TestException : Exception()

                @Throws(TestException::class)
                fun throwingFunction() {}

                @Throws(TestException::class)
                fun fn() {
                  run {
                    throwingFunction()
                  }
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)
            assertEquals(0, findings.size)
        }

        @Test
        fun `Error calling throws function inside crossinline lambda even when enclosing function declares throws`() {
            // A crossinline lambda may be invoked from a deferred context, so we conservatively treat
            // it as opaque like a non-inline lambda: the enclosing function's @Throws does not cover
            // it, and the exception must be handled inside the lambda.
            val code =
                """
                class TestException : Exception()

                @Throws(TestException::class)
                fun throwingFunction() {}

                inline fun runBlock(crossinline block: () -> Unit) = block()

                @Throws(TestException::class)
                fun fn() {
                  runBlock {
                    throwingFunction()
                  }
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)

            assertEquals(1, findings.size)
            assertThat(findings[0].message, containsString("Exception \"TestException\" not handled"))
            assertEquals(SourceLocation(11, 5), findings[0].entity.location.source)
        }
    }

    @Nested
    inner class `Throwing from inside a non-inline lambda function` {
        // Lambdas passed to non-inline functions are opaque: the checked exception cannot be
        // tracked through the function type, and a lambda has no @Throws escape hatch, so it must
        // be handled inside the lambda itself. Neither the enclosing function's @Throws nor a
        // surrounding try/catch rescues it.

        @Test
        fun `Error calling throws function inside non-inline lambda without handling`() {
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
            assertThat(findings[0].message, containsString("Exception \"TestException\" not handled"))
            assertEquals(SourceLocation(10, 5), findings[0].entity.location.source)
        }

        @Test
        fun `Accept calling throws function inside non-inline lambda handled within the lambda`() {
            val code =
                """
                class TestException : Exception()

                @Throws(TestException::class)
                fun throwingFunction() {}

                fun runBlock(block: () -> Unit) = block()

                fun fn() {
                  runBlock {
                    try {
                      throwingFunction()
                    } catch (e: TestException) {
                      // handled inside the lambda
                    }
                  }
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)
            assertEquals(0, findings.size)
        }

        @Test
        fun `Accept calling function throwing unchecked exception inside non-inline lambda`() {
            val code =
                """
                class RuntimeTestException : RuntimeException()

                @Throws(RuntimeTestException::class)
                fun throwingFunction() {}

                fun runBlock(block: () -> Unit) = block()

                fun fn() {
                  runBlock {
                    throwingFunction()
                  }
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)
            assertEquals(0, findings.size)
        }

        @Test
        fun `Accept calling non-throwing function inside non-inline lambda`() {
            val code =
                """
                fun nonThrowingFunction() {}

                fun runBlock(block: () -> Unit) = block()

                fun fn() {
                  runBlock {
                    nonThrowingFunction()
                  }
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)
            assertEquals(0, findings.size)
        }

        @Test
        fun `Error calling throws function inside non-inline lambda even when enclosing function declares throws`() {
            // The enclosing function's @Throws covers what fn itself throws, not the deferred body
            // of a non-inline lambda, so the exception must still be handled inside the lambda.
            val code =
                """
                class TestException : Exception()

                @Throws(TestException::class)
                fun throwingFunction() {}

                fun runBlock(block: () -> Unit) = block()

                @Throws(TestException::class)
                fun fn() {
                  runBlock {
                    throwingFunction()
                  }
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)

            assertEquals(1, findings.size)
            assertThat(findings[0].message, containsString("Exception \"TestException\" not handled"))
            assertEquals(SourceLocation(11, 5), findings[0].entity.location.source)
        }
    }

    @Nested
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
            assertEquals(SourceLocation(9, 7), findings[0].entity.location.source)
        }
    }

    @Nested
    inner class `Calling a suspend function that declares checked exceptions` {
        // suspend is just a modifier - it does not change call resolution or how @Throws is read -
        // so these behave exactly like regular functions.

        @Test
        fun `Error calling suspend throws function without handling`() {
            val code =
                """
                class TestException : Exception()

                @Throws(TestException::class)
                suspend fun throwingFunction() {}

                suspend fun fn() {
                  throwingFunction()
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)

            assertEquals(1, findings.size)
            assertThat(findings[0].message, containsString("Exception \"TestException\" not handled"))
            assertEquals(SourceLocation(7, 3), findings[0].entity.location.source)
        }

        @Test
        fun `Accept calling suspend function throwing unchecked exception`() {
            val code =
                """
                class RuntimeTestException : RuntimeException()

                @Throws(RuntimeTestException::class)
                suspend fun throwingFunction() {}

                suspend fun fn() {
                  throwingFunction()
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)
            assertEquals(0, findings.size)
        }

        @Test
        fun `Accept calling suspend throws function handled by catch`() {
            val code =
                """
                class TestException : Exception()

                @Throws(TestException::class)
                suspend fun throwingFunction() {}

                suspend fun fn() {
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
        fun `Accept calling suspend throws function handled by throws declaration`() {
            val code =
                """
                class TestException : Exception()

                @Throws(TestException::class)
                suspend fun throwingFunction() {}

                @Throws(TestException::class)
                suspend fun fn() {
                  throwingFunction()
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)
            assertEquals(0, findings.size)
        }
    }

    @Nested
    inner class `Calling a Java method that declares exceptions` {
        // Java methods have no @Throws annotation; their checked exceptions come from the `throws`
        // clause, read from the Java PSI (throws list) of the resolved method. JDK methods are used
        // here so no custom Java sources are needed.

        @Test
        fun `Error calling Java method declaring checked exception without handling`() {
            val code =
                """
                fun fn() {
                  Thread.sleep(1000)
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)

            assertEquals(1, findings.size)
            assertThat(findings[0].message, containsString("Exception \"InterruptedException\" not handled"))
        }

        @Test
        fun `Error calling Java method declaring IOException without handling`() {
            val code =
                """
                fun fn() {
                  java.io.File.createTempFile("pre", "suf")
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)

            assertEquals(1, findings.size)
            assertThat(findings[0].message, containsString("Exception \"IOException\" not handled"))
        }

        @Test
        fun `Accept calling Java method declaring unchecked exception`() {
            // Integer.parseInt declares `throws NumberFormatException`, which is unchecked.
            val code =
                """
                fun fn() {
                  Integer.parseInt("5")
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)
            assertEquals(0, findings.size)
        }

        @Test
        fun `Accept calling Java method with checked exception handled by catch`() {
            val code =
                """
                fun fn() {
                  try {
                    Thread.sleep(1000)
                  } catch (e: InterruptedException) {
                    // handled
                  }
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)
            assertEquals(0, findings.size)
        }

        @Test
        fun `Error calling Java method with checked exception caught by other exception`() {
            val code =
                """
                fun fn() {
                  try {
                    Thread.sleep(1000)
                  } catch (e: java.io.IOException) {
                    // unrelated
                  }
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)

            assertEquals(1, findings.size)
            assertThat(findings[0].message, containsString("Exception \"InterruptedException\" not handled"))
        }

        @Test
        fun `Accept calling Java method with checked exception handled by throws declaration`() {
            val code =
                """
                @Throws(InterruptedException::class)
                fun fn() {
                  Thread.sleep(1000)
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)
            assertEquals(0, findings.size)
        }
    }

    @Nested
    inner class `Private functions with inferred checked exceptions` {
        // A private function does not need a @Throws annotation. Instead, the checked exceptions it
        // can throw are inferred from its body, and calling it behaves as if it declared them - so
        // an unhandled exception is reported at the caller's call site, not inside the private
        // function itself.

        @Test
        fun `Accept private function throwing checked exception without annotation`() {
            val code =
                """
                class TestException : Exception()

                private fun p() {
                  throw TestException()
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)
            assertEquals(0, findings.size)
        }

        @Test
        fun `Error calling private function that throws without handling`() {
            val code =
                """
                class TestException : Exception()

                private fun p() {
                  throw TestException()
                }

                fun fn() {
                  p()
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)

            assertEquals(1, findings.size)
            assertThat(findings[0].message, containsString("Exception \"TestException\" not handled"))
            assertEquals(SourceLocation(8, 3), findings[0].entity.location.source)
        }

        @Test
        fun `Accept calling private function that throws when handled by catch`() {
            val code =
                """
                class TestException : Exception()

                private fun p() {
                  throw TestException()
                }

                fun fn() {
                  try {
                    p()
                  } catch (e: TestException) {
                    // handled
                  }
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)
            assertEquals(0, findings.size)
        }

        @Test
        fun `Accept private function that handles its own checked exception`() {
            val code =
                """
                class TestException : Exception()

                private fun p() {
                  try {
                    throw TestException()
                  } catch (e: TestException) {
                    // handled internally, nothing escapes
                  }
                }

                fun fn() {
                  p()
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)
            assertEquals(0, findings.size)
        }

        @Test
        fun `Error calling private function that calls a throwing function`() {
            val code =
                """
                class TestException : Exception()

                @Throws(TestException::class)
                fun throwingFunction() {}

                private fun p() {
                  throwingFunction()
                }

                fun fn() {
                  p()
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)

            assertEquals(1, findings.size)
            assertThat(findings[0].message, containsString("Exception \"TestException\" not handled"))
            assertEquals(SourceLocation(11, 3), findings[0].entity.location.source)
        }

        @Test
        fun `Accept calling private function that throws unchecked exception`() {
            val code =
                """
                private fun p() {
                  throw RuntimeException()
                }

                fun fn() {
                  p()
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)
            assertEquals(0, findings.size)
        }

        @Test
        fun `Error calling through a chain of private functions`() {
            val code =
                """
                class TestException : Exception()

                private fun a() {
                  throw TestException()
                }

                private fun b() {
                  a()
                }

                fun fn() {
                  b()
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)

            assertEquals(1, findings.size)
            assertThat(findings[0].message, containsString("Exception \"TestException\" not handled"))
            assertEquals(SourceLocation(12, 3), findings[0].entity.location.source)
        }

        @Test
        fun `Error calling private member function that throws`() {
            val code =
                """
                class TestException : Exception()

                class Foo {
                  private fun p() {
                    throw TestException()
                  }

                  fun fn() {
                    p()
                  }
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)

            assertEquals(1, findings.size)
            assertThat(findings[0].message, containsString("Exception \"TestException\" not handled"))
            assertEquals(SourceLocation(9, 5), findings[0].entity.location.source)
        }

        @Test
        fun `Error calling recursive private function that throws`() {
            // Inference must terminate when a private function (transitively) calls itself.
            val code =
                """
                class TestException : Exception()

                private fun p(n: Int) {
                  if (n > 0) p(n - 1)
                  throw TestException()
                }

                fun fn() {
                  p(3)
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)

            assertEquals(1, findings.size)
            assertThat(findings[0].message, containsString("Exception \"TestException\" not handled"))
            assertEquals(SourceLocation(9, 3), findings[0].entity.location.source)
        }
    }

    @Nested
    inner class `Implementing a Kotlin interface method` {
        // An override's allowed checked exceptions come from the interface method it implements: it
        // may throw those, but nothing more. Callers see the interface contract.

        @Test
        fun `Accept override throwing what the interface declares`() {
            val code =
                """
                class TestException : Exception()

                interface I {
                  @Throws(TestException::class)
                  fun m()
                }

                class C : I {
                  override fun m() {
                    throw TestException()
                  }
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)
            assertEquals(0, findings.size)
        }

        @Test
        fun `Error override throwing beyond what the interface declares`() {
            val code =
                """
                class TestException : Exception()
                class OtherException : Exception()

                interface I {
                  @Throws(TestException::class)
                  fun m()
                }

                class C : I {
                  override fun m() {
                    throw OtherException()
                  }
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)

            assertEquals(1, findings.size)
            assertThat(findings[0].message, containsString("Exception \"OtherException\" not handled"))
            assertEquals(SourceLocation(11, 5), findings[0].entity.location.source)
        }

        @Test
        fun `Accept override throwing beyond the interface but catching it internally`() {
            val code =
                """
                class TestException : Exception()
                class OtherException : Exception()

                interface I {
                  @Throws(TestException::class)
                  fun m()
                }

                class C : I {
                  override fun m() {
                    try {
                      throw OtherException()
                    } catch (e: OtherException) {
                      // handled
                    }
                  }
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)
            assertEquals(0, findings.size)
        }

        @Test
        fun `Error calling an override requires handling the interface exceptions`() {
            val code =
                """
                class TestException : Exception()

                interface I {
                  @Throws(TestException::class)
                  fun m()
                }

                class C : I {
                  override fun m() {}
                }

                fun fn(c: C) {
                  c.m()
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)

            assertEquals(1, findings.size)
            assertThat(findings[0].message, containsString("Exception \"TestException\" not handled"))
            assertEquals(SourceLocation(13, 5), findings[0].entity.location.source)
        }

        @Test
        fun `Error calling through the interface type requires handling`() {
            val code =
                """
                class TestException : Exception()

                interface I {
                  @Throws(TestException::class)
                  fun m()
                }

                fun fn(i: I) {
                  i.m()
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)

            assertEquals(1, findings.size)
            assertThat(findings[0].message, containsString("Exception \"TestException\" not handled"))
            assertEquals(SourceLocation(9, 5), findings[0].entity.location.source)
        }

        @Test
        fun `Accept override throwing a runtime exception`() {
            val code =
                """
                class TestException : Exception()

                interface I {
                  @Throws(TestException::class)
                  fun m()
                }

                class C : I {
                  override fun m() {
                    throw RuntimeException()
                  }
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)
            assertEquals(0, findings.size)
        }

        @Test
        fun `Accept override throwing an exception inherited through an override chain`() {
            val code =
                """
                class TestException : Exception()

                interface I {
                  @Throws(TestException::class)
                  fun m()
                }

                open class B : I {
                  override fun m() {}
                }

                class C : B() {
                  override fun m() {
                    throw TestException()
                  }
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)
            assertEquals(0, findings.size)
        }
    }

    @Nested
    inner class `Overriding methods from multiple interfaces` {
        @Test
        fun `Error override throwing what only one of two interfaces permits`() {
            // Each interface permits a different exception, so the override may only throw what both
            // permit - the intersection, which here is empty.
            val code =
                """
                class TestException : Exception()
                class OtherException : Exception()

                interface A {
                  @Throws(TestException::class)
                  fun m()
                }

                interface B {
                  @Throws(OtherException::class)
                  fun m()
                }

                class C : A, B {
                  override fun m() {
                    throw TestException()
                  }
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)

            assertEquals(1, findings.size)
            assertThat(findings[0].message, containsString("Exception \"TestException\" not handled"))
            assertEquals(SourceLocation(16, 5), findings[0].entity.location.source)
        }
    }

    @Nested
    inner class `Overriding a method in an anonymous object` {
        @Test
        fun `Accept anonymous object override throwing what the interface declares`() {
            val code =
                """
                class TestException : Exception()

                interface I {
                  @Throws(TestException::class)
                  fun m()
                }

                fun fn() {
                  object : I {
                    override fun m() {
                      throw TestException()
                    }
                  }
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)
            assertEquals(0, findings.size)
        }

        @Test
        fun `Error anonymous object override throwing beyond what the interface declares`() {
            val code =
                """
                class TestException : Exception()
                class OtherException : Exception()

                interface I {
                  @Throws(TestException::class)
                  fun m()
                }

                fun fn() {
                  object : I {
                    override fun m() {
                      throw OtherException()
                    }
                  }
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)

            assertEquals(1, findings.size)
            assertThat(findings[0].message, containsString("Exception \"OtherException\" not handled"))
            assertEquals(SourceLocation(12, 7), findings[0].entity.location.source)
        }

        @Test
        fun `Accept constructing an anonymous object whose method throws`() {
            // Constructing the object does not invoke its method, so the enclosing function is not
            // required to handle the exception - it surfaces wherever the method is later called.
            val code =
                """
                class TestException : Exception()

                interface I {
                  @Throws(TestException::class)
                  fun m()
                }

                fun fn(): I {
                  return object : I {
                    override fun m() {
                      throw TestException()
                    }
                  }
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)
            assertEquals(0, findings.size)
        }
    }

    @Nested
    inner class `Implementing a Java interface method` {
        // Java interface methods declare exceptions with the `throws` keyword instead of @Throws;
        // an override should be constrained the same way.

        @Test
        fun `Accept calling a Java method that narrows its throws clause to nothing`() {
            // Stream (via BaseStream) overrides AutoCloseable.close() - which throws Exception - but
            // declares no throws, so calling it throws nothing.
            val code =
                """
                fun fn(stream: java.util.stream.Stream<String>) {
                  stream.close()
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)
            assertEquals(0, findings.size)
        }

        @Test
        fun `Accept override throwing what the Java interface declares`() {
            val code =
                """
                class C : java.io.Closeable {
                  override fun close() {
                    throw java.io.IOException()
                  }
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)
            assertEquals(0, findings.size)
        }

        @Test
        fun `Error override throwing beyond what the Java interface declares`() {
            val code =
                """
                class TestException : Exception()

                class C : java.io.Closeable {
                  override fun close() {
                    throw TestException()
                  }
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)

            assertEquals(1, findings.size)
            assertThat(findings[0].message, containsString("Exception \"TestException\" not handled"))
            assertEquals(SourceLocation(5, 5), findings[0].entity.location.source)
        }

        @Test
        fun `Error calling a Java interface method requires handling`() {
            val code =
                """
                fun fn(c: java.io.Closeable) {
                  c.close()
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)

            assertEquals(1, findings.size)
            assertThat(findings[0].message, containsString("Exception \"IOException\" not handled"))
            assertEquals(SourceLocation(2, 5), findings[0].entity.location.source)
        }
    }

    @Nested
    inner class `@Throws on an override method` {
        // An override may carry @Throws, but only to narrow the overridden method's exceptions - it
        // may declare fewer or more specific ones, never more or broader.

        @Test
        fun `Accept @Throws on an override declaring the same exception`() {
            val code =
                """
                class TestException : Exception()

                interface I {
                  @Throws(TestException::class)
                  fun m()
                }

                class C : I {
                  @Throws(TestException::class)
                  override fun m() {}
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)
            assertEquals(0, findings.size)
        }

        @Test
        fun `Accept @Throws on an override that narrows to fewer exceptions`() {
            val code =
                """
                class TestException : Exception()
                class OtherException : Exception()

                interface I {
                  @Throws(TestException::class, OtherException::class)
                  fun m()
                }

                class C : I {
                  @Throws(TestException::class)
                  override fun m() {}
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)
            assertEquals(0, findings.size)
        }

        @Test
        fun `Accept @Throws on an override that narrows to a subtype`() {
            val code =
                """
                open class BaseException : Exception()
                class DerivedException : BaseException()

                interface I {
                  @Throws(BaseException::class)
                  fun m()
                }

                class C : I {
                  @Throws(DerivedException::class)
                  override fun m() {}
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)
            assertEquals(0, findings.size)
        }

        @Test
        fun `Error @Throws on an override that adds an extra exception`() {
            val code =
                """
                class TestException : Exception()
                class OtherException : Exception()

                interface I {
                  @Throws(TestException::class)
                  fun m()
                }

                class C : I {
                  @Throws(TestException::class, OtherException::class)
                  override fun m() {}
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)

            assertEquals(1, findings.size)
            assertThat(findings[0].message, containsString("narrow"))
            assertThat(findings[0].message, containsString("\"OtherException\""))
        }

        @Test
        fun `Error @Throws on an override declaring an exception the parent does not`() {
            val code =
                """
                class TestException : Exception()
                class OtherException : Exception()

                interface I {
                  @Throws(TestException::class)
                  fun m()
                }

                class C : I {
                  @Throws(OtherException::class)
                  override fun m() {}
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)

            assertEquals(1, findings.size)
            assertThat(findings[0].message, containsString("narrow"))
            assertThat(findings[0].message, containsString("\"OtherException\""))
        }

        @Test
        fun `Accept @Throws annotation on a function that does not override anything`() {
            val code =
                """
                class TestException : Exception()

                @Throws(TestException::class)
                fun m() {
                  throw TestException()
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)
            assertEquals(0, findings.size)
        }

        @Test
        fun `Accept calling an override that narrows to no exceptions`() {
            // An empty @Throws() narrows the interface's exceptions away, so callers handle nothing.
            val code =
                """
                class TestException : Exception()

                interface I {
                  @Throws(TestException::class)
                  fun m()
                }

                class C : I {
                  @Throws()
                  override fun m() {}
                }

                fun fn(c: C) {
                  c.m()
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)
            assertEquals(0, findings.size)
        }

        @Test
        fun `Error throwing an inherited exception in an override that narrows to no exceptions`() {
            // The override declared it throws nothing, so it may not throw the interface's exception.
            val code =
                """
                class TestException : Exception()

                interface I {
                  @Throws(TestException::class)
                  fun m()
                }

                class C : I {
                  @Throws()
                  override fun m() {
                    throw TestException()
                  }
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)

            assertEquals(1, findings.size)
            assertThat(findings[0].message, containsString("Exception \"TestException\" not handled"))
            assertEquals(SourceLocation(11, 5), findings[0].entity.location.source)
        }
    }

    @Nested
    inner class `Implementing an interface method with a lambda` {
        // A lambda SAM-converted to a functional interface inherits that interface method's declared
        // exceptions - it may throw those, but nothing more.

        @Test
        fun `Accept SAM lambda throwing what the interface declares`() {
            val code =
                """
                class TestException : Exception()

                fun interface Runner {
                  @Throws(TestException::class)
                  fun run()
                }

                fun fn() {
                  Runner {
                    throw TestException()
                  }
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)
            assertEquals(0, findings.size)
        }

        @Test
        fun `Error SAM lambda throwing beyond what the interface declares`() {
            val code =
                """
                class TestException : Exception()
                class OtherException : Exception()

                fun interface Runner {
                  @Throws(TestException::class)
                  fun run()
                }

                fun fn() {
                  Runner {
                    throw OtherException()
                  }
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)

            assertEquals(1, findings.size)
            assertThat(findings[0].message, containsString("Exception \"OtherException\" not handled"))
            assertEquals(SourceLocation(11, 5), findings[0].entity.location.source)
        }

        @Test
        fun `Error SAM lambda for an interface without throws throwing a checked exception`() {
            val code =
                """
                class TestException : Exception()

                fun fn() {
                  Runnable {
                    throw TestException()
                  }
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)

            assertEquals(1, findings.size)
            assertThat(findings[0].message, containsString("Exception \"TestException\" not handled"))
            assertEquals(SourceLocation(5, 5), findings[0].entity.location.source)
        }

        @Test
        fun `Accept SAM lambda of a Java interface throwing what its throws clause declares`() {
            val code =
                """
                fun fn() {
                  java.io.Closeable {
                    throw java.io.IOException()
                  }
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)
            assertEquals(0, findings.size)
        }

        @Test
        fun `Accept SAM lambda of a Java interface as implicit conversion throwing what its throws clause declares`() {
            val code =
                """
                fun withCloseable(closeable: java.io.Closeable) {}

                fun fn() {
                  withCloseable {
                    throw java.io.IOException()
                  }
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)
            assertEquals(0, findings.size)
        }

        @Test
        fun `Accept SAM lambda passed to a Java stdlib method throwing what the interface declares`() {
            // FutureTask's Callable constructor: call() declares `throws Exception`.
            val code =
                """
                fun fn() {
                  java.util.concurrent.FutureTask<String> {
                    throw java.io.IOException()
                  }
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)
            assertEquals(0, findings.size)
        }

        @Test
        fun `Accept SAM lambda of a Kotlin fun interface as implicit conversion throwing what it declares`() {
            val code =
                """
                class TestException : Exception()

                fun interface Runner {
                  @Throws(TestException::class)
                  fun run()
                }

                fun withRunner(runner: Runner) {}

                fun fn() {
                  withRunner {
                    throw TestException()
                  }
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)
            assertEquals(0, findings.size)
        }

        @Test
        fun `Error SAM lambda of a Java interface throwing beyond its throws clause`() {
            val code =
                """
                class TestException : Exception()

                fun fn() {
                  java.io.Closeable {
                    throw TestException()
                  }
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)

            assertEquals(1, findings.size)
            assertThat(findings[0].message, containsString("Exception \"TestException\" not handled"))
            assertEquals(SourceLocation(5, 5), findings[0].entity.location.source)
        }
    }

    @Nested
    inner class `Rethrowing a caught exception` {
        // `throw e` where `e` is a catch parameter only re-emits the checked exceptions that can
        // actually reach that clause: what the try block throws, narrowed to the catch type, minus
        // whatever earlier catch clauses already handle.

        @Test
        fun `Accept rethrowing when earlier clauses catch every checked exception the try can throw`() {
            val code =
                """
                class TestException : Exception()

                @Throws(TestException::class)
                fun doSomethingElse() {}

                fun doSomething() {
                  try {
                    doSomethingElse()
                  } catch (e: TestException) {
                    // known exception handled
                  } catch (e: Exception) {
                    throw e
                  }
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)
            assertEquals(0, findings.size)
        }

        @Test
        fun `Error rethrowing narrows to the checked exception no earlier clause catches`() {
            val code =
                """
                class TestException : Exception()
                class OtherException : Exception()

                @Throws(TestException::class, OtherException::class)
                fun doSomethingElse() {}

                fun doSomething() {
                  try {
                    doSomethingElse()
                  } catch (e: TestException) {
                    // only one known exception handled
                  } catch (e: Exception) {
                    throw e
                  }
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)

            assertEquals(1, findings.size)
            assertThat(findings[0].message, containsString("Exception \"OtherException\" not handled"))
            assertEquals(SourceLocation(13, 5), findings[0].entity.location.source)
        }

        @Test
        fun `Error rethrowing a catch-all over an uncaught checked exception`() {
            val code =
                """
                class TestException : Exception()

                @Throws(TestException::class)
                fun doSomethingElse() {}

                fun doSomething() {
                  try {
                    doSomethingElse()
                  } catch (e: Exception) {
                    throw e
                  }
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)

            assertEquals(1, findings.size)
            assertThat(findings[0].message, containsString("Exception \"TestException\" not handled"))
            assertEquals(SourceLocation(10, 5), findings[0].entity.location.source)
        }

        @Test
        fun `Accept rethrowing when the enclosing function declares the narrowed exception`() {
            val code =
                """
                class TestException : Exception()
                class OtherException : Exception()

                @Throws(TestException::class, OtherException::class)
                fun doSomethingElse() {}

                @Throws(OtherException::class)
                fun doSomething() {
                  try {
                    doSomethingElse()
                  } catch (e: TestException) {
                    // handled
                  } catch (e: Exception) {
                    throw e
                  }
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)
            assertEquals(0, findings.size)
        }

        @Test
        fun `Error calling a private function that rethrows contributes the narrowed exception`() {
            val code =
                """
                class TestException : Exception()
                class OtherException : Exception()

                @Throws(TestException::class, OtherException::class)
                fun doSomethingElse() {}

                private fun p() {
                  try {
                    doSomethingElse()
                  } catch (e: TestException) {
                    // handled
                  } catch (e: Exception) {
                    throw e
                  }
                }

                fun fn() {
                  p()
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)

            assertEquals(1, findings.size)
            assertThat(findings[0].message, containsString("Exception \"OtherException\" not handled"))
            assertEquals(SourceLocation(18, 3), findings[0].entity.location.source)
        }
    }

    @Nested
    inner class `Functions annotated with @ThrowsAsUnchecked` {
        // @ThrowsAsUnchecked(X) lets a function throw X in its body even though X is checked, while
        // callers treat X as unchecked (they need not handle it). Matched by simple name, so the
        // annotation can be declared anywhere.

        @Test
        fun `Accept throwing a listed exception in the body`() {
            val code =
                """
                class TestException : Exception()
                annotation class ThrowsAsUnchecked(vararg val exceptions: kotlin.reflect.KClass<out Throwable>)

                @ThrowsAsUnchecked(TestException::class)
                fun fn() {
                  throw TestException()
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)
            assertEquals(0, findings.size)
        }

        @Test
        fun `Accept calling a function that throws a listed exception`() {
            val code =
                """
                class TestException : Exception()
                annotation class ThrowsAsUnchecked(vararg val exceptions: kotlin.reflect.KClass<out Throwable>)

                @Throws(TestException::class)
                fun throwingFunction() {}

                @ThrowsAsUnchecked(TestException::class)
                fun fn() {
                  throwingFunction()
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)
            assertEquals(0, findings.size)
        }

        @Test
        fun `Error throwing a checked exception not listed in the annotation`() {
            val code =
                """
                class TestException : Exception()
                class OtherException : Exception()
                annotation class ThrowsAsUnchecked(vararg val exceptions: kotlin.reflect.KClass<out Throwable>)

                @ThrowsAsUnchecked(TestException::class)
                fun fn() {
                  throw OtherException()
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)

            assertEquals(1, findings.size)
            assertThat(findings[0].message, containsString("Exception \"OtherException\" not handled"))
            assertEquals(SourceLocation(7, 3), findings[0].entity.location.source)
        }

        @Test
        fun `Accept calling an annotated function without handling its exception`() {
            val code =
                """
                class TestException : Exception()
                annotation class ThrowsAsUnchecked(vararg val exceptions: kotlin.reflect.KClass<out Throwable>)

                @ThrowsAsUnchecked(TestException::class)
                fun throwsUnchecked() {
                  throw TestException()
                }

                fun fn() {
                  throwsUnchecked()
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)
            assertEquals(0, findings.size)
        }

        @Test
        fun `Accept calling a private annotated function without handling its exception`() {
            val code =
                """
                class TestException : Exception()
                annotation class ThrowsAsUnchecked(vararg val exceptions: kotlin.reflect.KClass<out Throwable>)

                @ThrowsAsUnchecked(TestException::class)
                private fun p() {
                  throw TestException()
                }

                fun fn() {
                  p()
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)
            assertEquals(0, findings.size)
        }

        @Test
        fun `Error calling a private annotated function that also throws an unlisted exception`() {
            val code =
                """
                class TestException : Exception()
                class OtherException : Exception()
                annotation class ThrowsAsUnchecked(vararg val exceptions: kotlin.reflect.KClass<out Throwable>)

                @Throws(OtherException::class)
                fun other() {}

                @ThrowsAsUnchecked(TestException::class)
                private fun p() {
                  other()
                  throw TestException()
                }

                fun fn() {
                  p()
                }
                """.trimIndent()

            val findings = subject.lintWithContext(env, code)

            assertEquals(1, findings.size)
            assertThat(findings[0].message, containsString("Exception \"OtherException\" not handled"))
            assertEquals(SourceLocation(15, 3), findings[0].entity.location.source)
        }
    }
}
