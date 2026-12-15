package com.example.data

object DemoDataProvider {
  fun demoTables(restaurantId: Long = 1L): List<TableEntity> =
    if (restaurantId == 1L) {
      listOf(
        TableEntity(restaurantId = 1L, tableNumber = "T-01", tableName = "Table 1", capacity = 4, area = "Main Hall", status = "Available"),
        TableEntity(restaurantId = 1L, tableNumber = "T-02", tableName = "Table 2", capacity = 4, area = "Main Hall", status = "Occupied"),
        TableEntity(restaurantId = 1L, tableNumber = "T-03", tableName = "Table 3", capacity = 2, area = "Main Hall", status = "Available"),
        TableEntity(restaurantId = 1L, tableNumber = "T-04", tableName = "Table 4", capacity = 4, area = "Main Hall", status = "Available"),
        TableEntity(restaurantId = 1L, tableNumber = "T-05", tableName = "Table 5", capacity = 6, area = "Main Hall", status = "Occupied"),
        TableEntity(restaurantId = 1L, tableNumber = "T-06", tableName = "Table 6", capacity = 4, area = "Main Dining Room", status = "Available"),
        TableEntity(restaurantId = 1L, tableNumber = "T-07", tableName = "Garden Table 7", capacity = 6, area = "Garden Area", status = "Reserved"),
        TableEntity(restaurantId = 1L, tableNumber = "T-08", tableName = "Garden Table 8", capacity = 4, area = "Garden Area", status = "Available"),
        TableEntity(restaurantId = 1L, tableNumber = "T-09", tableName = "Patio Table 9", capacity = 4, area = "Patio Terrace", status = "Available"),
        TableEntity(restaurantId = 1L, tableNumber = "T-10", tableName = "Patio Table 10", capacity = 6, area = "Patio Terrace", status = "Available"),
        TableEntity(restaurantId = 1L, tableNumber = "T-11", tableName = "VIP Lounge 11", capacity = 8, area = "VIP Lounge", status = "Available"),
        TableEntity(restaurantId = 1L, tableNumber = "T-12", tableName = "Rooftop Table 12", capacity = 4, area = "Rooftop Seating", status = "Available")
      )
    } else {
      (1..4).map { i ->
        TableEntity(
          restaurantId = restaurantId,
          tableNumber = "L-%02d".format(i),
          tableName = "Lakeside Deck $i",
          capacity = 4,
          area = "Lakeside Terrace",
          status = "Available"
        )
      }
    }

