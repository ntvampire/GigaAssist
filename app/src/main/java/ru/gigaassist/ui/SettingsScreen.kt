package ru.gigaassist.ui

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import ru.gigaassist.data.Repository

@Composable
fun SettingsScreen(repository: Repository) {
    val context = LocalContext.current
    var apiKey by remember { mutableStateOf(repository.getApiKey() ?: "") }
    var isChecking by remember { mutableStateOf(false) }
    var tokenStatus by remember { mutableStateOf<String?>(null) }
    var showBatteryDialog by remember { mutableStateOf(false) }

    val requestPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        // Результат запроса разрешения на игнорирование оптимизации батареи
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Настройки GigaAssist") }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Раздел ключа cloud.ru
            Text("Ключ cloud.ru", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(
                value = apiKey,
                onValueChange = { apiKey = it },
                label = { Text("Введите API-ключ") },
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(onClick = {
                    isChecking = true
                    tokenStatus = "Проверка..."
                    // TODO: Вызов OAuth-обмена
                    isChecking = false
                    tokenStatus = "Токен получен (заглушка)"
                }, enabled = !isChecking) {
                    Text("Проверить")
                }
                Button(onClick = {
                    repository.clearCredentials()
                    apiKey = ""
                    tokenStatus = "Ключ сброшен"
                }) {
                    Text("Сбросить ключ")
                }
            }
            if (tokenStatus != null) {
                Text(text = tokenStatus ?: "", color = if (tokenStatus?.contains("ошибка") == true) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
            }

            Divider(modifier = Modifier.padding(vertical = 8.dp))

            // Раздел голосового ввода
            Text("Голосовой ввод", style = MaterialTheme.typography.titleMedium)
            var voiceMode by remember { mutableStateOf(0) } // 0 - System, 1 - On-device
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = voiceMode == 0, onClick = { voiceMode = 0 })
                Text("Системный распознаватель")
                Spacer(Modifier.width(16.dp))
                RadioButton(selected = voiceMode == 1, onClick = { voiceMode = 1 })
                Text("On-device STT")
            }

            Divider(modifier = Modifier.padding(vertical = 8.dp))

            // Озвучка в чате
            var ttsInChat by remember { mutableStateOf(false) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = ttsInChat, onCheckedChange = { ttsInChat = it })
                Text("Озвучка ответов в чате")
            }

            Divider(modifier = Modifier.padding(vertical = 8.dp))

            // Системные действия
            Button(onClick = {
                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                intent.data = android.net.Uri.fromParts("package", context.packageName, null)
                context.startActivity(intent)
            }) {
                Text("Выбрать GigaAssist помощником")
            }

            Button(onClick = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                    intent.data = android.net.Uri.parse("package:${context.packageName}")
                    requestPermissionLauncher.launch(intent)
                } else {
                    val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                    context.startActivity(intent)
                }
            }) {
                Text("Выключить оптимизацию батареи")
            }

            Spacer(modifier = Modifier.weight(1f))

            Text("Версия 1.0", style = MaterialTheme.typography.bodySmall)
        }
    }
}