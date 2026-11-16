package io.github.johanblumenberg.detekt.checkedexp.rules

import com.intellij.psi.PsiElement
import com.intellij.psi.PsiMethod
import dev.detekt.api.Config
import dev.detekt.api.Entity
import dev.detekt.api.Finding
import dev.detekt.api.RequiresAnalysisApi
import dev.detekt.api.Rule
import org.jetbrains.kotlin.analysis.api.KaExperimentalApi
import org.jetbrains.kotlin.analysis.api.KaSession
import org.jetbrains.kotlin.analysis.api.analyze
import org.jetbrains.kotlin.analysis.api.annotations.KaAnnotationValue
import org.jetbrains.kotlin.analysis.api.components.asKaType
import org.jetbrains.kotlin.analysis.api.components.declaredMemberScope
import org.jetbrains.kotlin.analysis.api.components.directlyOverriddenSymbols
import org.jetbrains.kotlin.analysis.api.resolution.singleFunctionCallOrNull
import org.jetbrains.kotlin.analysis.api.resolution.symbol
import org.jetbrains.kotlin.analysis.api.symbols.KaCallableSymbol
import org.jetbrains.kotlin.analysis.api.symbols.KaDeclarationSymbol
import org.jetbrains.kotlin.analysis.api.symbols.KaNamedFunctionSymbol
import org.jetbrains.kotlin.analysis.api.symbols.KaSamConstructorSymbol
import org.jetbrains.kotlin.analysis.api.symbols.KaSymbolModality
import org.jetbrains.kotlin.analysis.api.symbols.KaSymbolOrigin
import org.jetbrains.kotlin.analysis.api.symbols.KaValueParameterSymbol
import org.jetbrains.kotlin.analysis.api.symbols.markers.KaDeclarationContainerSymbol
import org.jetbrains.kotlin.analysis.api.types.KaClassType
import org.jetbrains.kotlin.analysis.api.types.KaFlexibleType
import org.jetbrains.kotlin.analysis.api.types.KaType
import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtCatchClause
import org.jetbrains.kotlin.psi.KtElement
import org.jetbrains.kotlin.psi.KtExpression
import org.jetbrains.kotlin.psi.KtLambdaExpression
import org.jetbrains.kotlin.psi.KtNameReferenceExpression
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtParameter
import org.jetbrains.kotlin.psi.KtThrowExpression
import org.jetbrains.kotlin.psi.KtTryExpression
import org.jetbrains.kotlin.psi.psiUtil.collectDescendantsOfType
import org.jetbrains.kotlin.psi.psiUtil.getParentOfType
import org.jetbrains.kotlin.psi.psiUtil.isAncestor

private val THROWS_CLASS_IDS = setOf(
    ClassId.fromString("kotlin/jvm/Throws"),
    ClassId.fromString("kotlin/Throws"),
)
private val RUNTIME_EXCEPTION = ClassId.fromString("kotlin/RuntimeException")
private val ERROR = ClassId.fromString("kotlin/Error")
private const val THROWS_AS_UNCHECKED_NAME = "ThrowsAsUnchecked"

