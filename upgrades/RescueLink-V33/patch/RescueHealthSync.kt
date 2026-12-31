package com.rescuelink.app
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
@Composable internal fun SyncedHealthPanel(c:RescueController){
    Surface(shape=RoundedCornerShape(21.dp),color=MaterialTheme.colorScheme.surface,modifier=Modifier.fillMaxWidth()){
        Column(Modifier.padding(15.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text("Steps and synced metrics",fontWeight=FontWeight.Bold,fontSize=18.sp)
            Text("Health Connect integration is optional. Enable it with the installer -EnableHealthConnect option, then connect your wearable's companion app to Health Connect. Live BLE steps are not universally supported.",fontSize=13.sp)
        }
    }
}
