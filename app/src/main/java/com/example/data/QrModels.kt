package com.example.data

import java.util.UUID

data class CustomOption(
  val name: String,
  val extraPrice: Double = 0.0
)

object MenuCustomizationParser {
  fun parseOptionPairs(raw: String): List<CustomOption> {
    if (raw.isBlank()) return emptyList()
    return raw.split(",").mapNotNull { token ->
      val trimmed = token.trim()
      if (trimmed.isBlank()) return@mapNotNull null
      val parts = trimmed.split(":")
      val name = parts.getOrNull(0)?.trim().orEmpty()
      if (name.isBlank()) return@mapNotNull null
      val price = parts.getOrNull(1)?.trim()?.toDoubleOrNull() ?: 0.0
      CustomOption(name = name, extraPrice = price.coerceAtLeast(0.0))
    }
  }
}

data class CartItemCustomization(
  val optionGroup: String, // Size, Add-on, Extra, Spice Level, Sugar Level, Ice Level
  val optionName: String,
  val extraPrice: Double = 0.0
)

data class CustomerCartLine(
  val cartLineId: String = UUID.randomUUID().toString(),
  val menuItem: MenuItemEntity,
  val quantity: Int = 1,
  val selectedSize: CustomOption? = null,
  val selectedAddons: List<CustomOption> = emptyList(),
  val selectedExtras: List<CustomOption> = emptyList(),
  val spiceLevel: String? = null,
  val sugarLevel: String? = null,
  val iceLevel: String? = null,
  val specialInstructions: String = ""
) {
  val customizationExtraPerUnit: Double
    get() = (selectedSize?.extraPrice ?: 0.0) +
      selectedAddons.sumOf { it.extraPrice } +
      selectedExtras.sumOf { it.extraPrice }

  val unitTotalPrice: Double
    get() = menuItem.price + customizationExtraPerUnit

  val lineTotal: Double
    get() = unitTotalPrice * quantity

  fun allCustomizations(): List<CartItemCustomization> {
    val list = mutableListOf<CartItemCustomization>()
    selectedSize?.let { list.add(CartItemCustomization("Size", it.name, it.extraPrice)) }
    selectedAddons.forEach { list.add(CartItemCustomization("Add-on", it.name, it.extraPrice)) }
    selectedExtras.forEach { list.add(CartItemCustomization("Extra", it.name, it.extraPrice)) }
    spiceLevel?.takeIf { it.isNotBlank() }?.let { list.add(CartItemCustomization("Spice Level", it, 0.0)) }
    sugarLevel?.takeIf { it.isNotBlank() }?.let { list.add(CartItemCustomization("Sugar Level", it, 0.0)) }
    iceLevel?.takeIf { it.isNotBlank() }?.let { list.add(CartItemCustomization("Ice Level", it, 0.0)) }
    return list
  }

  fun summaryText(): String {
    val parts = mutableListOf<String>()
    selectedSize?.let { parts.add(it.name) }
    selectedAddons.forEach { parts.add("+${it.name}") }
    selectedExtras.forEach { parts.add(it.name) }
    spiceLevel?.takeIf { it.isNotBlank() }?.let { parts.add(it) }
    sugarLevel?.takeIf { it.isNotBlank() }?.let { parts.add("$it Sugar") }
    iceLevel?.takeIf { it.isNotBlank() }?.let { parts.add("$it Ice") }
    val customSuffix = if (parts.isNotEmpty()) " [${parts.joinToString(", ")}]" else ""
    return "${quantity}x ${menuItem.name}$customSuffix"
  }
}

sealed class QrScanResolution {
  data class Success(
    val restaurant: RestaurantTenantEntity,
    val qrCode: RestaurantQrCodeEntity,
    val settings: QrOrderingSettingsEntity,
    val activeSession: DiningSessionEntity?
  ) : QrScanResolution()

  data class Disabled(val message: String) : QrScanResolution()
  data class NotFound(val message: String) : QrScanResolution()
}

data class PlaceCustomerOrderResult(
  val success: Boolean,
  val message: String,
  val customerOrder: CustomerOrderEntity? = null
)

object QrDesignTemplates {
  fun applyTemplate(base: QrDesignEntity, template: String): QrDesignEntity {
    return when (template) {
      "Classic" -> base.copy(
        templateName = "Classic",
        qrColorHex = "#111827",
        backgroundColorHex = "#FFFFFF",
        borderColorHex = "#111827",
        frameStyle = "Rounded Card",
        showBorder = true,
        headerText = "SCAN MENU",
        scanMessage = "Point camera at QR to browse our menu"
      )
      "Modern" -> base.copy(
        templateName = "Modern",
        qrColorHex = "#252525",
        backgroundColorHex = "#FFFFFF",
        borderColorHex = "#C8102E",
        frameStyle = "Badge Frame",
        showBorder = true,
        headerText = "SCAN TO ORDER",
        scanMessage = "Order fresh dishes right from your table"
      )
      "Premium" -> base.copy(
        templateName = "Premium",
        qrColorHex = "#F59E0B",
        backgroundColorHex = "#18181B",
        borderColorHex = "#D97706",
        frameStyle = "Tabletop Tent",
        showBorder = true,
        headerText = "DIGITAL DINING",
        scanMessage = "Scan for curated chef specials & instant service"
      )
      "Minimal" -> base.copy(
        templateName = "Minimal",
        qrColorHex = "#1F2937",
        backgroundColorHex = "#F9FAFB",
        borderColorHex = "#E5E7EB",
        frameStyle = "Minimalist",
        showBorder = false,
        headerText = "MENU",
        scanMessage = "Scan to view menu"
      )
      "Cafe Style" -> base.copy(
        templateName = "Cafe Style",
        qrColorHex = "#4A2C2A",
        backgroundColorHex = "#FFF8F0",
        borderColorHex = "#92400E",
        frameStyle = "Badge Frame",
        showBorder = true,
        headerText = "COFFEE & BITES",
        scanMessage = "Customize your brew & order without waiting"
      )
      else -> base
    }
  }
}

object CustomerOrderStatuses {
  val orderedFlow = listOf(
    "Order Placed",
    "Order Accepted",
    "Preparing",
    "Ready",
    "Served",
    "Completed",
    "Cancelled"
  )

  fun toPosStatus(customerStatus: String): String = when (customerStatus) {
    "Order Placed", "Order Accepted" -> "Active"
    "Preparing" -> "KOT"
    "Ready", "Served" -> "Ready"
    "Completed" -> "Completed"
    "Cancelled" -> "Cancelled"
    else -> "Active"
  }

  fun fromPosStatus(posStatus: String, currentCustomerStatus: String): String = when (posStatus) {
    "Active" -> if (currentCustomerStatus == "Order Accepted") "Order Accepted" else "Order Placed"
    "KOT" -> "Preparing"
    "Ready" -> "Ready"
    "Completed" -> "Completed"
    "Cancelled" -> "Cancelled"
    else -> currentCustomerStatus
  }
}
