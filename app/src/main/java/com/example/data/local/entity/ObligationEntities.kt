package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.domain.model.CurrencyCode

enum class InterestMethod(val label: String) {
    REDUCING("Reducing balance"),
    FLAT("Flat rate")
}

enum class InstallmentStatus(val label: String) {
    PENDING("Pending"),
    PARTIAL("Partial"),
    PAID("Paid"),
    SKIPPED("Skipped")
}

enum class DebtDirection(val label: String) {
    LENT("I lent"),
    BORROWED("I borrowed")
}

enum class DebtStatus(val label: String) {
    OPEN("Open"),
    SETTLED("Settled"),
    WRITTEN_OFF("Written off")
}

@Entity(
    tableName = "credit_card_details",
    foreignKeys = [
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["accountId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["defaultPaymentAccountId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["accountId"], unique = true),
        Index(value = ["defaultPaymentAccountId"])
    ]
)
data class CreditCardDetailEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val accountId: Long,
    val creditLimitCents: Long,
    val statementDay: Int = 15,
    val dueDay: Int = 5,
    val minPaymentBps: Int = 500, // 5.00%
    val defaultPaymentAccountId: Long? = null,
    val issuerName: String = "",
    val lastFourDigits: String = ""
)

@Entity(
    tableName = "loans",
    foreignKeys = [
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["disbursementAccountId"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["linkedCardAccountId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index("disbursementAccountId"),
        Index("linkedCardAccountId")
    ]
)
data class LoanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val lenderName: String,
    val currency: CurrencyCode,
    val principalCents: Long,
    val annualRateBps: Int, // basis points, e.g. 1450 = 14.50%
    val method: InterestMethod,
    val termMonths: Int,
    val startDateEpochDay: Long,
    val installmentCents: Long,
    val dueDay: Int,
    val disbursementAccountId: Long? = null,
    val linkedCardAccountId: Long? = null,
    val isExistingOpening: Boolean = false,
    val openingOutstandingCents: Long = 0L,
    val isClosed: Boolean = false,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "loan_installments",
    foreignKeys = [
        ForeignKey(
            entity = LoanEntity::class,
            parentColumns = ["id"],
            childColumns = ["loanId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index("loanId"),
        Index("dueDateEpochDay")
    ]
)
data class LoanInstallmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val loanId: Long,
    val installmentNumber: Int,
    val dueDateEpochDay: Long,
    val principalCents: Long,
    val interestCents: Long,
    val isUserEdited: Boolean = false,
    val paidGroupId: String? = null,
    val status: InstallmentStatus = InstallmentStatus.PENDING
)

@Entity(
    tableName = "debts",
    foreignKeys = [
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["accountId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index("accountId"),
        Index("personName"),
        Index("dueDateEpochDay")
    ]
)
data class DebtEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val personName: String,
    val direction: DebtDirection,
    val currency: CurrencyCode,
    val amountCents: Long,
    val accountId: Long? = null,
    val dateEpochDay: Long,
    val dueDateEpochDay: Long? = null,
    val isExistingOpening: Boolean = false,
    val writeOffCents: Long = 0L,
    val status: DebtStatus = DebtStatus.OPEN,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis()
)
