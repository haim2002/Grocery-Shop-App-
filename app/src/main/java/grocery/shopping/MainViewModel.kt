package grocery.shopping

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.ValueEventListener
import grocery.shopping.data.LISTS_PATH
import grocery.shopping.data.ListInfo
import grocery.shopping.data.METADATA_PATH
import grocery.shopping.data.RECIPES_METADATA_PATH
import grocery.shopping.data.RecipeMetadata
import grocery.shopping.data.ShoppingRepository

class MainViewModel : ViewModel() {

    var shoppingLists by mutableStateOf<List<ListInfo>>(emptyList())
        private set

    var isLoading by mutableStateOf(true)
        private set

    var recipes by mutableStateOf<List<RecipeMetadata>>(emptyList())
        private set

    var isRecipesLoading by mutableStateOf(true)
        private set

    private var metadataListener: ValueEventListener? = null
    private var recipesListener: ValueEventListener? = null

    init {
        ShoppingRepository.database.child(LISTS_PATH).keepSynced(true)
        startListeningToMetadata()
        startListeningToRecipes()
    }

    private fun startListeningToMetadata() {
        if (metadataListener != null) return

        metadataListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val allMetadata = mutableListOf<ListInfo>()
                for (listSnapshot in snapshot.children) {
                    val metadata = listSnapshot.getValue(ListInfo::class.java)
                    if (metadata != null) {
                        metadata.firebaseKey = listSnapshot.key.toString()
                        allMetadata.add(metadata)
                    }
                }
                shoppingLists = allMetadata
                isLoading = false
            }

            override fun onCancelled(error: DatabaseError) {
                isLoading = false
            }
        }

        metadataListener?.let {
            ShoppingRepository.database.child(METADATA_PATH).addValueEventListener(it)
        }
    }

    private fun startListeningToRecipes() {
        if (recipesListener != null) return

        recipesListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val allRecipes = mutableListOf<RecipeMetadata>()
                for (recipeSnapshot in snapshot.children) {
                    val metadata = recipeSnapshot.getValue(RecipeMetadata::class.java)
                    if (metadata != null) {
                        metadata.firebaseKey = recipeSnapshot.key.toString()
                        allRecipes.add(metadata)
                    }
                }
                recipes = allRecipes
                isRecipesLoading = false
            }

            override fun onCancelled(error: DatabaseError) {
                isRecipesLoading = false
            }
        }

        recipesListener?.let {
            ShoppingRepository.database.child(RECIPES_METADATA_PATH).addValueEventListener(it)
        }
    }

    override fun onCleared() {
        super.onCleared()
        ShoppingRepository.database.child(LISTS_PATH).keepSynced(false)
        metadataListener?.let {
            ShoppingRepository.database.child(METADATA_PATH).removeEventListener(it)
        }
        recipesListener?.let {
            ShoppingRepository.database.child(RECIPES_METADATA_PATH).removeEventListener(it)
        }
    }
}
