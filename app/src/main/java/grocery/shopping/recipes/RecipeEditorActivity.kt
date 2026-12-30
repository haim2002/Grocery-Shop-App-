package grocery.shopping.recipes

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.widget.Toast
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack

import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator

import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import grocery.shopping.R
import grocery.shopping.data.GroceryCategoryClassifier
import grocery.shopping.data.GroceryItems
import grocery.shopping.data.Recipe
import grocery.shopping.data.RecipeMetadata
import grocery.shopping.data.ShoppingRepository
import grocery.shopping.data.UNNAMED_LIST
import grocery.shopping.data.choosingRecipeNameInDialog
import grocery.shopping.data.getGoogleUserName
import kotlinx.coroutines.launch

class RecipeEditorActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_RECIPE_ID = "RECIPE_ID"
        const val EXTRA_RECIPE_NAME = "RECIPE_NAME"
        const val EXTRA_RECIPE_CREATED_BY = "RECIPE_CREATED_BY"
        const val EXTRA_RECIPE_TEXT = "RECIPE_TEXT"
        const val EXTRA_ITEM_NAMES = "ITEM_NAMES"
        const val EXTRA_ITEM_QUANTITIES = "ITEM_QUANTITIES"
        const val EXTRA_ITEM_TYPES = "ITEM_TYPES"
    }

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

        val recipeId = intent.getStringExtra(EXTRA_RECIPE_ID)
        val initialName = intent.getStringExtra(EXTRA_RECIPE_NAME) ?: ""
        val initialCreatedBy = intent.getStringExtra(EXTRA_RECIPE_CREATED_BY) ?: getGoogleUserName()
        val initialRecipeText = intent.getStringExtra(EXTRA_RECIPE_TEXT) ?: ""

        val names = intent.getStringArrayListExtra(EXTRA_ITEM_NAMES) ?: arrayListOf()
        val quantities = intent.getIntegerArrayListExtra(EXTRA_ITEM_QUANTITIES) ?: arrayListOf()
        val types = intent.getStringArrayListExtra(EXTRA_ITEM_TYPES) ?: arrayListOf()

        val groceryList = mutableListOf<GroceryItems>()
        for (i in names.indices) {
            groceryList.add(
                GroceryItems(
                    type = types.getOrElse(i) { "GENERAL" },
                    name = names[i],
                    quantity = quantities.getOrElse(i) { 1 },
                    isChecked = false,
                ),
            )
        }

        setContent {
            MaterialTheme {
                var recipeText by remember { mutableStateOf(initialRecipeText) }
                var isSaving by remember { mutableStateOf(value = false) }
                val coroutineScope = rememberCoroutineScope()

                val performSave: () -> Unit = saveAction@{
                    if (isSaving) return@saveAction
                    coroutineScope.launch {
                        if (recipeId == null) {
                            val chosenName = choosingRecipeNameInDialog(this@RecipeEditorActivity)
                            if (chosenName == UNNAMED_LIST) {
                                Toast.makeText(
                                    this@RecipeEditorActivity,
                                    getString(R.string.toast_recipe_save_canceled),
                                    Toast.LENGTH_SHORT,
                                ).show()
                                return@launch
                            }
                            isSaving = true
                            val recipe = Recipe(
                                groceryList = groceryList,
                                recepie = recipeText,
                            )
                            val metadata = RecipeMetadata(
                                name = chosenName,
                                createdBy = getGoogleUserName(),
                            )
                            val result = ShoppingRepository.saveRecipe(recipe, metadata)
                            isSaving = false
                            if (result.isSuccess) {
                                val newKey = result.getOrNull()
                                if (newKey != null) {
                                    GroceryCategoryClassifier.classifyAndUpdateRecipeInBackground(
                                        newKey,
                                        groceryList,
                                    )
                                    val displayIntent = Intent(
                                        this@RecipeEditorActivity,
                                        RecipeDisplayerActivity::class.java,
                                    ).apply {
                                        putExtra(RecipeDisplayerActivity.EXTRA_RECIPE_ID, newKey)
                                        putExtra(RecipeDisplayerActivity.EXTRA_RECIPE_NAME, chosenName)
                                        putExtra(
                                            RecipeDisplayerActivity.EXTRA_RECIPE_CREATED_BY,
                                            metadata.createdBy,
                                        )
                                    }
                                    startActivity(displayIntent)
                                }
                                finish()
                            } else {
                                Toast.makeText(
                                    this@RecipeEditorActivity,
                                    getString(R.string.toast_network_error),
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                        } else {
                            isSaving = true
                            val finalName = initialName.ifBlank {
                                choosingRecipeNameInDialog(this@RecipeEditorActivity)
                            }
                            if (finalName == UNNAMED_LIST) {
                                isSaving = false
                                return@launch
                            }
                            val recipe = Recipe(
                                groceryList = groceryList,
                                recepie = recipeText,
                            )
                            val metadata = RecipeMetadata(
                                name = finalName,
                                createdBy = initialCreatedBy,
                            )
                            val result = ShoppingRepository.updateRecipe(recipeId, recipe, metadata)
                            isSaving = false
                            if (result.isSuccess) {
                                GroceryCategoryClassifier.classifyAndUpdateRecipeInBackground(
                                    recipeId,
                                    groceryList,
                                )
                                setResult(RESULT_OK)
                                finish()
                            } else {
                                Toast.makeText(
                                    this@RecipeEditorActivity,
                                    getString(R.string.toast_network_error),
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                        }
                    }
                }

                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Scaffold(
                        topBar = {
                            TopAppBar(
                                title = {
                                    Text(
                                        stringResource(
                                            if (recipeId == null) R.string.write_recipe_title
                                            else R.string.edit_recipe_title,
                                        ),
                                    )
                                },
                                navigationIcon = {
                                    IconButton(onClick = { onBackPressedDispatcher.onBackPressed() }) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                            contentDescription = stringResource(R.string.back),
                                        )
                                    }
                                },
                            )
                        }
                    ) { innerPadding ->
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                                .padding(16.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                                OutlinedTextField(
                                    value = recipeText,
                                    onValueChange = { recipeText = it },
                                    label = { Text(stringResource(R.string.recipe_instructions_label)) },
                                    placeholder = { Text(stringResource(R.string.recipe_instructions_hint)) },
                                    textStyle = LocalTextStyle.current.copy(
                                        textDirection = TextDirection.Rtl,
                                        textAlign = TextAlign.Right,
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 220.dp),
                                    maxLines = Int.MAX_VALUE,
                                )
                            }

                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.ingredients_count, groceryList.size),
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    groceryList.forEach { item ->
                                        Text(
                                            text = "${item.quantity} x ${item.name}",
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    }
                                }
                            }

                            Button(
                                onClick = performSave,
                                enabled = !isSaving,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (isSaving) {
                                    CircularProgressIndicator(
                                        modifier = Modifier
                                            .padding(end = 8.dp)
                                            .heightIn(max = 20.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                }
                                Text(
                                    stringResource(
                                        if (recipeId == null) R.string.name_and_save_recipe
                                        else R.string.save_recipe
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
