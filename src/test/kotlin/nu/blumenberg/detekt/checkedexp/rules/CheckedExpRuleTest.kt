package nu.blumenberg.detekt.checkedexp.rules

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

    // @Throws on interfaces
}
