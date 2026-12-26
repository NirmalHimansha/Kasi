package com.example

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.DefaultCategories
import com.example.data.local.KasiDatabase
import com.example.data.local.entity.AccountEntity
import com.example.domain.model.AccountType
import com.example.domain.model.CurrencyCode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `app name is Kasi and INTERNET permission is absent`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Kasi", context.getString(R.string.app_name))
        val pm = context.packageManager
        val info = pm.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        val permissions = info.requestedPermissions?.toList().orEmpty()
        assertFalse(
            "INTERNET permission must not be present in offline app",
            permissions.contains(Manifest.permission.INTERNET)
        )
    }

    @Test
    fun `in memory room database inserts account and all 16 default categories`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, KasiDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            db.categoryDao().insertCategories(DefaultCategories.list())
            val categories = db.categoryDao().observeAllCategories().first()
            assertEquals(16, categories.size)

            val id = db.accountDao().insertAccount(
                AccountEntity(
                    name = "Cash Wallet",
                    type = AccountType.CASH,
                    currency = CurrencyCode.LKR,
                    openingBalanceCents = 250_000L,
                    colorHex = 0xFFF5A623,
                    iconKey = "wallet"
                )
            )
            val saved = db.accountDao().getAccountById(id)
            assertEquals("Cash Wallet", saved?.name)
            assertEquals(250_000L, saved?.openingBalanceCents)
        } finally {
            db.close()
        }
    }
}
