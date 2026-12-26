package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.entity.CategoryEntity
import com.example.data.repository.CategoryRepository
import com.example.domain.model.CategoryKind
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class CategoryGroup(
    val parent: CategoryEntity,
    val subcategories: List<CategoryEntity>
)

data class CategoriesUiState(
    val isLoading: Boolean = true,
    val activeGroups: List<CategoryGroup> = emptyList(),
    val archivedCategories: List<CategoryEntity> = emptyList(),
    val parentOptions: List<CategoryEntity> = emptyList()
)

@HiltViewModel
class CategoriesViewModel @Inject constructor(
    private val categoryRepository: CategoryRepository
) : ViewModel() {

    val uiState: StateFlow<CategoriesUiState> = categoryRepository.allCategories
        .map { all ->
            val active = all.filter { !it.isArchived }
            val archived = all.filter { it.isArchived }
            val parents = active.filter { it.parentId == null }
            val childrenByParent = active.filter { it.parentId != null }.groupBy { it.parentId }
            val groups = parents.map { parent ->
                CategoryGroup(
                    parent = parent,
                    subcategories = childrenByParent[parent.id].orEmpty()
                )
            }
            CategoriesUiState(
                isLoading = false,
                activeGroups = groups,
                archivedCategories = archived,
                parentOptions = parents
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = CategoriesUiState()
        )

    fun saveCategory(
        existingId: Long,
        name: String,
        parentId: Long?,
        kind: CategoryKind,
        colorHex: Long,
        iconKey: String
    ) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            if (existingId == 0L) {
                categoryRepository.insert(
                    CategoryEntity(
                        name = trimmed,
                        parentId = parentId,
                        kind = kind,
                        colorHex = colorHex,
                        iconKey = iconKey,
                        isSystem = false,
                        isArchived = false,
                        sortOrder = 50
                    )
                )
            } else {
                val existing = categoryRepository.getById(existingId) ?: return@launch
                categoryRepository.update(
                    existing.copy(
                        name = trimmed,
                        parentId = if (existing.id == parentId) null else parentId,
                        kind = kind,
                        colorHex = colorHex,
                        iconKey = iconKey
                    )
                )
            }
        }
    }

    fun toggleArchive(category: CategoryEntity) {
        viewModelScope.launch {
            categoryRepository.setArchived(category.id, !category.isArchived)
        }
    }
}
