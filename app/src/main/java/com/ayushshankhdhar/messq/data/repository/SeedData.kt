package com.ayushshankhdhar.messq.data.repository

import com.ayushshankhdhar.messq.domain.model.Category
import com.ayushshankhdhar.messq.domain.model.MealType
import com.ayushshankhdhar.messq.domain.model.MenuItem

/** DEMO DATA ONLY (prices/items are configurable examples, not a real college menu). Loaded via Admin > Settings. */
object SeedData {
    private fun i(id: String, n: String, d: String, c: Category, m: MealType, p: Double, veg: Boolean = true, ing: List<String> = emptyList()) =
        MenuItem(itemId = "demo_$id", name = n, description = d, category = c, mealType = m, price = p, vegetarian = veg, ingredients = ing)

    val items = listOf(
        i("poha", "Poha", "Flattened rice cooked with onions, peanuts and mild spices.", Category.BREAKFAST, MealType.BREAKFAST, 25.0, ing = listOf("Flattened rice", "Onion", "Peanuts")),
        i("aloo_paratha", "Aloo Paratha", "Whole-wheat flatbread stuffed with spiced potato.", Category.BREAKFAST, MealType.BREAKFAST, 35.0),
        i("idli", "Idli (2 pcs)", "Steamed rice cakes served with sambar and chutney.", Category.BREAKFAST, MealType.BREAKFAST, 30.0),
        i("tea", "Tea", "Hot masala tea.", Category.BEVERAGES, MealType.BREAKFAST, 10.0),
        i("dal", "Dal", "Home-style lentil curry.", Category.LUNCH, MealType.LUNCH, 30.0),
        i("rice", "Steamed Rice", "Plain steamed rice.", Category.LUNCH, MealType.LUNCH, 20.0),
        i("chapati", "Chapati (2 pcs)", "Soft whole-wheat chapati.", Category.LUNCH, MealType.LUNCH, 15.0),
        i("paneer", "Paneer Curry", "Cottage cheese in a spiced tomato gravy.", Category.LUNCH, MealType.LUNCH, 60.0),
        i("salad", "Fresh Salad", "Cucumber, tomato and onion salad.", Category.LUNCH, MealType.LUNCH, 15.0),
        i("sandwich", "Veg Sandwich", "Grilled vegetable sandwich.", Category.SNACKS, MealType.SNACKS, 30.0),
        i("samosa", "Samosa", "Crisp pastry with spiced potato filling.", Category.SNACKS, MealType.SNACKS, 12.0),
        i("juice", "Fruit Juice", "Seasonal fruit juice.", Category.BEVERAGES, MealType.SNACKS, 25.0),
        i("roti", "Roti (2 pcs)", "Soft roti.", Category.DINNER, MealType.DINNER, 15.0),
        i("dinner_rice", "Jeera Rice", "Cumin-flavoured rice.", Category.DINNER, MealType.DINNER, 25.0),
        i("veg", "Seasonal Vegetables", "Mixed seasonal vegetable curry.", Category.DINNER, MealType.DINNER, 35.0),
        i("dinner_dal", "Dal Tadka", "Tempered lentils.", Category.DINNER, MealType.DINNER, 30.0),
        i("kheer", "Rice Kheer", "Sweet rice pudding.", Category.DESSERTS, MealType.DINNER, 25.0)
    )
}
