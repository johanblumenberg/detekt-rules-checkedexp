package nu.blumenberg.detekt.checkedexp.rules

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
import org.jetbrains.kotlin.analysis.api.types.KaClassType
import org.jetbrains.kotlin.analysis.api.types.KaType
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtTryExpression
import org.jetbrains.kotlin.psi.psiUtil.getParentOfType
import org.jetbrains.kotlin.psi.psiUtil.getStrictParentOfType

private val THROWS_CLASS_IDS = setOf(
    ClassId.fromString("kotlin/jvm/Throws"),
    ClassId.fromString("kotlin/Throws"),
)
private val RUNTIME_EXCEPTION = ClassId.fromString("kotlin/RuntimeException")
private val ERROR = ClassId.fromString("kotlin/Error")

class CheckedExpRule(config: Config) :
    Rule(
        config,
        "Reports calls to functions declaring checked exceptions (via @Throws) that are neither " +
            "caught nor re-declared by the caller.",
    ),
    RequiresAnalysisApi {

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

    /** Exception types the caller either catches (enclosing try) or re-declares (own @Throws). */
    private fun KaSession.handledExceptions(expression: KtCallExpression): List<KaType> {
        val caught = expression.getParentOfType<KtTryExpression>(strict = true)
            ?.catchClauses
            ?.mapNotNull { it.catchParameter?.typeReference?.type }
            .orEmpty()

        val declared = expression.getStrictParentOfType<KtNamedFunction>()
            ?.let { throwsExceptions(it.symbol) }
            .orEmpty()

        return caught + declared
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
