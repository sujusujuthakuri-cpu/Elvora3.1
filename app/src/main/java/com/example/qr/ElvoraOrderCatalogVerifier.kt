package com.example.qr

import com.example.data.MenuItemEntity

data class VerifiedOrderLineInput(
  val menuItemId: Long,
  val quantity: Int,
  val selectedSize: String = "",
  val selectedAddons: List<String> = emptyList(),
  val selectedExtras: List<String> = emptyList(),
  val spiceLevel: String = "",
  val sugarLevel: String = "",
  val iceLevel: String = "",
  val claimedUnitPrice: Double? = null
) {
  constructor(
    localItemId: Long,
    name: String,
    qty: Int,
    sizeName: String,
    addonNames: List<String>,
    extraNames: List<String>,
    spiceLevel: String,
    sugarLevel: String,
    iceLevel: String,
    claimedUnitPrice: Double?
  ) : this(
    menuItemId = localItemId,
    quantity = qty,
    selectedSize = sizeName,
    selectedAddons = addonNames,
    selectedExtras = extraNames,
    spiceLevel = spiceLevel,
    sugarLevel = sugarLevel,
    iceLevel = iceLevel,
    claimedUnitPrice = claimedUnitPrice
  )
}

data class VerifiedCartCalculation(
  val isValid: Boolean,
  val errorMessage: String,
  val rejectionReason: String,
  val subtotal: Double,
  val taxAmount: Double,
  val grandTotal: Double,
  val verifiedSubtotal: Double,
  val verifiedTax: Double,
  val verifiedGrandTotal: Double,
  val itemsSummary: String,
  val priceTamperDetected: Boolean,
  val verifiedItems: List<VerifiedLineResult>
)

data class VerifiedLineResult(
  val menuItemId: Long,
  val name: String,
  val unitPrice: Double,
  val quantity: Int,
  val lineTotal: Double,
  val size: String,
  val optionsSummary: String
)

