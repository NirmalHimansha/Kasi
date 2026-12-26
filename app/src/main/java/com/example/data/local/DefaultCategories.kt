package com.example.data.local

import com.example.data.local.entity.CategoryEntity
import com.example.domain.model.CategoryKind

object DefaultCategories {
    fun list(): List<CategoryEntity> = listOf(
        CategoryEntity(name = "Food", kind = CategoryKind.EXPENSE, colorHex = 0xFFF59E0B, iconKey = "restaurant", isSystem = true, sortOrder = 1),
        CategoryEntity(name = "Groceries", kind = CategoryKind.EXPENSE, colorHex = 0xFF84CC16, iconKey = "shopping_cart", isSystem = true, sortOrder = 2),
        CategoryEntity(name = "Transport", kind = CategoryKind.EXPENSE, colorHex = 0xFF38BDF8, iconKey = "directions_bus", isSystem = true, sortOrder = 3),
        CategoryEntity(name = "Fuel", kind = CategoryKind.EXPENSE, colorHex = 0xFFFB923C, iconKey = "local_gas_station", isSystem = true, sortOrder = 4),
        CategoryEntity(name = "Utilities", kind = CategoryKind.EXPENSE, colorHex = 0xFFFACC15, iconKey = "bolt", isSystem = true, sortOrder = 5),
        CategoryEntity(name = "Mobile/Internet", kind = CategoryKind.EXPENSE, colorHex = 0xFF818CF8, iconKey = "wifi", isSystem = true, sortOrder = 6),
        CategoryEntity(name = "Rent", kind = CategoryKind.EXPENSE, colorHex = 0xFFA78BFA, iconKey = "home", isSystem = true, sortOrder = 7),
        CategoryEntity(name = "Health", kind = CategoryKind.EXPENSE, colorHex = 0xFFF43F5E, iconKey = "medical_services", isSystem = true, sortOrder = 8),
        CategoryEntity(name = "Education", kind = CategoryKind.EXPENSE, colorHex = 0xFF2DD4BF, iconKey = "school", isSystem = true, sortOrder = 9),
        CategoryEntity(name = "Shopping", kind = CategoryKind.EXPENSE, colorHex = 0xFFEC4899, iconKey = "shopping_bag", isSystem = true, sortOrder = 10),
        CategoryEntity(name = "Entertainment", kind = CategoryKind.EXPENSE, colorHex = 0xFFC084FC, iconKey = "movie", isSystem = true, sortOrder = 11),
        CategoryEntity(name = "Family", kind = CategoryKind.EXPENSE, colorHex = 0xFFFB7185, iconKey = "family_restroom", isSystem = true, sortOrder = 12),
        CategoryEntity(name = "Salary", kind = CategoryKind.INCOME, colorHex = 0xFF22C55E, iconKey = "payments", isSystem = true, sortOrder = 13),
        CategoryEntity(name = "Business income", kind = CategoryKind.INCOME, colorHex = 0xFF10B981, iconKey = "storefront", isSystem = true, sortOrder = 14),
        CategoryEntity(name = "Loan interest and charges", kind = CategoryKind.EXPENSE, colorHex = 0xFFEF4444, iconKey = "percent", isSystem = true, sortOrder = 15),
        CategoryEntity(name = "Other", kind = CategoryKind.BOTH, colorHex = 0xFF9CA3AF, iconKey = "category", isSystem = true, sortOrder = 16)
    )
}
