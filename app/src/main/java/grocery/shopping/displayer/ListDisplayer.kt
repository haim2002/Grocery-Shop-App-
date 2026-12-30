package grocery.shopping.displayer

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.util.Log
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxColors
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.google.firebase.database.ValueEventListener
import grocery.shopping.R
import grocery.shopping.creator.ListCreator
import grocery.shopping.data.GroceryItems
import grocery.shopping.data.LISTS_PATH
import grocery.shopping.data.ShoppingRepository
import grocery.shopping.data.ShoppingRepository.fetchGroceryList
import grocery.shopping.data.ShoppingRepository.listenToGroceryList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

private val CheckedGreenAccent = ComposeColor(0xFF118049)
private val CheckedGreenContainer = ComposeColor(0xFFE6F4EA)
private val DisplayRowShape = RoundedCornerShape(12.dp)
private val CheckSpringSpec = spring<Float>(
    dampingRatio = Spring.DampingRatioMediumBouncy,
    stiffness = Spring.StiffnessMedium,
)

private class CheckedAnimationState(initialChecked: Boolean) {
    var lastChecked: Boolean = initialChecked
    val progress = Animatable(if (initialChecked) 1f else 0f)
}

private class DisplayGroceryRow(
    val key: String,
    val firebaseKey: String?,
    val name: String,
    val quantity: Int,
    initialChecked: Boolean,
) {
    // Per-row checked state isolates taps and Firebase echoes to the single toggled row.
    var isChecked by mutableStateOf(initialChecked)
}

class ListDisplayer : AppCompatActivity() {

    private lateinit var listId: String
    private var groceryListener: ValueEventListener? = null

    private var displayRows by mutableStateOf<List<DisplayGroceryRow>>(emptyList())
    private var isLoading by mutableStateOf(value = true)

    val startForResult =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == RESULT_OK) {
                refreshList()
            }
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

        val extraListId = intent.getStringExtra("LIST_ID")
        val listName = intent.getStringExtra("LIST_NAME") ?: ""
        Log.d("ListDisplayerID", "listId: $extraListId")

        if (extraListId == null) {
            Log.e("ListDisplayer", "Error: LIST_ID extra is missing or null!")
            finish()
            return
        }

        listId = extraListId
        groceryListener = listenToGroceryList(listId) { listFromFirebase ->
            updateList(listFromFirebase)
        }

        setContent {
            MaterialTheme {
                ListDisplayerScreen(
                    listName = listName,
                    rows = displayRows,
                    isLoading = isLoading,
                    onBack = { onBackPressedDispatcher.onBackPressed() },
                    onEditClick = {
                        Log.d("ListDisplayerID2", "listId: $listId")
                        val editIntent = Intent(this@ListDisplayer, ListCreator::class.java)
                        editIntent.putExtra("ListID", listId)
                        startForResult.launch(editIntent)
                    },
                ) { index, row, newCheckedState ->
                    row.isChecked = newCheckedState
                    val itemKey = row.firebaseKey ?: index.toString()
                    Log.d("ListDisplayerDebug", "isChecked: $newCheckedState")
                    Log.d("ListDisplayerDebug", "itemKey: $itemKey")
                    ShoppingRepository.updateCheckStatusInFirebase(listId, itemKey, newCheckedState)
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::listId.isInitialized) {
            groceryListener?.let {
                ShoppingRepository.database.child(LISTS_PATH).child(listId).removeEventListener(it)
            }
        }
    }

    private fun updateList(listFromFirebase: MutableList<GroceryItems>) {
        val counts = HashMap<String, Int>(listFromFirebase.size)
        val keys = ArrayList<String>(listFromFirebase.size)
        for (item in listFromFirebase) {
            val count = (counts[item.name] ?: 0) + 1
            counts[item.name] = count
            keys.add(if (count == 1) item.name else "${item.name}#$count")
        }

        val current = displayRows
        var structureMatches = current.size == listFromFirebase.size
        if (structureMatches) {
            for (i in current.indices) {
                val existing = current[i]
                val incoming = listFromFirebase[i]
                if ((existing.key != keys[i]) ||
                    (existing.firebaseKey != incoming.firebaseKey) ||
                    (existing.quantity != incoming.quantity)
                ) {
                    structureMatches = false
                    break
                }
            }
        }

        if (structureMatches) {
            // Sync only changed checkmarks in place; local echoes are complete no-ops (0 recompositions).
            for (i in current.indices) {
                val incomingChecked = listFromFirebase[i].isChecked
                if (current[i].isChecked != incomingChecked) {
                    current[i].isChecked = incomingChecked
                }
            }
        } else {
            displayRows = listFromFirebase.mapIndexed { index, item ->
                DisplayGroceryRow(
                    key = keys[index],
                    firebaseKey = item.firebaseKey,
                    name = item.name,
                    quantity = item.quantity,
                    initialChecked = item.isChecked,
                )
            }
        }
        isLoading = false
    }

    fun refreshList() {
        fetchGroceryList(listId) { listFromFirebase ->
            updateList(listFromFirebase)
        }
    }
}

