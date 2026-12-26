package com.kk.labelprinter.render

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.kk.labelprinter.R

/** The 6 food categories shown in the Editor icon picker tabs. */
enum class LabelIconCategory(
    val id: String,
    @StringRes val labelResId: Int
) {
    FRUITS("cat_fruits", R.string.icon_cat_fruits),
    VEGETABLES("cat_vegetables", R.string.icon_cat_vegetables),
    MEAT_FISH("cat_meat_fish", R.string.icon_cat_meat_fish),
    MEALS("cat_meals", R.string.icon_cat_meals),
    DAIRY_BAKERY("cat_dairy_bakery", R.string.icon_cat_dairy_bakery),
    HERBS_SWEET("cat_herbs_sweet", R.string.icon_cat_herbs_sweet)
}

/** Metadata linking a stable domain icon ID to its category, monochrome vector drawable, and label. */
data class FoodIconEntry(
    val id: String,
    val category: LabelIconCategory,
    @DrawableRes val drawableResId: Int,
    @StringRes val labelResId: Int
)

/**
 * Catalog of 71 monochrome vector food icons sourced from open-source libraries
 * (Microsoft Fluent Emoji High Contrast, Game-Icons, IconPark Outline, Tabler, MDI, UIX)
 * grouped into 6 practical categories for homemade preserves and freezer food.
 */
object LabelIconCatalog {

