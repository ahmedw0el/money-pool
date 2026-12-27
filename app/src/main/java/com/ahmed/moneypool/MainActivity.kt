package com.ahmed.moneypool

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private data class DemoMember(val number: Int, val name: String, val paid: Boolean)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MoneyPoolDemoApp() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MoneyPoolDemoApp() {
    var screen by remember { mutableStateOf("welcome") }
    var isAdmin by remember { mutableStateOf(false) }
    var signedInName by remember { mutableStateOf("") }
    var cycleNumber by remember { mutableIntStateOf(1) }
    var recipientNumber by remember { mutableIntStateOf(1) }
    var payoutCompleted by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf("") }
    val contribution = 500
    val members = remember {
        mutableStateListOf(
            DemoMember(1, "Ahmed", true),
            DemoMember(2, "Mona", true),
            DemoMember(3, "Omar", false),
            DemoMember(4, "Sara", false),
            DemoMember(5, "Youssef", false)
        )
    }

    fun enterAsAdmin() {
        isAdmin = true
        signedInName = "Administrator"
        notice = "Demo administrator access — no password or API required."
        screen = "dashboard"
    }
    fun enterAsMember(member: DemoMember) {
        isAdmin = false
        signedInName = member.name
        notice = "Demo member access — changes are stored only on this device."
        screen = "dashboard"
    }
    fun confirmPaid(number: Int) {
        val index = members.indexOfFirst { it.number == number }
        if (index >= 0) members[index] = members[index].copy(paid = true)
        notice = "${members.first { it.number == number }.name} marked as paid."
    }

    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Color(0xFF365D50), secondary = Color(0xFFB66B43),
            background = Color(0xFFF7F7F2), surface = Color(0xFFFFFFFF)
        )
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Money Pool", fontWeight = FontWeight.Bold) },
                    navigationIcon = {
                        Icon(Icons.Default.AccountBalanceWallet, contentDescription = null,
                            modifier = Modifier.padding(start = 16.dp))
                    },
                    actions = {
                        if (screen == "dashboard") {
                            IconButton(onClick = {
                                notice = "Demo data is local. Use Reset demo to restore the sample payments."
                            }) { Icon(Icons.Default.Refresh, contentDescription = "Refresh demo") }
                        }
                    }
                )
            }
        ) { padding ->
            Column(
                Modifier.fillMaxSize().padding(padding).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (notice.isNotBlank()) {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                        Text(notice, Modifier.padding(12.dp), color = MaterialTheme.colorScheme.onSecondaryContainer)
                    }
                }
                when (screen) {
                    "welcome" -> {
                        Spacer(Modifier.height(18.dp))
                        Text("Save together.\nTake turns.", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                        Text("Preview the five-member monthly money pool. No API, account, or internet connection is needed.")
                        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("DEMO MODE", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                Text("5 members  ·  500 EGP each  ·  2,500 EGP payout per cycle")
                                Text("Sample group code: DEMO2026")
                            }
                        }
                        Button(onClick = { screen = "chooseMember" }, modifier = Modifier.fillMaxWidth()) {
                            Text("Continue as any member")
                        }
                        OutlinedButton(onClick = { enterAsAdmin() }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Default.LockOpen, contentDescription = null)
                            Spacer(Modifier.width(8.dp)); Text("Enter as administrator (bypass)")
                        }
                        Text("Demo access only. It does not authenticate anyone or connect to a real group.", style = MaterialTheme.typography.bodySmall)
                    }
                    "chooseMember" -> {
                        Text("Choose a demo member", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text("Tap any name to open the app as that member.")
                        members.forEach { member ->
                            OutlinedButton(onClick = { enterAsMember(member) }, modifier = Modifier.fillMaxWidth()) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${member.number}. ${member.name}")
                                    Text(if (member.paid) "Paid" else "Not paid")
                                }
                            }
                        }
                        TextButton(onClick = { screen = "welcome" }) { Text("Back") }
                    }
                    "dashboard" -> {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Hi, $signedInName", style = MaterialTheme.typography.titleMedium)
                                Text("My Money Pool", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            }
                            Surface(color = if (isAdmin) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(50)) {
                                Text(if (isAdmin) "ADMIN" else "MEMBER", Modifier.padding(horizontal = 12.dp, vertical = 7.dp), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            }
                        }
                        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Cycle $cycleNumber", style = MaterialTheme.typography.titleMedium)
                                Text("Recipient: ${members.first { it.number == recipientNumber }.name}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                Text("Monthly contribution: $contribution EGP per member")
                                Text("Total payout: ${contribution * 5} EGP")
                                Text(if (payoutCompleted) "Payout completed" else "${members.count { it.paid }} of 5 payments confirmed")
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Payment status", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text("${members.count { it.paid }}/5 paid", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                        }
                        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(members, key = { it.number }) { member ->
                                Card(Modifier.fillMaxWidth()) {
                                    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text("${member.number}. ${member.name}", fontWeight = FontWeight.SemiBold)
                                            Text(if (member.paid) "Paid" else "Not paid", color = if (member.paid) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                                        }
                                        if (member.paid) {
                                            Icon(Icons.Default.CheckCircle, contentDescription = "Paid", tint = MaterialTheme.colorScheme.primary)
                                        } else if (isAdmin && !payoutCompleted) {
                                            Button(onClick = { confirmPaid(member.number) }) { Text("Mark paid") }
                                        } else if (!isAdmin && member.name == signedInName) {
                                            Text("Awaiting admin", style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                }
                            }
                        }
                        if (isAdmin) {
                            Button(
                                enabled = members.all { it.paid } && !payoutCompleted,
                                onClick = { payoutCompleted = true; notice = "Payout marked completed for this demo cycle." },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Mark payout completed") }
                            Button(
                                enabled = payoutCompleted,
                                onClick = {
                                    cycleNumber += 1
                                    recipientNumber = (recipientNumber % 5) + 1
                                    payoutCompleted = false
                                    for (i in members.indices) members[i] = members[i].copy(paid = false)
                                    notice = "Cycle $cycleNumber started. Recipient rotation moved to ${members.first { it.number == recipientNumber }.name}."
                                },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.outlinedButtonColors()
                            ) { Text("Start next cycle") }
                            OutlinedButton(
                                onClick = {
                                    cycleNumber = 1; recipientNumber = 1; payoutCompleted = false
                                    val sample = listOf(true, true, false, false, false)
                                    for (i in members.indices) members[i] = members[i].copy(paid = sample[i])
                                    notice = "Demo reset to the original sample data."
                                }, modifier = Modifier.fillMaxWidth()
                            ) { Text("Reset demo") }
                        }
                        TextButton(onClick = { screen = "welcome"; notice = "Choose another demo role." }, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("Switch demo user / sign out") }
                    }
                }
            }
        }
    }
}