class CheckedExpRule(config: Config) :
    Rule(
        config,
        "Enforces checked exceptions. A checked exception - thrown directly, or declared by a called " +
            "function via @Throws, a Java `throws` clause, an overridden interface method, or (for a " +
            "private function) inferred from its body - must be caught or declared by the enclosing scope.",
    ),
    RequiresAnalysisApi {
    override fun visitThrowExpression(expression: KtThrowExpression) {
        super.visitThrowExpression(expression)

        analyze(expression) {
            if (isInsidePrivateFunction(expression)) return
            val thrown = thrownCheckedExceptions(expression, emptySet())
            if (thrown.isEmpty()) return

            val handled = handledExceptions(expression)

            thrown
                .filterNot { exception -> handled.any { exception.isSubtypeOf(it) } }
                .forEach { exception ->
                    report(
                        Finding(
                            Entity.from(expression),
                            "Exception \"${exception.simpleName()}\" not handled",
                        ),
                    )
                }
        }
    }

    override fun visitCallExpression(expression: KtCallExpression) {
        super.visitCallExpression(expression)

        analyze(expression) {
            if (isInsidePrivateFunction(expression)) return
            val symbol = expression.resolveToCall()?.singleFunctionCallOrNull()?.symbol ?: return
            // Constructing a SAM instance (e.g. `Runnable { ... }`) does not invoke its method, so it
            // does not throw the method's exceptions here - they surface wherever it is later called.
            if (symbol is KaSamConstructorSymbol) return
            val declaredExceptions = checkedExceptions(symbol, expression)
            if (declaredExceptions.isEmpty()) return

            val handled = handledExceptions(expression)

            declaredExceptions
                .filterNot { exception -> handled.any { exception.isSubtypeOf(it) } }
                .forEach { exception ->
                    report(
                        Finding(
                            Entity.from(expression),
                            "Exception \"${exception.simpleName()}\" not handled",
                        ),
                    )
                }
        }
    }

    override fun visitNamedFunction(function: KtNamedFunction) {
        super.visitNamedFunction(function)

        if (!function.hasModifier(KtTokens.OVERRIDE_KEYWORD)) return
        analyze(function) {
            val symbol = function.symbol
            val declared = throwsExceptions(symbol)
            if (declared.isEmpty()) return

            // An override's @Throws may only narrow the overridden method's exceptions - each declared
            // exception must be permitted by it. Anything beyond that widens the contract.
            val permitted = overriddenExceptions(symbol, function)
            declared
                .filterNot { exception -> permitted.any { exception.isSubtypeOf(it) } }
                .forEach { exception ->
                    report(
                        Finding(
                            Entity.atName(function),
                            "@Throws on an override may only narrow the overridden method's exceptions; " +
                                "\"${exception.simpleName()}\" is not one of them.",
                        ),
                    )
                }
        }
    }
}

/**
 * A private function does not need to declare its checked exceptions; they are inferred from its
 * body instead. So anything escaping a private function is not an error there - it becomes part of
 * the function's inferred throws and is reported at the caller's call site instead.
 */
private fun KaSession.isInsidePrivateFunction(expression: KtExpression): Boolean =
    (enclosingScope(expression) as? KtNamedFunction)?.isPrivate() == true

/**
 * Exception types the enclosing scope is allowed to let escape: caught by an enclosing try, or
 * declared by the scope. A named function declares them via its own @Throws or - when it overrides
 * an interface method - via that method; a lambda declares them via the functional interface it is
 * SAM-converted to.
 */
private fun KaSession.handledExceptions(expression: KtExpression): List<KaType> {
    val boundary = enclosingScope(expression)
    val declared = when (boundary) {
        is KtNamedFunction -> permittedExceptions(boundary.symbol, expression) +
            throwsAsUncheckedExceptions(boundary.symbol)

        is KtLambdaExpression -> samInterfaceExceptions(boundary, expression)

        else -> emptyList()
    }

    return caughtExceptions(expression, boundary) + declared
}

/**
 * The exceptions a method may let escape: those it declares itself (a Kotlin @Throws or a Java
 * `throws` clause), or - when it declares none - those it inherits by overriding another method.
 */
private fun KaSession.permittedExceptions(symbol: KaDeclarationSymbol, useSite: KtElement): List<KaType> {
    val own = throwsExceptions(symbol) + javaThrowsExceptions(symbol, useSite)
    return declaredOrInherited(symbol, own, useSite)
}

/**
 * A method's declared exceptions: its own set when that is authoritative, or - only for a Kotlin
 * override with no @Throws of its own - those inherited from the method it overrides. Both a Java
 * method's `throws` clause and an explicit (even empty) @Throws are authoritative and never inherit,
 * so an override can narrow to nothing by writing `@Throws()`.
 */
private fun KaSession.declaredOrInherited(
    symbol: KaDeclarationSymbol,
    own: List<KaType>,
    useSite: KtElement,
): List<KaType> =
    if (symbol.isJavaMethod() || symbol.hasThrowsAnnotation()) {
        own
    } else {
        own.ifEmpty { overriddenExceptions(symbol, useSite) }
    }

private fun KaDeclarationSymbol.hasThrowsAnnotation(): Boolean =
    annotations.any { it.classId in THROWS_CLASS_IDS }

