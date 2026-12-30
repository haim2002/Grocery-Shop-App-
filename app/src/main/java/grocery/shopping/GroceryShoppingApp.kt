package grocery.shopping

import android.app.Application
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.database.DatabaseException
import com.google.firebase.database.database
import com.google.firebase.initialize

class GroceryShoppingApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Firebase.initialize(this)
        AppCheckInitializer.install()
        try {
            Firebase.database.setPersistenceEnabled(true)
        } catch (e: DatabaseException) {
            Log.w("GroceryShoppingApp", "Database persistence already initialized: ${e.message}")
        }
    }
}
