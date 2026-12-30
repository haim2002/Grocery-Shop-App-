package grocery.shopping.data

import com.google.firebase.database.Exclude
import com.google.firebase.database.PropertyName


@Suppress("unused")
open class GroceryItems(
    open var type: String = GENERAL_TYPE,
    open var name: String = DEFAULT_PRODUCT_NAME,
    open var quantity: Int = DEFAULT_ITEM_QUANTITY,
    @get:PropertyName("isChecked") // Forces Firebase to use "isChecked"
    @set:PropertyName("isChecked") // Forces Firebase to use "isChecked"
    open var isChecked: Boolean = false,
) {

    @get:Exclude
    @set:Exclude
    var firebaseKey: String? = null

    override fun toString(): String {
        return "GroceryItem(name='$name', qty=$quantity, type='$type')"
    }

    constructor() : this(GENERAL_TYPE, "", 0, false)
}


class Vegetables(
    name: String,
    quantity: Int,
    isChecked: Boolean = false,
) : GroceryItems(type = VEGETABLES_TYPE, name = name, quantity = quantity, isChecked = isChecked)

class Fruit(
    name: String,
    quantity: Int,
    isChecked: Boolean = false,
) : GroceryItems(type = FRUIT_TYPE, name = name, quantity = quantity, isChecked = isChecked)

class Drinks(
    name: String,
    quantity: Int,
    isChecked: Boolean = false,
) : GroceryItems(type = Drinks_TYPE, name = name, quantity = quantity, isChecked = isChecked)

class Dairy(
    name: String,
    quantity: Int,
    isChecked: Boolean = false,
) : GroceryItems(type = DAIRY_TYPE, name = name, quantity = quantity, isChecked = isChecked)

class Bakery(
    name: String,
    quantity: Int,
    isChecked: Boolean = false,
) : GroceryItems(type = BAKERY_TYPE, name = name, quantity = quantity, isChecked = isChecked)

class Meat(
    name: String,
    quantity: Int,
    isChecked: Boolean = false,
) : GroceryItems(type = MEAT_TYPE, name = name, quantity = quantity, isChecked = isChecked)

class Pantry(
    name: String,
    quantity: Int,
    isChecked: Boolean = false,
) : GroceryItems(type = Pantry_TYPE, name = name, quantity = quantity, isChecked = isChecked)

class Cleaning(
    name: String,
    quantity: Int,
    isChecked: Boolean = false,
) : GroceryItems(type = Cleaning_TYPE, name = name, quantity = quantity, isChecked = isChecked)