  fun demoMenuItems(): List<MenuItemEntity> = listOf(
    MenuItemEntity(
      restaurantId = 1L,
      name = "Chicken MoMo (Steam)",
      category = "Snacks",
      price = 280.0,
      description = "Juicy minced chicken dumplings steamed fresh with spicy tomato achar.",
      imageUrl = "res:img_dish_momo",
      isVeg = false,
      isAvailable = true,
      isFeatured = true,
      expectedPrepMinutes = 12,
      sizesConfig = "Regular (8 pcs):0,Jumbo (12 pcs):110",
      addonsConfig = "Pan-Fried Jhol:50,Extra Chili Oil:25",
      extrasConfig = "Extra Tomato Achar:30,Sesame Peanut Dip:35",
      enableSpiceLevel = true
    ),
    MenuItemEntity(
      restaurantId = 1L,
      name = "Buff Choila",
      category = "Snacks",
      price = 350.0,
      description = "Traditional grilled buffalo meat tossed in roasted spices and mustard oil.",
      imageUrl = "res:img_dish_momo",
      isVeg = false,
      isAvailable = true,
      isFeatured = true,
      expectedPrepMinutes = 10,
      addonsConfig = "Baji (Beaten Rice):45,Bhatmas Sadheko:60",
      extrasConfig = "Fresh Ginger-Garlic Garnish:20",
      enableSpiceLevel = true
    ),
    MenuItemEntity(
      restaurantId = 1L,
      name = "Classic Breakfast Platter",
      category = "Breakfast",
      price = 420.0,
      description = "Two farm eggs your way, sourdough toast, hashbrowns, grilled tomato & sausage.",
      imageUrl = "res:img_dish_thali",
      isVeg = false,
      isAvailable = true,
      isFeatured = true,
      expectedPrepMinutes = 12,
      sizesConfig = "Standard:0,Hungry Brunch:140",
      addonsConfig = "Avocado Mash:95,Crispy Bacon:120",
      extrasConfig = "Extra Sourdough Toast:45,Herb Butter:25"
    ),
    MenuItemEntity(
      restaurantId = 1L,
      name = "Wood-Fired Margherita Pizza",
      category = "Pizza",
      price = 560.0,
      description = "San Marzano tomato sauce, fresh buffalo mozzarella, and sweet basil leaves.",
      imageUrl = "res:img_dish_biryani",
      isVeg = true,
      isAvailable = true,
      isFeatured = true,
      expectedPrepMinutes = 15,
      sizesConfig = "Regular (9\"):0,Medium (12\"):180,Large (14\"):320",
      addonsConfig = "Extra Mozzarella:90,Jalapenos & Olives:65,Grilled Chicken:130",
      extrasConfig = "Garlic Herb Dip:40,Chili Flakes Jar:0",
      enableSpiceLevel = true
    ),
    MenuItemEntity(
      restaurantId = 1L,
      name = "Smash Crispy Chicken Burger",
      category = "Burgers",
      price = 440.0,
      description = "Brioche bun, spiced crispy chicken fillet, cheddar melt, pickles, and fries.",
      imageUrl = "res:img_dish_momo",
      isVeg = false,
      isAvailable = true,
      isFeatured = false,
      expectedPrepMinutes = 14,
      sizesConfig = "Single Patty:0,Double Patty:150",
      addonsConfig = "Extra Cheddar Slice:55,Fried Egg:45,Peri-Peri Fries Upgrade:70",
      extrasConfig = "Smoky Chipotle Dip:35",
      enableSpiceLevel = true
    ),
    MenuItemEntity(
      restaurantId = 1L,
      name = "Chicken Biryani",
      category = "Main Course",
      price = 450.0,
      description = "Fragrant saffron basmati rice slow-cooked with spiced chicken and herbs.",
      imageUrl = "res:img_dish_biryani",
      isVeg = false,
      isAvailable = true,
      isFeatured = true,
      expectedPrepMinutes = 18,
      sizesConfig = "Regular Bowl:0,Family Handi:390",
      addonsConfig = "Boiled Egg:40,Extra Chicken Piece:120",
      extrasConfig = "Mint Raita:45,Roasted Papad:30",
      enableSpiceLevel = true
    ),
    MenuItemEntity(
      restaurantId = 1L,
      name = "Dal Bhat Tarkari (Special)",
      category = "Main Course",
      price = 380.0,
      description = "Authentic Nepali thali with basmati rice, black lentil dal, curry, saag & achar.",
      imageUrl = "res:img_dish_thali",
      isVeg = true,
      isAvailable = true,
      isFeatured = true,
      expectedPrepMinutes = 15,
      sizesConfig = "Veg Thali:0,Chicken Upgrade:130,Mutton Upgrade:240",
      extrasConfig = "Extra Ghee:45,Dahi (Curd):55",
      enableSpiceLevel = true
    ),
    MenuItemEntity(
      restaurantId = 1L,
      name = "Butter Chicken & Naan",
      category = "Main Course",
      price = 520.0,
      description = "Creamy tomato makhani chicken served with warm butter naan.",
      imageUrl = "res:img_dish_biryani",
      isVeg = false,
      isAvailable = true,
      isFeatured = true,
      expectedPrepMinutes = 16,
      addonsConfig = "Garlic Naan Swap:40,Extra Naan:85",
      extrasConfig = "Mint Chutney:25",
      enableSpiceLevel = true
    ),
    MenuItemEntity(
      restaurantId = 1L,
      name = "Iced Caramel Latte",
      category = "Coffee",
      price = 220.0,
      description = "Double-shot espresso over cold milk, caramel drizzle, and cinnamon dust.",
      imageUrl = "res:img_dish_beverage",
      isVeg = true,
      isAvailable = true,
      isFeatured = true,
      expectedPrepMinutes = 5,
      sizesConfig = "Regular (12 oz):0,Large (16 oz):60",
      addonsConfig = "Extra Espresso Shot:70,Oat Milk Swap:80,Whipped Cream:45",
      enableSugarLevel = true,
      enableIceLevel = true
    ),
    MenuItemEntity(
      restaurantId = 1L,
      name = "Himalayan Masala Chai",
      category = "Tea",
      price = 90.0,
      description = "Slow-brewed Nepali spiced milk tea with cardamom, clove, and fresh ginger.",
      imageUrl = "res:img_dish_beverage",
      isVeg = true,
      isAvailable = true,
      isFeatured = false,
      expectedPrepMinutes = 4,
      sizesConfig = "Kulhad Cup:0,Pot for Two:85",
      extrasConfig = "Honey Drizzle:30",
      enableSugarLevel = true
    ),
    MenuItemEntity(
      restaurantId = 1L,
      name = "Fresh Mango Lassi",
      category = "Cold Drinks",
      price = 190.0,
      description = "Chilled yogurt blended with ripe Alphonso mango and crushed pistachios.",
      imageUrl = "res:img_dish_beverage",
      isVeg = true,
      isAvailable = true,
      isFeatured = true,
      expectedPrepMinutes = 4,
      sizesConfig = "Regular:0,Tall Glass:50",
      addonsConfig = "Pistachio & Saffron Topping:45",
      enableSugarLevel = true,
      enableIceLevel = true
    ),
    MenuItemEntity(
      restaurantId = 1L,
      name = "Truffle Tiramisu (Sold Out Demo)",
      category = "Desserts",
      price = 340.0,
      description = "Espresso-soaked savoiardi layered with whipped mascarpone and cocoa.",
      imageUrl = "",
      isVeg = true,
      isAvailable = false,
      isFeatured = false,
      expectedPrepMinutes = 5
    ),
    MenuItemEntity(
      restaurantId = 1L,
      name = "Gulab Jamun (2 pcs)",
      category = "Desserts",
      price = 160.0,
      description = "Warm golden milk dumplings soaked in rose-cardamom syrup.",
      imageUrl = "",
      isVeg = true,
      isAvailable = true,
      isFeatured = false,
      expectedPrepMinutes = 5,
      addonsConfig = "Vanilla Ice Cream Scoop:80"
    ),
    MenuItemEntity(
      restaurantId = 1L,
      name = "Elvora Duo MoMo & Latte Combo",
      category = "Combo Offers",
      price = 490.0,
      description = "2 Plates Chicken MoMo + 2 Iced Caramel Lattes + Spicy Achar Dip (Save 22%).",
      imageUrl = "res:img_dish_momo",
      isVeg = false,
      isAvailable = true,
      isFeatured = true,
      expectedPrepMinutes = 14,
      addonsConfig = "Cheese Topping:60,Extra Latte Shot:70",
      enableSpiceLevel = true,
      originalPrice = 630.0,
      offerBadge = "22% OFF COMBO",
      isCombo = true
    ),
    MenuItemEntity(
      restaurantId = 1L,
      name = "Burger, Fries & Mango Lassi Combo",
      category = "Combo Offers",
      price = 540.0,
      description = "Smash Crispy Chicken Burger, salted peri-peri fries & Fresh Mango Lassi.",
      imageUrl = "res:img_dish_thali",
      isVeg = false,
      isAvailable = true,
      isFeatured = true,
      expectedPrepMinutes = 15,
      addonsConfig = "Double Cheese Melt:65,Large Lassi Upgrade:40",
      enableSpiceLevel = true,
      originalPrice = 680.0,
      offerBadge = "COMBO DEAL",
      isCombo = true
    ),
    MenuItemEntity(
      restaurantId = 1L,
      name = "Royal Himalayan Thali Offer",
      category = "Main Course",
      price = 440.0,
      description = "Chef's special discounted platter with saffron rice, butter chicken, dal & gulab jamun.",
      imageUrl = "res:img_dish_biryani",
      isVeg = false,
      isAvailable = true,
      isFeatured = true,
      expectedPrepMinutes = 16,
      addonsConfig = "Garlic Naan Swap:40",
      enableSpiceLevel = true,
      originalPrice = 560.0,
      offerBadge = "SPECIAL OFFER -21%",
      isCombo = false
    ),
    // Tenant 2 (Pokhara Lakeside Cafe) isolated dishes
    MenuItemEntity(
      restaurantId = 2L,
      name = "Pokhara Phewa Trout Grill",
      category = "Main Course",
      price = 680.0,
      description = "Fresh rainbow trout herb-grilled with garlic butter and mashed potatoes.",
      imageUrl = "res:img_dish_thali",
      isVeg = false,
      isAvailable = true,
      isFeatured = true,
      expectedPrepMinutes = 20,
      enableSpiceLevel = true,
      originalPrice = 790.0,
      offerBadge = "LAKESIDE SPECIAL"
    ),
    MenuItemEntity(
      restaurantId = 2L,
      name = "Lakeside Espresso Tonic",
      category = "Coffee",
      price = 260.0,
      description = "Single-origin Nepali espresso poured over chilled botanical tonic water.",
      imageUrl = "res:img_dish_beverage",
      isVeg = true,
      isAvailable = true,
      isFeatured = true,
      expectedPrepMinutes = 4,
      enableIceLevel = true,
      enableSugarLevel = true
    )
  )

