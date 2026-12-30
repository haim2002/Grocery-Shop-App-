<div align="center">

  <img src="app/src/main/res/mipmap-hdpi/ic_launcher_round.webp" width="72" height="72" alt="Grocery Shopping Logo" />
  <h1>Grocery Shopping</h1>
  <p><b>Real-Time Mobile Grocery &amp; Recipe Assistant</b></p>

  [![Version](https://img.shields.io/badge/version-2.1.1-blue.svg?style=for-the-badge&logo=github)](https://github.com/haim2002/Grocery-Shop-App-)
  [![Kotlin](https://img.shields.io/badge/Kotlin-2.4-7F52FF.svg?style=for-the-badge&logo=kotlin&logoColor=white)](https://kotlinlang.org/)
  [![Compose](https://img.shields.io/badge/Jetpack_Compose-Material_3-4285F4.svg?style=for-the-badge&logo=jetpackcompose&logoColor=white)](https://developer.android.com/compose)
  [![Firebase](https://img.shields.io/badge/Backend-Firebase-FFCA28.svg?style=for-the-badge&logo=firebase&logoColor=black)](https://firebase.google.com/)
  [![Gemini AI](https://img.shields.io/badge/AI-Gemini-8E75B2.svg?style=for-the-badge&logo=googlegemini&logoColor=white)](https://firebase.google.com/docs/ai-logic)

  <br />

  <sub>Eliminating aisle backtracking, forgotten items, and out-of-sync household shopping through real-time cloud orchestration, Gemini AI category recognition, and integrated recipe management.</sub>

</div>

---

> [!IMPORTANT]
> ### Core Vision & Mission
>
> 1. **Zero Backtracking:** Automatically map and sort item entries into physical supermarket departments (`Vegetables`, `Fruit`, `Drinks`, `Dairy`, `Bakery`, `Meat`, `Pantry`, `Cleaning`) to guide users seamlessly from store entrance to checkout.
> 2. **Instant Household Convergence:** Real-time multi-device database mirroring so updates made by one family member at home reflect instantly on the shopper's phone in the store.
> 3. **Single-Handed In-Store UX:** Smooth 120Hz Jetpack Compose UI designed for fast, effortless interaction with clear visual confirmation during busy trips.

---

## App Walkthrough

### 1. Creating a Grocery List
Add items quickly with Hebrew autocomplete and quantity selectors, then name and save your list.

<p align="center">
  <img src="docs/videos/01_create_grocery_list.webp" width="260" alt="Creating a grocery list" />
</p>

### 2. Automatic Supermarket Department Sorting
Items entered in any order are automatically sorted by store department (Vegetables, Fruit, Dairy, Bakery, Meat, Cleaning) with smooth check-off feedback.

<p align="center">
  <img src="docs/videos/02_sorted_grocery_list.webp" width="260" alt="Sorted grocery list view" />
</p>

### 3. Multiple Lists Stacked on the Main Screen
Manage multiple household shopping lists at once, each showing creator, last editor, and timestamp.

<p align="center">
  <img src="docs/videos/03_multiple_lists_stacked.webp" width="260" alt="Multiple stacked shopping lists" />
</p>

### 4. Creating a New Recipe
Add ingredients, write RTL cooking instructions, and save your favorite recipes directly in the app.

<p align="center">
  <img src="docs/videos/04_create_new_recipe.webp" width="260" alt="Creating a new recipe" />
</p>

### 5. Recipes Main Screen
Switch smoothly between **Shopping Lists** and **Recipes** from the unified home screen.

<p align="center">
  <img src="docs/videos/05_recipes_main_screen.webp" width="260" alt="Recipes main screen" />
</p>

---

## AI-Powered Smart Categorization

When you save a shopping list or recipe, items are automatically organized by aisle using a fast, **three-tier recognition pipeline**:

1. **Instant Local Dictionary & Typo Tolerance** — A built-in Hebrew grocery dictionary classifies common items immediately with zero network delay, even handling phonetic spelling mix-ups (`ט/ת`, `א/ע`, `כ/ק`).
2. **Shared Firebase Custom Cache (`custom_categories`)** — Previously learned items are cached in Firebase Realtime Database so every household member benefits instantly without extra API calls.
3. **Background Gemini AI Recognition** — Truly unknown items are sent to **Gemini** via Firebase AI Logic (`gemini-3.5-flash-lite` with fallback to `gemini-3.8-flash`) asynchronously in the background. Saving stays instant, and once Gemini classifies an item, the result is saved to `custom_categories` and your list or recipe automatically re-sorts in place while preserving quantities and checked states.

---

## Recipes & Smart Ingredient Transfer

Keep all your favorite dishes right alongside your shopping lists and turn them into groceries in seconds:

- **Dedicated Recipes Tab** — Swipe smoothly between **Shopping Lists** and **Recipes** from the home screen, with long-press actions to rename or delete.
- **RTL-Friendly Cooking Instructions** — Recipe steps are always rendered right-to-left for Hebrew readability, regardless of the app's UI language (English, Hebrew, or Russian).
- **One-Tap Ingredient Picker** — Send ingredients from any recipe to an **existing shopping list** or create a **brand-new list**. A clean selection screen with square checkboxes and a **Select all** tri-state checkbox lets you choose only the items you actually need.
- **Edit Ingredients & Steps Anytime** — Update quantities, add/remove ingredients, or edit recipe instructions independently, with AI categorization running automatically in the background.

---

## Key Highlights

- **Google Identity Services:** Secure, one-tap sign-in via Android Credential Manager and Firebase Auth.
- **Zero-Latency Sync & Offline Support:** Powered by Firebase Realtime Database with disk persistence enabled so lists load immediately even offline.
- **Localized Fuzzy Autocomplete:** Fast Hebrew product suggestions with automatic trailing-space cursor placement.
- **120Hz Jetpack Compose UI:** Modern Material 3 design with edge-to-edge system bars, isolated per-row state for zero-jank scrolling and typing, and smooth draw-phase check animations.
- **Multi-Language Support:** Switch seamlessly between English, Hebrew, and Russian in Settings.

---

## System Architecture & Tech Stack

- **Language:** Kotlin
- **UI:** Jetpack Compose, Material 3, Edge-to-Edge
- **Backend & AI:** Firebase Realtime Database, Firebase Auth, Firebase App Check, Firebase AI Logic (Gemini)
- **Authentication:** Android Credential Manager & Google Identity (`googleid`)
- **Build:** Gradle (Kotlin DSL), Version Catalog (`libs.versions.toml`), R8 Minification

---

## Getting Started

1. **Clone the repository** and open it in **Android Studio**. Gradle will download all dependencies (including Firebase SDKs) automatically.
2. **Connect your Firebase project:**
   - Create a project in the [Firebase Console](https://console.firebase.google.com/) and register your Android app (`grocery.shopping`).
   - Download `google-services.json` and place it in `app/google-services.json` (excluded from Git via `.gitignore`). The database URL and web client ID are read automatically from this file.
   - Enable **Authentication (Google Sign-In)**, **Realtime Database**, **App Check**, and **Firebase AI Logic (Gemini)**.
3. **Build, run, and enjoy!**

> **Note:** Out of the box, this project is built to work with **Firebase** (Realtime Database, Auth, App Check, and Firebase AI Logic). Using a different backend is technically possible, though it would require modifying the repository and authentication layers in code.