fun sortGroceryInput(listOfProducts: MutableList<GroceryItems>): MutableList<GroceryItems> {

    val listOfVegetables: MutableList<Vegetables> = mutableListOf()
    val listOfFruit: MutableList<Fruit> = mutableListOf()
    val listOfDrinks: MutableList<Drinks> = mutableListOf()
    val listOfDairy: MutableList<Dairy> = mutableListOf()
    val listOfBakery: MutableList<Bakery> = mutableListOf()
    val listOfMeat: MutableList<Meat> = mutableListOf()
    val listOfPantry: MutableList<Pantry> = mutableListOf()
    val listOfCleaning: MutableList<Cleaning> = mutableListOf()
    val listOfGeneralItems: MutableList<GroceryItems> = mutableListOf()
    val finalSortedList: MutableList<GroceryItems> = mutableListOf()

    for (product in listOfProducts) {
        val itemQuantity = product.quantity
        val itemChecked = product.isChecked
        val productName = product.name.trim().replace("'", "")
        val detectedType = groceryMap.entries.find { (key, _) ->
            productName.startsWith(key) || ignoreMisspells(productName, key)
        }?.value

        if (productName == "תפוח אדמה") {

            listOfVegetables.add(Vegetables(name = productName, quantity = itemQuantity, isChecked = itemChecked))
        } else if (productName.isNotBlank()) {
            when (detectedType) {

                VEGETABLES_TYPE -> {
                    listOfVegetables.add(Vegetables(name = productName, quantity = itemQuantity, isChecked = itemChecked))
                }

                FRUIT_TYPE -> {
                    listOfFruit.add(Fruit(name = productName, quantity = itemQuantity, isChecked = itemChecked))
                }

                Drinks_TYPE -> {
                    listOfDrinks.add(Drinks(name = productName, quantity = itemQuantity, isChecked = itemChecked))
                }

                DAIRY_TYPE -> {
                    listOfDairy.add(Dairy(name = productName, quantity = itemQuantity, isChecked = itemChecked))
                }

                BAKERY_TYPE -> {
                    listOfBakery.add(Bakery(name = productName, quantity = itemQuantity, isChecked = itemChecked))
                }

                MEAT_TYPE -> {
                    listOfMeat.add(Meat(name = productName, quantity = itemQuantity, isChecked = itemChecked))
                }

                Pantry_TYPE -> {
                    listOfPantry.add(Pantry(name = productName, quantity = itemQuantity, isChecked = itemChecked))
                }

                Cleaning_TYPE -> {
                    listOfCleaning.add(Cleaning(name = productName, quantity = itemQuantity, isChecked = itemChecked))
                }

                else -> {
                    listOfGeneralItems.add(
                        GroceryItems(
                            name = productName,
                            quantity = itemQuantity,
                            isChecked = itemChecked,
                        ),
                    )
                }
            }

        }

    }

    finalSortedList.addAll(listOfVegetables.sortedBy { it.name })
    finalSortedList.addAll(listOfFruit.sortedBy { it.name })
    finalSortedList.addAll(listOfDrinks.sortedBy { it.name })
    finalSortedList.addAll(listOfDairy.sortedBy { it.name })
    finalSortedList.addAll(listOfBakery.sortedBy { it.name })
    finalSortedList.addAll(listOfMeat.sortedBy { it.name })
    finalSortedList.addAll(listOfPantry.sortedBy { it.name })
    finalSortedList.addAll(listOfCleaning.sortedBy { it.name })
    finalSortedList.addAll(listOfGeneralItems.sortedBy { it.name })
    return finalSortedList.distinctBy { it.name } as MutableList<GroceryItems>
}

private fun charsMatchOrConfusable(a: Char, b: Char): Boolean {
    return (a == b) || when (a) {
        'ט' -> b == 'ת'
        'ת' -> b == 'ט'
        'א' -> b == 'ע'
        'ע' -> b == 'א'
        'כ' -> b == 'ק'
        'ק' -> b == 'כ'
        else -> false
    }
}

fun ignoreMisspells(input: String, key: String): Boolean {
    val len = key.length
    if (len > input.length) return false
    for (i in 0 until len) {
        if (!charsMatchOrConfusable(input[i], key[i])) return false
    }
    return true
}

