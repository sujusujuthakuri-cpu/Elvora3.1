package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.QuickExpenseDialog
import com.example.ui.components.QuickIncomeDialog
import com.example.ui.components.QuickPurchaseDialog
import com.example.ui.theme.*
import com.example.ui.viewmodel.ElvoraViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FinanceScreen(viewModel: ElvoraViewModel) {
  val transactions by viewModel.transactions.collectAsStateWithLifecycle()
  val orders by viewModel.orders.collectAsStateWithLifecycle()

  var selectedFilter by remember { mutableStateOf("All") }
  var showIncomeDialog by remember { mutableStateOf(false) }
  var showExpenseDialog by remember { mutableStateOf(false) }
  var showPurchaseDialog by remember { mutableStateOf(false) }

  val curr = viewModel.currencySymbol
  val totalSales = remember(orders) { orders.filter { it.status != "Cancelled" }.sumOf { it.totalAmount } }
  val otherIncome = remember(transactions) { transactions.filter { it.type == "Income" }.sumOf { it.amount } }
  val totalExpenses = remember(transactions) { transactions.filter { it.type == "Expense" || it.type == "Purchase" }.sumOf { it.amount } }
  val netProfit = remember(totalSales, otherIncome, totalExpenses) { (totalSales + otherIncome) - totalExpenses }

  val filteredTransactions = remember(transactions, selectedFilter) {
    if (selectedFilter == "All") transactions else transactions.filter { it.type == selectedFilter }
  }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("Finance & P&L", fontWeight = FontWeight.Bold) },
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
    LazyColumn(modifier = Modifier.padding(padding).fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
      item {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
          FinanceSummaryCard(modifier = Modifier.weight(1f), title = "Sales & Income", amount = "$curr ${String.format("%,.0f", totalSales + otherIncome)}", color = ElvoraGreen)
          FinanceSummaryCard(modifier = Modifier.weight(1f), title = "Expenses & Stock", amount = "$curr ${String.format("%,.0f", totalExpenses)}", color = ElvoraPrimary)
        }
      }

      item {
        Card(
          shape = RoundedCornerShape(12.dp),
          colors = CardDefaults.cardColors(containerColor = ElvoraCharcoal)
        ) {
          Column(modifier = Modifier.padding(18.dp).fillMaxWidth()) {
            Text("Net Profit & P&L", color = Color.LightGray, fontSize = 13.sp)
            Spacer(modifier = Modifier.height(4.dp))
            Text("$curr ${String.format("%,.2f", netProfit)}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 24.sp)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              if (netProfit >= 0) "Positive operating cashflow" else "Operating deficit — review expenses",
              color = if (netProfit >= 0) ElvoraGreen else ElvoraPrimary,
              fontSize = 12.sp,
              fontWeight = FontWeight.SemiBold
            )
          }
        }
      }

      // Quick Entry Actions
      item {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Button(
            onClick = { showIncomeDialog = true },
            modifier = Modifier.weight(1f),
            colors = ButtonDefaults.buttonColors(containerColor = ElvoraGreen),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
            shape = RoundedCornerShape(8.dp)
          ) {
            Text("+ Income", fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.Bold)
          }
          Button(
            onClick = { showExpenseDialog = true },
            modifier = Modifier.weight(1f),
            colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
            shape = RoundedCornerShape(8.dp)
          ) {
            Text("+ Expense", fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.Bold)
          }
          Button(
            onClick = { showPurchaseDialog = true },
            modifier = Modifier.weight(1f),
            colors = ButtonDefaults.buttonColors(containerColor = ElvoraBlue),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
            shape = RoundedCornerShape(8.dp)
          ) {
            Text("+ Purchase", fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.Bold)
          }
        }
      }

      item {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(listOf("All", "Sale", "Income", "Expense", "Purchase"), key = { it }) { f ->
            FilterChip(selected = selectedFilter == f, onClick = { selectedFilter = f }, label = { Text(f, fontSize = 12.sp) })
          }
        }
      }

      item {
        Text("Transactions (${filteredTransactions.size})", fontWeight = FontWeight.Bold, fontSize = 16.sp)
      }

      if (filteredTransactions.isEmpty()) {
        item {
          Text("No transactions recorded for this filter.", color = ElvoraGrayText, fontSize = 14.sp)
        }
      } else {
        items(filteredTransactions, key = { it.id }) { tx ->
          val isCredit = tx.type == "Sale" || tx.type == "Income"
          Card(
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
          ) {
            Row(
              modifier = Modifier.padding(14.dp).fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                  modifier = Modifier.size(40.dp).background(if (isCredit) ElvoraGreen.copy(alpha = 0.15f) else ElvoraPrimary.copy(alpha = 0.15f), RoundedCornerShape(10.dp)),
                  contentAlignment = Alignment.Center
                ) {
                  Icon(
                    if (isCredit) Icons.Default.ArrowDownward else Icons.Default.ArrowUpward,
                    contentDescription = tx.type,
                    tint = if (isCredit) ElvoraGreen else ElvoraPrimary
                  )
                }
                Column {
                  Text(tx.title, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                  Text("${tx.type} • ${tx.paymentMethod}", fontSize = 12.sp, color = ElvoraGrayText)
                }
              }
              Text(
                "${if (isCredit) "+" else "-"} $curr ${String.format("%,.2f", tx.amount)}",
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = if (isCredit) ElvoraGreen else ElvoraPrimary
              )
            }
          }
        }
      }
    }

    if (showIncomeDialog) {
      QuickIncomeDialog(curr, onDismiss = { showIncomeDialog = false }) { t, a, m, n ->
        viewModel.addIncome(t, a, m, n)
        showIncomeDialog = false
      }
    }
    if (showExpenseDialog) {
      QuickExpenseDialog(curr, onDismiss = { showExpenseDialog = false }) { c, a, m, d ->
        viewModel.addExpense(c, a, m, d)
        showExpenseDialog = false
      }
    }
    if (showPurchaseDialog) {
      QuickPurchaseDialog(curr, onDismiss = { showPurchaseDialog = false }) { s, i, q, p, u ->
        viewModel.addPurchase(s, i, q, p, u)
        showPurchaseDialog = false
      }
    }
  }
}

@Composable
fun FinanceSummaryCard(modifier: Modifier = Modifier, title: String, amount: String, color: Color) {
  Card(modifier = modifier, shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
    Column(modifier = Modifier.padding(16.dp)) {
      Text(title, fontSize = 13.sp, color = ElvoraGrayText)
      Spacer(modifier = Modifier.height(6.dp))
      Text(amount, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = color)
    }
  }
}
