package com.example.data.local

import androidx.room.TypeConverter
import com.example.domain.model.AccountType
import com.example.domain.model.CategoryKind
import com.example.domain.model.CurrencyCode
import com.example.domain.model.TransactionType

class KasiConverters {
    @TypeConverter
    fun fromAccountType(value: AccountType): String = value.name

    @TypeConverter
    fun toAccountType(value: String): AccountType = AccountType.valueOf(value)

    @TypeConverter
    fun fromCurrencyCode(value: CurrencyCode): String = value.name

    @TypeConverter
    fun toCurrencyCode(value: String): CurrencyCode = CurrencyCode.valueOf(value)

    @TypeConverter
    fun fromCategoryKind(value: CategoryKind): String = value.name

    @TypeConverter
    fun toCategoryKind(value: String): CategoryKind = CategoryKind.valueOf(value)

    @TypeConverter
    fun fromTransactionType(value: TransactionType): String = value.name

    @TypeConverter
    fun toTransactionType(value: String): TransactionType = TransactionType.valueOf(value)
}
