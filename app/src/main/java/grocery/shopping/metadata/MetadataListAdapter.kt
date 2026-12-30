package grocery.shopping.metadata

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.google.firebase.auth.FirebaseAuth
import grocery.shopping.R
import grocery.shopping.data.ListInfo
import grocery.shopping.data.ShoppingRepository
import grocery.shopping.data.UNNAMED_LIST
import grocery.shopping.data.choosingListNameInDialog
import grocery.shopping.settings.SettingsActivity
import grocery.shopping.ui.login.GoogleSignInActivity
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Main Top App Bar component.
 * Automatically switches between the normal app bar (title + overflow menu)
 * and the contextual Edit/Delete bar when an item is long-pressed.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MetadataTopBar(
    selectedItem: ListInfo?,
    onDismissSelection: () -> Unit,
    onListChanged: () -> Unit
) {
    val context = LocalContext.current
    // Controls whether the 3-dot dropdown menu (Settings / Logout) is open
    var menuExpanded by remember { mutableStateOf(false) }

    if (selectedItem != null) {
        // Show the Edit / Delete bar when a list is selected
        MetadataActionTopBar(
            selectedItem = selectedItem,
            onDismiss = onDismissSelection,
            onListChanged = onListChanged
        )
    } else {
        // Default Top App Bar when no list is selected
        TopAppBar(
            title = { Text(stringResource(R.string.app_name)) },
            actions = {
                // 3-dot overflow menu button
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        Icons.Default.MoreVert,
                        contentDescription = stringResource(R.string.menu)
                    )
                }

                // Overflow menu items (only composed when expanded)
                if (menuExpanded) {
                    DropdownMenu(
                        expanded = true,
                        onDismissRequest = { menuExpanded = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.settings)) },
                            onClick = {
                                menuExpanded = false
                                context.startActivity(Intent(context, SettingsActivity::class.java))
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.logout)) },
                            onClick = {
                                menuExpanded = false
                                // Sign out from Firebase and clear navigation history back to log in
                                FirebaseAuth.getInstance().signOut()
                                val intent = Intent(context, GoogleSignInActivity::class.java).apply {
                                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                                }
                                context.startActivity(intent)
                            },
                        )
                    }
                }
            }
        )
    }
}

/**
 * Contextual Action Top Bar (replaces legacy ActionMode and list_delete_menu.xml).
 * Displays Edit (rename) and Delete buttons for the currently selected list.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MetadataActionTopBar(
    selectedItem: ListInfo,
    onDismiss: () -> Unit,
    onListChanged: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    TopAppBar(
        title = { Text("נבחרה רשימה") },
        // Close ('X') button to exit selection mode without making changes
        navigationIcon = {
            IconButton(onClick = onDismiss) {
                Icon(Icons.Default.Close, contentDescription = "Cancel selection")
            }
        },
        actions = {
            // Edit button: opens the rename dialog and refreshes the list from Firebase
            IconButton(
                onClick = {
                    coroutineScope.launch {
                        updateListName(selectedItem.firebaseKey, context)
                        onDismiss()
                        onListChanged()
                    }
                }
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.edit_list),
                    contentDescription = stringResource(id = R.string.edit_btn_title)
                )
            }

            // Delete button: removes the list from Firebase and refreshes the UI
            IconButton(
                onClick = {
                    ShoppingRepository.deleteListFromFirebase(selectedItem.firebaseKey)
                    onDismiss()
                    onListChanged()
                }
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.delete_trash_can),
                    contentDescription = stringResource(id = R.string.delete_btn_title)
                )
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer
        )
    )
}

/**
 * Single shopping list row card (replaces ViewHolder and metadata_list_adapter.xml).
 * Handles displaying list metadata, normal tap navigation, and long-press selection.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MetadataListItem(
    item: ListInfo,
    isSelected: Boolean,
    cardContainerColor: Color,
    selectedCardContainerColor: Color,
    selectedBorderColor: Color,
    titleStyle: TextStyle,
    bodyMediumStyle: TextStyle,
    bodySmallStyle: TextStyle,
    onSurfaceVariantColor: Color,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val createdByRaw = stringResource(R.string.created_by, item.createdBy)
    val updatedByRaw = stringResource(R.string.updated_by, item.updatedBy)
    val createdByStyled = remember(createdByRaw) {
        styledLabelText(fullText = createdByRaw, labelColor = MetadataLabelBlue)
    }
    val updatedByStyled = remember(updatedByRaw) {
        styledLabelText(fullText = updatedByRaw, labelColor = MetadataLabelBlue)
    }
    val formattedDate = remember(item.timeCreated) { setDateFormat(item.timeCreated) }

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
                text = item.listName,
                style = titleStyle,
            )
            Text(
                text = createdByStyled,
                style = bodyMediumStyle,
            )
            Text(
                text = updatedByStyled,
                style = bodyMediumStyle,
            )
            Text(
                text = stringResource(R.string.list_date, formattedDate),
                style = bodySmallStyle,
                color = onSurfaceVariantColor,
            )
        }
    }
}

internal val MetadataLabelBlue = Color(0xFF1A73E8)

internal fun styledLabelText(fullText: String, labelColor: Color) = buildAnnotatedString {
    val colonIndex = fullText.indexOf(':')
    if (colonIndex >= 0) {
        withStyle(SpanStyle(color = labelColor, fontWeight = FontWeight.Medium)) {
            append(fullText.substring(0, colonIndex + 1))
        }
        append(fullText.substring(colonIndex + 1))
    } else {
        append(fullText)
    }
}

private val cachedDateFormat = object : ThreadLocal<Pair<Locale, SimpleDateFormat>>() {}

/**
 * Formats a Unix timestamp (milliseconds) into a readable dd/MM/yy HH:mm string,
 * reusing a cached [SimpleDateFormat] per thread and locale to avoid repeated allocations.
 */
fun setDateFormat(timeCreated: Long): String {
    val currentLocale = Locale.getDefault()
    val existing = cachedDateFormat.get()
    val formatter = if ((existing != null) && (existing.first == currentLocale)) {
        existing.second
    } else {
        SimpleDateFormat("dd/MM/yy HH:mm", currentLocale).also {
            cachedDateFormat.set(currentLocale to it)
        }
    }
    return formatter.format(Date(timeCreated))
}

/**
 * Prompts the user with a dialog to enter a new list name and updates Firebase.
 */
suspend fun updateListName(listID: String, context: Context) {
    val listName = choosingListNameInDialog(context)
    if (listName == UNNAMED_LIST) return
    ShoppingRepository.updateListNameInFirebase(listID, listName)
}