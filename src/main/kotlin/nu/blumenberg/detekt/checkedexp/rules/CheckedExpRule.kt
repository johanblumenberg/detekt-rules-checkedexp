package nu.blumenberg.detekt.checkedexp.rules

import com.intellij.psi.PsiElement
import dev.detekt.api.Config
import dev.detekt.api.Entity
import dev.detekt.api.Finding
import dev.detekt.api.RequiresAnalysisApi
import dev.detekt.api.Rule
import org.jetbrains.kotlin.analysis.api.KaSession
import org.jetbrains.kotlin.analysis.api.analyze
import org.jetbrains.kotlin.analysis.api.annotations.KaAnnotationValue
import org.jetbrains.kotlin.analysis.api.resolution.singleFunctionCallOrNull
import org.jetbrains.kotlin.analysis.api.resolution.symbol
import org.jetbrains.kotlin.analysis.api.symbols.KaDeclarationSymbol
import org.jetbrains.kotlin.analysis.api.symbols.KaNamedFunctionSymbol
import org.jetbrains.kotlin.analysis.api.symbols.KaValueParameterSymbol
import org.jetbrains.kotlin.analysis.api.types.KaClassType
import org.jetbrains.kotlin.analysis.api.types.KaType
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtElement
import org.jetbrains.kotlin.psi.KtExpression
import org.jetbrains.kotlin.psi.KtLambdaExpression
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtThrowExpression
import org.jetbrains.kotlin.psi.KtTryExpression
import org.jetbrains.kotlin.psi.psiUtil.getParentOfType
import org.jetbrains.kotlin.psi.psiUtil.isAncestor

private val THROWS_CLASS_IDS = setOf(
    ClassId.fromString("kotlin/jvm/Throws"),
    ClassId.fromString("kotlin/Throws"),
)
private val RUNTIME_EXCEPTION = ClassId.fromString("kotlin/RuntimeException")
private val ERROR = ClassId.fromString("kotlin/Error")

class CheckedExpRule(config: Config) :
    Rule(
        config,
        "Reports checked exceptions - thrown directly or declared via @Throws on a called " +
            "function - that are neither caught nor re-declared by the enclosing function.",
    ),
    RequiresAnalysisApi {
    override fun visitThrowExpression(expression: KtThrowExpression) {
        super.visitThrowExpression(expression)

        analyze(expression) {
            val thrownType = expression.thrownExpression?.expressionType ?: return
            if (!isChecked(thrownType)) return

            val handled = handledExceptions(expression)
            if (handled.any { thrownType.isSubtypeOf(it) }) return

            report(
                Finding(
                    Entity.from(expression),
                    "Exception \"${thrownType.simpleName()}\" not handled",
                ),
            )
        }
    }

    override fun visitCallExpression(expression: KtCallExpression) {
        super.visitCallExpression(expression)

        analyze(expression) {
            val symbol = expression.resolveToCall()?.singleFunctionCallOrNull()?.symbol ?: return
            val declaredExceptions = checkedExceptions(symbol)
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

    /** Exception types the enclosing scope either catches (enclosing try) or re-declares (own @Throws). */
    private fun KaSession.handledExceptions(expression: KtExpression): List<KaType> {
        val boundary = enclosingScope(expression)
        val declared = (boundary as? KtNamedFunction)
            ?.let { throwsExceptions(it.symbol) }
            .orEmpty()

        return caughtExceptions(expression, boundary) + declared
    }

    /**
     * The nearest enclosing scope a checked exception cannot statically escape: a named function, or
     * a lambda passed to a non-inline parameter. A lambda passed to an inline parameter is inlined
     * into its caller, so it is transparent - we skip it and keep looking outwards.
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
     * Exception types caught by a try/catch between [expression] and [boundary]. A `try` only
     * protects code inside its own `try` block - not its `catch` or `finally` blocks - and clauses
     * outside the current scope do not apply, so we stop once we leave [boundary].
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
}

/** The checked (non-runtime, non-error) exception types listed in a symbol's @Throws annotations. */
private fun KaSession.checkedExceptions(symbol: KaDeclarationSymbol): List<KaType> =
    throwsExceptions(symbol).filter { isChecked(it) }

private fun KaSession.throwsExceptions(symbol: KaDeclarationSymbol): List<KaType> =
    symbol.annotations
        .filter { it.classId in THROWS_CLASS_IDS }
        .flatMap { annotation -> annotation.arguments }
        .flatMap { argument -> argument.expression.classLiteralTypes() }

private fun KaAnnotationValue.classLiteralTypes(): List<KaType> = when (this) {
    is KaAnnotationValue.ClassLiteralValue -> listOf(type)
    is KaAnnotationValue.ArrayValue -> values.flatMap { it.classLiteralTypes() }
    else -> emptyList()
}

private fun KaSession.isChecked(type: KaType): Boolean =
    !type.isSubtypeOf(RUNTIME_EXCEPTION) && !type.isSubtypeOf(ERROR)

private fun KaType.simpleName(): String =
    (this as? KaClassType)?.classId?.shortClassName?.asString() ?: toString()
