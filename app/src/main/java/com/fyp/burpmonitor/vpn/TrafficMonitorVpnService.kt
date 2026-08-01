package com.fyp.burpmonitor.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ProxyInfo
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import android.util.Log
import com.fyp.burpmonitor.AppRepository
import com.fyp.burpmonitor.MainActivity
import java.io.FileInputStream

/**
 * Per-app traffic monitor.
 *
 * How it works:
 *  1. We build a VPN interface but instead of doing full packet-level
 *     forwarding (tun2socks), we lean on VpnService.Builder.addAllowedApplication()
 *     to scope the VPN to ONLY the packages the user selected, and
 *     setHttpProxy() to point those apps' traffic at Burp's proxy listener.
 *  2. Apps that respect the system HTTP proxy (the vast majority of
 *     standard HttpURLConnection / OkHttp / WebView traffic) will now
 *     route straight through Burp.
 *  3. Apps that open raw sockets and ignore the system proxy will NOT be
 *     captured this way - that requires full L3 packet forwarding
 *     (a tun2socks implementation). That's flagged as future work /
 *     limitation in the FYP report - see README.
 */
class TrafficMonitorVpnService : VpnService() {

    private var vpnInterface: ParcelFileDescriptor? = null
    private var readerThread: Thread? = null
    @Volatile private var running = false

    companion object {
        const val ACTION_START = "com.fyp.burpmonitor.START"
        const val ACTION_STOP = "com.fyp.burpmonitor.STOP"
        const val EXTRA_BURP_HOST = "burp_host"
        const val EXTRA_BURP_PORT = "burp_port"
        private const val TAG = "TrafficMonitorVpn"
        private const val CHANNEL_ID = "vpn_monitor_channel"
        private const val NOTIF_ID = 1
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopVpn()
                return START_NOT_STICKY
            }
            else -> {
                val host = intent?.getStringExtra(EXTRA_BURP_HOST) ?: "127.0.0.1"
                val port = intent?.getIntExtra(EXTRA_BURP_PORT, 8080) ?: 8080
                startForegroundNotification()
                startVpn(host, port)
            }
        }
        return START_STICKY
    }

    private fun startVpn(burpHost: String, burpPort: Int) {
        if (running) return

        val monitoredPackages = AppRepository.getMonitoredPackages(applicationContext)
        if (monitoredPackages.isEmpty()) {
            Log.w(TAG, "No apps selected for monitoring - aborting VPN start")
            stopSelf()
            return
        }

        val builder = Builder()
            .setSession("Burp Monitor")
            .addAddress("10.0.0.2", 32)
            .addRoute("0.0.0.0", 0)
            .addDnsServer("8.8.8.8")
            .setMtu(1500)
            .setBlocking(false)

        // Scope the VPN to ONLY the apps the user selected.
        // Any app not in this set bypasses the tunnel entirely.
        for (pkg in monitoredPackages) {
            try {
                builder.addAllowedApplication(pkg)
            } catch (e: PackageManager.NameNotFoundException) {
                Log.w(TAG, "Package not found, skipping: $pkg")
            }
        }

        // Route traffic from those apps to Burp's proxy listener.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            builder.setHttpProxy(ProxyInfo.buildDirectProxy(burpHost, burpPort))
        }

        vpnInterface = builder.establish()
        if (vpnInterface == null) {
            Log.e(TAG, "Failed to establish VPN interface")
            stopSelf()
            return
        }

        running = true
        readerThread = Thread { runPacketLoop() }.apply { start() }
        Log.i(TAG, "VPN started, monitoring: $monitoredPackages -> $burpHost:$burpPort")
    }

    /**
     * Keeps the tun fd drained so the interface stays alive.
     * NOTE: this does not itself forward raw (non-proxy-aware) traffic -
     * see class doc. It exists so the OS doesn't consider the interface idle.
     */
    private fun runPacketLoop() {
        val fd = vpnInterface ?: return
        val input = FileInputStream(fd.fileDescriptor)
        val buffer = ByteArray(32767)
        try {
            while (running) {
                val length = input.read(buffer)
                if (length > 0) {
                    // Packet-level bytes available here if you extend this
                    // into a full tun2socks relay later.
                }
            }
        } catch (e: Exception) {
            if (running) Log.e(TAG, "Packet loop error", e)
        }
    }

    private fun stopVpn() {
        running = false
        readerThread?.interrupt()
        vpnInterface?.close()
        vpnInterface = null
        stopForeground(true)
        stopSelf()
        Log.i(TAG, "VPN stopped")
    }

    private fun startForegroundNotification() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID, "Traffic Monitoring", NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }

        val openIntent = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )

        val notification = Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("Burp Monitor active")
            .setContentText("Monitoring selected app traffic")
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .build()

        startForeground(NOTIF_ID, notification)
    }

    override fun onDestroy() {
        stopVpn()
        super.onDestroy()
    }

    override fun onRevoke() {
        stopVpn()
        super.onRevoke()
    }
}
