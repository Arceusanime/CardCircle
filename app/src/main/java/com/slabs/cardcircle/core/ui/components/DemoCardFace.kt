package com.slabs.cardcircle.core.ui.components

/** Presentation metadata for non-payable artwork. Never takes a full card number. */
class DemoCardFace(
    val issuer: String,
    val network: String,
    val ending: String? = null
) {
    init {
        require(ending == null || (ending.length == 4 && ending.all { it in '0'..'9' }))
        require(issuer.isNotBlank() && network.isNotBlank())
        require(listOf(issuer, network).all { label -> label.none { it.isDigit() } })
    }

    val maskedNumber = "\u2022\u2022\u2022\u2022 \u2022\u2022\u2022\u2022 \u2022\u2022\u2022\u2022 " + (ending ?: "\u2022\u2022\u2022\u2022")
}

