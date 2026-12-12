package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.CustomerSubScreen
import com.example.ui.viewmodel.ElvoraViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.round

private val CustomerPageBg = Color(0xFFF7F7F7)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerCartScreen(viewModel: ElvoraViewModel) {
  val cart = viewModel.customerCart
  val settings = viewModel.customerQrSettings ?: DemoDataProvider.demoQrSettings()
  val restaurant = viewModel.customerRestaurant
  val qrCode = viewModel.customerQrCode
  val curr = if (restaurant?.currency?.contains("USD", ignoreCase = true) == true) "$" else "Rs."

  var promoInput by remember { mutableStateOf(viewModel.customerPromoCode) }
  var promoMsg by remember { mutableStateOf<String?>(null) }
  var editingLine by remember { mutableStateOf<CustomerCartLine?>(null) }

  val subtotal = cart.sumOf { it.lineTotal }
  val discount = viewModel.customerDiscountAmount.coerceIn(0.0, subtotal)
  val taxable = (subtotal - discount).coerceAtLeast(0.0)
  val taxAmount = round(taxable * (settings.taxRatePercent / 100.0) * 100.0) / 100.0
  val serviceCharge = round(taxable * (settings.serviceChargePercent / 100.0) * 100.0) / 100.0
  val grandTotal = round((taxable + taxAmount + serviceCharge) * 100.0) / 100.0

  Scaffold(
    topBar = {
      TopAppBar(
        title = {
          Column {
            Text("Your Cart (${cart.sumOf { it.quantity }})", fontWeight = FontWeight.Bold)
            Text(qrCode?.let { "${restaurant?.restaurantName ?: "ELVORA"} • ${it.tableNumber}" } ?: "ELVORA", fontSize = 11.sp, color = ElvoraGrayText)
          }
        },
        navigationIcon = {
          IconButton(onClick = { viewModel.openCustomerSubView(CustomerSubScreen.Menu) }) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Menu")
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White)
      )
    },
    containerColor = CustomerPageBg,
    bottomBar = {
      if (cart.isNotEmpty()) {
        Surface(color = Color.White, shadowElevation = 8.dp) {
          Column(modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp)) {
            if (subtotal < settings.minimumOrderAmount) {
              Text(
                "Minimum order amount is $curr ${String.format("%,.0f", settings.minimumOrderAmount)}",
                color = ElvoraPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 6.dp)
              )
            }
            Button(
              onClick = { viewModel.openCustomerSubView(CustomerSubScreen.Checkout) },
              enabled = subtotal >= settings.minimumOrderAmount,
              colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.fillMaxWidth().height(52.dp).testTag("proceed_to_checkout_btn")
            ) {
              Text("Proceed to Checkout • $curr ${String.format("%,.2f", grandTotal)}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
          }
        }
      }
    }
  ) { padding ->
    if (cart.isEmpty()) {
      Box(modifier = Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Icon(Icons.Default.ShoppingBag, contentDescription = null, tint = ElvoraGrayText, modifier = Modifier.size(64.dp))
          Text("Your cart is empty", fontWeight = FontWeight.Bold, fontSize = 17.sp)
          Button(
            onClick = { viewModel.openCustomerSubView(CustomerSubScreen.Menu) },
            colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
            shape = RoundedCornerShape(10.dp)
          ) {
            Text("Browse Menu", color = Color.White, fontWeight = FontWeight.Bold)
          }
        }
      }
    } else {
      LazyColumn(
        modifier = Modifier.padding(padding).fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        items(cart, key = { it.cartLineId }) { line ->
          Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
          ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(line.menuItem.name, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = ElvoraCharcoal)
                  val customs = line.allCustomizations()
                  if (customs.isNotEmpty()) {
                    Text(
                      customs.joinToString(" • ") {
                        if (it.extraPrice > 0) "${it.optionName} (+$curr ${String.format("%.0f", it.extraPrice)})" else "${it.optionGroup}: ${it.optionName}"
                      },
                      fontSize = 12.sp,
                      color = ElvoraGrayText
                    )
                  }
                  if (line.specialInstructions.isNotBlank()) {
                    Text("Note: ${line.specialInstructions}", fontSize = 12.sp, color = ElvoraPrimary)
                  }
                }
                Text("$curr ${String.format("%,.0f", line.lineTotal)}", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = ElvoraPrimary)
              }

              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  TextButton(onClick = { editingLine = line }, contentPadding = PaddingValues(horizontal = 8.dp)) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Edit", fontSize = 12.sp)
                  }
                  TextButton(onClick = { viewModel.removeCartLine(line.cartLineId) }, contentPadding = PaddingValues(horizontal = 8.dp)) {
                    Icon(Icons.Default.Delete, contentDescription = null, tint = ElvoraPrimary, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Remove", fontSize = 12.sp, color = ElvoraPrimary)
                  }
                }

                Row(
                  modifier = Modifier.clip(RoundedCornerShape(10.dp)).border(1.dp, ElvoraBorderColor, RoundedCornerShape(10.dp)),
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  IconButton(onClick = { viewModel.decrementCartLine(line.cartLineId) }, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Default.Remove, contentDescription = "Decrease", modifier = Modifier.size(16.dp))
                  }
                  Text(line.quantity.toString(), fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp))
                  IconButton(onClick = { viewModel.incrementCartLine(line.cartLineId) }, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Default.Add, contentDescription = "Increase", modifier = Modifier.size(16.dp))
                  }
                }
              }
            }
          }
        }

        // Promo Code
        item {
          Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Text("Promo / Discount Code", fontWeight = FontWeight.Bold, fontSize = 14.sp)
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                  value = promoInput,
                  onValueChange = { promoInput = it },
                  placeholder = { Text("Try ELVORA10 or WELCOME50") },
                  singleLine = true,
                  modifier = Modifier.weight(1f)
                )
                Button(
                  onClick = {
                    val (_, msg) = viewModel.applyCustomerPromoCode(promoInput)
                    promoMsg = msg
                  },
                  colors = ButtonDefaults.buttonColors(containerColor = ElvoraCharcoal),
                  shape = RoundedCornerShape(10.dp)
                ) { Text("Apply", color = Color.White) }
              }
              promoMsg?.let { Text(it, fontSize = 12.sp, color = ElvoraPrimary, fontWeight = FontWeight.Medium) }
            }
          }
        }

        // Bill Summary
        item {
          BillBreakdownCard(curr, subtotal, taxAmount, settings.taxRatePercent, serviceCharge, settings.serviceChargePercent, discount, grandTotal)
        }
      }
    }
  }

  editingLine?.let { line ->
    FoodCustomizationSheet(
      dish = line.menuItem,
      curr = curr,
      canOrder = true,
      initialLine = line,
      onDismiss = { editingLine = null },
      onConfirm = { updated ->
        viewModel.updateCustomerCartLine(updated)
        editingLine = null
      }
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerCheckoutScreen(viewModel: ElvoraViewModel) {
  val cart = viewModel.customerCart
  val restaurant = viewModel.customerRestaurant
  val qrCode = viewModel.customerQrCode
  val settings = viewModel.customerQrSettings ?: DemoDataProvider.demoQrSettings()
  val curr = if (restaurant?.currency?.contains("USD", ignoreCase = true) == true) "$" else "Rs."

  var customerName by remember { mutableStateOf("") }
  var customerPhone by remember { mutableStateOf("") }
  var orderNotes by remember { mutableStateOf("") }
  var selectedPayment by remember { mutableStateOf("Pay at Table") }
  val submissionKey = remember { UUID.randomUUID().toString() }

  val subtotal = cart.sumOf { it.lineTotal }
  val discount = viewModel.customerDiscountAmount.coerceIn(0.0, subtotal)
  val taxable = (subtotal - discount).coerceAtLeast(0.0)
  val taxAmount = round(taxable * (settings.taxRatePercent / 100.0) * 100.0) / 100.0
  val serviceCharge = round(taxable * (settings.serviceChargePercent / 100.0) * 100.0) / 100.0
  val grandTotal = round((taxable + taxAmount + serviceCharge) * 100.0) / 100.0

  val paymentMethods = remember(settings.onlinePaymentEnabled, settings.paymentGatewayName) {
    buildList {
      add("Pay at Table")
      add("Pay at Counter")
      if (settings.onlinePaymentEnabled) {
        add("Online Payment")
      }
    }
  }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("Checkout", fontWeight = FontWeight.Bold) },
        navigationIcon = {
          IconButton(onClick = { viewModel.openCustomerSubView(CustomerSubScreen.Cart) }) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Cart")
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White)
      )
    },
    containerColor = CustomerPageBg
  ) { padding ->
    LazyColumn(
      modifier = Modifier.padding(padding).fillMaxSize().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      item {
        Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = ElvoraCharcoal)) {
          Row(modifier = Modifier.padding(16.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
              Text(restaurant?.restaurantName ?: "ELVORA", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
              Text("Order without registration • Guest checkout", color = Color.LightGray, fontSize = 12.sp)
            }
            Surface(shape = RoundedCornerShape(10.dp), color = ElvoraPrimary) {
              Text(
                qrCode?.let { if (it.qrType == "TABLE") it.tableNumber else it.tableLabel } ?: "T-01",
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp
              )
            }
          }
        }
      }

      item {
        Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Guest Details (Optional)", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            OutlinedTextField(
              value = customerName,
              onValueChange = { customerName = it },
              label = { Text("Your Name (Optional)") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
              value = customerPhone,
              onValueChange = { customerPhone = it },
              label = { Text("Phone Number (Optional)") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
              value = orderNotes,
              onValueChange = { orderNotes = it },
              label = { Text("Kitchen / Serving Instructions") },
              modifier = Modifier.fillMaxWidth()
            )
          }
        }
      }

      item {
        Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Payment Method", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            paymentMethods.forEach { pm ->
              val selected = selectedPayment == pm
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(10.dp))
                  .border(1.dp, if (selected) ElvoraPrimary else ElvoraBorderColor, RoundedCornerShape(10.dp))
                  .background(if (selected) ElvoraPrimary.copy(alpha = 0.06f) else Color.White)
                  .clickable { selectedPayment = pm }
                  .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
              ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  RadioButton(selected = selected, onClick = { selectedPayment = pm })
                  Column {
                    Text(pm, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    if (pm == "Online Payment") {
                      Text("Instant pay via ${settings.paymentGatewayName}", fontSize = 11.sp, color = ElvoraGreen)
                    }
                  }
                }
                Icon(
                  when (pm) {
                    "Pay at Table" -> Icons.Default.TableBar
                    "Pay at Counter" -> Icons.Default.PointOfSale
                    else -> Icons.Default.QrCode2
                  },
                  contentDescription = null,
                  tint = if (selected) ElvoraPrimary else ElvoraGrayText
                )
              }
            }
          }
        }
      }

      item {
        Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Ordered Items (${cart.size})", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            cart.forEach { line ->
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(line.summaryText(), fontSize = 13.sp, modifier = Modifier.weight(1f))
                Text("$curr ${String.format("%,.0f", line.lineTotal)}", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
              }
            }
          }
        }
      }

      item {
        BillBreakdownCard(curr, subtotal, taxAmount, settings.taxRatePercent, serviceCharge, settings.serviceChargePercent, discount, grandTotal)
      }

      viewModel.customerOrderError?.let { err ->
        item {
          Card(shape = RoundedCornerShape(10.dp), colors = CardDefaults.cardColors(containerColor = ElvoraPrimary.copy(alpha = 0.12f))) {
            Text(err, color = ElvoraPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.padding(12.dp))
          }
        }
      }

      item {
        Button(
          onClick = {
            viewModel.placeCustomerOrder(
              customerName = customerName,
              customerPhone = customerPhone,
              specialInstructions = orderNotes,
              paymentMethod = selectedPayment,
              submissionKey = submissionKey
            )
          },
          enabled = !viewModel.isPlacingCustomerOrder && cart.isNotEmpty(),
          colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().height(54.dp).testTag("place_customer_order_btn")
        ) {
          if (viewModel.isPlacingCustomerOrder) {
            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
          } else {
            Text("Place Order • $curr ${String.format("%,.2f", grandTotal)}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
          }
        }
      }
    }
  }
}

