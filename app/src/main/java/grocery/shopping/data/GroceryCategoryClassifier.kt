package grocery.shopping.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration.Companion.seconds

/**
 * Handles grocery item categorization by combining:
 * 1. Local hardcoded dictionaries (`groceryMap` in GroceryData).
 * 2. Firebase-persisted custom category cache (`custom_categories`).
 * 3. Gemini AI model fallback for unknown items, running entirely asynchronously in the background.
 */
object GroceryCategoryClassifier {

    private const val TAG = "GroceryAI"

    // Prefer lightweight Flash-Lite first (faster & higher free-tier quota), falling back to Flash.
    private val MODEL_CANDIDATES = listOf(
        "gemini-3.5-flash-lite",
        "gemini-3.8-flash",
    )

    private val CACHE_FETCH_TIMEOUT = 3.seconds
    private val AI_TIMEOUT = 15.seconds

    // Dedicated background scope for asynchronous AI classification and Firebase writes
    private val backgroundScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // Set of all allowed grocery categories
    private val validCategories = setOf(
        VEGETABLES_TYPE,
        FRUIT_TYPE,
        Drinks_TYPE,
        DAIRY_TYPE,
        BAKERY_TYPE,
        MEAT_TYPE,
        Pantry_TYPE,
        Cleaning_TYPE,
    )

    // Exact same category ordering used by sortGroceryInput() for consistent UI sorting
    private val categoryOrder = listOf(
        VEGETABLES_TYPE,
        FRUIT_TYPE,
        Drinks_TYPE,
        DAIRY_TYPE,
        BAKERY_TYPE,
        MEAT_TYPE,
        Pantry_TYPE,
        Cleaning_TYPE,
        GENERAL_TYPE,
    )

    // Thread-safe in-memory cache keyed by ShoppingRepository.sanitizeCategoryKey(name)
    private val cachedCategories = ConcurrentHashMap<String, String>()
    // Items that Gemini explicitly classified as GENERAL during this session (avoid burning quota)
    private val sessionGeneralItems = ConcurrentHashMap.newKeySet<String>()
    private val cacheMutex = Mutex()
    @Volatile
    private var cacheLoaded = false

    private fun cacheKey(name: String): String = ShoppingRepository.sanitizeCategoryKey(name)

    /**
     * Performs a fast, non-blocking sort using `groceryMap` + already-cached Firebase custom categories (0 AI wait).
     * Unknown items remain in [GENERAL_TYPE] until processed in the background.
     */
    suspend fun sortWithCacheOnly(items: MutableList<GroceryItems>): MutableList<GroceryItems> {
        // Step 1: Ensure custom categories cache from Firebase is loaded (bounded by a short timeout)
        ensureCacheLoaded()

        // Step 2: Sort using local hardcoded rules & dictionary
        val initialSorted = sortGroceryInput(items)

        // Step 3: Apply custom cached categories to any remaining GENERAL items
        return applyCachedCategories(initialSorted).first
    }

    /**
     * Returns distinct item names currently in [GENERAL_TYPE] that are not yet present in the custom cache.
     */
    fun getUnknownNames(items: List<GroceryItems>): List<String> {
        return items
            .asSequence()
            .filter { ((it.type == GENERAL_TYPE) || it.type.isBlank()) && it.name.isNotBlank() }
            .map { it.name.trim() }
            .filter { name ->
                val key = cacheKey(name)
                key.isNotEmpty() && (cachedCategories[key] == null) && !sessionGeneralItems.contains(key)
            }
            .distinct()
            .toList()
    }

    /**
     * Runs Gemini AI classification in the background without blocking list saving.
     * Caches results under `custom_categories` in Firebase and re-sorts the saved shopping list in place.
     */
    fun classifyAndUpdateShoppingListInBackground(listId: String, items: List<GroceryItems>) {
        val unknownNames = getUnknownNames(items)
        if (unknownNames.isEmpty()) return

        backgroundScope.launch {
            val aiResults = classifyAndCache(unknownNames)
            Log.d(TAG, "AI results for list $listId: $aiResults")

            try {
                val listRef = ShoppingRepository.database.child(LISTS_PATH).child(listId)
                val snapshot = listRef.get().await()
                val currentItems = mutableListOf<GroceryItems>()
                for (child in snapshot.children) {
                    val item = child.getValue(GroceryItems::class.java) ?: continue
                    currentItems.add(item)
                }
                if (currentItems.isEmpty()) return@launch

                // Apply any newly learned or cached categories while preserving quantities and checked states
                val (updated, updatedAny) = applyCachedCategories(currentItems)
                if (!updatedAny) {
                    Log.d(TAG, "No category updates to apply for shopping list $listId")
                    return@launch
                }

                listRef.setValue(updated).await()
                Log.d(TAG, "Background-updated shopping list $listId with ${aiResults.size} learned items")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to update shopping list in background: ${e.message}", e)
            }
        }
    }

