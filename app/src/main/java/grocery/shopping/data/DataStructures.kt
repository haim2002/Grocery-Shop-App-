package grocery.shopping.data

import com.google.firebase.database.Exclude

data class ListInfo(
    var listName: String = UNNAMED_LIST,
    var timeCreated: Long = System.currentTimeMillis(),
    var createdBy: String = DEFAULT_USER_NAME,
    var updatedBy: String = DEFAULT_USER_NAME,
    var firebaseKey: String = "null"
)

data class RecipeMetadata(
    var name: String = UNNAMED_LIST,
    var createdBy: String = DEFAULT_USER_NAME,
    @get:Exclude
    @set:Exclude
    var firebaseKey: String = "null"
)

data class Recipe(
    var groceryList: MutableList<GroceryItems> = mutableListOf(),
    var recepie: String = ""
)




