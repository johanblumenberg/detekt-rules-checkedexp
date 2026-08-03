package nu.blumenberg.detekt.checkedexp.rules

import io.gitlab.arturbosch.detekt.api.Config
import io.gitlab.arturbosch.detekt.api.Debt
import io.gitlab.arturbosch.detekt.api.DetektVisitor
import io.gitlab.arturbosch.detekt.api.Issue
import io.gitlab.arturbosch.detekt.api.Rule
import io.gitlab.arturbosch.detekt.api.Severity
import io.gitlab.arturbosch.detekt.api.internal.RequiresTypeResolution
import io.gitlab.arturbosch.detekt.rules.fqNameOrNull
import org.jetbrains.kotlin.descriptors.DeclarationDescriptor
import org.jetbrains.kotlin.name.FqName
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtClassLiteralExpression
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtTypeReference
import org.jetbrains.kotlin.resolve.BindingContext
import org.jetbrains.kotlin.resolve.bindingContextUtil.getReferenceTargets
import org.jetbrains.kotlin.resolve.descriptorUtil.fqNameOrNull

private val ThrowsFqName = FqName("kotlin.jvm.Throws")

@RequiresTypeResolution
class CheckedExpRule(config: Config) : Rule(config) {
    override val issue = Issue(
        javaClass.simpleName,
        Severity.Defect,
        "This rule reports problems using JsonValueAssertions assertions in tests.",
        Debt.FIVE_MINS,
    )

    private fun KtTypeReference.fqNameOrNull(bindingContext: BindingContext): FqName? {
        return bindingContext[BindingContext.TYPE, this]?.fqNameOrNull()
    }

    inner class FunctionContextVisitor : DetektVisitor() {
        override fun visitCallExpression(expression: KtCallExpression) {
            println("visitCallExpression(): ${expression.calleeExpression?.text}")

            val annotations = expression.calleeExpression?.getReferenceTargets(bindingContext)?.mapNotNull {
                it.annotations.findAnnotation(ThrowsFqName)
            }?.flatMap {
                it.allValueArguments.values
            }
            println(annotations)
        }
    }

    override fun visitNamedFunction(function: KtNamedFunction) {
        println("visitNamedFunction(): ${function.name}")

        if (function.bodyBlockExpression != null) {
            val throwsAnnotations = function.annotationEntries.filter {
                it.typeReference?.fqNameOrNull(bindingContext) == ThrowsFqName
            }.filterNotNull()

            val exceptions = throwsAnnotations.flatMap { ann ->
                ann.valueArguments.mapNotNull { arg ->
                    when (val value = arg.getArgumentExpression()) {
                        is KtClassLiteralExpression -> {
                            value.receiverExpression?.getReferenceTargets(bindingContext)?.mapNotNull(
                                DeclarationDescriptor::fqNameOrNull
                            )
                        }
                        else -> null
                    }
                }.flatten()
            }
            println(" -> Throws($exceptions)")

            val ctx = FunctionContextVisitor()
            ctx.visitNamedFunction(function)
        }
    }

    /*
    override fun visitCallExpression(expression: KtCallExpression) {
        super.visitCallExpression(expression)

        val callNameText = expression.getCallNameExpression()?.text
        val callNameFqName = expression.getResolvedCall(bindingContext)?.resultingDescriptor?.fqNameOrNull()

        rules.forEach {
            if (callNameText == it.callNameText) {
                if (callNameFqName == null) {
                    val loc = Entity.from(expression).location.let { l -> "${l.filePath.absolutePath}:${l.source}" }
                    val exp = expression.getCall(bindingContext).toString()
                    throw RuntimeException("Unable to parse expression: \"$exp\" $loc")
                }
                if (callNameFqName == it.callNameFqName) {
                    val argTypeFqName = expression.getArgumentByParameterIndex(it.argIndex, bindingContext)
                        .getOrNull(0)
                        ?.getArgumentExpression()
                        ?.getType(bindingContext)
                        ?.fqNameOrNull()

                    if (argTypeFqName == JsonValueFqName) {
                        report(
                            CodeSmell(
                                issue,
                                Entity.from(expression),
                                message =
                                    "Using ${it.callNameText} with JsonValue argument. Change to use JsonValueAssertions.${it.callNameText}.",
                            ),
                        )
                    }
                }
            }
        }
    }
    */
}
