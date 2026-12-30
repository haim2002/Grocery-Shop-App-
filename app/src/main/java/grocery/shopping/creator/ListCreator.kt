package grocery.shopping.creator

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.PopupProperties
import androidx.lifecycle.lifecycleScope
import grocery.shopping.R
import grocery.shopping.data.DEFAULT_ITEM_QUANTITY
import grocery.shopping.data.DEFAULT_PRODUCT_NAME
import grocery.shopping.data.GENERAL_TYPE
import grocery.shopping.data.GroceryCategoryClassifier
import grocery.shopping.data.GroceryItems
import grocery.shopping.data.ListInfo
import grocery.shopping.data.MAX_ITEM_QUANTITY
import grocery.shopping.data.MIN_ITEM_QUANTITY
import grocery.shopping.data.ShoppingRepository
import grocery.shopping.data.ShoppingRepository.fetchGroceryList
import grocery.shopping.data.ShoppingRepository.fetchMetadataList
import grocery.shopping.data.ShoppingRepository.fetchRecipeOnce
import grocery.shopping.data.UNNAMED_LIST
import grocery.shopping.data.choosingListNameInDialog
import grocery.shopping.data.getGoogleUserName
import grocery.shopping.data.groceryMap
import grocery.shopping.recipes.RecipeEditorActivity
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

private const val ALLOWED_PRODUCT_CHARS =
    "אבגדהוזחטיכלמנסעפצקרשתךםןףץ1234567890%' "

private val ALL_GROCERY_SUGGESTIONS: List<String> by lazy { groceryMap.keys.toList() }
private val RowCardShape = RoundedCornerShape(12.dp)
private val QtyPillShape = RoundedCornerShape(8.dp)
private val InputFieldShape = RoundedCornerShape(8.dp)

private val AllowedProductCharsTransformation = InputTransformation {
    val text = asCharSequence()
    for (i in text.length - 1 downTo 0) {
        if (text[i] !in ALLOWED_PRODUCT_CHARS) {
            replace(i, i + 1, "")
        }
    }
}

private fun findMatchingSuggestions(rawText: String): List<String> {
    val query = rawText.trim()
    if (query.isEmpty()) return emptyList()
    val prefixMatches = ArrayList<String>(6)
    val containsMatches = ArrayList<String>(6)
    for (candidate in ALL_GROCERY_SUGGESTIONS) {
        if (candidate == query) continue
        if (candidate.startsWith(query)) {
            prefixMatches.add(candidate)
            if (prefixMatches.size == 6) return prefixMatches
        } else if ((containsMatches.size < 6) && candidate.contains(query)) {
            containsMatches.add(candidate)
        }
    }
    return (prefixMatches + containsMatches).take(6)
}

private class EditableGroceryRow(
    val id: Long,
    val type: String = GENERAL_TYPE,
    initialName: String = DEFAULT_PRODUCT_NAME,
    initialQuantity: Int = DEFAULT_ITEM_QUANTITY,
    val isChecked: Boolean = false,
) {
    // Per-row state isolates typing and quantity edits so LazyColumn and sibling rows never recompose.
    val nameState = TextFieldState(initialText = initialName)
    var quantity by mutableIntStateOf(initialQuantity)
}

private class FocusedRowHolder {
    var id: Long? = null
}

class ListCreator : AppCompatActivity() {

    companion object {
        const val EXTRA_IS_RECIPE_MODE = "IS_RECIPE_MODE"
        const val EXTRA_RECIPE_ID = "RECIPE_ID"
        const val EXTRA_RECIPE_NAME = "RECIPE_NAME"
        const val EXTRA_RECIPE_CREATED_BY = "RECIPE_CREATED_BY"
        const val EXTRA_RECIPE_TEXT = "RECIPE_TEXT"
    }

    private var isRecipeMode: Boolean = false
    private var recipeId: String? = null
    private var recipeName: String? = null
    private var recipeCreatedBy: String? = null
    private var recipeText: String? = null
    private var listID: String? = null
    private var metadataList = ListInfo()

