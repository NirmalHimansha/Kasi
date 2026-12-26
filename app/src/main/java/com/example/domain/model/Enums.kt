package com.example.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class AccountType(val label: String) {
    CASH("Cash Wallet"),
    BANK("Bank Account"),
    SAVINGS("Savings"),
    CREDIT_CARD("Credit Card")
}

@Serializable
enum class CurrencyCode(val code: String, val symbol: String) {
    LKR("LKR", "Rs."),
    USD("USD", "$")
}

@Serializable
enum class CategoryKind(val label: String) {
    EXPENSE("Expense"),
    INCOME("Income"),
    BOTH("Both")
}

@Serializable
enum class TransactionType(val label: String) {
    INCOME("Income"),
    EXPENSE("Expense"),
    TRANSFER("Transfer"),
    FEE("Fee"),
    LOAN_DISBURSEMENT("Loan Received"),
    LOAN_PRINCIPAL("Loan Capital"),
    LOAN_INTEREST("Loan Interest"),
    DEBT_LENT("Money Lent"),
    DEBT_BORROWED("Money Borrowed"),
    DEBT_REPAY_IN("Repayment Received"),
    DEBT_REPAY_OUT("Repayment Paid");

    val countsAsIncomeReport: Boolean
        get() = this == INCOME

    val countsAsExpenseReport: Boolean
        get() = this == EXPENSE || this == FEE || this == LOAN_INTEREST
}

@Serializable
enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    DARK("Dark"),
    LIGHT("Light")
}
