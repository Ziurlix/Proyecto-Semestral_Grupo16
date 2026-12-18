package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.data.local.LocalOperationsStore
import com.example.data.repository.AuthRepository
import com.example.ui.HomeScreen
import com.example.ui.LoginScreen
import com.example.ui.theme.AppTheme
import com.example.viewmodel.DashboardViewModel
import com.example.viewmodel.LoginViewModel

class MainActivity : ComponentActivity() {
    private val loginViewModel: LoginViewModel by viewModels()
    private val dashboardViewModel: DashboardViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val store = LocalOperationsStore(this)
        val authRepo = AuthRepository(this)
        val rememberedSession = authRepo.obtenerSesionRecordada()

        if (rememberedSession != null) {
            val (savedEmail, savedRole) = rememberedSession
            loginViewModel.email = savedEmail
            loginViewModel.rolActivo = savedRole
            loginViewModel.rememberedRole = savedRole
            loginViewModel.rememberMe = true
            loginViewModel.loginSuccess = true
        }

        val startRoute = if (rememberedSession != null) "dashboard" else "login"

        enableEdgeToEdge()
        setContent {
            var isDarkMode by remember { mutableStateOf(store.isDarkMode()) }

            AppTheme(darkTheme = isDarkMode) {
                val navController = rememberNavController()
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    Box(modifier = Modifier.padding(innerPadding)) {
                        NavHost(navController = navController, startDestination = startRoute) {
                            composable("login") {
                                LoginScreen(loginViewModel) {
                                    navController.navigate("dashboard") {
                                        popUpTo("login") { inclusive = true }
                                    }
                                }
                            }
                            composable("dashboard") {
                                HomeScreen(
                                    email = loginViewModel.email,
                                    role = loginViewModel.rolActivo,
                                    viewModel = dashboardViewModel,
                                    loginViewModel = loginViewModel,
                                    isDarkMode = isDarkMode,
                                    onToggleDarkMode = {
                                        isDarkMode = it
                                        store.setDarkMode(it)
                                    },
                                    onCerrarSesion = {
                                        loginViewModel.resetLoginState(clearRemembered = true)
                                        navController.navigate("login") {
                                            popUpTo("dashboard") { inclusive = true }
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}