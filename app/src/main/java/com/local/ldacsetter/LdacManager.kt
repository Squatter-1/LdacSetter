package com.local.ldacsetter

import android.annotation.SuppressLint
import android.bluetooth.*
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import org.json.JSONArray
import org.json.JSONObject

data class DeviceProfile(
    val mac: String,
    val name: String,
    var enabled: Boolean = true,
    var mode: Int = 1 // 0 = Адаптивный, 1 = 48/24 @ 909, 2 = 96/24 @ 990
)

object LdacManager {

    private const val PREFS_NAME = "ldac_profiles_prefs"
    private const val KEY_MASTER_ENABLED = "master_enabled"
    private const val KEY_PROFILES = "profiles_json"

    fun isMasterEnabled(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_MASTER_ENABLED, true)
    }

    fun setMasterEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_MASTER_ENABLED, enabled)
            .apply()

        // Отключаем/включаем сам BroadcastReceiver в системе (0% расхода батареи в выкл. состоянии)
        val receiver = ComponentName(context, A2dpReceiver::class.java)
        val newState = if (enabled) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        } else {
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        }
        context.packageManager.setComponentEnabledSetting(
            receiver,
            newState,
            PackageManager.DONT_KILL_APP
        )
    }

    fun getProfiles(context: Context): MutableList<DeviceProfile> {
        val jsonStr = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_PROFILES, "[]") ?: "[]"
        val list = mutableListOf<DeviceProfile>()
        val array = JSONArray(jsonStr)
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            list.add(
                DeviceProfile(
                    mac = obj.getString("mac"),
                    name = obj.getString("name"),
                    enabled = obj.optBoolean("enabled", true),
                    mode = obj.optInt("mode", 1)
                )
            )
        }
        return list
    }

    fun saveProfiles(context: Context, profiles: List<DeviceProfile>) {
        val array = JSONArray()
        for (p in profiles) {
            val obj = JSONObject().apply {
                put("mac", p.mac)
                put("name", p.name)
                put("enabled", p.enabled)
                put("mode", p.mode)
            }
            array.put(obj)
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PROFILES, array.toString())
            .apply()
    }

    fun findActiveProfile(context: Context, mac: String): DeviceProfile? {
        if (!isMasterEnabled(context)) return null
        return getProfiles(context).firstOrNull {
            it.mac.equals(mac, ignoreCase = true) && it.enabled
        }
    }

    @SuppressLint("MissingPermission", "DiscouragedPrivateApi")
    fun applyConfigForDevice(
        context: Context,
        targetMac: String,
        mode: Int,
        onComplete: ((Boolean) -> Unit)? = null
    ) {
        val btManager = context.getSystemService(BluetoothManager::class.java)
        val adapter = btManager?.adapter ?: run {
            onComplete?.invoke(false)
            return
        }

        adapter.getProfileProxy(context.applicationContext, object : BluetoothProfile.ServiceListener {
            override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
                if (profile == BluetoothProfile.A2DP) {
                    val a2dp = proxy as BluetoothA2dp
                    val device = a2dp.connectedDevices.firstOrNull {
                        it.address.equals(targetMac, ignoreCase = true)
                    }

                    if (device == null) {
                        adapter.closeProfileProxy(BluetoothProfile.A2DP, proxy)
                        onComplete?.invoke(false)
                        return
                    }

                    try {
                        val builder = BluetoothCodecConfig.Builder()
                            .setCodecType(BluetoothCodecConfig.SOURCE_CODEC_TYPE_LDAC)
                            .setCodecPriority(BluetoothCodecConfig.CODEC_PRIORITY_HIGHEST)
                            .setChannelMode(BluetoothCodecConfig.CHANNEL_MODE_STEREO)

                        when (mode) {
                            0 -> { // 48 кГц / 24 бит / 606 кбит/с (Balanced / Connection)
                                builder.setSampleRate(BluetoothCodecConfig.SAMPLE_RATE_48000)
                                    .setBitsPerSample(BluetoothCodecConfig.BITS_PER_SAMPLE_24)
                                    .setCodecSpecific1(1001L)
                            }
                            1 -> { // 48 кГц / 24 бит / 909 кбит/с (Quality)
                                builder.setSampleRate(BluetoothCodecConfig.SAMPLE_RATE_48000)
                                    .setBitsPerSample(BluetoothCodecConfig.BITS_PER_SAMPLE_24)
                                    .setCodecSpecific1(1000L)
                            }
                            2 -> { // 96 кГц / 24 бит / 990 кбит/с (Max Quality)
                                builder.setSampleRate(BluetoothCodecConfig.SAMPLE_RATE_96000)
                                    .setBitsPerSample(BluetoothCodecConfig.BITS_PER_SAMPLE_24)
                                    .setCodecSpecific1(1000L)
                            }
                        }

                        val setMethod = BluetoothA2dp::class.java.getMethod(
                            "setCodecConfigPreference",
                            BluetoothDevice::class.java,
                            BluetoothCodecConfig::class.java
                        )
                        setMethod.invoke(a2dp, device, builder.build())

                        Handler(Looper.getMainLooper()).postDelayed({
                            adapter.closeProfileProxy(BluetoothProfile.A2DP, proxy)
                            onComplete?.invoke(true)
                        }, 400)
                    } catch (e: Exception) {
                        adapter.closeProfileProxy(BluetoothProfile.A2DP, proxy)
                        onComplete?.invoke(false)
                    }
                }
            }

            override fun onServiceDisconnected(profile: Int) {}
        }, BluetoothProfile.A2DP)
    }
}
