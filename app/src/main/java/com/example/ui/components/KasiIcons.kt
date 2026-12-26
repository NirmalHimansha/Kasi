package com.example.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.FamilyRestroom
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Percent
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.domain.model.AccountType

object KasiIcons {
    val allIconOptions: List<Pair<String, ImageVector>> = listOf(
        "wallet" to Icons.Rounded.AccountBalanceWallet,
        "bank" to Icons.Rounded.AccountBalance,
        "savings" to Icons.Rounded.Savings,
        "credit_card" to Icons.Rounded.CreditCard,
        "restaurant" to Icons.Rounded.Restaurant,
        "shopping_cart" to Icons.Rounded.ShoppingCart,
        "directions_bus" to Icons.Rounded.DirectionsBus,
        "local_gas_station" to Icons.Rounded.LocalGasStation,
        "bolt" to Icons.Rounded.Bolt,
        "wifi" to Icons.Rounded.Wifi,
        "home" to Icons.Rounded.Home,
        "medical_services" to Icons.Rounded.MedicalServices,
        "school" to Icons.Rounded.School,
        "shopping_bag" to Icons.Rounded.ShoppingBag,
        "movie" to Icons.Rounded.Movie,
        "family_restroom" to Icons.Rounded.FamilyRestroom,
        "payments" to Icons.Rounded.Payments,
        "storefront" to Icons.Rounded.Storefront,
        "percent" to Icons.Rounded.Percent,
        "category" to Icons.Rounded.Category
    )

    val colorPalette: List<Long> = listOf(
        0xFFF5A623, // Amber
        0xFF22C55E, // Emerald
        0xFF38BDF8, // Sky
        0xFFA78BFA, // Violet
        0xFFFB7185, // Rose
        0xFF2DD4BF, // Teal
        0xFFFB923C, // Orange
        0xFF84CC16, // Lime
        0xFF818CF8, // Indigo
        0xFFEC4899, // Pink
        0xFFFACC15, // Gold
        0xFF9CA3AF  // Slate
    )

    fun byKey(key: String): ImageVector =
        allIconOptions.firstOrNull { it.first == key }?.second ?: Icons.Rounded.Category

    fun defaultKeyForAccount(type: AccountType): String = when (type) {
        AccountType.CASH -> "wallet"
        AccountType.BANK -> "bank"
        AccountType.SAVINGS -> "savings"
        AccountType.CREDIT_CARD -> "credit_card"
    }
}
