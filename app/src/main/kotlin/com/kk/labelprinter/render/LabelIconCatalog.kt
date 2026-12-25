package com.kk.labelprinter.render

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.kk.labelprinter.R

/** The 8 food and preservation categories shown in the Editor icon picker tabs. */
enum class LabelIconCategory(
    val id: String,
    @StringRes val labelResId: Int
) {
    FRUITS("cat_fruits", R.string.icon_cat_fruits),
    VEGETABLES("cat_vegetables", R.string.icon_cat_vegetables),
    MUSHROOMS("cat_mushrooms", R.string.icon_cat_mushrooms),
    MEAT_FISH("cat_meat_fish", R.string.icon_cat_meat_fish),
    MEALS("cat_meals", R.string.icon_cat_meals),
    DAIRY_BAKERY("cat_dairy_bakery", R.string.icon_cat_dairy_bakery),
    HERBS_SWEET("cat_herbs_sweet", R.string.icon_cat_herbs_sweet),
    JARS_FREEZING("cat_jars_freezing", R.string.icon_cat_jars_freezing)
}

/** Metadata linking a stable domain icon ID to its category, monochrome vector drawable, and label. */
data class FoodIconEntry(
    val id: String,
    val category: LabelIconCategory,
    @DrawableRes val drawableResId: Int,
    @StringRes val labelResId: Int
)

/** Catalog of 53 monochrome vector food icons grouped into 8 categories. */
object LabelIconCatalog {

    val allIcons: List<FoodIconEntry> = listOf(
        // 1. Fruits (7)
        icon("fruit_apple", LabelIconCategory.FRUITS, R.drawable.ic_food_fruit_apple, R.string.icon_food_fruit_apple),
        icon(
            "fruit_cherries",
            LabelIconCategory.FRUITS,
            R.drawable.ic_food_fruit_cherries,
            R.string.icon_food_fruit_cherries
        ),
        icon("fruit_pear", LabelIconCategory.FRUITS, R.drawable.ic_food_fruit_pear, R.string.icon_food_fruit_pear),
        icon(
            "fruit_citrus",
            LabelIconCategory.FRUITS,
            R.drawable.ic_food_fruit_citrus,
            R.string.icon_food_fruit_citrus
        ),
        icon(
            "fruit_grapes",
            LabelIconCategory.FRUITS,
            R.drawable.ic_food_fruit_grapes,
            R.string.icon_food_fruit_grapes
        ),
        icon(
            "fruit_watermelon",
            LabelIconCategory.FRUITS,
            R.drawable.ic_food_fruit_watermelon,
            R.string.icon_food_fruit_watermelon
        ),
        icon(
            "fruit_pineapple",
            LabelIconCategory.FRUITS,
            R.drawable.ic_food_fruit_pineapple,
            R.string.icon_food_fruit_pineapple
        ),

        // 2. Vegetables (6)
        icon("veg_carrot", LabelIconCategory.VEGETABLES, R.drawable.ic_food_veg_carrot, R.string.icon_food_veg_carrot),
        icon(
            "veg_chili_mild",
            LabelIconCategory.VEGETABLES,
            R.drawable.ic_food_veg_chili_mild,
            R.string.icon_food_veg_chili_mild
        ),
        icon(
            "veg_pumpkin",
            LabelIconCategory.VEGETABLES,
            R.drawable.ic_food_veg_pumpkin,
            R.string.icon_food_veg_pumpkin
        ),
        icon("veg_corn", LabelIconCategory.VEGETABLES, R.drawable.ic_food_veg_corn, R.string.icon_food_veg_corn),
        icon("veg_sprout", LabelIconCategory.VEGETABLES, R.drawable.ic_food_veg_sprout, R.string.icon_food_veg_sprout),
        icon("veg_seed", LabelIconCategory.VEGETABLES, R.drawable.ic_food_veg_seed, R.string.icon_food_veg_seed),

        // 3. Mushrooms & forest (6)
        icon(
            "forest_mushroom",
            LabelIconCategory.MUSHROOMS,
            R.drawable.ic_food_forest_mushroom,
            R.string.icon_food_forest_mushroom
        ),
        icon(
            "forest_mushroom_outline",
            LabelIconCategory.MUSHROOMS,
            R.drawable.ic_food_forest_mushroom_outline,
            R.string.icon_food_forest_mushroom_outline
        ),
        icon(
            "forest_leaf",
            LabelIconCategory.MUSHROOMS,
            R.drawable.ic_food_forest_leaf,
            R.string.icon_food_forest_leaf
        ),
        icon(
            "forest_peanut",
            LabelIconCategory.MUSHROOMS,
            R.drawable.ic_food_forest_peanut,
            R.string.icon_food_forest_peanut
        ),
        icon(
            "forest_pine_tree",
            LabelIconCategory.MUSHROOMS,
            R.drawable.ic_food_forest_pine_tree,
            R.string.icon_food_forest_pine_tree
        ),
        icon(
            "forest_grain",
            LabelIconCategory.MUSHROOMS,
            R.drawable.ic_food_forest_grain,
            R.string.icon_food_forest_grain
        ),

        // 4. Meat & fish (7)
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
            "meat_sausage",
            LabelIconCategory.MEAT_FISH,
            R.drawable.ic_food_meat_sausage,
            R.string.icon_food_meat_sausage
        ),
        icon("meat_fish", LabelIconCategory.MEAT_FISH, R.drawable.ic_food_meat_fish, R.string.icon_food_meat_fish),
        icon("meat_pig", LabelIconCategory.MEAT_FISH, R.drawable.ic_food_meat_pig, R.string.icon_food_meat_pig),
        icon("meat_cow", LabelIconCategory.MEAT_FISH, R.drawable.ic_food_meat_cow, R.string.icon_food_meat_cow),
        icon(
            "meat_rabbit",
            LabelIconCategory.MEAT_FISH,
            R.drawable.ic_food_meat_rabbit,
            R.string.icon_food_meat_rabbit
        ),