    /**
     * Runs Gemini AI classification in the background without blocking recipe saving.
     * Caches results under `custom_categories` in Firebase and re-sorts the saved recipe's groceryList in place.
     */
    fun classifyAndUpdateRecipeInBackground(recipeId: String, items: List<GroceryItems>) {
        val unknownNames = getUnknownNames(items)
        if (unknownNames.isEmpty()) return

        backgroundScope.launch {
            val aiResults = classifyAndCache(unknownNames)
            Log.d(TAG, "AI results for recipe $recipeId: $aiResults")

            try {
                val listRef = ShoppingRepository.database
                    .child(RECIPES_PATH)
                    .child(recipeId)
                    .child("groceryList")
                val snapshot = listRef.get().await()
                val currentItems = mutableListOf<GroceryItems>()
                for (child in snapshot.children) {
                    val item = child.getValue(GroceryItems::class.java) ?: continue
                    currentItems.add(item)
                }
                if (currentItems.isEmpty()) return@launch

                val (updated, updatedAny) = applyCachedCategories(currentItems)
                if (!updatedAny) {
                    Log.d(TAG, "No category updates to apply for recipe $recipeId")
                    return@launch
                }

                listRef.setValue(updated).await()
                Log.d(TAG, "Background-updated recipe $recipeId with ${aiResults.size} learned items")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to update recipe in background: ${e.message}", e)
            }
        }
    }

    /**
     * Checks cache, filters out already known items, queries Gemini AI for truly unknown items,
     * and saves new classifications back to Firebase custom categories.
     */
    private suspend fun classifyAndCache(unknownNames: List<String>): Map<String, String> {
        ensureCacheLoaded()
        val stillUnknown = unknownNames.filter { name ->
            val key = cacheKey(name)
            key.isNotEmpty() && cachedCategories[key] == null && !sessionGeneralItems.contains(key)
        }
        if (stillUnknown.isEmpty()) return emptyMap()

        // Step 3: AI Fallback via Gemini
        val rawResults = classifyHebrewItemsWithGemini(stillUnknown)
        val validResults = mutableMapOf<String, String>()
        for ((name, category) in rawResults) {
            val key = cacheKey(name)
            if (key.isEmpty()) continue
            if (category in validCategories) {
                cachedCategories[key] = category
                validResults[key] = category
            } else if (category == GENERAL_TYPE) {
                sessionGeneralItems.add(key)
            }
        }

        if (validResults.isNotEmpty()) {
            ShoppingRepository.saveCustomCategories(validResults)
        }
        return validResults
    }

    /**
     * Replaces GENERAL (or blank) categories with resolved cached categories and sorts the list
     * according to categoryOrder. Returns the list and whether any item was updated.
     */
    private fun applyCachedCategories(items: List<GroceryItems>): Pair<MutableList<GroceryItems>, Boolean> {
        var updatedAny = false
        val reclassified = items.map { item ->
            val resolvedType = if (item.type == GENERAL_TYPE || item.type.isBlank()) {
                cachedCategories[cacheKey(item.name)]
            } else {
                null
            }
            if (resolvedType != null && resolvedType in validCategories) {
                updatedAny = true
                GroceryItems(
                    type = resolvedType,
                    name = item.name,
                    quantity = item.quantity,
                    isChecked = item.isChecked,
                )
            } else {
                item
            }
        }

        if (!updatedAny) {
            return items.toMutableList() to false
        }

        val sorted = reclassified
            .asSequence()
            .sortedWith(
                compareBy(
                    { categoryOrder.indexOf(it.type).let { idx -> if (idx >= 0) idx else categoryOrder.lastIndex } },
                    { it.name },
                ),
            )
            .toList()
            .toMutableList()
        return sorted to true
    }

