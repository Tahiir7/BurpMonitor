package com.fyp.burpmonitor

import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.fyp.burpmonitor.burp.BurpApiClient
import com.fyp.burpmonitor.databinding.ActivitySettingsBinding
import kotlinx.coroutines.launch

class SettingsActivity : AppCompatActivity() {

    companion object {
        const val PREFS = "burp_monitor_settings"
        const val KEY_HOST = "burp_proxy_host"
        const val KEY_PORT = "burp_proxy_port"
        const val KEY_API_HOST = "burp_api_host" // e.g. http://127.0.0.1:1337
        const val KEY_API_KEY = "burp_api_key"
    }

    private lateinit var binding: ActivitySettingsBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val prefs = getSharedPreferences(PREFS, MODE_PRIVATE)
        binding.etProxyHost.setText(prefs.getString(KEY_HOST, "127.0.0.1"))
        binding.etProxyPort.setText(prefs.getInt(KEY_PORT, 8080).toString())
        binding.etApiHost.setText(prefs.getString(KEY_API_HOST, "http://127.0.0.1:1337"))
        binding.etApiKey.setText(prefs.getString(KEY_API_KEY, ""))

        binding.btnSave.setOnClickListener {
            prefs.edit()
                .putString(KEY_HOST, binding.etProxyHost.text.toString())
                .putInt(KEY_PORT, binding.etProxyPort.text.toString().toIntOrNull() ?: 8080)
                .putString(KEY_API_HOST, binding.etApiHost.text.toString())
                .putString(KEY_API_KEY, binding.etApiKey.text.toString())
                .apply()
            Toast.makeText(this, "Settings saved", Toast.LENGTH_SHORT).show()
        }

        binding.btnTestConnection.setOnClickListener {
            val client = BurpApiClient(
                binding.etApiHost.text.toString(),
                binding.etApiKey.text.toString()
            )
            lifecycleScope.launch {
                val ok = client.checkConnection()
                Toast.makeText(
                    this@SettingsActivity,
                    if (ok) "Connected to Burp API" else "Could not reach Burp API",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }
}