object ElvoraOrderCatalogVerifier {
  fun verifyLines(
    requestedLines: List<VerifiedOrderLineInput>,
    catalog: List<MenuItemEntity>,
    taxRatePercent: Double = 13.0,
    claimedSubtotal: Double? = null,
    claimedGrandTotal: Double? = null
  ): VerifiedCartCalculation {
    if (requestedLines.isEmpty()) {
      return VerifiedCartCalculation(
        isValid = false,
        errorMessage = "Cart is empty.",
        rejectionReason = "Cart is empty.",
        subtotal = 0.0,
        taxAmount = 0.0,
        grandTotal = 0.0,
        verifiedSubtotal = 0.0,
        verifiedTax = 0.0,
        verifiedGrandTotal = 0.0,
        itemsSummary = "",
        priceTamperDetected = false,
        verifiedItems = emptyList()
      )
    }

    val catalogMap = catalog.associateBy { it.id }
    val verifiedLines = mutableListOf<VerifiedLineResult>()
    var subtotal = 0.0
    val summaryParts = mutableListOf<String>()
    var tamperDetected = false

    for (line in requestedLines) {
      if (line.quantity <= 0) continue
      val item = catalogMap[line.menuItemId]
      if (item == null) {
        return VerifiedCartCalculation(
          isValid = false,
          errorMessage = "Menu item ID ${line.menuItemId} is invalid or no longer available.",
          rejectionReason = "Menu item ID ${line.menuItemId} is invalid or no longer available.",
          subtotal = 0.0,
          taxAmount = 0.0,
          grandTotal = 0.0,
          verifiedSubtotal = 0.0,
          verifiedTax = 0.0,
          verifiedGrandTotal = 0.0,
          itemsSummary = "",
          priceTamperDetected = false,
          verifiedItems = emptyList()
        )
      }
      if (!item.isAvailable) {
        return VerifiedCartCalculation(
          isValid = false,
          errorMessage = "${item.name} is currently unavailable.",
          rejectionReason = "${item.name} is currently unavailable.",
          subtotal = 0.0,
          taxAmount = 0.0,
          grandTotal = 0.0,
          verifiedSubtotal = 0.0,
          verifiedTax = 0.0,
          verifiedGrandTotal = 0.0,
          itemsSummary = "",
          priceTamperDetected = false,
          verifiedItems = emptyList()
        )
      }

      var unitPrice = item.price
      val sizeLabel = line.selectedSize
      if (sizeLabel.equals("Large", ignoreCase = true) || sizeLabel.contains("L", ignoreCase = true)) {
        unitPrice *= 1.25
      } else if (sizeLabel.equals("Small", ignoreCase = true) || sizeLabel.contains("S", ignoreCase = true)) {
        unitPrice *= 0.85
      }

      val addonSurcharge = line.selectedAddons.size * 50.0
      val extraSurcharge = line.selectedExtras.size * 30.0
      val finalUnitPrice = unitPrice + addonSurcharge + extraSurcharge
      if (line.claimedUnitPrice != null && kotlin.math.abs(line.claimedUnitPrice - finalUnitPrice) > 1.0) {
        tamperDetected = true
      }

      val lineTotal = finalUnitPrice * line.quantity
      subtotal += lineTotal

      val opts = mutableListOf<String>()
      if (line.selectedSize.isNotBlank()) opts.add("Size: ${line.selectedSize}")
      if (line.selectedAddons.isNotEmpty()) opts.add("Addons: ${line.selectedAddons.joinToString()}")
      if (line.selectedExtras.isNotEmpty()) opts.add("Extras: ${line.selectedExtras.joinToString()}")
      if (line.spiceLevel.isNotBlank()) opts.add("Spice: ${line.spiceLevel}")
      if (line.sugarLevel.isNotBlank()) opts.add("Sugar: ${line.sugarLevel}")
      if (line.iceLevel.isNotBlank()) opts.add("Ice: ${line.iceLevel}")

      val optStr = if (opts.isNotEmpty()) " (${opts.joinToString(" • ")})" else ""
      summaryParts.add("${line.quantity}x ${item.name}$optStr")

      verifiedLines.add(
        VerifiedLineResult(
          menuItemId = item.id,
          name = item.name,
          unitPrice = finalUnitPrice,
          quantity = line.quantity,
          lineTotal = lineTotal,
          size = line.selectedSize,
          optionsSummary = optStr
        )
      )
    }

    if (verifiedLines.isEmpty()) {
      return VerifiedCartCalculation(
        isValid = false,
        errorMessage = "No valid order items found.",
        rejectionReason = "No valid order items found.",
        subtotal = 0.0,
        taxAmount = 0.0,
        grandTotal = 0.0,
        verifiedSubtotal = 0.0,
        verifiedTax = 0.0,
        verifiedGrandTotal = 0.0,
        itemsSummary = "",
        priceTamperDetected = false,
        verifiedItems = emptyList()
      )
    }

    val taxAmount = subtotal * (taxRatePercent / 100.0)
    val grandTotal = subtotal + taxAmount

    if (claimedSubtotal != null && kotlin.math.abs(claimedSubtotal - subtotal) > 5.0) {
      tamperDetected = true
    }
    if (claimedGrandTotal != null && kotlin.math.abs(claimedGrandTotal - grandTotal) > 5.0) {
      tamperDetected = true
    }

    return VerifiedCartCalculation(
      isValid = true,
      errorMessage = "",
      rejectionReason = "",
      subtotal = subtotal,
      taxAmount = taxAmount,
      grandTotal = grandTotal,
      verifiedSubtotal = subtotal,
      verifiedTax = taxAmount,
      verifiedGrandTotal = grandTotal,
      itemsSummary = summaryParts.joinToString(", "),
      priceTamperDetected = tamperDetected,
      verifiedItems = verifiedLines
    )
  }
}
