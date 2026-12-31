package com.rescuelink.app

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts

class MainActivity : ComponentActivity() {
    private lateinit var controller: RescueController
    private val locationRequest = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { if(::controller.isInitialized) controller.startLocation() }
    private val smsRequest = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> if(::controller.isInitialized) controller.updateAutoSms(granted) }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        cacheDir.listFiles()?.filter{it.name.startsWith("aidnet_cert_")&&it.name.endsWith(".pdf")}?.forEach{runCatching{it.delete()}}
        controller=RescueController(this)
        setContent { RescueApp(controller, { locationRequest.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION)) }, { smsRequest.launch(Manifest.permission.SEND_SMS) }) }
    }
    override fun onRequestPermissionsResult(requestCode:Int, permissions:Array<out String>, grantResults:IntArray) {
        super.onRequestPermissionsResult(requestCode,permissions,grantResults)
        if(requestCode==244 && grantResults.firstOrNull()==android.content.pm.PackageManager.PERMISSION_GRANTED) controller.toggleTorch()
    }
    override fun onStart() { super.onStart(); controller.startForeground() }
    override fun onStop() { controller.stopForeground(); super.onStop() }
    override fun onDestroy() { controller.close(); super.onDestroy() }
}
