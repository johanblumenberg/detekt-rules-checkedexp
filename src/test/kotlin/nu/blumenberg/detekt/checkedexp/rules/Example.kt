package nu.blumenberg.detekt.checkedexp.rules

class TestException : Exception()

@Throws(TestException::class)
fun throwingFunction() {}

@Throws(TestException::class)
fun fn() {
    throwingFunction()
}
