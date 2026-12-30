package grocery.shopping.recipes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import grocery.shopping.R
import grocery.shopping.data.RecipeMetadata
import grocery.shopping.data.ShoppingRepository
import grocery.shopping.data.UNNAMED_LIST
import grocery.shopping.data.choosingRecipeNameInDialog
import grocery.shopping.metadata.MetadataLabelBlue
import grocery.shopping.metadata.styledLabelText
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecipeActionTopBar(
    selectedRecipe: RecipeMetadata,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    TopAppBar(
        title = { Text(selectedRecipe.name) },
        navigationIcon = {
            IconButton(onClick = onDismiss) {
                Icon(Icons.Default.Close, contentDescription = stringResource(R.string.close))
            }
        },
        actions = {
            IconButton(
                onClick = {
                    coroutineScope.launch {
                        val newName = choosingRecipeNameInDialog(
                            context = context,
                            initialName = selectedRecipe.name,
                        )
                        if (newName != UNNAMED_LIST) {
                            ShoppingRepository.updateRecipeNameInFirebase(
                                selectedRecipe.firebaseKey,
                                newName,
                            )
                        }
                        onDismiss()
                    }
                },
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.edit_list),
                    contentDescription = stringResource(id = R.string.edit_btn_title),
                )
            }

            IconButton(
                onClick = {
                    ShoppingRepository.deleteRecipeFromFirebase(selectedRecipe.firebaseKey)
                    onDismiss()
                },
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.delete_trash_can),
                    contentDescription = stringResource(id = R.string.delete_btn_title),
                )
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
        ),
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RecipeMetadataItem(
    item: RecipeMetadata,
    isSelected: Boolean,
    cardContainerColor: Color,
    selectedCardContainerColor: Color,
    selectedBorderColor: Color,
    titleStyle: TextStyle,
    bodyMediumStyle: TextStyle,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val createdByRaw = stringResource(R.string.created_by, item.createdBy)
    val createdByStyled = remember(createdByRaw) {
        styledLabelText(fullText = createdByRaw, labelColor = MetadataLabelBlue)
    }

    Card(
        border = if (isSelected) BorderStroke(2.dp, selectedBorderColor) else null,
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) selectedCardContainerColor else cardContainerColor,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = item.name,
                style = titleStyle,
            )
            Text(
                text = createdByStyled,
                style = bodyMediumStyle,
            )
        }
    }
}
