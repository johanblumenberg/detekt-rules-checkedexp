package nu.blumenberg.detekt.checkedexp

import io.gitlab.arturbosch.detekt.api.Config
import io.gitlab.arturbosch.detekt.api.ConfigValidator
import io.gitlab.arturbosch.detekt.api.Notification

class CheckedExpConfigValidator : ConfigValidator {
    override val id: String = "CheckedExpConfigValidator"

    override fun validate(config: Config): Collection<Notification> {
        return emptyList()
    }
}