/**
 * Exceptions the method(s) a [symbol] overrides permit. When a method overrides several methods it
 * may only throw what they all permit, so we take the intersection: a checked exception is kept only
 * if every overridden method permits a supertype of it. Each overridden method's permitted set is
 * resolved recursively, so exceptions inherited through a chain of overrides are carried through.
 */
private fun KaSession.overriddenExceptions(symbol: KaDeclarationSymbol, useSite: KtElement): List<KaType> {
    val overridden = (symbol as? KaCallableSymbol)?.directlyOverriddenSymbols?.toList().orEmpty()
    if (overridden.isEmpty()) return emptyList()
    val permittedByEach = overridden.map { permittedExceptions(it, useSite) }
    return permittedByEach.flatten().filter { candidate ->
        permittedByEach.all { permitted -> permitted.any { candidate.isSubtypeOf(it) } }
    }
}

/** Exceptions declared by the functional interface a lambda is SAM-converted to, if any. */
@OptIn(KaExperimentalApi::class)
private fun KaSession.samInterfaceExceptions(lambda: KtLambdaExpression, useSite: KtElement): List<KaType> {
    val call = lambda.getParentOfType<KtCallExpression>(strict = true) ?: return emptyList()
    val functionCall = call.resolveToCall()?.singleFunctionCallOrNull() ?: return emptyList()
    val symbol = functionCall.symbol

    // The functional interface the lambda is converted to: the SAM constructor's return type for an
    // explicit conversion (`Closeable { ... }`), or the type of the parameter it is passed to for an
    // implicit one (`withCloseable { ... }`).
    val interfaceType = when (symbol) {
        is KaSamConstructorSymbol -> symbol.returnType
        else -> (functionCall.argumentMapping[lambda]?.symbol as? KaValueParameterSymbol)?.returnType
    } ?: return emptyList()

    // Read the exceptions declared by the interface's single abstract method - a Kotlin @Throws or a
    // Java `throws` clause - which covers both interface kinds and both explicit and implicit conversion.
    val abstractMethod = interfaceType.classType()?.symbol
        ?.let { it as? KaDeclarationContainerSymbol }
        ?.declaredMemberScope
        ?.callables
        ?.filterIsInstance<KaNamedFunctionSymbol>()
        ?.firstOrNull { it.modality == KaSymbolModality.ABSTRACT }
        ?: return emptyList()

    return throwsExceptions(abstractMethod) + javaThrowsExceptions(abstractMethod, useSite)
}

/**
 * The nearest enclosing scope a checked exception cannot statically escape: a named function, or a
 * lambda passed to a non-inline parameter. A lambda passed to an inline parameter is inlined into
 * its caller, so it is transparent - we skip it and keep looking outwards.
 */
private fun KaSession.enclosingScope(expression: KtExpression): KtElement? {
    var current: PsiElement? = expression.parent
    while (current != null) {
        when (current) {
            is KtNamedFunction -> return current
            is KtLambdaExpression -> if (!isInlinedLambda(current)) return current
        }
        current = current.parent
    }
    return null
}

/** True if [lambda] is passed to an inline parameter, meaning its body is inlined into the caller. */
private fun KaSession.isInlinedLambda(lambda: KtLambdaExpression): Boolean {
    val call = lambda.getParentOfType<KtCallExpression>(strict = true) ?: return false
    val functionCall = call.resolveToCall()?.singleFunctionCallOrNull() ?: return false
    if ((functionCall.symbol as? KaNamedFunctionSymbol)?.isInline != true) return false
    val parameter = functionCall.argumentMapping[lambda]?.symbol as? KaValueParameterSymbol ?: return false
    return !parameter.isNoinline && !parameter.isCrossinline
}

/**
 * Exception types caught by a try/catch between [expression] and [boundary]. A `try` only protects
 * code inside its own `try` block - not its `catch` or `finally` blocks - and clauses outside the
 * current scope do not apply, so we stop once we leave [boundary].
 */