  fun demoInventory(): List<InventoryItemEntity> = listOf(
    InventoryItemEntity(itemName = "Basmati Rice", category = "Grains", currentStock = 120, minStock = 25, unit = "Kg", unitPrice = 140.0, supplierName = "Himalayan Agro", expiryDate = "2027-03-15"),
    InventoryItemEntity(itemName = "Chicken (Fresh)", category = "Meat", currentStock = 12, minStock = 15, unit = "Kg", unitPrice = 380.0, supplierName = "Valley Meat", expiryDate = "2026-12-14"),
    InventoryItemEntity(itemName = "Fresh Milk", category = "Dairy", currentStock = 2, minStock = 5, unit = "Litre", unitPrice = 110.0, supplierName = "DDC Dairy", expiryDate = "2026-12-12"),
    InventoryItemEntity(itemName = "Cooking Oil", category = "Pantry", currentStock = 18, minStock = 8, unit = "Litre", unitPrice = 240.0, supplierName = "Swastik Traders", expiryDate = "2027-06-30"),
    InventoryItemEntity(itemName = "Paneer (Fresh)", category = "Dairy", currentStock = 6, minStock = 4, unit = "Kg", unitPrice = 620.0, supplierName = "DDC Dairy", expiryDate = "2026-12-15"),
    InventoryItemEntity(itemName = "Coffee Beans", category = "Beverages", currentStock = 4, minStock = 2, unit = "Kg", unitPrice = 1450.0, supplierName = "Himalayan Java Supply", expiryDate = "2027-04-01"),
    InventoryItemEntity(itemName = "Tomatoes & Onions", category = "Produce", currentStock = 22, minStock = 10, unit = "Kg", unitPrice = 85.0, supplierName = "Kalimati Fresh", expiryDate = "2026-12-18")
  )

