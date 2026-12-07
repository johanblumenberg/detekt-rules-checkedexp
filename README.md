# detekt-rules-checkedexp

A [Detekt](https://detekt.dev) rule set that brings Java-style checked exceptions to Kotlin.
A checked exception (any exception that is not a `RuntimeException` or an `Error`) must be
caught or declared with `@Throws` by the enclosing function.

```kotlin
class ParseException : Exception()

@Throws(ParseException::class)
fun parse(s: String): Int = s.toIntOrNull() ?: throw ParseException()

fun total(values: List<String>): Int =
    values.sumOf { parse(it) }  // Exception "ParseException" not handled
```

## Usage

Requires Detekt 2.0 (built against `2.0.0-alpha.6`, Kotlin 2.3). The rule uses type resolution.

Add the plugin, with Gradle:

```kotlin
dependencies {
    detektPlugins("io.github.johanblumenberg.detekt:detekt-rules-checkedexp:0.1.0")
}
```

Enable the rule in your Detekt config:

```yaml
checkedexp:
  CheckedExpRule:
    active: true
```

## What is checked

An exception is reported where it can escape a function without being caught or declared. Exceptions are
picked up from:

- `throw` expressions
- calls to functions annotated with `@Throws`
- calls to Java methods with a `throws` clause
- overridden methods, which inherit the `@Throws` of the method they override

Further behaviour:

- **Private functions** don't need `@Throws`. Their exceptions are inferred from the body and reported
  at the call site instead.
- **Lambdas** passed to inline functions are transparent. Other lambdas may only throw what the
  functional interface they are converted to declares.
- **Rethrowing** a caught exception (`catch (e: Exception) { throw e }`) only counts the checked
  exceptions that can actually reach that `catch`.
- **Overrides** may narrow the overridden method's exceptions but not widen them. `@Throws()` narrows
  to none.
- **`@ThrowsAsUnchecked(X::class)`** lets a function throw `X` without declaring it, and callers don't
  need to handle it. Declare the annotation yourself in any package. It is matched by name:

  ```kotlin
  annotation class ThrowsAsUnchecked(vararg val exceptions: KClass<out Throwable>)
  ```

## Verifying releases

Releases are signed with the GPG key
`259C 0EB5 7D95 3D97 0AE8  5AC2 DDCD C2E4 A249 4F82`
(available on keyserver.ubuntu.com), and the jars carry GitHub build provenance:

```sh
gh attestation verify detekt-rules-checkedexp-0.1.0.jar --repo johanblumenberg/detekt-rules-checkedexp
```

The build is reproducible: building the release tag with the same JDK produces identical jars.

## License

[Apache License 2.0](LICENSE)
