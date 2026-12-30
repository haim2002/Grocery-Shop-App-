package grocery.shopping.creator

import android.text.TextWatcher
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.AutoCompleteTextView
import android.widget.EditText
import android.widget.Spinner
import android.widget.Toast
import androidx.core.widget.doAfterTextChanged
import androidx.recyclerview.widget.RecyclerView
import grocery.shopping.R
import grocery.shopping.data.ListInfo
import grocery.shopping.data.DEFAULT_ITEM_QUANTITY
import grocery.shopping.data.DEFAULT_PRODUCT_NAME
import grocery.shopping.data.GroceryCategoryClassifier
import grocery.shopping.data.GroceryItems
import grocery.shopping.data.MAX_ITEM_QUANTITY
import grocery.shopping.data.MIN_ITEM_QUANTITY
import grocery.shopping.data.ShoppingRepository
import grocery.shopping.data.UNNAMED_LIST
import grocery.shopping.data.choosingListNameInDialog
import grocery.shopping.data.getGoogleUserName
import grocery.shopping.data.groceryMap

class ListCreatorAdapter(
    var listOfProducts: MutableList<GroceryItems>,
    var metadataList: ListInfo,
    var listID: String?,
) : RecyclerView.Adapter<ListCreatorAdapter.ItemViewHolder>() {


    class ItemViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        //reference to the views in the layout
        // Change this line
        val productName: AutoCompleteTextView = itemView.findViewById(R.id.productName)
        val productAmount: Spinner = itemView.findViewById(R.id.productAmount)


    }

    init {

        Log.d("ListCreatorAdapter", "listOfProducts: $listOfProducts")


    }


    override fun onCreateViewHolder(
        parent: ViewGroup,
        viewType: Int,
    ): ItemViewHolder { //inflate the layout of each item
        val inflatedView: View = LayoutInflater.from(parent.context)
            .inflate(R.layout.list_creator_adapter, parent, false)
        return ItemViewHolder(inflatedView)
    }

    override fun onBindViewHolder(holder: ItemViewHolder, position: Int) {
        val currentItem = listOfProducts[position]

        // Remove the old listener stored in the tag
        (holder.productName.tag as? TextWatcher)?.let {
            holder.productName.removeTextChangedListener(it)
        }

        // update the views with the data
        holder.productName.setText(currentItem.name)

        // update the name for what the user typed
        val watcher = holder.productName.doAfterTextChanged { text ->
            currentItem.name = text.toString()
        }
        holder.productName.tag = watcher


        // creates auto complete suggestions from the grocery map
        val suggestionsList = groceryMap.keys.toList()
        val adapter = ArrayAdapter(
            holder.itemView.context,
            android.R.layout.simple_dropdown_item_1line,
            suggestionsList
        )
        holder.productName.threshold = 1
        holder.productName.setAdapter(adapter)
        holder.productName.setText(currentItem.name, false)


        // SPINNER SETUP
        val options = (MIN_ITEM_QUANTITY..MAX_ITEM_QUANTITY).map { it.toString() }
        val spinnerAdapter = ArrayAdapter(
            holder.itemView.context,
            android.R.layout.simple_spinner_item,
            options
        )
        holder.productAmount.adapter = spinnerAdapter

        // Show the saved quantity
        val selectionIndex = (currentItem.quantity - MIN_ITEM_QUANTITY).coerceAtLeast(0)
        holder.productAmount.setSelection(
            selectionIndex,
            false
        ) // 'false' prevents triggering listener immediately

        // save spinner quantity to the list as int
        holder.productAmount.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, pos: Int, id: Long) {
                currentItem.quantity = options[pos].toInt()
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
    }

    // return the number of items in the list
    override fun getItemCount(): Int {

        return listOfProducts.size
    }

    // Add a new item to the list
    fun addNewItem(recyclerView: RecyclerView) {

        if (listOfProducts.isEmpty() || listOfProducts[listOfProducts.size - 1].name.isNotBlank()) {

            listOfProducts.add(
                GroceryItems(
                    name = DEFAULT_PRODUCT_NAME,
                    quantity = DEFAULT_ITEM_QUANTITY
                )
            )
            // Notify the adapter that an item has been added
            notifyItemInserted(listOfProducts.size - 1)

            useKeyboardForNextLIne(recyclerView)
        } else {
            Toast.makeText(
                recyclerView.context,
                recyclerView.context.getString(R.string.toast_fill_current_line),
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    // make keyboard show for the new line in recyclerview
    fun useKeyboardForNextLIne(recyclerView: RecyclerView) {
        // Scroll to the new item
        recyclerView.scrollToPosition(listOfProducts.size - 1)
        recyclerView.post {
            // refence to the last item in the list
            val viewHolder = recyclerView.findViewHolderForAdapterPosition(listOfProducts.size - 1)
            //reference to the edit text in the last item
            val editText = viewHolder?.itemView?.findViewById<EditText>(R.id.productName)
            editText?.let {
                // Set focus on the EditText
                it.requestFocus()
                // Show the keyboard
                val activity = recyclerView.context as? android.app.Activity
                activity?.window?.let { window ->
                    androidx.core.view.WindowCompat.getInsetsController(window, it).show(androidx.core.view.WindowInsetsCompat.Type.ime())
                }
            }
        }

    }

    fun removeItem(position: Int) {
        if (listOfProducts.isNotEmpty()) {
            listOfProducts.removeAt(position)
            notifyItemRemoved(position)
        }
    }

    fun replaceItems(newItems: List<GroceryItems>) {
        val oldSize = listOfProducts.size
        listOfProducts.clear()
        if (oldSize > 0) {
            notifyItemRangeRemoved(0, oldSize)
        }
        listOfProducts.addAll(newItems)
        if (listOfProducts.isNotEmpty()) {
            notifyItemRangeInserted(0, listOfProducts.size)
        }
    }

    suspend fun saveItems(recyclerView: RecyclerView): SaveResult {


        //  check if data is valid
        if (!isDataValid(listOfProducts)) {
            return SaveResult.EmptyList
        }

        // prepare the data instantly using groceryMap + cached categories (no AI wait)
        Log.d("list before sorting", "listOfProducts: $listOfProducts")
        val finalSortedList = GroceryCategoryClassifier.sortWithCacheOnly(listOfProducts)
        Log.d("list after sorting", "finalSortedList: $finalSortedList")


        //if there is no previous list, create a new one from scratch
        if (listID == null) {

            val listName = choosingListNameInDialog(recyclerView.context)
            metadataList = ListInfo(
                listName = listName,
                createdBy = getGoogleUserName(),
                updatedBy = getGoogleUserName()
            )
            if (metadataList.listName == UNNAMED_LIST) {
                return SaveResult.CanceledByUserInfo
            }
            //save to firebase
            val result = ShoppingRepository.saveList(finalSortedList, metadataList)
            return if (result.isSuccess) {
                result.getOrNull()?.let { createdId ->
                    GroceryCategoryClassifier.classifyAndUpdateShoppingListInBackground(
                        createdId,
                        finalSortedList
                    )
                }
                SaveResult.Success
            } else {
                SaveResult.NetworkError
            }
        } else {

            metadataList.timeCreated = System.currentTimeMillis()
            metadataList.updatedBy = getGoogleUserName()
            Log.d("FirebaseDebug", "Sending Update to ID: '$listID'")
            val result =
                ShoppingRepository.updateListInFirebase(listID!!, finalSortedList, metadataList)
            return if (result.isSuccess) {
                GroceryCategoryClassifier.classifyAndUpdateShoppingListInBackground(
                    listID!!,
                    finalSortedList
                )
                SaveResult.Success
            } else {
                SaveResult.NetworkError
            }
        }

    }

    sealed class SaveResult {
        object Success : SaveResult()
        object EmptyList : SaveResult()
        object CanceledByUserInfo : SaveResult()
        object NetworkError : SaveResult()
    }

    // check if the list is valid
    fun isDataValid(listOfProducts: MutableList<GroceryItems>): Boolean {
        return listOfProducts.any { it.name.isNotBlank() }
    }
}