private fun KaSession.caughtExceptions(expression: KtExpression, boundary: KtElement?): List<KaType> = buildList {
    var enclosing = expression.getParentOfType<KtTryExpression>(strict = true)
    while (enclosing != null && (boundary == null || boundary.isAncestor(enclosing))) {
        if (enclosing.tryBlock.isAncestor(expression)) {
            addAll(enclosing.catchClauses.mapNotNull { it.catchParameter?.typeReference?.type })
        }
        enclosing = enclosing.getParentOfType<KtTryExpression>(strict = true)
    }
}

/**
 * The checked (non-runtime, non-error) exception types a function is declared to throw: from a
 * Kotlin @Throws annotation, from the `throws` clause of a Java method (which the Analysis API does
 * not expose), or - for a private function - inferred from its body. [useSite] provides resolution
 * context for the Java-to-Kotlin type conversion; [visited] guards inference against recursion.
 */
private fun KaSession.checkedExceptions(
    symbol: KaDeclarationSymbol,
    useSite: KtElement,
    visited: Set<KtNamedFunction> = emptySet(),
): List<KaType> {
    val own = throwsExceptions(symbol) + javaThrowsExceptions(symbol, useSite) + inferredExceptions(symbol, visited)
    return declaredOrInherited(symbol, own, useSite).filter { isChecked(it) }
}

private fun KaSession.throwsExceptions(symbol: KaDeclarationSymbol): List<KaType> =
    symbol.annotations
        .filter { it.classId in THROWS_CLASS_IDS }
        .flatMap { annotation -> annotation.arguments }
        .flatMap { argument -> argument.expression.classLiteralTypes() }

/**
 * Exceptions a function is annotated to let escape as unchecked via @ThrowsAsUnchecked: permitted to
 * escape its body even though they are checked, and not propagated to callers. Matched by the
 * annotation's simple name, so the annotation can be declared in any package.
 */
private fun KaSession.throwsAsUncheckedExceptions(symbol: KaDeclarationSymbol): List<KaType> =
    symbol.annotations
        .filter { it.classId?.shortClassName?.asString() == THROWS_AS_UNCHECKED_NAME }
        .flatMap { annotation -> annotation.arguments }
        .flatMap { argument -> argument.expression.classLiteralTypes() }

/** Exception types from a Java method's `throws` clause, which the Analysis API does not expose. */
@OptIn(KaExperimentalApi::class)
private fun KaSession.javaThrowsExceptions(symbol: KaDeclarationSymbol, useSite: KtElement): List<KaType> =
    (symbol.psi as? PsiMethod)
        ?.throwsList
        ?.referencedTypes
        ?.mapNotNull { it.asKaType(useSite) }
        .orEmpty()

/** The checked exceptions escaping a private function's body, inferred as if it declared @Throws. */
private fun KaSession.inferredExceptions(symbol: KaDeclarationSymbol, visited: Set<KtNamedFunction>): List<KaType> {
    val function = (symbol.psi as? KtNamedFunction)?.takeIf { it.isPrivate() } ?: return emptyList()
    if (function in visited) return emptyList()
    val body = function.bodyExpression ?: return emptyList()
    // @ThrowsAsUnchecked exceptions are not propagated to callers, so they are excluded from what a
    // private function is inferred to throw.
    val unchecked = throwsAsUncheckedExceptions(symbol)
    return escapingExceptions(body, boundary = function, scope = function, visited = visited + function)
        .filterNot { exception -> unchecked.any { exception.isSubtypeOf(it) } }
}

/**
 * The checked exceptions that escape [container] - thrown directly or by a called function - minus
 * those caught by a try/catch within [boundary]. Only expressions whose enclosing scope is [scope]
 * count, so exceptions handled inside a nested lambda or local function are excluded.
 */
private fun KaSession.escapingExceptions(
    container: KtElement,
    boundary: KtElement,
    scope: KtElement?,
    visited: Set<KtNamedFunction>,
): List<KaType> {
    val thrown = container.collectDescendantsOfType<KtThrowExpression>()
        .filter { enclosingScope(it) == scope }
        .flatMap { throwExpression ->
            thrownCheckedExceptions(throwExpression, visited).filter { escapes(it, throwExpression, boundary) }
        }

    val called = container.collectDescendantsOfType<KtCallExpression>()
        .filter { enclosingScope(it) == scope }
        .flatMap { call ->
            val callee = call.resolveToCall()?.singleFunctionCallOrNull()?.symbol ?: return@flatMap emptyList()
            checkedExceptions(callee, call, visited).filter { escapes(it, call, boundary) }
        }

    return thrown + called
}

