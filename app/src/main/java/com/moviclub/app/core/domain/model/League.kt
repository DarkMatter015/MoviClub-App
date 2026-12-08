package com.moviclub.app.core.domain.model

enum class League(
    val displayName: String,
    val minPoints: Int,
    val maxPoints: Int?
) {
    BRONZE("Bronze", 0, 499),
    SILVER("Prata", 500, 1499),
    GOLD("Ouro", 1500, 2999),
    DIAMOND("Diamante", 3000, null)
}