        // 5. Soups & meals (7)
        icon("meal_bowl", LabelIconCategory.MEALS, R.drawable.ic_food_meal_bowl, R.string.icon_food_meal_bowl),
        icon("meal_pot", LabelIconCategory.MEALS, R.drawable.ic_food_meal_pot, R.string.icon_food_meal_pot),
        icon(
            "meal_croissant",
            LabelIconCategory.MEALS,
            R.drawable.ic_food_meal_croissant,
            R.string.icon_food_meal_croissant
        ),
        icon("meal_sauce", LabelIconCategory.MEALS, R.drawable.ic_food_meal_sauce, R.string.icon_food_meal_sauce),
        icon("meal_pizza", LabelIconCategory.MEALS, R.drawable.ic_food_meal_pizza, R.string.icon_food_meal_pizza),
        icon(
            "meal_cutlery",
            LabelIconCategory.MEALS,
            R.drawable.ic_food_meal_cutlery,
            R.string.icon_food_meal_cutlery
        ),
        icon("meal_pasta", LabelIconCategory.MEALS, R.drawable.ic_food_meal_pasta, R.string.icon_food_meal_pasta),

        // 6. Dairy & bakery (7)
        icon(
            "dairy_bread",
            LabelIconCategory.DAIRY_BAKERY,
            R.drawable.ic_food_dairy_bread,
            R.string.icon_food_dairy_bread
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
        icon(
            "dairy_baguette",
            LabelIconCategory.DAIRY_BAKERY,
            R.drawable.ic_food_dairy_baguette,
            R.string.icon_food_dairy_baguette
        ),

        // 7. Herbs, honey & sweets (6)
        icon("herb_bee", LabelIconCategory.HERBS_SWEET, R.drawable.ic_food_herb_bee, R.string.icon_food_herb_bee),
        icon("herb_grass", LabelIconCategory.HERBS_SWEET, R.drawable.ic_food_herb_grass, R.string.icon_food_herb_grass),
        icon(
            "herb_chili_hot",
            LabelIconCategory.HERBS_SWEET,
            R.drawable.ic_food_herb_chili_hot,
            R.string.icon_food_herb_chili_hot
        ),
        icon(
            "herb_flower",
            LabelIconCategory.HERBS_SWEET,
            R.drawable.ic_food_herb_flower,
            R.string.icon_food_herb_flower
        ),
        icon("herb_tea", LabelIconCategory.HERBS_SWEET, R.drawable.ic_food_herb_tea, R.string.icon_food_herb_tea),
        icon("herb_candy", LabelIconCategory.HERBS_SWEET, R.drawable.ic_food_herb_candy, R.string.icon_food_herb_candy),

        // 8. Jars & freezing (7)
        icon(
            "jar_preserve",
            LabelIconCategory.JARS_FREEZING,
            R.drawable.ic_food_jar_preserve,
            R.string.icon_food_jar_preserve
        ),
        icon(
            "jar_snowflake",
            LabelIconCategory.JARS_FREEZING,
            R.drawable.ic_food_jar_snowflake,
            R.string.icon_food_jar_snowflake
        ),
        icon(
            "jar_ice_cube",
            LabelIconCategory.JARS_FREEZING,
            R.drawable.ic_food_jar_ice_cube,
            R.string.icon_food_jar_ice_cube
        ),
        icon(
            "jar_bottle_wine",
            LabelIconCategory.JARS_FREEZING,
            R.drawable.ic_food_jar_bottle_wine,
            R.string.icon_food_jar_bottle_wine
        ),
        icon(
            "jar_container",
            LabelIconCategory.JARS_FREEZING,
            R.drawable.ic_food_jar_container,
            R.string.icon_food_jar_container
        ),
        icon("jar_heart", LabelIconCategory.JARS_FREEZING, R.drawable.ic_food_jar_heart, R.string.icon_food_jar_heart),
        icon(
            "jar_fridge",
            LabelIconCategory.JARS_FREEZING,
            R.drawable.ic_food_jar_fridge,
            R.string.icon_food_jar_fridge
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