val groceryMap = mapOf(

    // --- Vegetables (ירקות) ---
    "אבוקדו" to "Vegetables",
    "אפונה" to "Vegetables",
    "ארטישוק" to "Vegetables",
    "בזיליקום" to "Vegetables",
    "בטטה" to "Vegetables",
    "במיה" to "Vegetables",
    "בצל" to "Vegetables",
    "בצל ירוק" to "Vegetables",
    "בצל סגול" to "Vegetables",
    "ברוקולי" to "Vegetables",
    "ג'ינג'ר" to "Vegetables",
    "גזר" to "Vegetables",
    "גמבה" to "Vegetables",
    "דלורית" to "Vegetables",
    "דלעת" to "Vegetables",
    "חסה" to "Vegetables",
    "חציל" to "Vegetables",
    "כוסברה" to "Vegetables",
    "כרוב" to "Vegetables",
    "כרוב לבן" to "Vegetables",
    "כרוב סגול" to "Vegetables",
    "כרובית" to "Vegetables",
    "כרישה" to "Vegetables",
    "לבבות חסה" to "Vegetables",
    "מלפפון" to "Vegetables",
    "מנגולד" to "Vegetables",
    "נבטים" to "Vegetables",
    "נענע" to "Vegetables",
    "סלרי" to "Vegetables",
    "סלק" to "Vegetables",
    "עגבניה" to "Vegetables",
    "עגבניות" to "Vegetables",
    "עגבניות שרי" to "Vegetables",
    "עירית" to "Vegetables",
    "עלי בייבי" to "Vegetables",
    "פטרוזיליה" to "Vegetables",
    "פטריות" to "Vegetables",
    "פלפל" to "Vegetables",
    "פלפל אדום" to "Vegetables",
    "פלפל חריף" to "Vegetables",
    "פלפל צהוב" to "Vegetables",
    "צ'ילי חריף" to "Vegetables",
    "צנון" to "Vegetables",
    "צנונית" to "Vegetables",
    "קולורבי" to "Vegetables",
    "קישוא" to "Vegetables",
    "קישואים" to "Vegetables",
    "רוקט" to "Vegetables",
    "שום" to "Vegetables",
    "שורש סלרי" to "Vegetables",
    "שורש פטרוזיליה" to "Vegetables",
    "שמיר" to "Vegetables",
    "שעועית ירוקה" to "Vegetables",
    "שרי" to "Vegetables",
    "תחתיות ארטישוק" to "Vegetables",
    "תירס" to "Vegetables",
    "תפוא" to "Vegetables",
    "תפוח אדמה" to "Vegetables",
    "תרד" to "Vegetables",

    // --- Fruit (פירות) ---
    "אבטיח" to "Fruit",
    "אגס" to "Fruit",
    "אוכמניות" to "Fruit",
    "אננס" to "Fruit",
    "אפרסמון" to "Fruit",
    "אפרסמון קרמבו" to "Fruit",
    "אפרסק" to "Fruit",
    "אשכולית" to "Fruit",
    "בננה" to "Fruit",
    "דובדבן" to "Fruit",
    "לימון" to "Fruit",
    "ליצ'י" to "Fruit",
    "מלון" to "Fruit",
    "מנגו" to "Fruit",
    "נקטרינה" to "Fruit",
    "ענבים" to "Fruit",
    "פומלה" to "Fruit",
    "פומלית" to "Fruit",
    "פטל" to "Fruit",
    "קוקוס" to "Fruit",
    "קיווי" to "Fruit",
    "קלמנטינה" to "Fruit",
    "רימון" to "Fruit",
    "שזיף" to "Fruit",
    "שסק" to "Fruit",
    "תאנה" to "Fruit",
    "תות" to "Fruit",
    "תותים" to "Fruit",
    "תפוז" to "Fruit",
    "תפוח" to "Fruit",

    // --- Drinks (שתייה) ---
    "בירה" to "Drinks",
    "בירה שחורה" to "Drinks",
    "גזוז" to "Drinks",
    "דיאט קולה" to "Drinks",
    "וודקה" to "Drinks",
    "ויסקי" to "Drinks",
    "חליטת תה" to "Drinks",
    "יין" to "Drinks",
    "לימונדה" to "Drinks",
    "מונסטר" to "Drinks",
    "מים" to "Drinks",
    "מים מינרלים" to "Drinks",
    "מיץ" to "Drinks",
    "מיץ אשכוליות" to "Drinks",
    "מיץ ענבים" to "Drinks",
    "מיץ תפוזים" to "Drinks",
    "מיץ תפוחים" to "Drinks",
    "משקה אנרגיה" to "Drinks",
    "סודה" to "Drinks",
    "ספרייט" to "Drinks",
    "ספרייט זירו" to "Drinks",
    "ערק" to "Drinks",
    "פאנטה" to "Drinks",
    "פיוז טי" to "Drinks",
    "פריגת" to "Drinks",
    "קוקה קולה" to "Drinks",
    "קולה" to "Drinks",
    "קולה זירו" to "Drinks",
    "שוופס" to "Drinks",
    "תה" to "Drinks",
    "תה ירוק" to "Drinks",
    "תירוש" to "Drinks",
    "תרכיז" to "Drinks",
    "תרכיז פטל" to "Drinks",

    // --- Dairy, Eggs & Coffee (חלב, ביצים, גבינות וקפה) ---
    "אייס קפה" to "Dairy",
    "אקטימל" to "Dairy",
    "אשל" to "Dairy",
    "בולגרית" to "Dairy",
    "ביצים" to "Dairy",
    "ברי" to "Dairy",
    "גאודה" to "Dairy",
    "גבינה" to "Dairy",
    "גבינה לבנה" to "Dairy",
    "גבינה מגורדת" to "Dairy",
    "גבינה מלוחה" to "Dairy",
    "גבינה צהובה" to "Dairy",
    "גבינת כבשים" to "Dairy",
    "גבינת משולשים" to "Dairy",
    "גבינת עזים" to "Dairy",
    "גבינת פטה" to "Dairy",
    "גבינת פטה 5%" to "Dairy",
    "גבינת פטה 20%" to "Dairy",
    "גבינת שמנת" to "Dairy",
    "גיל" to "Dairy",
    "דני" to "Dairy",
    "חלב" to "Dairy",
    "חלומי" to "Dairy",
    "חמאה" to "Dairy",
    "יוגורט" to "Dairy",
    "יוגורט יווני" to "Dairy",
    "לאבנה" to "Dairy",
    "מוצרלה" to "Dairy",
    "מחמאה" to "Dairy",
    "מילקי" to "Dairy",
    "מסקרפונה" to "Dairy",
    "מעדן" to "Dairy",
    "מעדן חלב" to "Dairy",
    "מרגרינה" to "Dairy",
    "נס קפה" to "Dairy",
    "נסקפה" to "Dairy",
    "עמק" to "Dairy",
    "פטה" to "Dairy",
    "פטה 5%" to "Dairy",
    "פטה 20%" to "Dairy",
    "פטה כבשים" to "Dairy",
    "פטה עיזים" to "Dairy",
    "פרמזן" to "Dairy",
    "פתיתי גבינה" to "Dairy",
    "צ'דר" to "Dairy",
    "צדר" to "Dairy",
    "צפתית" to "Dairy",
    "טברוג" to "Dairy",
    "טברג" to "Dairy",
    "תברג" to "Dairy",
    "קוטג" to "Dairy",
    "קוטג 1%" to "Dairy",
    "קוטג 3%" to "Dairy",
    "קוטג 5%" to "Dairy",
    "קוטג 9%" to "Dairy",
    "קוטג 12%" to "Dairy",
    "קוטג'" to "Dairy",
    "קוטג' 1%" to "Dairy",
    "קוטג' 3%" to "Dairy",
    "קוטג' 5%" to "Dairy",
    "קוטג' 9%" to "Dairy",
    "קוטג' 12%" to "Dairy",
    "קממבר" to "Dairy",
    "קפה" to "Dairy",
    "קפה נמס" to "Dairy",
    "קפה שחור" to "Dairy",
    "קפסולות קפה" to "Dairy",
    "קשקבל" to "Dairy",
    "ריוויון" to "Dairy",
    "ריקוטה" to "Dairy",
    "שוקו" to "Dairy",
    "שמנת" to "Dairy",
    "שמנת חמוצה" to "Dairy",
    "שמנת לבישול" to "Dairy",
    "שמנת להקצפה" to "Dairy",
    "שמנת מתוקה" to "Dairy",

    // --- Meat & Fish (בשר ודגים) ---
    "אונטריב" to "Meat",
    "אוסובוקו" to "Meat",
    "אמנון" to "Meat",
    "אנטריקוט" to "Meat",
    "אסאדו" to "Meat",
    "בורי" to "Meat",
    "בשר" to "Meat",
    "בשר טחון" to "Meat",
    "בריסקט" to "Meat",
    "דג" to "Meat",
    "דג מושט" to "Meat",
    "דניס" to "Meat",
    "הודו" to "Meat",
    "הודו טחון" to "Meat",
    "המבורגר" to "Meat",
    "חזה בקר" to "Meat",
    "חזה הודו" to "Meat",
    "חזה עוף" to "Meat",
    "טלה" to "Meat",
    "כבד" to "Meat",
    "כבד עוף" to "Meat",
    "כבש" to "Meat",
    "כנפיים" to "Meat",
    "כרעיים" to "Meat",
    "כתף בקר" to "Meat",
    "לבבות" to "Meat",
    "לברק" to "Meat",
    "מושט" to "Meat",
    "נסיכת הנילוס" to "Meat",
    "נקניק" to "Meat",
    "נקניקיות" to "Meat",
    "סטייק" to "Meat",
    "סינטה" to "Meat",
    "סלמון" to "Meat",
    "סלמי" to "Meat",
    "עוף" to "Meat",
    "עוף טחון" to "Meat",
    "עוף שלם" to "Meat",
    "פילה בקר" to "Meat",
    "פילה דג" to "Meat",
    "פיקניה" to "Meat",
    "פסטרמה" to "Meat",
    "פרגיות" to "Meat",
    "צלי כתף" to "Meat",
    "צלעות" to "Meat",
    "צלעות בקר" to "Meat",
    "קבב" to "Meat",
    "שווארמה" to "Meat",
    "שוקיים" to "Meat",
    "שורט ריבס" to "Meat",
    "שייטל" to "Meat",
    "שיפודי עוף" to "Meat",
    "שניצל" to "Meat",
    "מרטדלה" to "Meat",
    "מורטדלה" to "Meat",

    // --- Bakery & Dough (מאפים, לחם ובצקים) ---
    "בגט" to "Bakery",
    "בורקס" to "Bakery",
    "בייגלה" to "Bakery",
    "בצק עלים" to "Bakery",
    "ג'חנון" to "Bakery",
    "חלה" to "Bakery",
    "טורטייה" to "Bakery",
    "טורטיות" to "Bakery",
    "לאפה" to "Bakery",
    "לחם" to "Bakery",
    "לחם אחיד" to "Bakery",
    "לחם דגנים" to "Bakery",
    "לחם כוסמין" to "Bakery",
    "לחם מחמצת" to "Bakery",
    "לחם מלא" to "Bakery",
    "לחם פרוס" to "Bakery",
    "לחם שיפון" to "Bakery",
    "לחמניה" to "Bakery",
    "לחמניות" to "Bakery",
    "לחמניות המבורגר" to "Bakery",
    "לחמניות כוסמין" to "Bakery",
    "מאפין" to "Bakery",
    "מלוואח" to "Bakery",
    "עוגה" to "Bakery",
    "עוגיה" to "Bakery",
    "עוגיות" to "Bakery",
    "עוגת שמרים" to "Bakery",
    "פוקאצ'ה" to "Bakery",
    "פיצה" to "Bakery",
    "פיתה" to "Bakery",
    "פיתה מקמח מלא" to "Bakery",
    "פיתות" to "Bakery",
    "קרואסון" to "Bakery",
    "רוגלך" to "Bakery",

    // --- Pantry, Cooking & Snacks (מזווה, בישול וחטיפים) ---
    "אבקת אפייה" to "Pantry",
    "אבקת מרק" to "Pantry",
    "אבקת סוכר" to "Pantry",
    "אגוז מוסקט" to "Pantry",
    "אגוזי מלך" to "Pantry",
    "אורגנו" to "Pantry",
    "אורז" to "Pantry",
    "אורז בסמטי" to "Pantry",
    "אורז יסמין" to "Pantry",
    "אורז עגול" to "Pantry",
    "אטריות" to "Pantry",
    "בהרט" to "Pantry",
    "בוטנים" to "Pantry",
    "בורגול" to "Pantry",
    "ביסלי" to "Pantry",
    "ביסקוויטים" to "Pantry",
    "במבה" to "Pantry",
    "ג'לי" to "Pantry",
    "גרגרי חומוס" to "Pantry",
    "גרנולה" to "Pantry",
    "גרעינים" to "Pantry",
    "דבש" to "Pantry",
    "דגני בוקר" to "Pantry",
    "וופלים" to "Pantry",
    "זיתים" to "Pantry",
    "זעתר" to "Pantry",
    "זרעי צ'יה" to "Pantry",
    "חוויאג'" to "Pantry",
    "חומוס" to "Pantry",
    "חומץ" to "Pantry",
    "חומץ בלסמי" to "Pantry",
    "חומץ תפוחים" to "Pantry",
    "חטיף אנרגיה" to "Pantry",
    "חלבה" to "Pantry",
    "חלב קוקוס" to "Pantry",
    "חמאת בוטנים" to "Pantry",
    "חמוצים" to "Pantry",
    "חרדל" to "Pantry",
    "טונה" to "Pantry",
    "טחינה" to "Pantry",
    "טחינה גולמית" to "Pantry",
    "כורכום" to "Pantry",
    "כמון" to "Pantry",
    "מיונז" to "Pantry",
    "מלח" to "Pantry",
    "מלח גס" to "Pantry",
    "מלח לימון" to "Pantry",
    "מלפפון חמוץ" to "Pantry",
    "ממרח שוקולד" to "Pantry",
    "מרק עוף" to "Pantry",
    "נודלס" to "Pantry",
    "נוטלה" to "Pantry",
    "סודה לשתייה" to "Pantry",
    "סויה" to "Pantry",
    "סוכר" to "Pantry",
    "סוכר וניל" to "Pantry",
    "סוכר חום" to "Pantry",
    "סולת" to "Pantry",
    "סילאן" to "Pantry",
    "סירופ מייפל" to "Pantry",
    "ספגטי" to "Pantry",
    "סרדינים" to "Pantry",
    "עדשים" to "Pantry",
    "עגבניות מרוסקות" to "Pantry",
    "עלי גפן" to "Pantry",
    "פופקורן" to "Pantry",
    "פיצוחים" to "Pantry",
    "פירורי לחם" to "Pantry",
    "פלפל לבן" to "Pantry",
    "פלפל שחור" to "Pantry",
    "פסטה" to "Pantry",
    "פסטו" to "Pantry",
    "פפריקה" to "Pantry",
    "פתיבר" to "Pantry",
    "פתיתים" to "Pantry",
    "צ'ילי" to "Pantry",
    "צנוברים" to "Pantry",
    "קוסקוס" to "Pantry",
    "קורנפלור" to "Pantry",
    "קורנפלקס" to "Pantry",
    "קטשופ" to "Pantry",
    "קינואה" to "Pantry",
    "קינמון" to "Pantry",
    "קמח" to "Pantry",
    "קמח כוסמין" to "Pantry",
    "קמח לחם" to "Pantry",
    "קמח מלא" to "Pantry",
    "קמח שיפון" to "Pantry",
    "קמח תופח" to "Pantry",
    "קרוטונים" to "Pantry",
    "קשיו" to "Pantry",
    "ראב לבשר" to "Pantry",
    "רוטב ברביקיו" to "Pantry",
    "רוטב טריאקי" to "Pantry",
    "רוטב סויה" to "Pantry",
    "רוטב עגבניות" to "Pantry",
    "רוטב פיצה" to "Pantry",
    "רוטב צ'ילי" to "Pantry",
    "ריבה" to "Pantry",
    "רסק עגבניות" to "Pantry",
    "שוקולד" to "Pantry",
    "שוקולד לבישול" to "Pantry",
    "שוקולד מריר" to "Pantry",
    "שוקולד פרה" to "Pantry",
    "שוקולית" to "Pantry",
    "שיבולת שועל" to "Pantry",
    "שימורים" to "Pantry",
    "שמן" to "Pantry",
    "שמן זית" to "Pantry",
    "שמן קנולה" to "Pantry",
    "שמרים" to "Pantry",
    "שמרים יבשים" to "Pantry",
    "שעועית" to "Pantry",
    "שעועית לבנה" to "Pantry",
    "שקדי מרק" to "Pantry",
    "שקדים" to "Pantry",
    "תבלין גריל" to "Pantry",
    "תבלין לפיצה" to "Pantry",
    "תבלין על האש" to "Pantry",
    "תבלין שווארמה" to "Pantry",
    "תירס בקופסה" to "Pantry",
    "תמצית וניל" to "Pantry",
    "תערובת קארי" to "Pantry",
    "תפוצ'יפס" to "Pantry",

    // --- Cleaning & Household (ניקיון, טואלטיקה ובית) ---
    "אבקת כביסה" to "Cleaning",
    "אבקת ניקוי" to "Cleaning",
    "אקונומיקה" to "Cleaning",
    "ברזלית" to "Cleaning",
    "ג'ל כביסה" to "Cleaning",
    "ג'ל רחצה" to "Cleaning",
    "דאודורנט" to "Cleaning",
    "דפים למייבש" to "Cleaning",
    "חוט דנטלי" to "Cleaning",
    "חומר ניקוי כללי" to "Cleaning",
    "טבליות למדיח" to "Cleaning",
    "טישיו" to "Cleaning",
    "כפפות חד פעמיות" to "Cleaning",
    "מבריק למדיח" to "Cleaning",
    "מברשת שיניים" to "Cleaning",
    "מברשת שיער" to "Cleaning",
    "מגבונים" to "Cleaning",
    "מגבונים לחים" to "Cleaning",
    "מטליות לחות" to "Cleaning",
    "מי פה" to "Cleaning",
    "מלח למדיח" to "Cleaning",
    "מנקה אסלות" to "Cleaning",
    "מנקה חלונות" to "Cleaning",
    "מסיר אבנית" to "Cleaning",
    "מסיר כתמים" to "Cleaning",
    "מסיר שומנים" to "Cleaning",
    "מרכך" to "Cleaning",
    "מרכך כביסה" to "Cleaning",
    "מרכך שיער" to "Cleaning",
    "משחת שיניים" to "Cleaning",
    "נוזל כלים" to "Cleaning",
    "נוזל רצפות" to "Cleaning",
    "ניילון נצמד" to "Cleaning",
    "נייר אלומיניום" to "Cleaning",
    "נייר אפייה" to "Cleaning",
    "נייר טואלט" to "Cleaning",
    "נייר כסף" to "Cleaning",
    "נייר סופג" to "Cleaning",
    "סבון" to "Cleaning",
    "סבון גוף" to "Cleaning",
    "סבון ידיים" to "Cleaning",
    "סכיני גילוח" to "Cleaning",
    "סמרטוט" to "Cleaning",
    "סמרטוט רצפה" to "Cleaning",
    "ספוג הפלא" to "Cleaning",
    "סקוטש" to "Cleaning",
    "פדים" to "Cleaning",
    "צמר גפן" to "Cleaning",
    "קיסמי אוזניים" to "Cleaning",
    "קיסמי שיניים" to "Cleaning",
    "קפסולות כביסה" to "Cleaning",
    "קצף גילוח" to "Cleaning",
    "שמפו" to "Cleaning",
    "שקיות" to "Cleaning",
    "שקיות אוכל" to "Cleaning",
    "שקיות אשפה" to "Cleaning",
    "שקיות זיפר" to "Cleaning",
    "תחבושות היגייניות" to "Cleaning",
    "תחליב רחצה" to "Cleaning",
    "תרסיס לניקוי" to "Cleaning",
)