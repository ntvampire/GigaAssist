package ru.gigaassist.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import ru.gigaassist.data.Repository
import ru.gigaassist.network.GigaChatClient
import ru.gigaassist.update.UpdateManager

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(repository: Repository) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val updateManager = remember { UpdateManager(context, "ntvampire", "GigaAssist") }
    val gigaChatClient = remember { GigaChatClient(context.applicationContext, repository) }

    // Поле всегда пустое при открытии: сохранённый ключ не показываем в интерфейсе.
    var apiKey by remember { mutableStateOf("") }
    var hasSavedKey by remember { mutableStateOf(!repository.getApiKey().isNullOrBlank()) }
    var isChecking by remember { mutableStateOf(false) }
    var tokenStatus by remember { mutableStateOf<String?>(null) }

    var updateStatus by remember { mutableStateOf<String?>(null) }
    var isUpdating by remember { mutableStateOf(false) }

    // Локальные настройки (v1: в памяти, не persisted — Persistent-хранилище только для ключа).
    var voiceMode by remember { mutableStateOf(0) } // 0 - системный, 1 - on-device STT
    var ttsInChat by remember { mutableStateOf(false) }

    // Первый запуск: показываем только ключ + статус (не пустая простыня). Остальное — после первого действия.
    var showAll by remember { mutableStateOf(hasSavedKey) }

    // Загрузка сохраненных настроек при первом входе
    LaunchedEffect(Unit) {
        voiceMode = repository.getVoiceMode()
        ttsInChat = repository.getTtsInChat()
    }

    // Сохранение настроек при изменении
    LaunchedEffect(voiceMode) {
        repository.saveVoiceMode(voiceMode)
    }
    LaunchedEffect(ttsInChat) {
        repository.saveTtsInChat(ttsInChat)
    }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("Настройки GigaAssist") })
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                // Стартовый вид: ключ + статус. Остальное — после первого показа (не пустая простыня).
                Text("Ключ cloud.ru", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = { Text(if (hasSavedKey) "API-ключ сохранён" else "Введите API-ключ") },
                    placeholder = {
                        if (hasSavedKey) Text("Ключ скрыт. Введите новый, чтобы заменить")
                    },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        val key = apiKey.trim()
                        if (key.isEmpty() && !hasSavedKey) {
                            tokenStatus = "Введите API-ключ"
                            return@Button
                        }
                        isChecking = true
                        tokenStatus = "Проверка ключа…"
                        if (key.isNotEmpty()) {
                            repository.saveApiKey(key)
                            hasSavedKey = true
                            apiKey = ""
                        }
                        scope.launch {
                            val candidate = key.ifEmpty { repository.getApiKey().orEmpty() }
                            val result = gigaChatClient.verifyApiKey(candidate)
                            tokenStatus = if (result.isSuccess) {
                                "Ключ проверен: API доступен"
                            } else {
                                "Ошибка проверки ключа: ${result.exceptionOrNull()?.message}"
                            }
                            isChecking = false
                            showAll = true
                        }
                    }, enabled = !isChecking) {
                        Text("Проверить")
                    }
                    Button(onClick = {
                        repository.clearCredentials()
                        apiKey = ""
                        hasSavedKey = false
                        tokenStatus = "Ключ сброшен"
                        showAll = false
                    }) {
                        Text("Сбросить ключ")
                    }
                }
                if (tokenStatus != null) {
                    Text(
                        text = tokenStatus ?: "",
                        color = if (tokenStatus?.contains("Ошибка", ignoreCase = true) == true) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                    )
                }

                // Выравнивание пунктов и чекбоксов единое: подпись в weight(1f), радио/чекбокс фиксированной ширины, всё по центру по вертикали — не «прыгает».
                if (showAll) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                    Text("Голосовой ввод", style = MaterialTheme.typography.titleMedium)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = voiceMode == 0, onClick = { voiceMode = 0 })
                        Text("Системный распознаватель", modifier = Modifier.weight(1f))
                        RadioButton(selected = voiceMode == 1, onClick = { voiceMode = 1 })
                        Text("On-device STT", modifier = Modifier.weight(1f))
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                    Text("Озвучка ответов", style = MaterialTheme.typography.titleMedium)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = ttsInChat, onCheckedChange = { ttsInChat = it })
                        Text("Озвучка ответов в чате", modifier = Modifier.weight(1f))
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                    // Обновления
                    Text("Обновления", style = MaterialTheme.typography.titleMedium)
                    Button(onClick = {
                        scope.launch {
                            isUpdating = true
                            updateStatus = "Проверка обновлений…"
                            val result = updateManager.checkForUpdate()
                            val release = result.getOrNull()
                            when {
                                result.isFailure -> {
                                    updateStatus = "Ошибка: ${result.exceptionOrNull()?.message}"
                                }
                                release == null -> {
                                    // Fallback: releases/latest может указывать на старый тег (индексация/403) —
                                    // смотрим список релизов, есть ли новее установленной. Не полагаемся на флаг latest.
                                    val newer = updateManager.findNewerReleaseFromList()
                                    if (newer != null) {
                                        updateStatus = "Найден ${newer.tagName} (${newer.apkName}), скачиваю…"
                                        val installResult = updateManager.downloadAndInstall(newer)
                                        updateStatus = installResult.fold(
                                            onSuccess = { "Запущена установка ${newer.tagName}" },
                                            onFailure = { it.message ?: "Не удалось скачать обновление" }
                                        )
                                    } else {
                                        updateStatus = "Установлена последняя версия (${updateManager.currentVersion})"
                                    }
                                }
                                else -> {
                                    updateStatus = "Найден ${release.tagName} (${release.apkName}), скачиваю…"
                                    val installResult = updateManager.downloadAndInstall(release)
                                    updateStatus = installResult.fold(
                                        onSuccess = { "Запущена установка ${release.tagName}" },
                                        onFailure = { it.message ?: "Не удалось скачать обновление" }
                                    )
                                }
                            }
                            isUpdating = false
                        }
                    }, enabled = !isUpdating) {
                        Text("Проверить обновления")
                    }
                    if (updateStatus != null) {
                        Text(
                            text = updateStatus ?: "",
                            color = if (updateStatus?.contains("Ошибка", ignoreCase = true) == true ||
                                updateStatus?.contains("не удалось", ignoreCase = true) == true ||
                                updateStatus?.contains("Разрешите", ignoreCase = true) == true
                            ) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                        )
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                    // Системные действия
                    Button(onClick = {
                        // Открываем системный экран «Приложения по умолчанию» -> Цифровой помощник
                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                        intent.data = Uri.fromParts("package", context.packageName, null)
                        context.startActivity(intent)
                    }) {
                        Text("Выбрать GigaAssist помощником")
                    }

                    Button(onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                            val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
                            if (powerManager.isIgnoringBatteryOptimizations(context.packageName)) {
                                Toast.makeText(context, "Оптимизация батареи уже отключена", Toast.LENGTH_SHORT).show()
                            } else {
                                try {
                                    val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                                    intent.data = Uri.parse("package:${context.packageName}")
                                    context.startActivity(intent)
                                } catch (e: Exception) {
                                    context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                                }
                            }
                        } else {
                            context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                        }
                    }) {
                        Text("Выключить оптимизацию батареи")
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text("Версия ${updateManager.currentVersion}", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}