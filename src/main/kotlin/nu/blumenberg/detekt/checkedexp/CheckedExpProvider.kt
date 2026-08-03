package nu.blumenberg.detekt.checkedexp

import nu.blumenberg.detekt.checkedexp.rules.CheckedExpRule
import io.gitlab.arturbosch.detekt.api.Config
import io.gitlab.arturbosch.detekt.api.RuleSet
import io.gitlab.arturbosch.detekt.api.RuleSetProvider

class CheckedExpProvider : RuleSetProvider {
    override val ruleSetId: String = "checkedexp"

    override fun instance(config: Config): RuleSet = RuleSet(
        ruleSetId,
        listOf(
            CheckedExpRule(config),
        ),
    )
}