    private var editableRows by mutableStateOf<List<EditableGroceryRow>>(emptyList())
    private var nextRowId: Long = 1L
    private var isSaving by mutableStateOf(value = false)
    private var pendingFocusRowId by mutableLongStateOf(value = -1L)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                Color.TRANSPARENT,
                Color.TRANSPARENT,
            ),
            navigationBarStyle = SystemBarStyle.light(
                Color.TRANSPARENT,
                Color.TRANSPARENT,
            ),
        )

        isRecipeMode = intent.getBooleanExtra(EXTRA_IS_RECIPE_MODE, false)
        recipeId = intent.getStringExtra(EXTRA_RECIPE_ID)
        recipeName = intent.getStringExtra(EXTRA_RECIPE_NAME)
        recipeCreatedBy = intent.getStringExtra(EXTRA_RECIPE_CREATED_BY)
        recipeText = intent.getStringExtra(EXTRA_RECIPE_TEXT)
        listID = if (isRecipeMode) null else intent.getStringExtra("ListID")

        Log.d("ListCreator", "listId: $listID, isRecipeMode: $isRecipeMode")
        Log.d("ListCreatorSent", "listId: $listID")

        if (isRecipeMode && (recipeId != null)) {
            fetchRecipeOnce(recipeId) { existingRecipe ->
                if (existingRecipe != null) {
                    if (recipeText == null) {
                        recipeText = existingRecipe.recepie
                    }
                    replaceRows(existingRecipe.groceryList)
                }
            }
        } else if (listID != null) {
            fetchMetadataList(listID) { listFromFirebase ->
                metadataList.listName = listFromFirebase.listName
                metadataList.createdBy = listFromFirebase.createdBy
                Log.d("ListCreator", "listFromFirebase: $listFromFirebase")
                Log.d("ListCreator", "metadataList: $metadataList")
            }

            fetchGroceryList(listID) { listFromFirebase2 ->
                Log.d("ListCreator", "listFromFirebase2: $listFromFirebase2")
                replaceRows(listFromFirebase2)
            }
        }

        val screenTitle = getString(
            if (isRecipeMode) R.string.recipe_ingredients_title else R.string.edit_list_title,
        )

        setContent {
            MaterialTheme {
                ListCreatorScreen(
                    title = screenTitle,
                    rows = editableRows,
                    isSaving = isSaving,
                    pendingFocusRowId = pendingFocusRowId,
                    onPendingFocusConsumed = { pendingFocusRowId = -1L },
                    onBack = { onBackPressedDispatcher.onBackPressed() },
                    onAddRow = { addNewItem() },
                    onDeleteRow = { focusedId -> deleteFocusedItem(focusedId) },
                    onSave = { handleSave() },
                )
            }
        }
    }

    private fun replaceRows(items: List<GroceryItems>) {
        editableRows = items.map { item ->
            EditableGroceryRow(
                id = nextRowId++,
                type = item.type,
                initialName = item.name,
                initialQuantity = item.quantity,
                isChecked = item.isChecked,
            )
        }
    }

    private fun addNewItem() {
        if (editableRows.isEmpty() || editableRows.last().nameState.text.isNotBlank()) {
            val newId = nextRowId++
            editableRows = editableRows + EditableGroceryRow(
                id = newId,
                initialName = DEFAULT_PRODUCT_NAME,
                initialQuantity = DEFAULT_ITEM_QUANTITY,
            )
            pendingFocusRowId = newId
        } else {
            Toast.makeText(
                this,
                getString(R.string.toast_fill_current_line),
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    private fun deleteFocusedItem(focusedId: Long?) {
        val index = if (focusedId != null) {
            editableRows.indexOfFirst { it.id == focusedId }
        } else {
            -1
        }
        if (index != -1) {
            editableRows = editableRows.toMutableList().apply { removeAt(index) }
        } else {
            Toast.makeText(
                this,
                getString(R.string.toast_select_item_to_delete),
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    private fun toGroceryItemsList(): MutableList<GroceryItems> {
        return editableRows.asSequence().map { row ->
            GroceryItems(
                type = row.type,
                name = row.nameState.text.toString(),
                quantity = row.quantity,
                isChecked = row.isChecked,
            )
        }.toMutableList()
    }

    private fun handleSave() {
        if (isSaving) return
        isSaving = true

        if (isRecipeMode) {
            lifecycleScope.launch {
                try {
                    val sortedList = GroceryCategoryClassifier.sortWithCacheOnly(toGroceryItemsList())
                    if (sortedList.isEmpty()) {
                        Toast.makeText(
                            this@ListCreator,
                            getString(R.string.toast_empty_list),
                            Toast.LENGTH_SHORT,
                        ).show()
                        return@launch
                    }

                    val editorIntent = Intent(this@ListCreator, RecipeEditorActivity::class.java).apply {
                        putExtra(RecipeEditorActivity.EXTRA_RECIPE_ID, recipeId)
                        putExtra(RecipeEditorActivity.EXTRA_RECIPE_NAME, recipeName)
                        putExtra(RecipeEditorActivity.EXTRA_RECIPE_CREATED_BY, recipeCreatedBy)
                        putExtra(RecipeEditorActivity.EXTRA_RECIPE_TEXT, recipeText)
                        putStringArrayListExtra(
                            RecipeEditorActivity.EXTRA_ITEM_NAMES,
                            ArrayList(sortedList.map { it.name }),
                        )
                        putIntegerArrayListExtra(
                            RecipeEditorActivity.EXTRA_ITEM_QUANTITIES,
                            ArrayList(sortedList.map { it.quantity }),
                        )
                        putStringArrayListExtra(
                            RecipeEditorActivity.EXTRA_ITEM_TYPES,
                            ArrayList(sortedList.map { it.type }),
                        )
                    }
                    startActivity(editorIntent)
                    finish()
                } finally {
                    isSaving = false
                }
            }
            return
        }

        lifecycleScope.launch {
            try {
                when (saveShoppingList()) {
                    is ListCreatorAdapter.SaveResult.Success -> {
                        val returnIntent = Intent()
                        setResult(RESULT_OK, returnIntent)
                        finish()
                    }

                    is ListCreatorAdapter.SaveResult.EmptyList -> {
                        Toast.makeText(
                            this@ListCreator,
                            getString(R.string.toast_empty_list),
                            Toast.LENGTH_SHORT,
                        ).show()
                    }

                    is ListCreatorAdapter.SaveResult.NetworkError -> {
                        Toast.makeText(
                            this@ListCreator,
                            getString(R.string.toast_network_error),
                            Toast.LENGTH_SHORT,
                        ).show()
                    }

                    is ListCreatorAdapter.SaveResult.CanceledByUserInfo -> {
                        Toast.makeText(
                            this@ListCreator,
                            getString(R.string.toast_list_save_canceled),
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                }
            } finally {
                isSaving = false
            }
        }
    }

    private suspend fun saveShoppingList(): ListCreatorAdapter.SaveResult {
        val listOfProducts = toGroceryItemsList().onEach { it.isChecked = false }
        if (listOfProducts.none { it.name.isNotBlank() }) {
            return ListCreatorAdapter.SaveResult.EmptyList
        }

        Log.d("list before sorting", "listOfProducts: $listOfProducts")
        val finalSortedList = GroceryCategoryClassifier.sortWithCacheOnly(listOfProducts)
        Log.d("list after sorting", "finalSortedList: $finalSortedList")

        if (finalSortedList.isEmpty()) {
            return ListCreatorAdapter.SaveResult.EmptyList
        }

        val currentListId = listID
        if (currentListId == null) {
            val listName = choosingListNameInDialog(this)
            metadataList = ListInfo(
                listName = listName,
                createdBy = getGoogleUserName(),
                updatedBy = getGoogleUserName(),
            )
            if (metadataList.listName == UNNAMED_LIST) {
                return ListCreatorAdapter.SaveResult.CanceledByUserInfo
            }
            val result = ShoppingRepository.saveList(finalSortedList, metadataList)
            return if (result.isSuccess) {
                result.getOrNull()?.let { createdId ->
                    GroceryCategoryClassifier.classifyAndUpdateShoppingListInBackground(
                        createdId,
                        finalSortedList,
                    )
                }
                ListCreatorAdapter.SaveResult.Success
            } else {
                ListCreatorAdapter.SaveResult.NetworkError
            }
        } else {
            metadataList.timeCreated = System.currentTimeMillis()
            metadataList.updatedBy = getGoogleUserName()
            Log.d("FirebaseDebug", "Sending Update to ID: '$currentListId'")
            val result =
                ShoppingRepository.updateListInFirebase(currentListId, finalSortedList, metadataList)
            return if (result.isSuccess) {
                GroceryCategoryClassifier.classifyAndUpdateShoppingListInBackground(
                    currentListId,
                    finalSortedList,
                )
                ListCreatorAdapter.SaveResult.Success
            } else {
                ListCreatorAdapter.SaveResult.NetworkError
            }
        }
    }
}

@Composable
private fun ListCreatorScreen(
    title: String,
    rows: List<EditableGroceryRow>,
    isSaving: Boolean,
    pendingFocusRowId: Long,
    onPendingFocusConsumed: () -> Unit,
    onBack: () -> Unit,
    onAddRow: () -> Unit,
    onDeleteRow: (Long?) -> Unit,
    onSave: () -> Unit,
) {
    val listState = rememberLazyListState()
    val focusedRow = remember { FocusedRowHolder() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val productPlaceholder = stringResource(R.string.list_text_description)
    val outlineColor = MaterialTheme.colorScheme.outline
    val focusedOutlineColor = MaterialTheme.colorScheme.primary
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariantColor = MaterialTheme.colorScheme.onSurfaceVariant
    val primaryColor = MaterialTheme.colorScheme.primary
    val inputTextStyle = MaterialTheme.typography.bodyLarge.copy(
        color = onSurfaceColor,
        textDirection = TextDirection.Rtl,
        textAlign = TextAlign.Right,
    )
    val placeholderTextStyle = inputTextStyle.copy(color = onSurfaceVariantColor)
    val qtyTextStyle = MaterialTheme.typography.titleMedium.copy(color = primaryColor)

    if (pendingFocusRowId != -1L) {
        LaunchedEffect(pendingFocusRowId) {
            val targetIndex = rows.indexOfFirst { it.id == pendingFocusRowId }
            if (targetIndex >= 0) {
                listState.scrollToItem(targetIndex)
            }
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = title,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack, enabled = !isSaving) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.back),
                            )
                        }
                    },
                    actions = {
                        TextButton(onClick = onSave, enabled = !isSaving) {
                            if (isSaving) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                )
                            } else {
                                Text(stringResource(R.string.save_button_text))
                            }
                        }
                        TextButton(
                            onClick = {
                                onDeleteRow(focusedRow.id)
                                focusedRow.id = null
                            },
                            enabled = !isSaving,
                        ) {
                            Text(stringResource(R.string.delete_btn_title))
                        }
                        TextButton(
                            onClick = onAddRow,
                            enabled = !isSaving,
                        ) {
                            Text(stringResource(R.string.addItemText))
                        }
                    },
                )
            },
        ) { innerPadding ->
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding)
                    .imePadding(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(
                    items = rows,
                    key = { row -> row.id },
                    contentType = { "editable_grocery_row" },
                ) { row ->
                    EditableGroceryRowCard(
                        row = row,
                        productPlaceholder = productPlaceholder,
                        keyboardController = keyboardController,
                        outlineColor = outlineColor,
                        focusedOutlineColor = focusedOutlineColor,
                        primaryColor = primaryColor,
                        inputTextStyle = inputTextStyle,
                        placeholderTextStyle = placeholderTextStyle,
                        qtyTextStyle = qtyTextStyle,
                        shouldRequestFocus = row.id == pendingFocusRowId,
                        onFocusRequested = onPendingFocusConsumed,
                        onFocusChanged = { isFocused ->
                            if (isFocused) {
                                focusedRow.id = row.id
                            } else if (focusedRow.id == row.id) {
                                focusedRow.id = null
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun EditableGroceryRowCard(
    row: EditableGroceryRow,
    productPlaceholder: String,
    keyboardController: SoftwareKeyboardController?,
    outlineColor: ComposeColor,
    focusedOutlineColor: ComposeColor,
    primaryColor: ComposeColor,
    inputTextStyle: TextStyle,
    placeholderTextStyle: TextStyle,
    qtyTextStyle: TextStyle,
    shouldRequestFocus: Boolean,
    onFocusRequested: () -> Unit,
    onFocusChanged: (Boolean) -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    var isTextFocused by remember { mutableStateOf(value = false) }

    if (shouldRequestFocus) {
        LaunchedEffect(row.id) {
            focusRequester.requestFocus()
            keyboardController?.show()
            bringIntoViewRequester.bringIntoView()
            // Re-align once the IME finish animation shrinks the LazyColumn viewport.
            delay(280.milliseconds)
            bringIntoViewRequester.bringIntoView()
            onFocusRequested()
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .bringIntoViewRequester(bringIntoViewRequester)
            .clip(RowCardShape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        QuantitySelector(
            row = row,
            outlineColor = outlineColor,
            primaryColor = primaryColor,
            qtyTextStyle = qtyTextStyle,
        )

        // Lightweight RTL BasicTextField using TextFieldState (zero backwards writes or row recompositions on typing).
        Box(modifier = Modifier.weight(1f)) {
            val fieldBorderColor = if (isTextFocused) focusedOutlineColor else outlineColor
            val fieldBorderWidth = if (isTextFocused) 2.dp else 1.dp

            BasicTextField(
                state = row.nameState,
                inputTransformation = AllowedProductCharsTransformation,
                textStyle = inputTextStyle,
                lineLimits = TextFieldLineLimits.SingleLine,
                cursorBrush = SolidColor(focusedOutlineColor),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .border(fieldBorderWidth, fieldBorderColor, InputFieldShape)
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .focusRequester(focusRequester)
                    .onFocusChanged { focusState ->
                        isTextFocused = focusState.isFocused
                        onFocusChanged(focusState.isFocused)
                    },
                decorator = { innerTextField ->
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.CenterEnd,
                    ) {
                        if (row.nameState.text.isEmpty()) {
                            Text(
                                text = productPlaceholder,
                                style = placeholderTextStyle,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        innerTextField()
                    }
                },
            )

            // Only composed for the single focused row; unfocused rows never read text or filter suggestions.
            if (isTextFocused) {
                ProductAutocompletePopup(
                    nameState = row.nameState,
                    inputTextStyle = inputTextStyle,
                )
            }
        }
    }
}

@Composable
private fun QuantitySelector(
    row: EditableGroceryRow,
    outlineColor: ComposeColor,
    primaryColor: ComposeColor,
    qtyTextStyle: TextStyle,
) {
    var quantityExpanded by remember { mutableStateOf(value = false) }

    Box {
        Row(
            modifier = Modifier
                .widthIn(min = 60.dp)
                .heightIn(min = 42.dp)
                .clip(QtyPillShape)
                .border(1.dp, outlineColor, QtyPillShape)
                .clickable { quantityExpanded = true }
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Text(
                text = row.quantity.toString(),
                style = qtyTextStyle,
            )
            Icon(
                imageVector = Icons.Default.ArrowDropDown,
                contentDescription = null,
                tint = primaryColor,
                modifier = Modifier.size(18.dp),
            )
        }

        if (quantityExpanded) {
            DropdownMenu(
                expanded = true,
                onDismissRequest = { quantityExpanded = false },
            ) {
                (MIN_ITEM_QUANTITY..MAX_ITEM_QUANTITY).forEach { qty ->
                    DropdownMenuItem(
                        text = { Text(qty.toString()) },
                        onClick = {
                            quantityExpanded = false
                            row.quantity = qty
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ProductAutocompletePopup(
    nameState: TextFieldState,
    inputTextStyle: TextStyle,
) {
    var dismissedForText by remember { mutableStateOf<String?>(null) }
    val currentText = nameState.text.toString()
    val matchingSuggestions = remember(currentText, dismissedForText) {
        if (currentText == dismissedForText) {
            emptyList()
        } else {
            findMatchingSuggestions(currentText)
        }
    }

    if (matchingSuggestions.isNotEmpty()) {
        DropdownMenu(
            expanded = true,
            onDismissRequest = { dismissedForText = currentText },
            properties = PopupProperties(focusable = false),
        ) {
            matchingSuggestions.forEach { suggestion ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = suggestion,
                            style = inputTextStyle,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    },
                    onClick = {
                        val withTrailingSpace = "$suggestion "
                        dismissedForText = withTrailingSpace
                        nameState.setTextAndPlaceCursorAtEnd(withTrailingSpace)
                    },
                )
            }
        }
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
private fun ListCreatorPreview() {
    MaterialTheme {
        ListCreatorScreen(
            title = "Edit List",
            rows = listOf(
                EditableGroceryRow(id = 1, initialName = "עגבניות שרי", initialQuantity = 2),
                EditableGroceryRow(id = 2, initialName = "חלב", initialQuantity = 1),
                EditableGroceryRow(id = 3, initialName = "", initialQuantity = 1),
            ),
            isSaving = false,
            pendingFocusRowId = -1L,
            onPendingFocusConsumed = {},
            onBack = {},
            onAddRow = {},
            onDeleteRow = {},
            onSave = {},
        )
    }
}
