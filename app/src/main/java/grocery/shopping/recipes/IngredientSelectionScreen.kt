package grocery.shopping.recipes

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateSetOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import grocery.shopping.R
import grocery.shopping.data.GroceryItems

private val SelectionRowShape = RoundedCornerShape(12.dp)

/**
 * Full-screen picker allowing the user to select which recipe ingredients to add to a
 * shopping list using per-item square checkboxes and a "Select all" checkbox.
 *
 * Uses [isNewList] flag to indicate whether the selected items will create a new list
 * or be merged into an existing one.
 */
@Composable
fun IngredientSelectionScreen(
    ingredients: List<GroceryItems>,
    targetListName: String,
    isNewList: Boolean,
    isProcessing: Boolean,
    onBack: () -> Unit,
    onConfirm: (List<GroceryItems>) -> Unit,
) {
    // O(1) SnapshotStateSet of selected indices, all selected by default.
    val selectedIndices = remember(ingredients) {
        mutableStateSetOf<Int>().apply {
            for (i in ingredients.indices) {
                add(i)
            }
        }
    }

    val xLabel = stringResource(R.string.x_string)
    val itemKeys = remember(ingredients) {
        val counts = HashMap<String, Int>(ingredients.size)
        ingredients.map { item ->
            val count = (counts[item.name] ?: 0) + 1
            counts[item.name] = count
            if (count == 1) item.name else "${item.name}#$count"
        }
    }

    val selectedCount = selectedIndices.size
    val allSelected = ingredients.isNotEmpty() && (selectedCount == ingredients.size)
    val checkAllState = when {
        allSelected -> ToggleableState.On
        selectedCount > 0 -> ToggleableState.Indeterminate
        else -> ToggleableState.Off
    }

    val toggleAll: () -> Unit = {
        if (allSelected) {
            selectedIndices.clear()
        } else {
            for (i in ingredients.indices) {
                selectedIndices.add(i)
            }
        }
    }

    BackHandler(enabled = !isProcessing, onBack = onBack)

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(stringResource(R.string.select_ingredients_title))
                            Text(
                                text = if (isNewList) {
                                    targetListName
                                } else {
                                    stringResource(
                                        R.string.add_selected_to_list_subtitle,
                                        targetListName,
                                    )
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack, enabled = !isProcessing) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.back),
                            )
                        }
                    },
                )
            },
            bottomBar = {
                Surface(
                    tonalElevation = 3.dp,
                    shadowElevation = 6.dp,
                ) {
                    Button(
                        onClick = {
                            val selectedSnapshot = selectedIndices.toSet()
                            val chosen = ingredients.filterIndexed { index, _ ->
                                index in selectedSnapshot
                            }
                            onConfirm(chosen)
                        },
                        enabled = (selectedCount > 0) && !isProcessing,
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        if (isProcessing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text(
                            text = stringResource(
                                R.string.add_selected_ingredients,
                                selectedCount,
                            ),
                        )
                    }
                }
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                // Check-all header row (aligned with card checkboxes)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !isProcessing, onClick = toggleAll)
                        .padding(horizontal = 32.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "${stringResource(R.string.select_all)} ($selectedCount/${ingredients.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    TriStateCheckbox(
                        state = checkAllState,
                        onClick = if (!isProcessing) toggleAll else null,
                    )
                }

                HorizontalDivider()

                val checkedContainerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                val uncheckedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                val qtyStyle = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                val xStyle = MaterialTheme.typography.bodyMedium.copy(
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val nameStyle = MaterialTheme.typography.bodyLarge

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(
                        items = ingredients,
                        key = { index, _ -> itemKeys[index] },
                        contentType = { _, _ -> "ingredient_selection_row" },
                    ) { index, ingredient ->
                        IngredientSelectionRow(
                            ingredient = ingredient,
                            xLabel = xLabel,
                            isProcessing = isProcessing,
                            checkedContainerColor = checkedContainerColor,
                            uncheckedContainerColor = uncheckedContainerColor,
                            qtyStyle = qtyStyle,
                            xStyle = xStyle,
                            nameStyle = nameStyle,
                            isSelectedProvider = { index in selectedIndices },
                            onToggle = { checked ->
                                if (checked) {
                                    selectedIndices.add(index)
                                } else {
                                    selectedIndices.remove(index)
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun IngredientSelectionRow(
    ingredient: GroceryItems,
    xLabel: String,
    isProcessing: Boolean,
    checkedContainerColor: Color,
    uncheckedContainerColor: Color,
    qtyStyle: TextStyle,
    xStyle: TextStyle,
    nameStyle: TextStyle,
    isSelectedProvider: () -> Boolean,
    onToggle: (Boolean) -> Unit,
) {
    // O(1) SnapshotStateSet read isolated to this leaf row composable.
    val isChecked = isSelectedProvider()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(SelectionRowShape)
            .background(if (isChecked) checkedContainerColor else uncheckedContainerColor)
            .clickable(enabled = !isProcessing) { onToggle(!isChecked) }
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = ingredient.quantity.toString(),
                style = qtyStyle,
            )
            Text(
                text = xLabel,
                style = xStyle,
            )
            Text(
                text = ingredient.name,
                style = nameStyle,
            )
        }
        Checkbox(
            checked = isChecked,
            onCheckedChange = if (!isProcessing) onToggle else null,
        )
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
private fun IngredientSelectionScreenPreview() {
    MaterialTheme {
        IngredientSelectionScreen(
            ingredients = listOf(
                GroceryItems(name = "עגבניות שרי", quantity = 2),
                GroceryItems(name = "מלפפון", quantity = 5),
                GroceryItems(name = "שמן זית", quantity = 1),
            ),
            targetListName = "קניות שבועיות",
            isNewList = false,
            isProcessing = false,
            onBack = {},
        ) {}
    }
}
