package grocery.shopping

import android.app.Application
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.database.DatabaseException
import com.google.firebase.database.database
import com.google.firebase.initialize
import grocery.shopping.data.DATABASE_URL

class GroceryShoppingApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Firebase.initialize(this)
        AppCheckInitializer.install()
        try {
            Firebase.database(DATABASE_URL).setPersistenceEnabled(true)
        } catch (e: DatabaseException) {
            Log.w("GroceryShoppingApp", "Database persistence already initialized: ${e.message}")
        }
    }
}
