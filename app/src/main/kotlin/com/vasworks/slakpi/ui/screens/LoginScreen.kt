package com.vasworks.slakpi.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vasworks.slakpi.core.Role
import com.vasworks.slakpi.data.prefs.SettingsStore
import com.vasworks.slakpi.data.repo.AuthRepository
import com.vasworks.slakpi.data.repo.AuthResult
import com.vasworks.slakpi.ui.components.ErrorText
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class LoginViewModel @Inject constructor(private val auth: AuthRepository, private val settings: SettingsStore) : ViewModel() {
    var loading by mutableStateOf(false); private set
    var error by mutableStateOf<String?>(null); private set
    var server by mutableStateOf("")

    init { viewModelScope.launch { server = settings.settings.first().serverUrl } }

    fun login(user: String, pass: String) {
        if (loading) return
        loading = true; error = null
        viewModelScope.launch {
            (auth.login(server, user, pass) as? AuthResult.Error)?.let { error = it.message }
            loading = false
        }
    }

    fun demo(role: Role) { viewModelScope.launch { loading = true; auth.startDemo(role); loading = false } }
}

@Composable
fun LoginScreen(vm: LoginViewModel = hiltViewModel()) {
    var user by rememberSaveable { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    Column(
        Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Spacer(Modifier.height(32.dp))
        Text("SLA KPI", style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.primary)
        Text("Field inspections & service-level compliance", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(16.dp))
        OutlinedTextField(vm.server, { vm.server = it }, label = { Text("Server") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri))
        OutlinedTextField(user, { user = it }, label = { Text("Username") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(pass, { pass = it }, label = { Text("Password") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
        ErrorText(vm.error)
        Button(onClick = { vm.login(user, pass) }, enabled = !vm.loading, modifier = Modifier.fillMaxWidth()) {
            if (vm.loading) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) else Text("Sign in")
        }
        HorizontalDivider(Modifier.padding(vertical = 12.dp))
        Text("No server yet? Explore with sample data stored only on this device.", style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(Role.OPERATOR, Role.SUPERVISOR, Role.ADMIN).forEach { r ->
                OutlinedButton(onClick = { vm.demo(r) }, enabled = !vm.loading) { Text(r.name.lowercase().replaceFirstChar { it.uppercase() }) }
            }
        }
    }
}
