package com.fyp.burpmonitor

import android.content.Intent
import android.net.VpnService
import android.os.Bundle
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.fyp.burpmonitor.databinding.ActivityMainBinding
import com.fyp.burpmonitor.vpn.TrafficMonitorVpnService

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    private val vpnPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            startMonitoring()
        } else {
            Toast.makeText(this, "VPN permission is required to monitor traffic", Toast.LENGTH_LONG).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        refreshSelectedCount()

        binding.btnSelectApps.setOnClickListener {
            startActivity(Intent(this, AppPickerActivity::class.java))
        }

        binding.btnSettings.setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }

        binding.btnStart.setOnClickListener {
            val monitored = AppRepository.getMonitoredPackages(this)
            if (monitored.isEmpty()) {
                Toast.makeText(this, "Select at least one app first", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val prepareIntent = VpnService.prepare(this)
            if (prepareIntent != null) {
                vpnPermissionLauncher.launch(prepareIntent)
            } else {
                startMonitoring()
            }
        }

        binding.btnStop.setOnClickListener {
            val intent = Intent(this, TrafficMonitorVpnService::class.java).apply {
                action = TrafficMonitorVpnService.ACTION_STOP
            }
            startService(intent)
            Toast.makeText(this, "Monitoring stopped", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onResume() {
        super.onResume()
        refreshSelectedCount()
    }

    private fun refreshSelectedCount() {
        val count = AppRepository.getMonitoredPackages(this).size
        binding.tvSelectedCount.text = "$count app(s) selected for monitoring"
    }

    private fun startMonitoring() {
        val prefs = getSharedPreferences(SettingsActivity.PREFS, MODE_PRIVATE)
        val host = prefs.getString(SettingsActivity.KEY_HOST, "127.0.0.1") ?: "127.0.0.1"
        val port = prefs.getInt(SettingsActivity.KEY_PORT, 8080)

        val intent = Intent(this, TrafficMonitorVpnService::class.java).apply {
            action = TrafficMonitorVpnService.ACTION_START
            putExtra(TrafficMonitorVpnService.EXTRA_BURP_HOST, host)
            putExtra(TrafficMonitorVpnService.EXTRA_BURP_PORT, port)
        }
        startService(intent)
        Toast.makeText(this, "Monitoring started -> $host:$port", Toast.LENGTH_SHORT).show()
    }
}