/**
 * The checked exceptions a `throw` contributes. A plain `throw` contributes its thrown type; a
 * rethrow of a catch parameter (`throw e`) contributes only the checked exceptions that can actually
 * reach that clause - what the try block throws, narrowed to the catch type, minus what earlier
 * catch clauses already handle.
 */
private fun KaSession.thrownCheckedExceptions(
    expression: KtThrowExpression,
    visited: Set<KtNamedFunction>,
): List<KaType> {
    val thrownExpression = expression.thrownExpression ?: return emptyList()
    val catchParameter = rethrownCatchParameter(thrownExpression)
    return if (catchParameter != null) {
        reachableExceptions(catchParameter, visited)
    } else {
        listOfNotNull(thrownExpression.expressionType?.takeIf { isChecked(it) })
    }
}

/** The checked exceptions a `throw e` of [catchParameter] can actually re-emit. */
private fun KaSession.reachableExceptions(catchParameter: KtParameter, visited: Set<KtNamedFunction>): List<KaType> {
    val catchClause = catchParameter.getParentOfType<KtCatchClause>(strict = true) ?: return emptyList()
    val tryExpression = catchClause.parent as? KtTryExpression ?: return emptyList()
    val catchType = catchParameter.typeReference?.type ?: return emptyList()
    val earlierTypes = tryExpression.catchClauses
        .takeWhile { it !== catchClause }
        .mapNotNull { it.catchParameter?.typeReference?.type }

    return escapingExceptions(tryExpression.tryBlock, tryExpression.tryBlock, enclosingScope(tryExpression), visited)
        .filter { it.isSubtypeOf(catchType) }
        .filterNot { exception -> earlierTypes.any { exception.isSubtypeOf(it) } }
}

/** The catch parameter a bare `throw e` re-throws, or null if [thrownExpression] is not such a rethrow. */
private fun rethrownCatchParameter(thrownExpression: KtExpression): KtParameter? {
    val name = (thrownExpression as? KtNameReferenceExpression)?.getReferencedName() ?: return null
    var current: PsiElement? = thrownExpression.parent
    while (current != null) {
        when (current) {
            is KtNamedFunction, is KtLambdaExpression -> return null
            is KtCatchClause -> current.catchParameter?.let { if (it.name == name) return it }
        }
        current = current.parent
    }
    return null
}

/** True if [exception] is not caught by any try/catch between [expression] and [boundary]. */
private fun KaSession.escapes(exception: KaType, expression: KtExpression, boundary: KtElement): Boolean =
    caughtExceptions(expression, boundary).none { exception.isSubtypeOf(it) }

private fun KaAnnotationValue.classLiteralTypes(): List<KaType> = when (this) {
    is KaAnnotationValue.ClassLiteralValue -> listOf(type)
    is KaAnnotationValue.ArrayValue -> values.flatMap { it.classLiteralTypes() }
    else -> emptyList()
}

private fun KtNamedFunction.isPrivate(): Boolean = hasModifier(KtTokens.PRIVATE_KEYWORD)

private fun KaDeclarationSymbol.isJavaMethod(): Boolean =
    origin == KaSymbolOrigin.JAVA_SOURCE || origin == KaSymbolOrigin.JAVA_LIBRARY

private fun KaSession.isChecked(type: KaType): Boolean =
    !type.isSubtypeOf(RUNTIME_EXCEPTION) && !type.isSubtypeOf(ERROR)

private fun KaType.simpleName(): String =
    classType()?.classId?.shortClassName?.asString() ?: toString()

/** The [KaClassType] of this type, unwrapping the flexible (platform) types that Java types produce. */
private fun KaType.classType(): KaClassType? = when (this) {
    is KaClassType -> this
    is KaFlexibleType -> lowerBound as? KaClassType
    else -> null
}
