package com.rescuelink.app.ui.navigation

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rescuelink.app.ui.components.BottomNavBar
import com.rescuelink.app.ui.screens.HomeScreen

@Composable
fun AppNavigation(
    darkTheme: Boolean,
    onThemeChange: () -> Unit
) {
    var selected by remember { mutableStateOf("Home") }

    Scaffold(
        bottomBar = {
            BottomNavBar(selected) { selected = it }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (selected == "Home") {
                HomeScreen(darkTheme, onThemeChange)
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(selected, fontSize = 32.sp)
                    Spacer(Modifier.height(12.dp))
                    Text("Feature under development")
                    Spacer(Modifier.height(20.dp))
                    OutlinedButton(
                        onClick = { selected = "Home" }
                    ) {
                        Text("Return Home")
                    }
                }
            }
        }
    }
}
