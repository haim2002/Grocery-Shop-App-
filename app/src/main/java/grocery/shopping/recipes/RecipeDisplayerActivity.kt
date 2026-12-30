package grocery.shopping.recipes

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.google.firebase.database.ValueEventListener
import grocery.shopping.R
import grocery.shopping.creator.ListCreator
import grocery.shopping.data.GroceryItems
import grocery.shopping.data.ListInfo
import grocery.shopping.data.RECIPES_PATH
import grocery.shopping.data.Recipe
import grocery.shopping.data.ShoppingRepository
import grocery.shopping.data.UNNAMED_LIST
import grocery.shopping.data.choosingRecipeNameInDialog
import kotlinx.coroutines.launch

class RecipeDisplayerActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_RECIPE_ID = "RECIPE_ID"
        const val EXTRA_RECIPE_NAME = "RECIPE_NAME"
        const val EXTRA_RECIPE_CREATED_BY = "RECIPE_CREATED_BY"
    }

    private var recipeListener: ValueEventListener? = null
    private lateinit var recipeId: String

    private data class PendingListSelection(
        val ingredients: List<GroceryItems>,
        val targetListName: String,
        val targetListId: String?,
        val isNewList: Boolean,
    )

    private var currentRecipe by mutableStateOf<Recipe?>(null)
    private var isLoading by mutableStateOf(value = true)
    private var showExistingListsDialog by mutableStateOf(value = false)
    private var existingLists by mutableStateOf<List<ListInfo>>(emptyList())
    private var isFetchingLists by mutableStateOf(value = false)
    private var isProcessingAction by mutableStateOf(value = false)
    private var pendingSelection by mutableStateOf<PendingListSelection?>(null)

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                Color.TRANSPARENT,
                Color.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.light(
                Color.TRANSPARENT,
                Color.TRANSPARENT
            )
        )

        recipeId = intent.getStringExtra(EXTRA_RECIPE_ID) ?: ""
        val recipeName = intent.getStringExtra(EXTRA_RECIPE_NAME) ?: getString(R.string.recipe_section_title)
        val createdBy = intent.getStringExtra(EXTRA_RECIPE_CREATED_BY) ?: ""

        if (recipeId.isBlank()) {
            finish()
            return
        }

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        recipeListener = ShoppingRepository.listenToRecipe(recipeId) { recipe ->
            currentRecipe = recipe
            isLoading = false
        }

        setContent {
            MaterialTheme {
                val coroutineScope = rememberCoroutineScope()

                val openEditIngredients: () -> Unit = {
                    val editIntent = Intent(this@RecipeDisplayerActivity, ListCreator::class.java).apply {
                        putExtra(ListCreator.EXTRA_IS_RECIPE_MODE, true)
                        putExtra(ListCreator.EXTRA_RECIPE_ID, recipeId)
                        putExtra(ListCreator.EXTRA_RECIPE_NAME, recipeName)
                        putExtra(ListCreator.EXTRA_RECIPE_CREATED_BY, createdBy)
                        putExtra(ListCreator.EXTRA_RECIPE_TEXT, currentRecipe?.recepie ?: "")
                    }
                    startActivity(editIntent)
                }

                val openEditRecipeText: () -> Unit = {
                    val items = currentRecipe?.groceryList ?: emptyList()
                    val editorIntent = Intent(
                        this@RecipeDisplayerActivity,
                        RecipeEditorActivity::class.java
                    ).apply {
                        putExtra(RecipeEditorActivity.EXTRA_RECIPE_ID, recipeId)
                        putExtra(RecipeEditorActivity.EXTRA_RECIPE_NAME, recipeName)
                        putExtra(RecipeEditorActivity.EXTRA_RECIPE_CREATED_BY, createdBy)
                        putExtra(RecipeEditorActivity.EXTRA_RECIPE_TEXT, currentRecipe?.recepie ?: "")
                        putStringArrayListExtra(
                            RecipeEditorActivity.EXTRA_ITEM_NAMES,
                            ArrayList(items.map { it.name })
                        )
                        putIntegerArrayListExtra(
                            RecipeEditorActivity.EXTRA_ITEM_QUANTITIES,
                            ArrayList(items.map { it.quantity })
                        )
                        putStringArrayListExtra(
                            RecipeEditorActivity.EXTRA_ITEM_TYPES,
                            ArrayList(items.map { it.type })
                        )
                    }
                    startActivity(editorIntent)
                }

                val activeSelection = pendingSelection
                if (activeSelection != null) {
                    IngredientSelectionScreen(
                        ingredients = activeSelection.ingredients,
                        targetListName = activeSelection.targetListName,
                        isNewList = activeSelection.isNewList,
                        isProcessing = isProcessingAction,
                        onBack = { pendingSelection = null },
                        onConfirm = { selectedItems ->
                            if (selectedItems.isEmpty()) {
                                Toast.makeText(
                                    this@RecipeDisplayerActivity,
                                    getString(R.string.toast_select_at_least_one_ingredient),
                                    Toast.LENGTH_SHORT,
                                ).show()
                                return@IngredientSelectionScreen
                            }
                            coroutineScope.launch {
                                isProcessingAction = true
                                val result = if (activeSelection.isNewList) {
                                    ShoppingRepository.createShoppingListFromRecipe(
                                        listName = activeSelection.targetListName,
                                        items = selectedItems,
                                    )
                                } else {
                                    ShoppingRepository.addItemsToExistingShoppingList(
                                        listId = activeSelection.targetListId!!,
                                        itemsToAdd = selectedItems,
                                    )
                                }
                                isProcessingAction = false

                                if (result.isSuccess) {
                                    pendingSelection = null
                                    Toast.makeText(
                                        this@RecipeDisplayerActivity,
                                        if (activeSelection.isNewList) {
                                            getString(
                                                R.string.toast_added_as_new_list,
                                                activeSelection.targetListName,
                                            )
                                        } else {
                                            getString(
                                                R.string.toast_added_to_existing_list,
                                                activeSelection.targetListName,
                                            )
                                        },
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                } else {
                                    Toast.makeText(
                                        this@RecipeDisplayerActivity,
                                        getString(R.string.toast_network_error),
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                }
                            }
                        },
                    )
                    return@MaterialTheme
                }

                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Scaffold(
                        topBar = {
                            TopAppBar(
                                title = { Text(recipeName) },
                                navigationIcon = {
                                    IconButton(onClick = { onBackPressedDispatcher.onBackPressed() }) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                            contentDescription = stringResource(R.string.back)
                                        )
                                    }
                                }
                            )
                        }
                    ) { innerPadding ->
                        when {
                            isLoading -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(innerPadding),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator()
                                }
                            }

                            currentRecipe == null -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(innerPadding),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(stringResource(R.string.recipe_not_found))
                                }
                            }

                            else -> {
                                val recipe = currentRecipe!!
                                val xLabel = stringResource(R.string.x_string)
                                val ingredientRowColor = MaterialTheme.colorScheme.surfaceContainerLow
                                val ingredientRowShape = remember { RoundedCornerShape(12.dp) }
                                val qtyStyle = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                )
                                val xStyle = MaterialTheme.typography.bodyMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                val nameStyle = MaterialTheme.typography.bodyLarge
                                val ingredientKeys = remember(recipe.groceryList) {
                                    val counts = HashMap<String, Int>(recipe.groceryList.size)
                                    recipe.groceryList.map { item ->
                                        val count = (counts[item.name] ?: 0) + 1
                                        counts[item.name] = count
                                        if (count == 1) item.name else "${item.name}#$count"
                                    }
                                }

                                LazyColumn(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(innerPadding),
                                    contentPadding = PaddingValues(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    // Recipe text section
                                    item(key = "recipe_instructions", contentType = "recipe_instructions") {
                                        Card(
                                            modifier = Modifier.fillMaxWidth(),
                                            colors = CardDefaults.cardColors(
                                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                            ),
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(16.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Text(
                                                        text = stringResource(R.string.recipe_section_title),
                                                        style = MaterialTheme.typography.titleMedium,
                                                        fontWeight = FontWeight.Bold,
                                                    )
                                                    TextButton(onClick = openEditRecipeText) {
                                                        Text(stringResource(R.string.edit_text))
                                                    }
                                                }
                                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                                                    Text(
                                                        text = recipe.recepie.ifBlank {
                                                            stringResource(R.string.no_recipe_instructions)
                                                        },
                                                        style = MaterialTheme.typography.bodyLarge.copy(
                                                            textDirection = TextDirection.Rtl,
                                                            textAlign = TextAlign.Right,
                                                        ),
                                                        modifier = Modifier.fillMaxWidth(),
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    // Scrollable ingredients list below
                                    item(key = "ingredients_header", contentType = "ingredients_header") {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(top = 8.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = stringResource(
                                                    R.string.ingredients_count,
                                                    recipe.groceryList.size,
                                                ),
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                            )
                                            TextButton(onClick = openEditIngredients) {
                                                Text(stringResource(R.string.edit_ingredients))
                                            }
                                        }
                                    }

                                    itemsIndexed(
                                        items = recipe.groceryList,
                                        key = { index, _ -> ingredientKeys[index] },
                                        contentType = { _, _ -> "recipe_ingredient" },
                                    ) { _, ingredient ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(ingredientRowShape)
                                                .background(ingredientRowColor)
                                                .padding(horizontal = 16.dp, vertical = 12.dp),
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
                                    }

                                    // Shopping list actions at the end of the screen
                                    item(key = "recipe_actions", contentType = "recipe_actions") {
                                        Column(
                                            modifier = Modifier.padding(top = 8.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Button(
                                                onClick = {
                                                    if (recipe.groceryList.isEmpty()) {
                                                        Toast.makeText(
                                                            this@RecipeDisplayerActivity,
                                                            getString(R.string.toast_no_ingredients_to_add),
                                                            Toast.LENGTH_SHORT
                                                        ).show()
                                                        return@Button
                                                    }
                                                    showExistingListsDialog = true
                                                    isFetchingLists = true
                                                    ShoppingRepository.fetchAllShoppingMetadataOnce { lists ->
                                                        existingLists = lists
                                                        isFetchingLists = false
                                                    }
                                                },
                                                enabled = !isProcessingAction,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Text(stringResource(R.string.add_to_existing_list))
                                            }

                                            OutlinedButton(
                                                onClick = {
                                                    if (recipe.groceryList.isEmpty()) {
                                                        Toast.makeText(
                                                            this@RecipeDisplayerActivity,
                                                            getString(R.string.toast_no_ingredients_to_add),
                                                            Toast.LENGTH_SHORT
                                                        ).show()
                                                        return@OutlinedButton
                                                    }
                                                    coroutineScope.launch {
                                                        val listName = choosingRecipeNameInDialog(
                                                            context = this@RecipeDisplayerActivity,
                                                            initialName = recipeName,
                                                            title = getString(R.string.dialog_new_list_from_recipe_title),
                                                            hint = getString(R.string.dialog_list_name_hint),
                                                            defaultName = getString(R.string.default_list_name)
                                                        )
                                                        if (listName == UNNAMED_LIST) return@launch
                                                        pendingSelection = PendingListSelection(
                                                            ingredients = recipe.groceryList.toList(),
                                                            targetListName = listName,
                                                            targetListId = null,
                                                            isNewList = true,
                                                        )
                                                    }
                                                },
                                                enabled = !isProcessingAction,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Text(stringResource(R.string.add_as_new_list))
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (showExistingListsDialog) {
                            AlertDialog(
                                onDismissRequest = { showExistingListsDialog = false },
                                title = { Text(stringResource(R.string.choose_shopping_list)) },
                                text = {
                                    when {
                                        isFetchingLists -> {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(16.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                CircularProgressIndicator()
                                            }
                                        }

                                        existingLists.isEmpty() -> {
                                            Text(stringResource(R.string.no_existing_lists))
                                        }

                                        else -> {
                                            Column(
                                                modifier = Modifier
                                                    .heightIn(max = 320.dp)
                                                    .verticalScroll(rememberScrollState())
                                            ) {
                                                existingLists.forEachIndexed { index, listInfo ->
                                                    Column(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .clickable {
                                                                val itemsSnapshot =
                                                                    currentRecipe?.groceryList?.toList()
                                                                        ?: return@clickable
                                                                showExistingListsDialog = false
                                                                pendingSelection = PendingListSelection(
                                                                    ingredients = itemsSnapshot,
                                                                    targetListName = listInfo.listName,
                                                                    targetListId = listInfo.firebaseKey,
                                                                    isNewList = false,
                                                                )
                                                            }
                                                            .padding(vertical = 12.dp)
                                                    ) {
                                                        Text(
                                                            text = listInfo.listName,
                                                            style = MaterialTheme.typography.titleSmall
                                                        )
                                                        Text(
                                                            text = stringResource(
                                                                R.string.created_by,
                                                                listInfo.createdBy
                                                            ),
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                    if (index < existingLists.lastIndex) {
                                                        HorizontalDivider()
                                                    }
                                                }
                                            }
                                        }
                                    }
                                },
                                confirmButton = {
                                    TextButton(onClick = { showExistingListsDialog = false }) {
                                        Text(stringResource(R.string.cancel))
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        recipeListener?.let {
            ShoppingRepository.database.child(RECIPES_PATH).child(recipeId).removeEventListener(it)
        }
    }
}