  fun demoRecipes(): List<RecipeItemEntity> = listOf(
    RecipeItemEntity(menuName = "Chicken MoMo (Steam)", ingredientName = "Chicken (Fresh)", quantity = 0.25, unit = "Kg"),
    RecipeItemEntity(menuName = "Chicken Biryani", ingredientName = "Basmati Rice", quantity = 0.30, unit = "Kg"),
    RecipeItemEntity(menuName = "Dal Bhat Tarkari (Special)", ingredientName = "Basmati Rice", quantity = 0.25, unit = "Kg"),
    RecipeItemEntity(menuName = "Iced Caramel Latte", ingredientName = "Fresh Milk", quantity = 0.25, unit = "Litre")
  )

  fun demoOrders(now: Long = System.currentTimeMillis()): List<OrderEntity> = listOf(
    OrderEntity(
      restaurantId = 1L,
      orderNumber = "ORD-1001",
      orderType = "Dine-in",
      tableName = "T-02 • Table 2",
      customerName = "Sita Sharma",
      itemsSummary = "2x Chicken MoMo (Steam), 1x Chicken Biryani",
      totalAmount = 1141.3,
      tax = 131.3,
      status = "KOT",
      paymentMethod = "Cash",
      timestamp = now - 16L * 60_000L,
      prepDurationMinutes = 12,
      isDelayed = true
    ),
    OrderEntity(
      restaurantId = 1L,
      orderNumber = "ORD-1002",
      orderType = "Dine-in",
      tableName = "T-05 • Table 5",
      customerName = "Aarav Thapa",
      itemsSummary = "2x Dal Bhat Tarkari (Special), 2x Fresh Mango Lassi",
      totalAmount = 1288.2,
      tax = 148.2,
      status = "Active",
      paymentMethod = "Fonepay",
      timestamp = now - 4L * 60_000L,
      prepDurationMinutes = 15
    ),
    OrderEntity(
      restaurantId = 1L,
      orderNumber = "ORD-1003",
      orderType = "Takeaway",
      tableName = "Takeaway Counter",
      customerName = "Priya Adhikari",
      itemsSummary = "1x Butter Chicken & Naan, 2x Gulab Jamun (2 pcs)",
      totalAmount = 949.2,
      tax = 109.2,
      status = "Ready",
      paymentMethod = "Esewa",
      timestamp = now - 9L * 60_000L,
      prepDurationMinutes = 16
    ),
    OrderEntity(
      restaurantId = 1L,
      orderNumber = "ORD-1004",
      orderType = "Delivery",
      tableName = "Lazimpat, Kathmandu",
      customerName = "Rohan Karki",
      itemsSummary = "2x Chicken Biryani, 2x Iced Caramel Latte",
      totalAmount = 1514.2,
      tax = 174.2,
      status = "Completed",
      paymentMethod = "Cash on Delivery",
      timestamp = now - 45L * 60_000L,
      prepDurationMinutes = 18
    ),
    OrderEntity(
      restaurantId = 1L,
      orderNumber = "QB-1005",
      orderType = "Quick Billing",
      tableName = "Counter",
      customerName = "Walk-in Guest",
      itemsSummary = "3x Chicken MoMo (Steam), 3x Himalayan Masala Chai",
      totalAmount = 1254.3,
      tax = 144.3,
      status = "Completed",
      paymentMethod = "Cash",
      timestamp = now - 95L * 60_000L,
      prepDurationMinutes = 10
    ),
    OrderEntity(
      restaurantId = 1L,
      orderNumber = "ORD-1006",
      orderType = "Dine-in",
      tableName = "T-07 • Garden Table 7",
      customerName = "Nisha Rai",
      itemsSummary = "1x Wood-Fired Margherita Pizza, 2x Gulab Jamun (2 pcs)",
      totalAmount = 994.4,
      tax = 114.4,
      status = "Completed",
      paymentMethod = "Card",
      timestamp = now - 160L * 60_000L,
      prepDurationMinutes = 12
    )
  )

