package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*
import com.example.ui.viewmodel.ElvoraViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShiftClosingScreen(viewModel: ElvoraViewModel) {
  val shiftClosings by viewModel.shiftClosings.collectAsState()
  val orders by viewModel.orders.collectAsState()
  val transactions by viewModel.transactions.collectAsState()

  val curr = viewModel.currencySymbol
  val liveCashSales = orders.filter { it.status != "Cancelled" && it.paymentMethod.contains("Cash", ignoreCase = true) }.sumOf { it.totalAmount }
  val liveDigitalSales = orders.filter { it.status != "Cancelled" && !it.paymentMethod.contains("Cash", ignoreCase = true) }.sumOf { it.totalAmount }
  val liveCashExpenses = transactions.filter { (it.type == "Expense" || it.type == "Purchase") && it.paymentMethod.contains("Cash", ignoreCase = true) }.sumOf { it.amount }

  var openingCashInput by remember { mutableStateOf("5000") }
  var cashSalesInput by remember { mutableStateOf(liveCashSales.toInt().toString()) }
  var digitalSalesInput by remember { mutableStateOf(liveDigitalSales.toInt().toString()) }
  var expensesInput by remember { mutableStateOf(liveCashExpenses.toInt().toString()) }
  var actualCashInput by remember { mutableStateOf((5000 + liveCashSales - liveCashExpenses).toInt().toString()) }
  var staffName by remember { mutableStateOf(viewModel.currentUserName) }

  val opening = openingCashInput.toDoubleOrNull() ?: 0.0
  val cashSales = cashSalesInput.toDoubleOrNull() ?: 0.0
  val digitalSales = digitalSalesInput.toDoubleOrNull() ?: 0.0
  val expenses = expensesInput.toDoubleOrNull() ?: 0.0
  val actualCash = actualCashInput.toDoubleOrNull() ?: 0.0

  val expectedCash = opening + cashSales - expenses
  val cashDifference = actualCash - expectedCash

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("Staff Shift Handover & Closing", fontWeight = FontWeight.Bold) },
        navigationIcon = {
          IconButton(onClick = { viewModel.navigateBack() }) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
      )
    },
    containerColor = MaterialTheme.colorScheme.background
  ) { padding ->
    LazyColumn(modifier = Modifier.padding(padding).fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
      item {
        Card(
          shape = RoundedCornerShape(12.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
              Text("New Shift Closing Entry", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = ElvoraPrimary)
              TextButton(onClick = {
                cashSalesInput = String.format("%.0f", liveCashSales)
                digitalSalesInput = String.format("%.0f", liveDigitalSales)
                expensesInput = String.format("%.0f", liveCashExpenses)
                viewModel.showMessage("Synced live POS cash & digital totals.")
              }) {
                Text("Sync POS", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = ElvoraBlue)
              }
            }

            OutlinedTextField(value = staffName, onValueChange = { staffName = it }, label = { Text("Staff / Cashier Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
              OutlinedTextField(value = openingCashInput, onValueChange = { openingCashInput = it }, label = { Text("Opening Cash ($curr)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
              OutlinedTextField(value = cashSalesInput, onValueChange = { cashSalesInput = it }, label = { Text("Cash Sales ($curr)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
              OutlinedTextField(value = digitalSalesInput, onValueChange = { digitalSalesInput = it }, label = { Text("Digital Sales ($curr)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
              OutlinedTextField(value = expensesInput, onValueChange = { expensesInput = it }, label = { Text("Cash Expenses ($curr)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
            }

            OutlinedTextField(value = actualCashInput, onValueChange = { actualCashInput = it }, label = { Text("Actual Cash Counted ($curr)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())

            HorizontalDivider()

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
              ShiftSummaryRow("Expected Closing Cash:", "$curr ${String.format("%,.2f", expectedCash)}")
              ShiftSummaryRow("Actual Cash Counted:", "$curr ${String.format("%,.2f", actualCash)}")
              ShiftSummaryRow(
                "Cash Drawer Difference:",
                "$curr ${String.format("%,.2f", cashDifference)}",
                textColor = if (cashDifference == 0.0) ElvoraGreen else ElvoraPrimary
              )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Button(
              onClick = {
                if (staffName.isNotBlank()) {
                  viewModel.submitShiftClosing(opening, cashSales, digitalSales, expenses, actualCash, staffName.trim())
                }
              },
              modifier = Modifier.fillMaxWidth().height(48.dp),
              colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
              shape = RoundedCornerShape(10.dp),
              enabled = staffName.isNotBlank()
            ) {
              Icon(Icons.Default.Check, contentDescription = null, tint = Color.White)
              Spacer(modifier = Modifier.width(8.dp))
              Text("Submit Shift Closing Report", fontWeight = FontWeight.Bold, color = Color.White)
            }
          }
        }
      }

      item {
        Text("Previous Shift History (${shiftClosings.size})", fontWeight = FontWeight.Bold, fontSize = 16.sp)
      }

      items(shiftClosings) { shift ->
        Card(
          shape = RoundedCornerShape(12.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
              Text(shift.staffName, fontWeight = FontWeight.Bold, fontSize = 15.sp)
              Surface(
                shape = RoundedCornerShape(4.dp),
                color = if (shift.status == "Approved") ElvoraGreen.copy(alpha = 0.15f) else ElvoraYellow.copy(alpha = 0.2f)
              ) {
                Text(
                  shift.status,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                  fontSize = 10.sp,
                  fontWeight = FontWeight.Bold,
                  color = if (shift.status == "Approved") ElvoraGreen else ElvoraYellow
                )
              }
            }
            Text("Opening: $curr ${shift.openingCash} | Cash Sales: $curr ${shift.cashSales} | Digital: $curr ${shift.digitalSales}", fontSize = 12.sp, color = ElvoraGrayText)
            Text("Expected: $curr ${shift.expectedCash} | Actual: $curr ${shift.actualCash} | Diff: $curr ${shift.cashDifference}", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            if (shift.status != "Approved") {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                OutlinedButton(
                  onClick = { viewModel.approveShiftClosing(shift) },
                  modifier = Modifier.height(32.dp),
                  contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                ) {
                  Text("Manager Approve", fontSize = 11.sp, color = ElvoraGreen, fontWeight = FontWeight.Bold)
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
fun ShiftSummaryRow(label: String, value: String, textColor: Color = MaterialTheme.colorScheme.onSurface) {
  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
    Text(label, fontSize = 14.sp, color = ElvoraGrayText)
    Text(value, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = textColor)
  }
}
