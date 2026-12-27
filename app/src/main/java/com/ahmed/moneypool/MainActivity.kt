package com.ahmed.moneypool

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

class MainActivity : ComponentActivity() {
    private val api = PoolApi()
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MoneyPoolApp(api) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoneyPoolApp(api: PoolApi) {
    var screen by remember { mutableStateOf("welcome") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var groupCode by remember { mutableStateOf("") }
    var memberName by remember { mutableStateOf("") }
    var groupName by remember { mutableStateOf("My Money Pool") }
    var contribution by remember { mutableStateOf("500") }
    var groupId by remember { mutableStateOf("") }
    var groupTitle by remember { mutableStateOf("") }
    var memberRows by remember { mutableStateOf(JSONArray()) }
    var cycleRows by remember { mutableStateOf(JSONArray()) }
    var detail by remember { mutableStateOf(JSONObject()) }
    val scope = rememberCoroutineScope()

    fun runTask(action: suspend () -> Unit) {
        scope.launch {
            busy = true; message = ""
            try { action() } catch (e: Exception) { message = e.message ?: "Something went wrong" }
            busy = false
        }
    }
    fun loadGroup(id: String) {
        runTask {
            val d = withContext(Dispatchers.IO) { api.groupDetails(id) }
            val m = withContext(Dispatchers.IO) { api.members(id) }
            val c = withContext(Dispatchers.IO) { api.cycles(id) }
            groupId = id; detail = d; memberRows = m; cycleRows = c
            groupTitle = d.optString("group_name", "Money Pool")
            screen = "dashboard"
        }
    }

    MaterialTheme(colorScheme = lightColorScheme(primary = androidx.compose.ui.graphics.Color(0xFF365D50), secondary = androidx.compose.ui.graphics.Color(0xFFB66B43), background = androidx.compose.ui.graphics.Color(0xFFF7F7F2))) {
        Scaffold(topBar = {
            TopAppBar(title = { Text("Money Pool", fontWeight = FontWeight.Bold) }, navigationIcon = { Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, modifier = Modifier.padding(start = 16.dp)) })
        }) { padding ->
            Column(Modifier.fillMaxSize().padding(padding).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                if (message.isNotBlank()) Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) { Text(message, Modifier.padding(12.dp), color = MaterialTheme.colorScheme.onErrorContainer) }
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                when (screen) {
                    "welcome" -> {
                        Spacer(Modifier.height(24.dp))
                        Text("Save together. Take turns.", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                        Text("A simple monthly money pool for exactly five members.")
                        Button(onClick = { screen = "member" }, modifier = Modifier.fillMaxWidth()) { Text("Join with group code") }
                        OutlinedButton(onClick = { screen = "admin" }, modifier = Modifier.fillMaxWidth()) { Text("Administrator login") }
                    }
                    "member" -> {
                        Text("Join your group", style = MaterialTheme.typography.headlineSmall)
                        OutlinedTextField(memberName, { memberName = it }, label = { Text("Your name") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(groupCode, { groupCode = it }, label = { Text("Shared group code") }, modifier = Modifier.fillMaxWidth())
                        Button(enabled = !busy && memberName.isNotBlank() && groupCode.isNotBlank(), onClick = {
                            runTask {
                                withContext(Dispatchers.IO) { api.memberSignIn(); api.redeemCode(groupCode, memberName) }
                                val groups = withContext(Dispatchers.IO) { api.myGroups() }
                                if (groups.length() == 0) throw Exception("This code did not add you to a group")
                                loadGroup(groups.getJSONObject(0).getString("group_id"))
                            }
                        }, modifier = Modifier.fillMaxWidth()) { Text("Join group") }
                        TextButton(onClick = { screen = "welcome" }) { Text("Back") }
                    }
                    "admin" -> {
                        Text("Administrator", style = MaterialTheme.typography.headlineSmall)
                        OutlinedTextField(email, { email = it }, label = { Text("Admin email") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(password, { password = it }, label = { Text("Password") }, modifier = Modifier.fillMaxWidth(), visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation())
                        Button(enabled = !busy && email.isNotBlank() && password.isNotBlank(), onClick = {
                            runTask {
                                withContext(Dispatchers.IO) { api.adminLogin(email, password) }
                                screen = "adminHome"
                            }
                        }, modifier = Modifier.fillMaxWidth()) { Text("Sign in") }
                        TextButton(onClick = { screen = "welcome" }) { Text("Back") }
                    }
                    "adminHome" -> {
                        Text("Administrator dashboard", style = MaterialTheme.typography.headlineSmall)
                        Text("Create a group for five members or open an existing group.")
                        OutlinedTextField(groupName, { groupName = it }, label = { Text("Group name") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(contribution, { contribution = it.filter(Char::isDigit) }, label = { Text("Monthly contribution (EGP)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                        Button(enabled = !busy && contribution.toIntOrNull() != null, onClick = {
                            runTask {
                                val created = withContext(Dispatchers.IO) { api.createGroup(groupName, contribution.toInt()) }
                                groupCode = created.optString("group_code")
                                groupId = created.getString("group_id")
                                groupTitle = groupName
                                screen = "created"
                            }
                        }, modifier = Modifier.fillMaxWidth()) { Text("Create five-member group") }
                        Button(onClick = {
                            runTask {
                                val groups = withContext(Dispatchers.IO) { api.adminGroups() }
                                if (groups.length() == 0) message = "No groups yet. Create your first group above."
                                else loadGroup(groups.getJSONObject(0).getString("id"))
                            }
                        }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.outlinedButtonColors()) { Text("Open latest group") }
                        TextButton(onClick = { api.logout(); screen = "welcome" }) { Text("Sign out") }
                    }
                    "created" -> {
                        Text("Group created", style = MaterialTheme.typography.headlineSmall)
                        Text("Share this code with all five members. Keep it private to your group.")
                        Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) { Text(groupCode, Modifier.padding(20.dp), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold) }
                        Button(onClick = { loadGroup(groupId) }, modifier = Modifier.fillMaxWidth()) { Text("Open group dashboard") }
                        TextButton(onClick = { screen = "adminHome" }) { Text("Back to admin dashboard") }
                    }
                    "dashboard" -> {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.weight(1f)) { Text(groupTitle, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold); Text("Five members · ${detail.optInt("contribution_amount")} ${detail.optString("currency", "EGP")} each") }
                            IconButton(onClick = { loadGroup(groupId) }) { Icon(Icons.Default.Refresh, contentDescription = "Refresh") }
                        }
                        val cycle = if (cycleRows.length() > 0) cycleRows.optJSONObject(0) else null
                        val recipientNo = cycle?.optInt("recipient_member_no", 1) ?: 1
                        val cycleStatus = cycle?.optString("status", "collecting") ?: "collecting"
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Current cycle", style = MaterialTheme.typography.titleMedium)
                                Text("Recipient: Member $recipientNo", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                Text("Status: ${cycleStatus.replaceFirstChar { it.uppercase() }}")
                                Text("Pool total: ${detail.optInt("contribution_amount") * 5} ${detail.optString("currency", "EGP")}")
                            }
                        }
                        Text("Payment status", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items((0 until memberRows.length()).map { memberRows.getJSONObject(it) }) { member ->
                                val paid = member.optBoolean("is_paid")
                                Card(Modifier.fillMaxWidth()) {
                                    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text("${member.optInt("member_no")}. ${member.optString("member_name")}", fontWeight = FontWeight.SemiBold)
                                            Text(if (paid) "Paid" else "Not paid", color = if (paid) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                                        }
                                        if (api.adminMode() && !paid) {
                                            Button(onClick = { runTask { withContext(Dispatchers.IO) { api.confirmPayment(groupId, member.optInt("member_no")) }; loadGroup(groupId) } }) { Text("Confirm") }
                                        } else if (paid) Icon(Icons.Default.CheckCircle, contentDescription = "Paid", tint = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                        if (api.adminMode()) {
                            Button(enabled = !busy && memberRows.length() == 5 && (0 until memberRows.length()).all { memberRows.getJSONObject(it).optBoolean("is_paid") } && cycleStatus == "collecting", onClick = {
                                runTask { withContext(Dispatchers.IO) { api.completePayout(groupId) }; loadGroup(groupId) }
                            }, modifier = Modifier.fillMaxWidth()) { Text("Mark payout completed") }
                            Button(enabled = !busy && cycleStatus == "paid", onClick = { runTask { withContext(Dispatchers.IO) { api.startNextCycle(groupId) }; loadGroup(groupId) } }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.outlinedButtonColors()) { Text("Start next cycle") }
                        }
                        TextButton(onClick = { api.logout(); screen = "welcome" }) { Text("Sign out") }
                    }
                }
            }
        }
    }
}