    val allIcons: List<FoodIconEntry> = listOf(
        // 1. Fruits (20)
        icon("fruit_apple", LabelIconCategory.FRUITS, R.drawable.ic_food_fruit_apple, R.string.icon_food_fruit_apple),
        icon("fruit_pear", LabelIconCategory.FRUITS, R.drawable.ic_food_fruit_pear, R.string.icon_food_fruit_pear),
        icon("fruit_plum", LabelIconCategory.FRUITS, R.drawable.ic_food_fruit_plum, R.string.icon_food_fruit_plum),
        icon("fruit_peach", LabelIconCategory.FRUITS, R.drawable.ic_food_fruit_peach, R.string.icon_food_fruit_peach),
        icon(
            "fruit_apricot",
            LabelIconCategory.FRUITS,
            R.drawable.ic_food_fruit_apricot,
            R.string.icon_food_fruit_apricot
        ),
        icon(
            "fruit_cherries",
            LabelIconCategory.FRUITS,
            R.drawable.ic_food_fruit_cherries,
            R.string.icon_food_fruit_cherries
        ),
        icon(
            "fruit_strawberry",
            LabelIconCategory.FRUITS,
            R.drawable.ic_food_fruit_strawberry,
            R.string.icon_food_fruit_strawberry
        ),
        icon(
            "fruit_raspberry",
            LabelIconCategory.FRUITS,
            R.drawable.ic_food_fruit_raspberry,
            R.string.icon_food_fruit_raspberry
        ),
        icon(
            "fruit_blueberries",
            LabelIconCategory.FRUITS,
            R.drawable.ic_food_fruit_blueberries,
            R.string.icon_food_fruit_blueberries
        ),
        icon(
            "fruit_gooseberry",
            LabelIconCategory.FRUITS,
            R.drawable.ic_food_fruit_gooseberry,
            R.string.icon_food_fruit_gooseberry
        ),
        icon(
            "fruit_currant",
            LabelIconCategory.FRUITS,
            R.drawable.ic_food_fruit_currant,
            R.string.icon_food_fruit_currant
        ),
        icon(
            "fruit_grapes",
            LabelIconCategory.FRUITS,
            R.drawable.ic_food_fruit_grapes,
            R.string.icon_food_fruit_grapes
        ),
        icon(
            "fruit_citrus",
            LabelIconCategory.FRUITS,
            R.drawable.ic_food_fruit_citrus,
            R.string.icon_food_fruit_citrus
        ),
        icon(
            "fruit_orange",
            LabelIconCategory.FRUITS,
            R.drawable.ic_food_fruit_orange,
            R.string.icon_food_fruit_orange
        ),
        icon(
            "fruit_watermelon",
            LabelIconCategory.FRUITS,
            R.drawable.ic_food_fruit_watermelon,
            R.string.icon_food_fruit_watermelon
        ),
        icon("fruit_melon", LabelIconCategory.FRUITS, R.drawable.ic_food_fruit_melon, R.string.icon_food_fruit_melon),
        icon(
            "fruit_banana",
            LabelIconCategory.FRUITS,
            R.drawable.ic_food_fruit_banana,
            R.string.icon_food_fruit_banana
        ),
        icon(
            "fruit_pineapple",
            LabelIconCategory.FRUITS,
            R.drawable.ic_food_fruit_pineapple,
            R.string.icon_food_fruit_pineapple
        ),
        icon("fruit_kiwi", LabelIconCategory.FRUITS, R.drawable.ic_food_fruit_kiwi, R.string.icon_food_fruit_kiwi),
        icon("fruit_mango", LabelIconCategory.FRUITS, R.drawable.ic_food_fruit_mango, R.string.icon_food_fruit_mango),

        // 2. Vegetables (23 - includes mushroom)
        icon(
            "veg_mushroom",
            LabelIconCategory.VEGETABLES,
            R.drawable.ic_food_veg_mushroom,
            R.string.icon_food_veg_mushroom
        ),
        icon("veg_carrot", LabelIconCategory.VEGETABLES, R.drawable.ic_food_veg_carrot, R.string.icon_food_veg_carrot),
        icon(
            "veg_parsley",
            LabelIconCategory.VEGETABLES,
            R.drawable.ic_food_veg_parsley,
            R.string.icon_food_veg_parsley
        ),
        icon("veg_celery", LabelIconCategory.VEGETABLES, R.drawable.ic_food_veg_celery, R.string.icon_food_veg_celery),
        icon("veg_tomato", LabelIconCategory.VEGETABLES, R.drawable.ic_food_veg_tomato, R.string.icon_food_veg_tomato),
        icon(
            "veg_cucumber",
            LabelIconCategory.VEGETABLES,
            R.drawable.ic_food_veg_cucumber,
            R.string.icon_food_veg_cucumber
        ),
        icon(
            "veg_bell_pepper",
            LabelIconCategory.VEGETABLES,
            R.drawable.ic_food_veg_bell_pepper,
            R.string.icon_food_veg_bell_pepper
        ),
        icon(
            "veg_chili_mild",
            LabelIconCategory.VEGETABLES,
            R.drawable.ic_food_veg_chili_mild,
            R.string.icon_food_veg_chili_mild
        ),
        icon("veg_onion", LabelIconCategory.VEGETABLES, R.drawable.ic_food_veg_onion, R.string.icon_food_veg_onion),
        icon("veg_garlic", LabelIconCategory.VEGETABLES, R.drawable.ic_food_veg_garlic, R.string.icon_food_veg_garlic),
        icon("veg_potato", LabelIconCategory.VEGETABLES, R.drawable.ic_food_veg_potato, R.string.icon_food_veg_potato),
        icon("veg_beet", LabelIconCategory.VEGETABLES, R.drawable.ic_food_veg_beet, R.string.icon_food_veg_beet),
        icon("veg_radish", LabelIconCategory.VEGETABLES, R.drawable.ic_food_veg_radish, R.string.icon_food_veg_radish),
        icon(
            "veg_cabbage",
            LabelIconCategory.VEGETABLES,
            R.drawable.ic_food_veg_cabbage,
            R.string.icon_food_veg_cabbage
        ),
        icon(
            "veg_broccoli",
            LabelIconCategory.VEGETABLES,
            R.drawable.ic_food_veg_broccoli,
            R.string.icon_food_veg_broccoli
        ),
        icon(
            "veg_pumpkin",
            LabelIconCategory.VEGETABLES,
            R.drawable.ic_food_veg_pumpkin,
            R.string.icon_food_veg_pumpkin
        ),
        icon(
            "veg_zucchini",
            LabelIconCategory.VEGETABLES,
            R.drawable.ic_food_veg_zucchini,
            R.string.icon_food_veg_zucchini
        ),
        icon(
            "veg_eggplant",
            LabelIconCategory.VEGETABLES,
            R.drawable.ic_food_veg_eggplant,
            R.string.icon_food_veg_eggplant
        ),
        icon("veg_corn", LabelIconCategory.VEGETABLES, R.drawable.ic_food_veg_corn, R.string.icon_food_veg_corn),
        icon(
            "veg_pea_pod",
            LabelIconCategory.VEGETABLES,
            R.drawable.ic_food_veg_pea_pod,
            R.string.icon_food_veg_pea_pod
        ),
        icon("veg_beans", LabelIconCategory.VEGETABLES, R.drawable.ic_food_veg_beans, R.string.icon_food_veg_beans),
        icon("veg_leek", LabelIconCategory.VEGETABLES, R.drawable.ic_food_veg_leek, R.string.icon_food_veg_leek),
        icon(
            "veg_avocado",
            LabelIconCategory.VEGETABLES,
            R.drawable.ic_food_veg_avocado,
            R.string.icon_food_veg_avocado
        ),

        // 3. Meat & fish (8)
        icon(
            "meat_drumstick",
            LabelIconCategory.MEAT_FISH,
            R.drawable.ic_food_meat_drumstick,
            R.string.icon_food_meat_drumstick
        ),
        icon(
            "meat_steak",
            LabelIconCategory.MEAT_FISH,
            R.drawable.ic_food_meat_steak,
            R.string.icon_food_meat_steak
        ),
        icon(
            "meat_bacon",
            LabelIconCategory.MEAT_FISH,
            R.drawable.ic_food_meat_bacon,
            R.string.icon_food_meat_bacon
        ),
        icon(
            "meat_sausage",
            LabelIconCategory.MEAT_FISH,
            R.drawable.ic_food_meat_sausage,
            R.string.icon_food_meat_sausage
        ),
        icon("meat_fish", LabelIconCategory.MEAT_FISH, R.drawable.ic_food_meat_fish, R.string.icon_food_meat_fish),
        icon(
            "meat_shrimp",
            LabelIconCategory.MEAT_FISH,
            R.drawable.ic_food_meat_shrimp,
            R.string.icon_food_meat_shrimp
        ),
        icon("meat_pig", LabelIconCategory.MEAT_FISH, R.drawable.ic_food_meat_pig, R.string.icon_food_meat_pig),
        icon("meat_cow", LabelIconCategory.MEAT_FISH, R.drawable.ic_food_meat_cow, R.string.icon_food_meat_cow),

        // 4. Soups & meals (7)
        icon("meal_bowl", LabelIconCategory.MEALS, R.drawable.ic_food_meal_bowl, R.string.icon_food_meal_bowl),
        icon("meal_pot", LabelIconCategory.MEALS, R.drawable.ic_food_meal_pot, R.string.icon_food_meal_pot),
        icon(
            "meal_dumpling",
            LabelIconCategory.MEALS,
            R.drawable.ic_food_meal_dumpling,
            R.string.icon_food_meal_dumpling
        ),
        icon("meal_pasta", LabelIconCategory.MEALS, R.drawable.ic_food_meal_pasta, R.string.icon_food_meal_pasta),
        icon("meal_pizza", LabelIconCategory.MEALS, R.drawable.ic_food_meal_pizza, R.string.icon_food_meal_pizza),
        icon("meal_sauce", LabelIconCategory.MEALS, R.drawable.ic_food_meal_sauce, R.string.icon_food_meal_sauce),
        icon(
            "meal_cutlery",
            LabelIconCategory.MEALS,
            R.drawable.ic_food_meal_cutlery,
            R.string.icon_food_meal_cutlery
        ),

        // 5. Dairy & bakery (7)
        icon(
            "dairy_bread",
            LabelIconCategory.DAIRY_BAKERY,
            R.drawable.ic_food_dairy_bread,
            R.string.icon_food_dairy_bread
        ),
        icon(
            "dairy_baguette",
            LabelIconCategory.DAIRY_BAKERY,
            R.drawable.ic_food_dairy_baguette,
            R.string.icon_food_dairy_baguette
        ),
        icon(
            "dairy_cake",
            LabelIconCategory.DAIRY_BAKERY,
            R.drawable.ic_food_dairy_cake,
            R.string.icon_food_dairy_cake
        ),
        icon(
            "dairy_cookie",
            LabelIconCategory.DAIRY_BAKERY,
            R.drawable.ic_food_dairy_cookie,
            R.string.icon_food_dairy_cookie
        ),
        icon(
            "dairy_cheese",
            LabelIconCategory.DAIRY_BAKERY,
            R.drawable.ic_food_dairy_cheese,
            R.string.icon_food_dairy_cheese
        ),
        icon("dairy_egg", LabelIconCategory.DAIRY_BAKERY, R.drawable.ic_food_dairy_egg, R.string.icon_food_dairy_egg),
        icon("dairy_cup", LabelIconCategory.DAIRY_BAKERY, R.drawable.ic_food_dairy_cup, R.string.icon_food_dairy_cup),

        // 6. Herbs, honey & extras (6)
        icon("herb_bee", LabelIconCategory.HERBS_SWEET, R.drawable.ic_food_herb_bee, R.string.icon_food_herb_bee),
        icon("herb_grass", LabelIconCategory.HERBS_SWEET, R.drawable.ic_food_herb_grass, R.string.icon_food_herb_grass),
        icon(
            "herb_ginger",
            LabelIconCategory.HERBS_SWEET,
            R.drawable.ic_food_herb_ginger,
            R.string.icon_food_herb_ginger
        ),
        icon(
            "herb_flower",
            LabelIconCategory.HERBS_SWEET,
            R.drawable.ic_food_herb_flower,
            R.string.icon_food_herb_flower
        ),
        icon("herb_tea", LabelIconCategory.HERBS_SWEET, R.drawable.ic_food_herb_tea, R.string.icon_food_herb_tea),
        icon(
            "herb_peanuts",
            LabelIconCategory.HERBS_SWEET,
            R.drawable.ic_food_herb_peanuts,
            R.string.icon_food_herb_peanuts
        )
    )

    private val iconsById: Map<String, FoodIconEntry> = allIcons.associateBy { it.id }
    private val iconsByCategory: Map<LabelIconCategory, List<FoodIconEntry>> = allIcons.groupBy { it.category }

    fun findById(iconId: String): FoodIconEntry? = iconsById[iconId]

    fun byCategory(category: LabelIconCategory): List<FoodIconEntry> = iconsByCategory[category].orEmpty()

    private fun icon(
        id: String,
        category: LabelIconCategory,
        @DrawableRes drawableResId: Int,
        @StringRes labelResId: Int
    ): FoodIconEntry = FoodIconEntry(
        id = id,
        category = category,
        drawableResId = drawableResId,
        labelResId = labelResId
    )
}
