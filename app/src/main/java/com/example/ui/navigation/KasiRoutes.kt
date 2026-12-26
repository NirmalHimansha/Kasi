package com.example.ui.navigation

import kotlinx.serialization.Serializable

sealed interface KasiRoute {
    @Serializable
    data object Dashboard : KasiRoute

    @Serializable
    data object Transactions : KasiRoute

    @Serializable
    data object Accounts : KasiRoute

    @Serializable
    data object LoansHub : KasiRoute

    @Serializable
    data object More : KasiRoute

    @Serializable
    data object Categories : KasiRoute

    @Serializable
    data class AccountEditor(
        val accountId: Long = 0L,
        val initialTypeName: String? = null
    ) : KasiRoute

    @Serializable
    data class CreditCardDetail(val accountId: Long) : KasiRoute

    @Serializable
    data class LoanDetail(val loanId: Long) : KasiRoute
}