  fun demoTransactions(now: Long = System.currentTimeMillis()): List<TransactionEntity> = listOf(
    TransactionEntity(type = "Sale", title = "Order #ORD-1001 Payment", amount = 1141.3, paymentMethod = "Cash", date = now - 16L * 60_000L),
    TransactionEntity(type = "Sale", title = "Order #ORD-1002 Payment", amount = 1288.2, paymentMethod = "Fonepay", date = now - 4L * 60_000L),
    TransactionEntity(type = "Sale", title = "Order #ORD-1003 Payment", amount = 949.2, paymentMethod = "Esewa", date = now - 9L * 60_000L),
    TransactionEntity(type = "Sale", title = "Order #ORD-1004 Delivery", amount = 1514.2, paymentMethod = "Cash", date = now - 45L * 60_000L),
    TransactionEntity(type = "Sale", title = "Quick Bill #QB-1005", amount = 1254.3, paymentMethod = "Cash", date = now - 95L * 60_000L),
    TransactionEntity(type = "Sale", title = "Order #ORD-1006 Card", amount = 994.4, paymentMethod = "Card", date = now - 160L * 60_000L),
    TransactionEntity(type = "Income", title = "Corporate Catering Advance", amount = 3500.0, paymentMethod = "Bank", date = now - 180L * 60_000L),
    TransactionEntity(type = "Purchase", title = "Himalayan Agro (Basmati Rice)", amount = 2800.0, paymentMethod = "Cash", date = now - 210L * 60_000L),
    TransactionEntity(type = "Expense", title = "Utilities: Electricity & Gas", amount = 1450.0, paymentMethod = "Cash", date = now - 240L * 60_000L)
  )

