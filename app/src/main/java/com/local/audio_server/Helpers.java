package com.local.audio_server;

import android.util.Log;

import java.net.Inet4Address;
import java.net.NetworkInterface;

public final class Helpers {
    public static String getLocalIpAddress() {
        try {
            var interfaces = NetworkInterface.getNetworkInterfaces();
            while (interfaces.hasMoreElements()) {
                var networkInterface = interfaces.nextElement();

                if (!networkInterface.isUp() || networkInterface.isLoopback() || networkInterface.isVirtual()) {
                    continue;
                }

                var addresses = networkInterface.getInetAddresses();
                while (addresses.hasMoreElements()) {
                    var address = addresses.nextElement();
                    if (!(address instanceof Inet4Address) ||
                            address.isLoopbackAddress()) {
                        continue;
                    }

                    var ip = address.getHostAddress();
                    if (ip != null &&
                            (ip.startsWith("192.168.") ||
                                    ip.startsWith("10.") ||
                                    is172Private(ip))) {
                        return ip;
                    }
                }
            }
        } catch (Exception e) {
            Log.e("Helpers", "Failed to get local ip: " + e.getMessage());
        }

        return null;
    }

    private static boolean is172Private(String ip) {
        var parts = ip.split("\\.");
        if (parts.length != 4) {
            return false;
        }

        var second = Integer.parseInt(parts[1]);
        return parts[0].equals("172") && second >= 16 && second <= 31;
    }
}
