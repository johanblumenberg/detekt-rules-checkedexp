package io.github.johanblumenberg.detekt.checkedexp

import dev.detekt.api.Config
import dev.detekt.api.ConfigValidator
import dev.detekt.api.Notification

class CheckedExpConfigValidator : ConfigValidator {
    override val id: String = "CheckedExpConfigValidator"

    override fun validate(config: Config): Collection<Notification> {
        return emptyList()
    }
}
