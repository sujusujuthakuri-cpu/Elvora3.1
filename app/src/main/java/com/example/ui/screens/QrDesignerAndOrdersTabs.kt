package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.*
import com.example.qr.QrCodeGenerator
import com.example.qr.ScannableQrCodeCanvas
import com.example.ui.theme.*
import com.example.ui.viewmodel.ElvoraViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun QrDesignerTab(viewModel: ElvoraViewModel) {
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()
  val savedDesign by viewModel.qrDesign.collectAsState()
  val qrCodes by viewModel.qrCodes.collectAsState()
  val localNet by viewModel.localNetworkInfo.collectAsState()
  val customBaseUrl by viewModel.customServerBaseUrl.collectAsState()
  val previewQr = qrCodes.firstOrNull() ?: RestaurantQrCodeEntity(
    restaurantId = viewModel.activeRestaurantId,
    tableNumber = "T-01",
    tableLabel = "Table 1",
    qrType = "TABLE",
    restaurantToken = "elvora-ktm-01",
    tableToken = "tbl-t01-preview",
    qrUrl = "https://elvora.com/menu/elvora-ktm-01/tbl-t01-preview"
  )
  val scannablePreviewUrl = remember(previewQr, localNet, customBaseUrl) {
    viewModel.getScannableQrUrl(previewQr)
  }

  var draft by remember(savedDesign) { mutableStateOf(savedDesign) }

  val templates = listOf("Classic", "Modern", "Premium", "Minimal", "Cafe Style")
  val frames = listOf("Rounded Card", "Badge Frame", "Tabletop Tent", "Minimalist")
  val qrColorPresets = listOf("#252525", "#C8102E", "#1D4ED8", "#065F46", "#4A2C2A", "#F59E0B")
  val bgPresets = listOf("#FFFFFF", "#FFF8F0", "#FFF1F2", "#ECFDF5", "#18181B")
  val borderPresets = listOf("#C8102E", "#252525", "#D97706", "#065F46", "#1D4ED8")

  val bgColor = QrCodeGenerator.parseComposeColor(draft.backgroundColorHex, Color.White)
  val borderColor = QrCodeGenerator.parseComposeColor(draft.borderColorHex, ElvoraPrimary)
  val isDarkBg = draft.backgroundColorHex.equals("#18181B", ignoreCase = true)

  LazyColumn(
    modifier = Modifier.fillMaxSize().padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp)
  ) {
    item {
      Text("Choose QR Template", fontWeight = FontWeight.Bold, fontSize = 15.sp)
      Spacer(modifier = Modifier.height(8.dp))
      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(templates) { tpl ->
          FilterChip(
            selected = draft.templateName == tpl,
            onClick = { draft = QrDesignTemplates.applyTemplate(draft, tpl) },
            label = { Text(tpl, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
          )
        }
      }
    }

    // Live Scannable QR Preview Card
    item {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(20.dp))
          .background(bgColor)
          .then(
            if (draft.showBorder) {
              Modifier.border(
                width = when (draft.frameStyle) {
                  "Tabletop Tent" -> 4.dp
                  "Badge Frame" -> 3.dp
                  else -> 2.dp
                },
                color = borderColor,
                shape = RoundedCornerShape(20.dp)
              )
            } else Modifier
          )
          .padding(20.dp),
        contentAlignment = Alignment.Center
      ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
          if (draft.frameStyle == "Badge Frame" || draft.frameStyle == "Tabletop Tent") {
            Surface(shape = RoundedCornerShape(10.dp), color = borderColor) {
              Text(
                draft.headerText.uppercase(),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                letterSpacing = 1.sp
              )
            }
          } else {
            Text(
              draft.headerText.uppercase(),
              color = borderColor,
              fontWeight = FontWeight.Bold,
              fontSize = 13.sp,
              letterSpacing = 1.2.sp
            )
          }

          if (draft.showLogo) {
            Image(
              painter = painterResource(id = R.drawable.ic_elvora_logo),
              contentDescription = "Restaurant Logo",
              modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp))
            )
          }

          Text(
            draft.restaurantDisplayName,
            color = if (isDarkBg) Color.White else ElvoraCharcoal,
            fontWeight = FontWeight.Bold,
            fontSize = 17.sp,
            textAlign = TextAlign.Center
          )

          Box(
            modifier = Modifier
              .size(176.dp)
              .clip(RoundedCornerShape(14.dp))
              .background(Color.White)
              .border(1.dp, ElvoraBorderColor, RoundedCornerShape(14.dp))
              .padding(10.dp)
          ) {
            ScannableQrCodeCanvas(
              content = scannablePreviewUrl,
              qrColorHex = draft.qrColorHex,
              modifier = Modifier.fillMaxSize()
            )
          }

          if (draft.showTableNumber) {
            Surface(shape = RoundedCornerShape(20.dp), color = borderColor) {
              Text(
                "${previewQr.tableNumber} • ${previewQr.tableLabel}",
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp
              )
            }
          }

          Text(
            draft.scanMessage,
            color = if (isDarkBg) Color.LightGray else ElvoraCharcoal,
            fontSize = 12.sp,
            textAlign = TextAlign.Center
          )
          Text(
            draft.footerText,
            color = if (isDarkBg) Color.Gray else ElvoraGrayText,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
          )
        }
      }
    }

    // Customization Controls
    item {
      Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Text("Customize Branding & Colors", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = ElvoraPrimary)

          OutlinedTextField(
            value = draft.restaurantDisplayName,
            onValueChange = { draft = draft.copy(restaurantDisplayName = it) },
            label = { Text("Restaurant Name on QR") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
          OutlinedTextField(
            value = draft.headerText,
            onValueChange = { draft = draft.copy(headerText = it) },
            label = { Text("Header Text") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
          OutlinedTextField(
            value = draft.scanMessage,
            onValueChange = { draft = draft.copy(scanMessage = it) },
            label = { Text("Scan to Order Message") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
          OutlinedTextField(
            value = draft.footerText,
            onValueChange = { draft = draft.copy(footerText = it) },
            label = { Text("Footer Text") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )

          Text("QR Frame Style", fontSize = 12.sp, color = ElvoraGrayText, fontWeight = FontWeight.SemiBold)
          LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(frames) { frame ->
              FilterChip(
                selected = draft.frameStyle == frame,
                onClick = { draft = draft.copy(frameStyle = frame) },
                label = { Text(frame, fontSize = 11.sp) }
              )
            }
          }

          ColorSwatchRow("QR Matrix Color", qrColorPresets, draft.qrColorHex) {
            draft = draft.copy(qrColorHex = it)
          }
          ColorSwatchRow("Card Background Color", bgPresets, draft.backgroundColorHex) {
            draft = draft.copy(backgroundColorHex = it)
          }
          ColorSwatchRow("Border & Accent Color", borderPresets, draft.borderColorHex) {
            draft = draft.copy(borderColorHex = it)
          }

          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Show Restaurant Logo", fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Switch(checked = draft.showLogo, onCheckedChange = { draft = draft.copy(showLogo = it) })
          }
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Show Table Number Pill", fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Switch(checked = draft.showTableNumber, onCheckedChange = { draft = draft.copy(showTableNumber = it) })
          }
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Show Card Border", fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Switch(checked = draft.showBorder, onCheckedChange = { draft = draft.copy(showBorder = it) })
          }
        }
      }
    }

    item {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedButton(
          onClick = {
            coroutineScope.launch {
              val file = withContext(Dispatchers.IO) {
                QrCodeGenerator.exportSingleQrPng(context, previewQr, draft) {
                  viewModel.getScannableQrUrl(it)
                }
              }
              QrCodeGenerator.shareExportedFile(context, file, "image/png", "ELVORA Custom QR Preview")
            }
          },
          modifier = Modifier.weight(1f).height(48.dp),
          shape = RoundedCornerShape(10.dp)
        ) {
          Text("Export Sample PNG", fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        Button(
          onClick = { viewModel.saveQrDesign(draft) },
          modifier = Modifier.weight(1f).height(48.dp),
          colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
          shape = RoundedCornerShape(10.dp)
        ) {
          Text("Save QR Design", color = Color.White, fontWeight = FontWeight.Bold)
        }
      }
    }
  }
}

