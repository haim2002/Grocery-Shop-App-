package grocery.shopping

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.google.firebase.auth.FirebaseAuth
import grocery.shopping.creator.ListCreator
import grocery.shopping.data.ListInfo
import grocery.shopping.data.RecipeMetadata
import grocery.shopping.metadata.MetadataListItem
import grocery.shopping.metadata.MetadataTopBar
import grocery.shopping.recipes.RecipeActionTopBar
import grocery.shopping.recipes.RecipeMetadataItem
import grocery.shopping.ui.login.GoogleSignInActivity
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private val viewModel: MainViewModel by viewModels()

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

        if (FirebaseAuth.getInstance().currentUser == null) {
            startActivity(Intent(this, GoogleSignInActivity::class.java))
            finish()
            return
        }

        setContent {
            MaterialTheme {
                val context = LocalContext.current
                var selectedItem by remember { mutableStateOf<ListInfo?>(null) }
                var selectedRecipe by remember { mutableStateOf<RecipeMetadata?>(null) }

                val tabs = listOf(
                    stringResource(R.string.tab_shopping_lists),
                    stringResource(R.string.tab_recipes)
                )
                val pagerState = rememberPagerState(pageCount = { tabs.size })
                val coroutineScope = rememberCoroutineScope()

                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Scaffold(
                        topBar = {
                            Column {
                                if (pagerState.currentPage == 1 && selectedRecipe != null) {
                                    RecipeActionTopBar(
                                        selectedRecipe = selectedRecipe!!,
                                        onDismiss = { selectedRecipe = null }
                                    )
                                } else {
                                    MetadataTopBar(
                                        selectedItem = if (pagerState.currentPage == 0) selectedItem else null,
                                        onDismissSelection = { selectedItem = null },
                                        onListChanged = { /* Handled reactively by ViewModel */ }
                                    )
                                }

                                PrimaryTabRow(selectedTabIndex = pagerState.currentPage) {
                                    tabs.forEachIndexed { index, title ->
                                        Tab(
                                            selected = pagerState.currentPage == index,
                                            onClick = {
                                                selectedItem = null
                                                selectedRecipe = null
                                                coroutineScope.launch {
                                                    pagerState.animateScrollToPage(index)
                                                }
                                            },
                                            text = { Text(title) }
                                        )
                                    }
                                }
                            }
                        },
                        floatingActionButton = {
                            val nothingSelected =
                                (pagerState.currentPage == 0 && selectedItem == null) ||
                                    (pagerState.currentPage == 1 && selectedRecipe == null)
                            if (nothingSelected) {
                                FloatingActionButton(
                                    onClick = {
                                        val intent = Intent(this@MainActivity, ListCreator::class.java)
                                        if (pagerState.currentPage == 1) {
                                            intent.putExtra(ListCreator.EXTRA_IS_RECIPE_MODE, true)
                                        }
                                        startActivity(intent)
                                    }
                                ) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.add_new_list),
                                        contentDescription = stringResource(id = R.string.add_new_item)
                                    )
                                }
                            }
                        }
                    ) { innerPadding ->
                        val cardContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        val selectedCardContainerColor = MaterialTheme.colorScheme.secondaryContainer
                        val selectedBorderColor = MaterialTheme.colorScheme.primary
                        val titleStyle = MaterialTheme.typography.titleMedium
                        val bodyMediumStyle = MaterialTheme.typography.bodyMedium
                        val bodySmallStyle = MaterialTheme.typography.bodySmall
                        val onSurfaceVariantColor = MaterialTheme.colorScheme.onSurfaceVariant

                        HorizontalPager(
                            state = pagerState,
                            beyondViewportPageCount = 1,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding),
                        ) { page ->
                            when (page) {
                                0 -> {
                                    when {
                                        viewModel.isLoading -> {
                                            Box(
                                                modifier = Modifier.fillMaxSize(),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                CircularProgressIndicator()
                                            }
                                        }

                                        viewModel.shoppingLists.isEmpty() -> {
                                            Box(
                                                modifier = Modifier.fillMaxSize(),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(stringResource(R.string.empty_shopping_lists))
                                            }
                                        }

                                        else -> {
                                            LazyColumn(
                                                modifier = Modifier.fillMaxSize(),
                                                contentPadding = PaddingValues(16.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                items(
                                                    items = viewModel.shoppingLists,
                                                    key = { it.firebaseKey },
                                                    contentType = { "shopping_list" },
                                                ) { item ->
                                                    MetadataListItem(
                                                        item = item,
                                                        isSelected = selectedItem?.firebaseKey == item.firebaseKey,
                                                        cardContainerColor = cardContainerColor,
                                                        selectedCardContainerColor = selectedCardContainerColor,
                                                        selectedBorderColor = selectedBorderColor,
                                                        titleStyle = titleStyle,
                                                        bodyMediumStyle = bodyMediumStyle,
                                                        bodySmallStyle = bodySmallStyle,
                                                        onSurfaceVariantColor = onSurfaceVariantColor,
                                                        onClick = {
                                                            val currentSelected = selectedItem
                                                            if (currentSelected == null) {
                                                                val intent = Intent(
                                                                    context,
                                                                    grocery.shopping.displayer.ListDisplayer::class.java,
                                                                ).apply {
                                                                    putExtra("LIST_ID", item.firebaseKey)
                                                                    putExtra("LIST_NAME", item.listName)
                                                                }
                                                                context.startActivity(intent)
                                                            } else {
                                                                selectedItem =
                                                                    if (currentSelected.firebaseKey == item.firebaseKey) {
                                                                        null
                                                                    } else {
                                                                        item
                                                                    }
                                                            }
                                                        },
                                                        onLongClick = {
                                                            if (selectedItem == null) {
                                                                selectedItem = item
                                                            }
                                                        },
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                1 -> {
                                    when {
                                        viewModel.isRecipesLoading -> {
                                            Box(
                                                modifier = Modifier.fillMaxSize(),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                CircularProgressIndicator()
                                            }
                                        }

                                        viewModel.recipes.isEmpty() -> {
                                            Box(
                                                modifier = Modifier.fillMaxSize(),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(stringResource(R.string.empty_recipes))
                                            }
                                        }

                                        else -> {
                                            LazyColumn(
                                                modifier = Modifier.fillMaxSize(),
                                                contentPadding = PaddingValues(16.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                items(
                                                    items = viewModel.recipes,
                                                    key = { it.firebaseKey },
                                                    contentType = { "recipe" },
                                                ) { recipe ->
                                                    RecipeMetadataItem(
                                                        item = recipe,
                                                        isSelected = selectedRecipe?.firebaseKey == recipe.firebaseKey,
                                                        cardContainerColor = cardContainerColor,
                                                        selectedCardContainerColor = selectedCardContainerColor,
                                                        selectedBorderColor = selectedBorderColor,
                                                        titleStyle = titleStyle,
                                                        bodyMediumStyle = bodyMediumStyle,
                                                        onClick = {
                                                            val currentSelected = selectedRecipe
                                                            if (currentSelected == null) {
                                                                val intent = Intent(
                                                                    context,
                                                                    grocery.shopping.recipes.RecipeDisplayerActivity::class.java,
                                                                ).apply {
                                                                    putExtra(
                                                                        grocery.shopping.recipes.RecipeDisplayerActivity.EXTRA_RECIPE_ID,
                                                                        recipe.firebaseKey,
                                                                    )
                                                                    putExtra(
                                                                        grocery.shopping.recipes.RecipeDisplayerActivity.EXTRA_RECIPE_NAME,
                                                                        recipe.name,
                                                                    )
                                                                    putExtra(
                                                                        grocery.shopping.recipes.RecipeDisplayerActivity.EXTRA_RECIPE_CREATED_BY,
                                                                        recipe.createdBy,
                                                                    )
                                                                }
                                                                context.startActivity(intent)
                                                            } else {
                                                                selectedRecipe =
                                                                    if (currentSelected.firebaseKey == recipe.firebaseKey) {
                                                                        null
                                                                    } else {
                                                                        recipe
                                                                    }
                                                            }
                                                        },
                                                        onLongClick = {
                                                            if (selectedRecipe == null) {
                                                                selectedRecipe = recipe
                                                            }
                                                        },
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}