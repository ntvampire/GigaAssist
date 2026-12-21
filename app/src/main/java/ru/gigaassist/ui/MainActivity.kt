package ru.gigaassist.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import ru.gigaassist.data.Repository
import ru.gigaassist.ui.theme.GigaAssistTheme

class MainActivity : ComponentActivity() {
    private lateinit var repository: Repository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        repository = Repository(applicationContext)
        setContent {
            GigaAssistTheme {
                SettingsScreen(repository = repository)
            }
        }
    }
}

@Composable
fun MainScreen() {
    val context = LocalContext.current
    val repository = remember { Repository(context) }
    SettingsScreen(repository = repository)
}

@Preview(showBackground = true)
@Composable
fun SettingsPreview() {
    GigaAssistTheme {
        MainScreen()
    }
}