@Composable
fun CustomerOrderConfirmationScreen(viewModel: ElvoraViewModel) {
  val order = viewModel.lastPlacedCustomerOrder
  val restaurant = viewModel.customerRestaurant
  val allItems by viewModel.allCustomerOrderItems.collectAsState()
  val orderItems = remember(allItems, order?.id) {
    if (order == null) emptyList() else allItems.filter { it.customerOrderId == order.id }
  }
  val curr = if (restaurant?.currency?.contains("USD", ignoreCase = true) == true) "$" else "Rs."

  Box(
    modifier = Modifier.fillMaxSize().background(CustomerPageBg).statusBarsPadding().navigationBarsPadding().padding(24.dp),
    contentAlignment = Alignment.Center
  ) {
    Card(
      shape = RoundedCornerShape(22.dp),
      colors = CardDefaults.cardColors(containerColor = Color.White),
      elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
      modifier = Modifier.fillMaxWidth().widthIn(max = 520.dp)
    ) {
      Column(
        modifier = Modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
      ) {
        Box(
          modifier = Modifier.size(76.dp).clip(CircleShape).background(ElvoraGreen.copy(alpha = 0.14f)),
          contentAlignment = Alignment.Center
        ) {
          Icon(Icons.Default.CheckCircle, contentDescription = "Success", tint = ElvoraGreen, modifier = Modifier.size(48.dp))
        }
        Text(
          "Your order has been placed successfully!",
          fontWeight = FontWeight.Bold,
          fontSize = 20.sp,
          textAlign = TextAlign.Center,
          color = ElvoraCharcoal
        )
        Text(
          "We've sent your order directly to the kitchen and cashier.",
          fontSize = 13.sp,
          color = ElvoraGrayText,
          textAlign = TextAlign.Center
        )

        if (order != null) {
          Surface(shape = RoundedCornerShape(14.dp), color = CustomerPageBg, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Order Number", color = ElvoraGrayText, fontSize = 13.sp)
                Text(order.orderNumber, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = ElvoraPrimary)
              }
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Table Number", color = ElvoraGrayText, fontSize = 13.sp)
                Text(order.tableNumber, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = ElvoraCharcoal)
              }
              if (orderItems.isNotEmpty()) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                Text("Ordered Food (${orderItems.sumOf { it.quantity }})", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = ElvoraCharcoal)
                orderItems.forEach { item ->
                  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${item.quantity}x ${item.itemName}", fontSize = 13.sp, color = ElvoraCharcoal, modifier = Modifier.weight(1f))
                    Text("$curr ${String.format("%,.0f", item.lineTotal)}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = ElvoraGrayText)
                  }
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
              }
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Payment", color = ElvoraGrayText, fontSize = 13.sp)
                Text("${order.paymentMethod} (${order.paymentStatus})", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
              }
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Total", color = ElvoraGrayText, fontSize = 13.sp)
                Text("$curr ${String.format("%,.2f", order.grandTotal)}", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = ElvoraPrimary)
              }
            }
          }

          Button(
            onClick = { viewModel.trackCustomerOrder(order.id) },
            colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("track_live_order_btn")
          ) {
            Icon(Icons.Default.TrackChanges, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Track Live Order Status", color = Color.White, fontWeight = FontWeight.Bold)
          }

          var feedbackRating by remember { mutableStateOf(5) }
          var feedbackComment by remember { mutableStateOf("") }
          var feedbackSubmitted by remember { mutableStateOf(false) }

          Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = CustomerPageBg),
            modifier = Modifier.fillMaxWidth()
          ) {
            Column(
              modifier = Modifier.padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
              horizontalAlignment = Alignment.CenterHorizontally
            ) {
              Text("Rate Your Dining Experience", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = ElvoraCharcoal)
              if (feedbackSubmitted) {
                Text("⭐ Thank you for your feedback!", color = ElvoraGreen, fontWeight = FontWeight.Bold, fontSize = 12.sp)
              } else {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                  for (i in 1..5) {
                    IconButton(onClick = { feedbackRating = i }, modifier = Modifier.size(32.dp)) {
                      Icon(
                        if (i <= feedbackRating) Icons.Default.Star else Icons.Default.StarBorder,
                        contentDescription = "$i Stars",
                        tint = ElvoraGold
                      )
                    }
                  }
                }
                OutlinedTextField(
                  value = feedbackComment,
                  onValueChange = { feedbackComment = it },
                  placeholder = { Text("How was the food and service? (optional)") },
                  modifier = Modifier.fillMaxWidth(),
                  shape = RoundedCornerShape(10.dp),
                  textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp)
                )
                Button(
                  onClick = {
                    feedbackSubmitted = true
                    viewModel.showMessage("Thank you for your rating & feedback!")
                  },
                  colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
                  shape = RoundedCornerShape(10.dp),
                  modifier = Modifier.fillMaxWidth().height(40.dp)
                ) {
                  Text("Submit Feedback", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
              }
            }
          }
        }

        OutlinedButton(
          onClick = { viewModel.startOrderMore() },
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().height(48.dp)
        ) {
          Icon(Icons.Default.AddShoppingCart, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Order More Food", fontWeight = FontWeight.Bold, color = ElvoraCharcoal)
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerOrderTrackingScreen(viewModel: ElvoraViewModel) {
  val trackedOrder by viewModel.customerTrackedOrder.collectAsState()
  val history by viewModel.customerTrackedOrderHistory.collectAsState()
  val sessionOrders by viewModel.customerSessionOrders.collectAsState()
  val allOrderItems by viewModel.allCustomerOrderItems.collectAsState()
  val restaurant = viewModel.customerRestaurant
  val settings = viewModel.customerQrSettings ?: DemoDataProvider.demoQrSettings()
  val curr = if (restaurant?.currency?.contains("USD", ignoreCase = true) == true) "$" else "Rs."

  val timeFormat = remember { SimpleDateFormat("hh:mm a", Locale.getDefault()) }

  val steps = listOf(
    "Order Placed",
    "Order Accepted",
    "Preparing",
    "Ready",
    "Served",
    "Completed"
  )

  Scaffold(
    topBar = {
      TopAppBar(
        title = {
          Column {
            Text("Live Order Tracking", fontWeight = FontWeight.Bold)
            Text("${restaurant?.restaurantName ?: "ELVORA"} • Real-time updates", fontSize = 11.sp, color = ElvoraGreen)
          }
        },
        navigationIcon = {
          IconButton(onClick = { viewModel.openCustomerSubView(CustomerSubScreen.Menu) }) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Menu")
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White)
      )
    },
    containerColor = CustomerPageBg
  ) { padding ->
    LazyColumn(
      modifier = Modifier.padding(padding).fillMaxSize().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      if (sessionOrders.size > 1) {
        item {
          Text("Your Table Orders (${sessionOrders.size})", fontWeight = FontWeight.Bold, fontSize = 14.sp)
          Spacer(modifier = Modifier.height(6.dp))
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            sessionOrders.forEach { ord ->
              FilterChip(
                selected = trackedOrder?.id == ord.id,
                onClick = { viewModel.trackCustomerOrder(ord.id) },
                label = { Text("${ord.orderNumber} (${ord.status})", fontSize = 11.sp) }
              )
            }
          }
        }
      }

      val order = trackedOrder ?: sessionOrders.firstOrNull()
      if (order == null) {
        item {
          Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
            Text("No active order selected.", modifier = Modifier.padding(20.dp), color = ElvoraGrayText)
          }
        }
      } else {
        val trackedItems = allOrderItems.filter { it.customerOrderId == order.id }
        item {
          Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = ElvoraCharcoal)) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(order.orderNumber, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Surface(shape = RoundedCornerShape(8.dp), color = if (order.status == "Cancelled") ElvoraPrimary else ElvoraGreen) {
                  Text(order.status, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
              }
              Text("Table ${order.tableNumber} • ${order.paymentMethod} • $curr ${String.format("%,.2f", order.grandTotal)}", color = Color.LightGray, fontSize = 13.sp)
              if (trackedItems.isNotEmpty()) {
                Text(
                  "Food: ${trackedItems.joinToString(", ") { "${it.quantity}x ${it.itemName}" }}",
                  color = Color(0xFFF3EFE6),
                  fontSize = 12.sp,
                  fontWeight = FontWeight.Medium
                )
              }
            }
          }
        }

        if (order.status == "Cancelled") {
          item {
            Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = ElvoraPrimary.copy(alpha = 0.12f))) {
              Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Default.Cancel, contentDescription = null, tint = ElvoraPrimary)
                Text("This order was cancelled. Please speak with our staff if you need assistance.", color = ElvoraPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
              }
            }
          }
        } else {
          item {
            val activeIdx = steps.indexOf(order.status).coerceAtLeast(0)
            Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
              Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Order Progress", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                steps.forEachIndexed { index, stepName ->
                  val done = index <= activeIdx
                  val current = index == activeIdx
                  val histEntry = history.lastOrNull { it.status == stepName }

                  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                      modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(if (done) ElvoraGreen else Color.LightGray.copy(alpha = 0.35f)),
                      contentAlignment = Alignment.Center
                    ) {
                      if (done) {
                        Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                      } else {
                        Text("${index + 1}", fontSize = 11.sp, color = ElvoraGrayText, fontWeight = FontWeight.Bold)
                      }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        stepName,
                        fontWeight = if (current) FontWeight.Bold else FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = if (done) ElvoraCharcoal else ElvoraGrayText
                      )
                      if (histEntry != null) {
                        Text(
                          "${histEntry.note} • ${timeFormat.format(Date(histEntry.timestamp))}",
                          fontSize = 11.sp,
                          color = ElvoraGrayText
                        )
                      }
                    }
                    if (current) {
                      Surface(shape = RoundedCornerShape(6.dp), color = ElvoraPrimary.copy(alpha = 0.12f)) {
                        Text("LIVE", modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = ElvoraPrimary)
                      }
                    }
                  }
                }
              }
            }
          }
        }
      }

      if (settings.allowAdditionalOrders) {
        item {
          Button(
            onClick = { viewModel.startOrderMore() },
            colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("order_more_food_btn")
          ) {
            Icon(Icons.Default.AddShoppingCart, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("+ Order More Food for This Table", color = Color.White, fontWeight = FontWeight.Bold)
          }
        }
      }
    }
  }
}

