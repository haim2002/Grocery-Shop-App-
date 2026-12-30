# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.

-if class androidx.credentials.CredentialManager
-keep class androidx.credentials.playservices.** {
    *;
}

# Preserve generic signatures and runtime annotations (@PropertyName, @Exclude) for Firebase RTDB
-keepattributes Signature,RuntimeVisibleAnnotations,AnnotationDefault

# Keep Firebase Realtime Database data model classes and their members
-keep class grocery.shopping.data.GroceryItems { *; }
-keep class * extends grocery.shopping.data.GroceryItems { *; }
-keep class grocery.shopping.data.ListInfo { *; }
-keep class grocery.shopping.data.RecipeMetadata { *; }
-keep class grocery.shopping.data.Recipe { *; }