  fun demoShiftClosings(now: Long = System.currentTimeMillis()): List<ShiftClosingEntity> = listOf(
    ShiftClosingEntity(
      openingCash = 5000.0,
      cashSales = 3875.9,
      digitalSales = 2813.7,
      expenses = 1450.0,
      expectedCash = 7425.9,
      actualCash = 7425.9,
      cashDifference = 0.0,
      staffName = "Anita Gurung (Morning Cashier)",
      status = "Approved",
      timestamp = now - 300L * 60_000L
    ),
    ShiftClosingEntity(
      openingCash = 5000.0,
      cashSales = 6200.0,
      digitalSales = 4900.0,
      expenses = 950.0,
      expectedCash = 10250.0,
      actualCash = 10200.0,
      cashDifference = -50.0,
      staffName = "Suman KC (Evening Cashier)",
      status = "Submitted",
      timestamp = now - 60L * 60_000L
    )
  )

  fun demoWasteRecords(now: Long = System.currentTimeMillis()): List<WasteRecordEntity> = listOf(
    WasteRecordEntity(itemName = "Fresh Milk", quantity = 1.5, unit = "Litre", reason = "Expired", cost = 165.0, staffName = "Ram Bahadur", date = now - 120L * 60_000L),
    WasteRecordEntity(itemName = "Tomatoes & Onions", quantity = 2.0, unit = "Kg", reason = "Spoiled", cost = 170.0, staffName = "Ram Bahadur", date = now - 200L * 60_000L)
  )

  fun demoCustomers(): List<CustomerEntity> = listOf(
    CustomerEntity(name = "Sita Sharma", phone = "9801122334", email = "sita@example.com", address = "Lazimpat, Kathmandu", totalSpending = 4850.0, visitsCount = 6),
    CustomerEntity(name = "Aarav Thapa", phone = "9841556677", email = "aarav@example.com", address = "Jhamsikhel, Lalitpur", totalSpending = 3120.0, visitsCount = 4),
    CustomerEntity(name = "Priya Adhikari", phone = "9813445566", email = "priya@example.com", address = "Baluwatar, Kathmandu", totalSpending = 2240.0, visitsCount = 3),
    CustomerEntity(name = "Rohan Karki", phone = "9851099887", email = "rohan@example.com", address = "Maharajgunj, Kathmandu", totalSpending = 6190.0, visitsCount = 8)
  )

  fun demoStaff(): List<StaffEntity> = listOf(
    StaffEntity(name = "Ram Bahadur", role = "Chef", phone = "9841001122", email = "ram@elvora.com", salary = 32000.0, attendance = "Present"),
    StaffEntity(name = "Anita Gurung", role = "Cashier", phone = "9841003344", email = "anita@elvora.com", salary = 24000.0, attendance = "Present"),
    StaffEntity(name = "Suman KC", role = "Cashier", phone = "9841005566", email = "suman@elvora.com", salary = 23000.0, attendance = "Present"),
    StaffEntity(name = "Bikash Tamang", role = "Waiter", phone = "9841007788", email = "bikash@elvora.com", salary = 20000.0, attendance = "Present")
  )
}