@Composable
private fun ListDisplayerScreen(
    listName: String,
    rows: List<DisplayGroceryRow>,
    isLoading: Boolean,
    onBack: () -> Unit,
    onEditClick: () -> Unit,
    onToggleChecked: (index: Int, row: DisplayGroceryRow, newChecked: Boolean) -> Unit,
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = listName,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.back),
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = onEditClick) {
                            Icon(
                                painter = painterResource(id = R.drawable.edit_list),
                                contentDescription = stringResource(R.string.edit_btn_title),
                            )
                        }
                    },
                )
            },
        ) { innerPadding ->
            if (isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            } else {
                // Hoist all theme/resource lookups and a single animation scope once for the entire list.
                val animationScope = rememberCoroutineScope()
                val xLabel = stringResource(R.string.x_string)
                val uncheckedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
                val onSurfaceColor = MaterialTheme.colorScheme.onSurface
                val onSurfaceVariantColor = MaterialTheme.colorScheme.onSurfaceVariant
                val qtyBaseStyle = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                )
                val xStyle = MaterialTheme.typography.bodyMedium.copy(
                    color = onSurfaceVariantColor,
                )
                val nameBaseStyle = MaterialTheme.typography.bodyLarge.copy(
                    textDirection = TextDirection.Rtl,
                    textAlign = TextAlign.Right,
                )
                val checkboxColors = CheckboxDefaults.colors(
                    checkedColor = CheckedGreenAccent,
                    checkmarkColor = ComposeColor.White,
                    uncheckedColor = CheckedGreenAccent,
                )

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(
                        items = rows,
                        key = { _, row -> row.key },
                        contentType = { _, _ -> "grocery_item" },
                    ) { index, row ->
                        GroceryDisplayRow(
                            row = row,
                            xLabel = xLabel,
                            animationScope = animationScope,
                            uncheckedContainerColor = uncheckedContainerColor,
                            onSurfaceColor = onSurfaceColor,
                            qtyBaseStyle = qtyBaseStyle,
                            xStyle = xStyle,
                            nameBaseStyle = nameBaseStyle,
                            checkboxColors = checkboxColors,
                            modifier = Modifier.animateItem(),
                        ) { checked ->
                            onToggleChecked(index, row, checked)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GroceryDisplayRow(
    row: DisplayGroceryRow,
    xLabel: String,
    animationScope: CoroutineScope,
    uncheckedContainerColor: ComposeColor,
    onSurfaceColor: ComposeColor,
    qtyBaseStyle: TextStyle,
    xStyle: TextStyle,
    nameBaseStyle: TextStyle,
    checkboxColors: CheckboxColors,
    modifier: Modifier = Modifier,
    onCheckedChange: (Boolean) -> Unit,
) {
    val isChecked = row.isChecked

    // Zero coroutines/LaunchedEffects during scroll; only animates when isChecked actually toggles.
    val animState = remember { CheckedAnimationState(isChecked) }
    SideEffect {
        if (animState.lastChecked != isChecked) {
            animState.lastChecked = isChecked
            animationScope.launch {
                animState.progress.animateTo(
                    targetValue = if (isChecked) 1f else 0f,
                    animationSpec = CheckSpringSpec,
                )
            }
        }
    }

    val textColor = if (isChecked) CheckedGreenAccent else onSurfaceColor
    val textDecoration = if (isChecked) TextDecoration.LineThrough else TextDecoration.None

    Row(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                val p = animState.progress.value
                val scale = 1f - (0.02f * p)
                scaleX = scale
                scaleY = scale
            }
            .clip(DisplayRowShape)
            .drawBehind {
                val p = animState.progress.value.coerceIn(0f, 1f)
                drawRect(lerp(uncheckedContainerColor, CheckedGreenContainer, p))
            }
            .clickable { onCheckedChange(!isChecked) }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .graphicsLayer {
                    val p = animState.progress.value.coerceIn(0f, 1f)
                    alpha = 1f - (0.4f * p)
                },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = row.quantity.toString(),
                style = qtyBaseStyle,
                textDecoration = textDecoration,
                color = textColor,
            )
            Text(
                text = xLabel,
                style = xStyle,
            )
            Text(
                text = row.name,
                style = nameBaseStyle,
                textDecoration = textDecoration,
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
        Checkbox(
            checked = isChecked,
            onCheckedChange = onCheckedChange,
            colors = checkboxColors,
        )
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
private fun ListDisplayerPreview() {
    MaterialTheme {
        ListDisplayerScreen(
            listName = "קניות שבועיות",
            rows = listOf(
                DisplayGroceryRow(key = "עגבניות שרי", firebaseKey = "0", name = "עגבניות שרי", quantity = 2, initialChecked = false),
                DisplayGroceryRow(key = "חלב 3%", firebaseKey = "1", name = "חלב 3%", quantity = 1, initialChecked = true),
                DisplayGroceryRow(key = "לחם שיפון", firebaseKey = "2", name = "לחם שיפון", quantity = 1, initialChecked = false),
            ),
            isLoading = false,
            onBack = {},
            onEditClick = {},
            onToggleChecked = { _, _, _ -> },
        )
    }
}
