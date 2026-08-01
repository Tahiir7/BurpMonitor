# Burp Monitor - Per-App Traffic Capture for FYP

An Android app that lets a user select installed apps and route **only
their** network traffic through Burp Suite for interception and
vulnerability scanning.

## How it works

1. **App selection** (`AppPickerActivity`) - lists installed apps via
   `PackageManager`, user toggles which ones to monitor. Choices persist
   in `SharedPreferences`.
2. **Per-app VPN** (`TrafficMonitorVpnService`) - uses Android's
   `VpnService` with `addAllowedApplication()` so ONLY the selected
   apps' traffic enters the tunnel; everything else on the device
   bypasses it untouched.
3. **Routing to Burp** - `setHttpProxy()` points those apps at Burp's
   proxy listener (host/port configured in Settings).
4. **Burp REST API** (`BurpApiClient`) - once traffic is in Burp's
   proxy history, the app can trigger active scans and poll results
   using Burp's REST API and your API key.

## Setup checklist

**On the Burp Suite machine:**
- Proxy tab -> Options -> add a listener bound to `0.0.0.0` (not just
  127.0.0.1) on the port you'll use, e.g. 8080, and check "All
  interfaces" so the phone can reach it over the network.
- Export the Burp CA certificate (`http://burp` while proxy is active,
  or Proxy > Options > Import/Export CA certificate) and install it
  as a trusted user certificate on the Android device (Settings >
  Security > Encryption & credentials > Install a certificate).
- Enable the REST API (Burp Pro: User options > Misc > REST API) and
  generate an API key.

**On the Android device (emulator or physical, same Wi-Fi as the Burp
machine):**
- Install this app, open Settings, set the Burp proxy host/port and
  the REST API base URL + key.
- Go to "Select Apps to Monitor" and enable the target app(s).
- Tap "Start Monitoring" and accept the VPN permission dialog.
- Use the target app normally - HTTP(S) calls it makes will appear in
  Burp's Proxy > HTTP history.

## Known limitations (worth documenting in your FYP report)

- **Proxy-aware traffic only.** This implementation uses
  `VpnService.Builder.setHttpProxy()`, which apps that respect the
  system HTTP proxy setting (most `HttpURLConnection`/`OkHttp`/WebView
  traffic) will honor automatically. Apps using raw sockets that
  ignore the system proxy will not be captured this way. Full
  capture of all traffic types requires implementing a userspace
  TCP/IP stack (tun2socks) to forward every packet at L3 - a good
  "future work" section for your report.
- **Certificate pinning.** Apps that pin certificates will reject
  Burp's CA regardless of trust settings - flag this as expected
  behavior, not a bug.
- **iOS has no equivalent without MDM.** Per-app VPN filtering on iOS
  needs an enterprise Network Extension entitlement from Apple; a
  consumer app can only do device-wide proxying.
- **Android 7+ user CA restrictions.** Some apps opt out of trusting
  user-installed CAs via their own `network_security_config.xml`,
  independent of this app's settings.

## Suggested FYP report structure

1. Problem statement - why per-app-scoped interception matters for
   mobile pentesting (avoids noise from OS + other apps' traffic).
2. Related work - HTTP Toolkit, PCAPdroid, existing Burp mobile
   guidance.
3. System design - the four components above, with a sequence diagram:
   User selects app -> VpnService scopes tunnel -> traffic hits Burp
   proxy -> tester reviews in Burp -> REST API triggers active scan.
4. Implementation - this codebase.
5. Evaluation - test against a few real apps, document what worked
   (proxy-aware traffic) vs. what didn't (pinned/raw-socket traffic),
   and discuss the tun2socks extension as future work.
