package com.rescuelink.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rescuelink.app.ui.components.SOSButton

@Composable
fun HomeScreen(
    darkTheme: Boolean,
    onThemeChange: () -> Unit
) {
    var active by remember { mutableStateOf(false) }
    var selectedFeature by remember {
        mutableStateOf<String?>(null)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                "RescueLink.",
                fontSize = 28.sp,
                fontWeight = FontWeight.Black
            )

            OutlinedButton(onClick = onThemeChange) {
                Text(if (darkTheme) "Light" else "Dark")
            }
        }

        Spacer(Modifier.height(24.dp))

        Text(
            "PERSONAL SAFETY NETWORK",
            fontSize = 10.sp,
            letterSpacing = 2.sp,
            color = Color.Gray
        )

        Text(
            "Always protected.",
            fontSize = 30.sp,
            fontWeight = FontWeight.Bold
        )

        Text(
            "Wherever life takes you.",
            color = Color.Gray
        )

        Spacer(Modifier.height(20.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("GPS: Pending", fontSize = 12.sp)
                Text("Demo mode", fontSize = 12.sp)
                Text("Offline: Setup", fontSize = 12.sp)
            }
        }

        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            SOSButton(
                active = active,
                onSOS = { active = true }
            )
        }

        if (active) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = Color(0xFF8B1020),
                    contentColor = Color.White
                )
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        "SOS SIMULATION ACTIVE",
                        fontWeight = FontWeight.Bold
                    )
                    Text("No real emergency alert has been sent.")

                    Button(
                        onClick = { active = false },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("I'm Safe")
                    }
                }
            }
        } else {
            Text(
                "Hold SOS to simulate an emergency",
                modifier = Modifier.align(
                    Alignment.CenterHorizontally
                ),
                fontSize = 12.sp,
                color = Color.Gray
            )
        }

        Spacer(Modifier.height(28.dp))

        Text(
            "Your surroundings",
            fontSize = 21.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(Modifier.height(12.dp))

        val places = listOf(
            "Hospitals", "Police",
            "Petrol pumps", "Cafes"
        )

        places.chunked(2).forEach { items ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items.forEach { item ->
                    OutlinedCard(
                        onClick = { selectedFeature = item },
                        modifier = Modifier
                            .weight(1f)
                            .height(85.dp)
                    ) {
                        Box(
                            Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(item, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }

        Spacer(Modifier.height(16.dp))

        Text(
            "Safety toolkit",
            fontSize = 21.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(Modifier.height(12.dp))

        val features = listOf(
            "Offline Maps" to "Download regions",
            "Trusted Circle" to "Emergency contacts",
            "Journey Guardian" to "Travel safety",
            "Emergency Radar" to "Nearby assistance",
            "Medical ID" to "Medical information",
            "Survival Toolkit" to "Siren and compass"
        )

        features.chunked(2).forEach { items ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items.forEach { item ->
                    OutlinedCard(
                        onClick = {
                            selectedFeature = item.first
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(110.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Text(
                                item.first,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                item.second,
                                color = Color.Gray,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }

    selectedFeature?.let { feature ->
        AlertDialog(
            onDismissRequest = { selectedFeature = null },
            title = { Text(feature) },
            text = {
                Text("This feature will be connected in the next development phases.")
            },
            confirmButton = {
                TextButton(
                    onClick = { selectedFeature = null }
                ) {
                    Text("Close")
                }
            }
        )
    }
}