@Composable
private fun BillBreakdownCard(
  curr: String,
  subtotal: Double,
  taxAmount: Double,
  taxPercent: Double,
  serviceCharge: Double,
  servicePercent: Double,
  discount: Double,
  grandTotal: Double
) {
  Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Text("Bill Summary", fontWeight = FontWeight.Bold, fontSize = 15.sp)
      BillRow("Item Subtotal", "$curr ${String.format("%,.2f", subtotal)}")
      BillRow("Tax (${taxPercent.toString().removeSuffix(".0")}%)", "$curr ${String.format("%,.2f", taxAmount)}")
      BillRow("Service Charge (${servicePercent.toString().removeSuffix(".0")}%)", "$curr ${String.format("%,.2f", serviceCharge)}")
      if (discount > 0) {
        BillRow("Discount", "-$curr ${String.format("%,.2f", discount)}", ElvoraGreen)
      }
      HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("Grand Total", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = ElvoraCharcoal)
        Text("$curr ${String.format("%,.2f", grandTotal)}", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = ElvoraPrimary)
      }
    }
  }
}

@Composable
private fun BillRow(label: String, value: String, valueColor: Color = ElvoraCharcoal) {
  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
    Text(label, fontSize = 13.sp, color = ElvoraGrayText)
    Text(value, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = valueColor)
  }
}
