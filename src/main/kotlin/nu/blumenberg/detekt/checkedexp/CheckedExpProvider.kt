package nu.blumenberg.detekt.checkedexp

import dev.detekt.api.RuleSet
import dev.detekt.api.RuleSetId
import dev.detekt.api.RuleSetProvider
import nu.blumenberg.detekt.checkedexp.rules.CheckedExpRule

class CheckedExpProvider : RuleSetProvider {
    override val ruleSetId = RuleSetId("checkedexp")

    override fun instance(): RuleSet = RuleSet(
        ruleSetId,
        listOf(
            ::CheckedExpRule,
        ),
    )
}
