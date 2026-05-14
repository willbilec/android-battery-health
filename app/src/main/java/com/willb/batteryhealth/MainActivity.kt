package com.willb.batteryhealth

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.remember
import androidx.lifecycle.viewmodel.compose.viewModel
import com.willb.batteryhealth.data.BatteryRepository
import com.willb.batteryhealth.shizuku.ShizukuManager
import com.willb.batteryhealth.ui.BatteryHealthApp
import com.willb.batteryhealth.ui.BatteryHealthViewModel
import com.willb.batteryhealth.ui.BatteryHealthViewModelFactory

class MainActivity : ComponentActivity() {

    private lateinit var shizukuManager: ShizukuManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        shizukuManager = ShizukuManager(applicationContext)

        setContent {
            val repository = remember { BatteryRepository(applicationContext, shizukuManager) }
            val viewModel: BatteryHealthViewModel = viewModel(
                factory = BatteryHealthViewModelFactory(repository, shizukuManager),
            )
            BatteryHealthApp(viewModel = viewModel)
        }
    }

    override fun onStart() {
        super.onStart()
        shizukuManager.start()
    }

    override fun onStop() {
        super.onStop()
        shizukuManager.stop()
        shizukuManager.shutdown()
    }
}