    /**
     * Lazily loads custom categories from Firebase Realtime Database into memory once.
     * Uses a short timeout so saving is never blocked, and retries later if a fetch failed.
     */
    private suspend fun ensureCacheLoaded() {
        if (cacheLoaded) return
        cacheMutex.withLock {
            if (cacheLoaded) return
            val fetchResult = withTimeoutOrNull(CACHE_FETCH_TIMEOUT) {
                ShoppingRepository.fetchCustomCategories()
            }
            if (fetchResult != null && fetchResult.isSuccess) {
                fetchResult.getOrNull()?.let { fromFirebase ->
                    cachedCategories.putAll(fromFirebase)
                }
                cacheLoaded = true
            } else if (fetchResult == null) {
                Log.w(TAG, "Fetching custom categories timed out after $CACHE_FETCH_TIMEOUT, continuing without blocking")
            }
        }
    }

    /**
     * Sends a prompt to Gemini (trying models in [MODEL_CANDIDATES] order) to classify unknown Hebrew items.
     */
    private suspend fun classifyHebrewItemsWithGemini(names: List<String>): Map<String, String> {
        val prompt = buildString {
            appendLine(
                "Classify each Hebrew grocery item into the single best category from: " +
                    "Vegetables, Fruit, Drinks, Dairy, Bakery, Meat, Pantry, Cleaning. " +
                    "Only use GENERAL if it clearly does not belong to any grocery or household category.",
            )
            appendLine("Reply ONLY with plain lines formatted exactly as: item=Category (no bullets, numbering, or markdown).")
            appendLine("Items:")
            names.forEach { appendLine(it) }
        }

        for (modelName in MODEL_CANDIDATES) {
            try {
                val model = Firebase.ai(backend = GenerativeBackend.googleAI())
                    .generativeModel(modelName)

                val response = withTimeoutOrNull(AI_TIMEOUT) {
                    model.generateContent(prompt)
                }
                if (response == null) {
                    Log.w(TAG, "AI classification ($modelName) timed out after $AI_TIMEOUT, trying next model")
                    continue
                }

                response.usageMetadata?.let { usage ->
                    Log.d(
                        TAG,
                        "[$modelName] Tokens used -> prompt: ${usage.promptTokenCount}, " +
                            "output: ${usage.candidatesTokenCount}, total: ${usage.totalTokenCount}",
                    )
                }

                val text = response.text.orEmpty()
                Log.d(TAG, "[$modelName] Gemini raw response:\n$text")
                return parseClassificationResponse(text, names)
            } catch (e: Exception) {
                Log.e(TAG, "AI classification failed on $modelName: ${e.message}")
            }
        }

        Log.e(TAG, "All Gemini models failed for items: $names, keeping GENERAL")
        return emptyMap()
    }

    private fun normalizeForMatching(text: String): String {
        return text
            .trim()
            .replace(Regex("""^[-*•\d.)\s]+"""), "")
            .trim('"', '\'', '`', '*', ' ')
            .replace("'", "")
            .replace(Regex("""\s+"""), " ")
            .lowercase()
    }

    /**
     * Parses key=Value response lines from Gemini into a validated category map.
     * Tolerates markdown formatting, bullets, extra whitespace, and trailing punctuation.
     */
    private fun parseClassificationResponse(
        responseText: String,
        requestedNames: List<String>,
    ): Map<String, String> {
        val allowedCategories = (validCategories + GENERAL_TYPE).associateBy { it.lowercase() }
        val requestedByNormalized = requestedNames.associateBy { normalizeForMatching(it) }
        val parsed = mutableMapOf<String, String>()

        for (rawLine in responseText.lines()) {
            val line = rawLine.trim()
            if (!line.contains("=")) continue
            val parts = line.split("=", limit = 2)
            val normalizedName = normalizeForMatching(parts[0])
            val cleanedCategory = parts[1]
                .trim()
                .trim('"', '\'', '`', '*', '.', ',', ';', ' ')
                .lowercase()
            val resolvedCategory = allowedCategories[cleanedCategory] ?: continue
            val originalName = requestedByNormalized[normalizedName] ?: continue
            parsed[originalName] = resolvedCategory
        }
        return parsed
    }
}
