package grocery.shopping.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.ValueEventListener
import com.google.firebase.database.database
import kotlinx.coroutines.tasks.await

object ShoppingRepository {

    val database = Firebase.database(DATABASE_URL).reference

    //function that saves the list to firebase
    suspend fun saveList(
        shoppingList: MutableList<GroceryItems>,
        shoppingListDetails: ListInfo,
    ): Result<String> = try {

        //generates firebase key
        val newListKey = database.child(LISTS_PATH).push().key
            ?: throw Exception("Could not generate Firebase Key")

        //sends the data to firebase
        val updates = mapOf(
            "$METADATA_PATH/$newListKey" to shoppingListDetails,
            "$LISTS_PATH/$newListKey" to shoppingList,
        )

        //waits for request to complete
        database.updateChildren(updates).await()

        //returns created list key
        Result.success(newListKey)
    } catch (e: Exception) {
        Result.failure(e)
    }

    //function that fetches the specific list from firebase
    fun fetchGroceryList(key: String?, onResult: (MutableList<GroceryItems>) -> Unit) {

        if (key == null) return
        // Point to the "LISTS_PATH" node, then the specific key
        val specificRef = database.child(LISTS_PATH).child(key)

        specificRef.addListenerForSingleValueEvent(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val items = mutableListOf<GroceryItems>()

                // 2. Iterate through the children to build your list
                for (itemSnapshot in snapshot.children) {
                    val item = itemSnapshot.getValue(GroceryItems::class.java)
                    if (item != null) {
                        item.firebaseKey = itemSnapshot.key
                        items.add(item)
                    }
                }

                onResult(items)
            }

            override fun onCancelled(error: DatabaseError) {
                Log.e("Firebase", "Error: ${error.message}")
            }
        })
    }

    //function that listens to real-time changes in a specific grocery list
    fun listenToGroceryList(key: String?, onResult: (MutableList<GroceryItems>) -> Unit): ValueEventListener? {
        if (key == null) return null
        val specificRef = database.child(LISTS_PATH).child(key)

        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val items = mutableListOf<GroceryItems>()
                for (itemSnapshot in snapshot.children) {
                    val item = itemSnapshot.getValue(GroceryItems::class.java)
                    if (item != null) {
                        item.firebaseKey = itemSnapshot.key
                        items.add(item)
                    }
                }
                onResult(items)
            }

            override fun onCancelled(error: DatabaseError) {
                Log.e("Firebase", "Error listening to grocery list: ${error.message}")
            }
        }
        specificRef.addValueEventListener(listener)
        return listener
    }

    // function that fetches specific metadata list from firebase
    fun fetchMetadataList(key: String?, onResult: (ListInfo) -> Unit) {
        if (key == null) return
        // Point to the "METADATA_PATH" node, then the specific key
        val specificRef = database.child(METADATA_PATH).child(key)

        specificRef.addListenerForSingleValueEvent(
            object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val item = snapshot.getValue(ListInfo::class.java)
                    item?.let(onResult)
                }

                override fun onCancelled(error: DatabaseError) {
                    Log.e("Firebase", error.message)
                }
            },
        )
    }

    //function that deletes the list from firebase
    fun deleteListFromFirebase(firebaseKey: String) {
        if (firebaseKey.isNotEmpty()) {
            database.child(METADATA_PATH).child(firebaseKey).removeValue()
            database.child(LISTS_PATH).child(firebaseKey).removeValue().addOnSuccessListener {
                Log.d("DELETE_CHECK", "Successfully deleted: $firebaseKey")
            }.addOnFailureListener { error ->
                Log.e("DELETE_CHECK", "Failed to delete: ${error.message}")
            }
        }
    }

    // a function that updates specific branch in the firebase
    suspend fun updateListInFirebase(
        id: String, items: List<GroceryItems>, meta: ListInfo
    ): Result<Unit> {
        return try {
            // update metadata and grocery list at a specific branch
            database.child(LISTS_PATH).child(id).setValue(items).await()
            database.child(METADATA_PATH).child(id).setValue(meta).await()


            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // function that updates the checkbox status in firebase
    fun updateCheckStatusInFirebase(listId: String, itemID: String, isChecked: Boolean) {

        // Point to the specific item
        val itemRef = database.child(LISTS_PATH).child(listId).child(itemID)

        // Create a map of the updates
        val updates = mapOf(
            "isChecked" to isChecked
        )

        //Use updateChildren to merge the change
        itemRef.updateChildren(updates).addOnFailureListener {
            // Handle any database errors here
            Log.e("Firebase", "Failed to update checkbox", it)
        }
    }

    // a function that updates the list name in firebase
    fun updateListNameInFirebase(listId: String, listName: String) {

        // Point to the specific item
        val itemRef = database.child(METADATA_PATH).child(listId)

        // Create a map of the updates
        val updates = mapOf(
            "listName" to listName

        )

        // Use updateChildren to merge the change
        itemRef.updateChildren(updates).addOnFailureListener {
            // Handle any database errors here
            Log.e("Firebase", "Failed to update name", it)
        }
    }

    // --- Recipes ---

    suspend fun saveRecipe(
        recipe: Recipe,
        metadata: RecipeMetadata
    ): Result<String> = try {
        val newRecipeKey = database.child(RECIPES_PATH).push().key
            ?: throw Exception("Could not generate Firebase Key")

        val updates = mapOf(
            "$RECIPES_METADATA_PATH/$newRecipeKey" to metadata,
            "$RECIPES_PATH/$newRecipeKey" to recipe
        )

        database.updateChildren(updates).await()
        Result.success(newRecipeKey)
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun updateRecipe(
        recipeId: String,
        recipe: Recipe,
        metadata: RecipeMetadata
    ): Result<Unit> = try {
        val updates = mapOf(
            "$RECIPES_METADATA_PATH/$recipeId" to metadata,
            "$RECIPES_PATH/$recipeId" to recipe
        )
        database.updateChildren(updates).await()
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    fun deleteRecipeFromFirebase(recipeId: String) {
        if (recipeId.isNotEmpty()) {
            database.child(RECIPES_METADATA_PATH).child(recipeId).removeValue()
            database.child(RECIPES_PATH).child(recipeId).removeValue().addOnSuccessListener {
                Log.d("DELETE_RECIPE", "Successfully deleted recipe: $recipeId")
            }.addOnFailureListener { error ->
                Log.e("DELETE_RECIPE", "Failed to delete recipe: ${error.message}")
            }
        }
    }

    fun updateRecipeNameInFirebase(recipeId: String, newName: String) {
        val itemRef = database.child(RECIPES_METADATA_PATH).child(recipeId)
        val updates = mapOf("name" to newName)
        itemRef.updateChildren(updates).addOnFailureListener {
            Log.e("Firebase", "Failed to update recipe name", it)
        }
    }

    fun listenToRecipe(key: String?, onResult: (Recipe?) -> Unit): ValueEventListener? {
        if (key == null) return null
        val specificRef = database.child(RECIPES_PATH).child(key)

        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val recipe = snapshot.getValue(Recipe::class.java)
                onResult(recipe)
            }

            override fun onCancelled(error: DatabaseError) {
                Log.e("Firebase", "Error listening to recipe: ${error.message}")
            }
        }
        specificRef.addValueEventListener(listener)
        return listener
    }

    fun fetchRecipeOnce(key: String?, onResult: (Recipe?) -> Unit) {
        if (key == null) return
        database.child(RECIPES_PATH).child(key)
            .addListenerForSingleValueEvent(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    onResult(snapshot.getValue(Recipe::class.java))
                }

                override fun onCancelled(error: DatabaseError) {
                    Log.e("Firebase", "Error fetching recipe: ${error.message}")
                    onResult(null)
                }
            })
    }

    fun fetchAllShoppingMetadataOnce(onResult: (List<ListInfo>) -> Unit) {
        database.child(METADATA_PATH)
            .addListenerForSingleValueEvent(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val allMetadata = mutableListOf<ListInfo>()
                    for (listSnapshot in snapshot.children) {
                        val metadata = listSnapshot.getValue(ListInfo::class.java)
                        if (metadata != null) {
                            metadata.firebaseKey = listSnapshot.key.toString()
                            allMetadata.add(metadata)
                        }
                    }
                    onResult(allMetadata)
                }

                override fun onCancelled(error: DatabaseError) {
                    Log.e("Firebase", "Failed to fetch shopping metadata: ${error.message}")
                    onResult(emptyList())
                }
            })
    }

    suspend fun addItemsToExistingShoppingList(
        listId: String,
        itemsToAdd: List<GroceryItems>
    ): Result<Unit> = try {
        val listRef = database.child(LISTS_PATH).child(listId)
        val snapshot = listRef.get().await()

        val mergedList = mutableListOf<GroceryItems>()
        for (child in snapshot.children) {
            val item = child.getValue(GroceryItems::class.java)
            item?.let(mergedList::add)
        }

        val existingNames = mergedList.mapTo(HashSet()) { it.name.trim() }

        for (newItem in itemsToAdd) {
            val trimmedName = newItem.name.trim()
            if (trimmedName.isNotEmpty() && existingNames.add(trimmedName)) {
                mergedList.add(
                    GroceryItems(
                        type = newItem.type,
                        name = trimmedName,
                        quantity = newItem.quantity,
                        isChecked = false,
                    ),
                )
            }
        }

        val sortedList = GroceryCategoryClassifier.sortWithCacheOnly(mergedList)

        val metadataUpdates = mapOf(
            "updatedBy" to getGoogleUserName(),
            "timeCreated" to System.currentTimeMillis()
        )
        listRef.setValue(sortedList).await()
        database.child(METADATA_PATH).child(listId).updateChildren(metadataUpdates).await()

        GroceryCategoryClassifier.classifyAndUpdateShoppingListInBackground(listId, sortedList)

        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun createShoppingListFromRecipe(
        listName: String,
        items: List<GroceryItems>
    ): Result<Unit> {
        val freshItems = GroceryCategoryClassifier.sortWithCacheOnly(
            items.asSequence().map {
                GroceryItems(
                    type = it.type,
                    name = it.name,
                    quantity = it.quantity,
                    isChecked = false,
                )
            }.toMutableList(),
        )
        val user = getGoogleUserName()
        val metadata = ListInfo(
            listName = listName,
            createdBy = user,
            updatedBy = user
        )
        return saveList(freshItems, metadata).onSuccess { createdId ->
            GroceryCategoryClassifier.classifyAndUpdateShoppingListInBackground(
                createdId,
                freshItems
            )
        }.map { }
    }

    // --- Custom AI-learned category cache ---

    internal fun sanitizeCategoryKey(name: String): String {
        return name.trim()
            .replace(".", "")
            .replace("#", "")
            .replace("$", "")
            .replace("[", "")
            .replace("]", "")
            .replace("/", "")
    }

    suspend fun fetchCustomCategories(): Result<Map<String, String>> = try {
        val snapshot = database.child(CUSTOM_CATEGORIES_PATH).get().await()
        val result = mutableMapOf<String, String>()
        for (child in snapshot.children) {
            val key = child.key ?: continue
            val category = child.getValue(String::class.java) ?: continue
            val sanitizedKey = sanitizeCategoryKey(key)
            if (sanitizedKey.isNotEmpty()) {
                result[sanitizedKey] = category
            }
        }
        Log.d("GroceryAI", "Loaded ${result.size} custom categories from Firebase")
        Result.success(result)
    } catch (e: Exception) {
        Log.e("GroceryAI", "Failed to fetch custom categories: ${e.message}", e)
        Result.failure(e)
    }

    suspend fun saveCustomCategories(newEntries: Map<String, String>): Result<Unit> {
        if (newEntries.isEmpty()) return Result.success(Unit)
        return try {
            val sanitizedUpdates = mutableMapOf<String, Any>()
            for ((name, category) in newEntries) {
                val key = sanitizeCategoryKey(name)
                if (key.isNotEmpty()) {
                    sanitizedUpdates[key] = category
                }
            }
            if (sanitizedUpdates.isNotEmpty()) {
                database.child(CUSTOM_CATEGORIES_PATH).updateChildren(sanitizedUpdates).await()
                Log.d("GroceryAI", "Saved ${sanitizedUpdates.size} custom categories to Firebase: $sanitizedUpdates")
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("GroceryAI", "Failed to save custom categories: ${e.message}", e)
            Result.failure(e)
        }
    }

}