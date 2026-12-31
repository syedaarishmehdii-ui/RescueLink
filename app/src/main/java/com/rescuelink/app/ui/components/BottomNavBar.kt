package com.rescuelink.app.ui.components

import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.sp

@Composable
fun BottomNavBar(
    selected: String,
    onSelect: (String) -> Unit
) {
    val tabs = listOf(
        "Home" to "⌂",
        "Explore" to "◎",
        "Safety" to "◇",
        "Activity" to "≡",
        "Profile" to "○"
    )

    NavigationBar {
        tabs.forEach { tab ->
            NavigationBarItem(
                selected = selected == tab.first,
                onClick = { onSelect(tab.first) },
                icon = {
                    Text(tab.second, fontSize = 24.sp)
                },
                label = {
                    Text(tab.first, fontSize = 10.sp)
                }
            )
        }
    }
}