@Composable
private fun ColorSwatchRow(
  label: String,
  hexColors: List<String>,
  selectedHex: String,
  onSelect: (String) -> Unit
) {
  Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Text(label, fontSize = 12.sp, color = ElvoraGrayText, fontWeight = FontWeight.SemiBold)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      hexColors.forEach { hex ->
        val color = QrCodeGenerator.parseComposeColor(hex)
        val isSelected = selectedHex.equals(hex, ignoreCase = true)
        Box(
          modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(color)
            .border(
              width = if (isSelected) 3.dp else 1.dp,
              color = if (isSelected) ElvoraPrimary else ElvoraBorderColor,
              shape = CircleShape
            )
            .clickable { onSelect(hex) }
        )
      }
    }
  }
}

@Composable
fun QrCustomerOrdersTab(viewModel: ElvoraViewModel) {
  val customerOrders by viewModel.customerOrders.collectAsState()
  val allItems by viewModel.allCustomerOrderItems.collectAsState()
  val allCustoms by viewModel.allOrderCustomizations.collectAsState()
  val curr = viewModel.currencySymbol

  var statusFilter by remember { mutableStateOf("Active") }

  val filteredOrders = remember(customerOrders, statusFilter) {
    when (statusFilter) {
      "Active" -> customerOrders.filter { it.status !in listOf("Completed", "Cancelled") }
      "Completed" -> customerOrders.filter { it.status == "Completed" }
      "Cancelled" -> customerOrders.filter { it.status == "Cancelled" }
      else -> customerOrders
    }
  }

  val itemsByOrderId = remember(allItems) { allItems.groupBy { it.customerOrderId } }
  val customsByItemId = remember(allCustoms) { allCustoms.groupBy { it.customerOrderItemId } }

  Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      items(listOf("Active", "All", "Completed", "Cancelled")) { filter ->
        FilterChip(
          selected = statusFilter == filter,
          onClick = { statusFilter = filter },
          label = { Text(filter, fontSize = 12.sp) }
        )
      }
    }
    Spacer(modifier = Modifier.height(10.dp))

    if (filteredOrders.isEmpty()) {
      Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text("No customer QR orders in '$statusFilter'.", color = ElvoraGrayText)
      }
    } else {
      LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items(filteredOrders, key = { it.id }) { order ->
          val itemsForOrder = itemsByOrderId[order.id].orEmpty()
          val statusColor = when (order.status) {
            "Order Placed" -> ElvoraPrimary
            "Order Accepted" -> ElvoraBlue
            "Preparing" -> ElvoraYellow
            "Ready", "Served" -> ElvoraPurple
            "Completed" -> ElvoraGreen
            else -> ElvoraGrayText
          }

          Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
          ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                  Text(order.orderNumber, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                  Surface(shape = RoundedCornerShape(6.dp), color = ElvoraCharcoal) {
                    Text(order.tableNumber, modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                  }
                }
                Surface(shape = RoundedCornerShape(6.dp), color = statusColor.copy(alpha = 0.14f)) {
                  Text(order.status, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp), color = statusColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
              }

              Text(
                "${order.customerName} • ${order.orderType} • ${order.paymentMethod} (${order.paymentStatus})",
                fontSize = 12.sp,
                color = ElvoraGrayText
              )

              itemsForOrder.forEach { item ->
                val customs = customsByItemId[item.id].orEmpty()
                Column(modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f), RoundedCornerShape(8.dp)).padding(8.dp)) {
                  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${item.quantity}x ${item.itemName}", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Text("$curr ${String.format("%,.0f", item.lineTotal)}", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                  }
                  if (customs.isNotEmpty()) {
                    Text(
                      customs.joinToString(" • ") { "${it.optionGroup}: ${it.optionName}" },
                      fontSize = 11.sp,
                      color = ElvoraGrayText
                    )
                  }
                  if (item.specialInstructions.isNotBlank()) {
                    Text("Note: ${item.specialInstructions}", fontSize = 11.sp, color = ElvoraPrimary)
                  }
                }
              }

              if (order.specialInstructions.isNotBlank()) {
                Text("Order Note: ${order.specialInstructions}", fontSize = 12.sp, color = ElvoraPrimary, fontWeight = FontWeight.Medium)
              }

              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Sub: $curr ${String.format("%.0f", order.subtotal)} + Tax: ${String.format("%.0f", order.taxAmount)} + Svc: ${String.format("%.0f", order.serviceChargeAmount)}", fontSize = 11.sp, color = ElvoraGrayText)
                Text("$curr ${String.format("%,.2f", order.grandTotal)}", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = ElvoraPrimary)
              }

              // Status transition actions
              val nextActions = when (order.status) {
                "Order Placed" -> listOf("Order Accepted" to ElvoraBlue, "Preparing" to ElvoraYellow, "Cancelled" to ElvoraGrayText)
                "Order Accepted" -> listOf("Preparing" to ElvoraYellow, "Ready" to ElvoraPurple, "Cancelled" to ElvoraGrayText)
                "Preparing" -> listOf("Ready" to ElvoraPurple, "Served" to ElvoraGreen)
                "Ready" -> listOf("Served" to ElvoraGreen, "Completed" to ElvoraGreen)
                "Served" -> listOf("Completed" to ElvoraGreen)
                else -> emptyList()
              }
              if (nextActions.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  items(nextActions) { (nextStatus, btnColor) ->
                    Button(
                      onClick = { viewModel.updateCustomerOrderStatus(order, nextStatus) },
                      colors = ButtonDefaults.buttonColors(containerColor = btnColor),
                      shape = RoundedCornerShape(8.dp),
                      contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                      modifier = Modifier.height(34.dp)
                    ) {
                      Text(nextStatus, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}
