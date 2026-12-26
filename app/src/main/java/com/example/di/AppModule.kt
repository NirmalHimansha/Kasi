package com.example.di

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.local.DefaultCategories
import com.example.data.local.KasiDatabase
import com.example.data.local.dao.AccountDao
import com.example.data.local.dao.CategoryDao
import com.example.data.local.dao.CreditCardDetailDao
import com.example.data.local.dao.DebtDao
import com.example.data.local.dao.LoanDao
import com.example.data.local.dao.TransactionDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.time.ZoneId
import javax.inject.Singleton

private val Context.kasiDataStore: DataStore<Preferences> by preferencesDataStore(name = "kasi_settings")

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideKasiDatabase(
        @ApplicationContext context: Context
    ): KasiDatabase {
        return Room.databaseBuilder(
            context,
            KasiDatabase::class.java,
            KasiDatabase.DB_NAME
        )
            .addMigrations(KasiDatabase.MIGRATION_1_2)
            .addCallback(object : RoomDatabase.Callback() {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    super.onCreate(db)
                    DefaultCategories.list().forEach { cat ->
                        val values = ContentValues().apply {
                            put("name", cat.name)
                            putNull("parentId")
                            put("kind", cat.kind.name)
                            put("colorHex", cat.colorHex)
                            put("iconKey", cat.iconKey)
                            put("isSystem", if (cat.isSystem) 1 else 0)
                            put("isArchived", if (cat.isArchived) 1 else 0)
                            put("sortOrder", cat.sortOrder)
                        }
                        db.insert("categories", SQLiteDatabase.CONFLICT_IGNORE, values)
                    }
                }
            })
            .build()
    }

    @Provides
    fun provideAccountDao(db: KasiDatabase): AccountDao = db.accountDao()

    @Provides
    fun provideCategoryDao(db: KasiDatabase): CategoryDao = db.categoryDao()

    @Provides
    fun provideTransactionDao(db: KasiDatabase): TransactionDao = db.transactionDao()

    @Provides
    fun provideCreditCardDetailDao(db: KasiDatabase): CreditCardDetailDao = db.creditCardDetailDao()

    @Provides
    fun provideLoanDao(db: KasiDatabase): LoanDao = db.loanDao()

    @Provides
    fun provideDebtDao(db: KasiDatabase): DebtDao = db.debtDao()

    @Provides
    @Singleton
    fun provideDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        context.kasiDataStore

    @Provides
    @Singleton
    fun provideZoneId(): ZoneId = ZoneId.systemDefault()
}
