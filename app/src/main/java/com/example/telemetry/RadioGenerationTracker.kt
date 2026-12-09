package com.example.telemetry

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import android.telephony.CellInfo
import android.telephony.CellSignalStrengthNr
import android.telephony.PhoneStateListener
import android.telephony.SignalStrength
import android.telephony.TelephonyCallback
import android.telephony.TelephonyDisplayInfo
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import com.example.data.model.FiveGVerificationMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.Executors

enum class RadioGeneration(
    val shortLabel: String,
    val is5g: Boolean,
    val is5gStandalone: Boolean
) {
    FIVE_G_SA("5G SA", true, true),
    FIVE_G_NSA("5G NSA", true, false),
    FOUR_G_LTE("4G LTE", false, false),
    LEGACY_3G_2G("3G/2G", false, false),
    WIFI("Wi-Fi", false, false),
    OFFLINE("Offline", false, false),
    UNKNOWN("Cellular", false, false)
}

data class LiveRadioState(
    val generation: RadioGeneration = RadioGeneration.UNKNOWN,
    val isCellularActive: Boolean = false,
    val hasActiveNrCellSignal: Boolean = false,
    val nrSignalDbm: Int? = null,
    val isCarrierSignaledUnmetered: Boolean = false,
    val operatorName: String = "",
    val hasPhoneStatePermission: Boolean = false,
    val isLiveGuardRunning: Boolean = false
) {
    fun conciseStatusLabel(mode: FiveGVerificationMode): String = when {
        generation == RadioGeneration.WIFI -> "Wi-Fi"
        generation == RadioGeneration.OFFLINE -> "Offline"
        !isCellularActive -> generation.shortLabel
        generation == RadioGeneration.FIVE_G_SA -> "5G SA"
        generation == RadioGeneration.FIVE_G_NSA -> when (mode) {
            FiveGVerificationMode.NR_CELL_VERIFIED -> if (hasActiveNrCellSignal) "5G NR" else "5G Idle · 4G"
            FiveGVerificationMode.STRICT_SA_ONLY -> "NSA · 4G"
            FiveGVerificationMode.OS_ICON_ONLY -> "5G NSA"
        }
        else -> generation.shortLabel
    }
}

/**
 * Dual-factor 4G LTE vs 5G SA/NSA radio tracker:
 * Combines TelephonyDisplayInfo (SA/NSA status) with SignalStrengthsListener
 * (CellSignalStrengthNr attachment check) so 5G NSA only counts as Unlimited 5G
 * when an actual NR radio cell is active—eliminating false 5G-icon drift on LTE anchors.
 */
object RadioGenerationTracker {

    private val _radioState = MutableStateFlow(LiveRadioState())
    val radioState: StateFlow<LiveRadioState> = _radioState.asStateFlow()

    private val lock = Any()
    private val executor = Executors.newSingleThreadExecutor()
    private var telephonyCallback: Any? = null
    @Suppress("DEPRECATION")
    private var legacyListener: PhoneStateListener? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    @Volatile
    private var lastDisplayInfoGeneration: RadioGeneration = RadioGeneration.UNKNOWN
    @Volatile
    private var lastActiveNrSignal: Boolean = false
    @Volatile
    private var lastNrDbm: Int? = null
    @Volatile
    private var isStarted = false

    fun hasReadPhoneStatePermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun setLiveGuardRunning(running: Boolean) {
        _radioState.value = _radioState.value.copy(isLiveGuardRunning = running)
    }

    @SuppressLint("MissingPermission")
    fun startListening(context: Context) {
        val appCtx = context.applicationContext
        val hasPerm = hasReadPhoneStatePermission(appCtx)
        val tm = appCtx.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
        val cm = appCtx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

        val operator = try {
            tm?.networkOperatorName.orEmpty()
        } catch (_: Exception) {
            ""
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && tm != null && hasPerm) {
            try {
                tm.signalStrength?.let { extractNrSignal(it) }
            } catch (_: Exception) {
                // Ignore if unavailable
            }
        }

        _radioState.value = _radioState.value.copy(
            hasPhoneStatePermission = hasPerm,
            operatorName = operator,
            hasActiveNrCellSignal = lastActiveNrSignal,
            nrSignalDbm = lastNrDbm
        )

        refreshTransportSnapshot(cm, tm, hasPerm)

        synchronized(lock) {
            if (!isStarted) {
                isStarted = true
                if (cm != null && networkCallback == null) {
                    val netCb = object : ConnectivityManager.NetworkCallback() {
                        override fun onAvailable(network: Network) {
                            refreshTransportSnapshot(cm, tm, hasReadPhoneStatePermission(appCtx))
                        }

                        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                            refreshTransportSnapshot(cm, tm, hasReadPhoneStatePermission(appCtx))
                        }

                        override fun onLost(network: Network) {
                            refreshTransportSnapshot(cm, tm, hasReadPhoneStatePermission(appCtx))
                        }
                    }
                    try {
                        cm.registerDefaultNetworkCallback(netCb)
                        networkCallback = netCb
                    } catch (_: Exception) {
                        // Ignore registration failure
                    }
                }
            }

            if (tm != null && hasPerm && telephonyCallback == null && legacyListener == null) {
                registerTelephonyListenerLocked(appCtx, cm, tm)
            } else if (tm != null && !hasPerm) {
                unregisterTelephonyListenerLocked(tm)
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun rebindTelephonyIfPermitted(context: Context) {
        val appCtx = context.applicationContext
        val hasPerm = hasReadPhoneStatePermission(appCtx)
        val tm = appCtx.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
        val cm = appCtx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        _radioState.value = _radioState.value.copy(hasPhoneStatePermission = hasPerm)
        synchronized(lock) {
            if (hasPerm && tm != null && telephonyCallback == null && legacyListener == null) {
                registerTelephonyListenerLocked(appCtx, cm, tm)
            } else if (!hasPerm && tm != null) {
                unregisterTelephonyListenerLocked(tm)
            }
        }
        refreshTransportSnapshot(cm, tm, hasPerm)
    }

    private fun unregisterTelephonyListenerLocked(tm: TelephonyManager) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (telephonyCallback as? TelephonyCallback)?.let { cb ->
                    tm.unregisterTelephonyCallback(cb)
                }
                telephonyCallback = null
            } else {
                @Suppress("DEPRECATION")
                legacyListener?.let { listener ->
                    tm.listen(listener, PhoneStateListener.LISTEN_NONE)
                }
                legacyListener = null
            }
        } catch (_: Exception) {
            telephonyCallback = null
            legacyListener = null
        }
        lastDisplayInfoGeneration = RadioGeneration.UNKNOWN
        lastActiveNrSignal = false
        lastNrDbm = null
    }

    @SuppressLint("MissingPermission")
    private fun registerTelephonyListenerLocked(
        appCtx: Context,
        cm: ConnectivityManager?,
        tm: TelephonyManager
    ) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val cb = object : TelephonyCallback(),
                    TelephonyCallback.DisplayInfoListener,
                    TelephonyCallback.SignalStrengthsListener {

                    override fun onDisplayInfoChanged(telephonyDisplayInfo: TelephonyDisplayInfo) {
                        lastDisplayInfoGeneration = classifyDisplayInfo(telephonyDisplayInfo)
                        refreshTransportSnapshot(cm, tm, hasReadPhoneStatePermission(appCtx))
                    }

                    override fun onSignalStrengthsChanged(signalStrength: SignalStrength) {
                        extractNrSignal(signalStrength)
                        refreshTransportSnapshot(cm, tm, hasReadPhoneStatePermission(appCtx))
                    }
                }
                tm.registerTelephonyCallback(executor, cb)
                telephonyCallback = cb
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                @Suppress("DEPRECATION")
                val listener = object : PhoneStateListener() {
                    @Deprecated("Deprecated in Java")
                    override fun onDisplayInfoChanged(telephonyDisplayInfo: TelephonyDisplayInfo) {
                        lastDisplayInfoGeneration = classifyDisplayInfo(telephonyDisplayInfo)
                        refreshTransportSnapshot(cm, tm, hasReadPhoneStatePermission(appCtx))
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onSignalStrengthsChanged(signalStrength: SignalStrength?) {
                        if (signalStrength != null) {
                            extractNrSignal(signalStrength)
                            refreshTransportSnapshot(cm, tm, hasReadPhoneStatePermission(appCtx))
                        }
                    }
                }
                @Suppress("DEPRECATION")
                tm.listen(
                    listener,
                    PhoneStateListener.LISTEN_DISPLAY_INFO_CHANGED or PhoneStateListener.LISTEN_SIGNAL_STRENGTHS
                )
                legacyListener = listener
            }
        } catch (_: SecurityException) {
            // Permission revoked
        } catch (_: Exception) {
            // OEM quirk
        }
    }

    private fun extractNrSignal(signalStrength: SignalStrength) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            lastActiveNrSignal = false
            lastNrDbm = null
            return
        }
        val nrList = signalStrength.getCellSignalStrengths(CellSignalStrengthNr::class.java)
        val activeNr = nrList.firstOrNull { nr ->
            val validSs = nr.ssRsrp != CellInfo.UNAVAILABLE && nr.ssRsrp in -140..-44
            val validCsi = nr.csiRsrp != CellInfo.UNAVAILABLE && nr.csiRsrp in -140..-44
            nr.level > 0 || validSs || validCsi
        }
        lastActiveNrSignal = activeNr != null
        lastNrDbm = when {
            activeNr == null -> null
            activeNr.ssRsrp != CellInfo.UNAVAILABLE && activeNr.ssRsrp in -140..-44 -> activeNr.ssRsrp
            activeNr.csiRsrp != CellInfo.UNAVAILABLE && activeNr.csiRsrp in -140..-44 -> activeNr.csiRsrp
            else -> null
        }
    }

    @SuppressLint("MissingPermission")
    private fun refreshTransportSnapshot(
        cm: ConnectivityManager?,
        tm: TelephonyManager?,
        hasPerm: Boolean
    ) {
        val activeNetwork = cm?.activeNetwork
        val caps = if (activeNetwork != null) cm.getNetworkCapabilities(activeNetwork) else null

        val isWifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        val isCellular = caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true
        val isTempUnmetered = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && caps != null) {
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_TEMPORARILY_NOT_METERED) ||
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
        } else {
            false
        }

        val resolvedGen = when {
            isWifi -> RadioGeneration.WIFI
            !isCellular -> RadioGeneration.OFFLINE
            !hasPerm -> if (isTempUnmetered) RadioGeneration.FIVE_G_NSA else RadioGeneration.UNKNOWN
            lastDisplayInfoGeneration != RadioGeneration.UNKNOWN -> lastDisplayInfoGeneration
            else -> classifyRawDataNetworkType(tm)
        }

        val operator = try {
            tm?.networkOperatorName.orEmpty()
        } catch (_: Exception) {
            _radioState.value.operatorName
        }

        _radioState.value = _radioState.value.copy(
            generation = resolvedGen,
            isCellularActive = isCellular,
            hasActiveNrCellSignal = isCellular && (resolvedGen == RadioGeneration.FIVE_G_SA || lastActiveNrSignal),
            nrSignalDbm = if (isCellular) lastNrDbm else null,
            isCarrierSignaledUnmetered = isCellular && isTempUnmetered,
            operatorName = operator,
            hasPhoneStatePermission = hasPerm
        )
    }

    @SuppressLint("MissingPermission")
    private fun classifyRawDataNetworkType(tm: TelephonyManager?): RadioGeneration {
        val type = try {
            tm?.dataNetworkType ?: TelephonyManager.NETWORK_TYPE_UNKNOWN
        } catch (_: Exception) {
            TelephonyManager.NETWORK_TYPE_UNKNOWN
        }
        return when (type) {
            TelephonyManager.NETWORK_TYPE_NR -> RadioGeneration.FIVE_G_SA
            TelephonyManager.NETWORK_TYPE_LTE -> RadioGeneration.FOUR_G_LTE
            TelephonyManager.NETWORK_TYPE_UNKNOWN -> RadioGeneration.UNKNOWN
            else -> RadioGeneration.LEGACY_3G_2G
        }
    }

    fun classifyDisplayInfo(info: TelephonyDisplayInfo): RadioGeneration {
        return classifyNetworkTypes(info.networkType, info.overrideNetworkType)
    }

    fun classifyNetworkTypes(baseNetworkType: Int, overrideNetworkType: Int): RadioGeneration {
        if (baseNetworkType == TelephonyManager.NETWORK_TYPE_NR) {
            return RadioGeneration.FIVE_G_SA
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val isNsa = overrideNetworkType == TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_NR_NSA ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    overrideNetworkType == TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_NR_ADVANCED)
            if (isNsa) return RadioGeneration.FIVE_G_NSA
        }
        return when (baseNetworkType) {
            TelephonyManager.NETWORK_TYPE_LTE -> RadioGeneration.FOUR_G_LTE
            TelephonyManager.NETWORK_TYPE_UNKNOWN -> RadioGeneration.UNKNOWN
            else -> RadioGeneration.LEGACY_3G_2G
        }
    }

    /**
     * Evaluates whether current cellular traffic counts as Unlimited 5G under the plan's
     * configured FiveGVerificationMode.
     */
    fun isCurrentRadioUnlimited5g(
        state: LiveRadioState,
        planSupports5gUnlimited: Boolean,
        verificationMode: FiveGVerificationMode,
        manual5gOverride: Boolean
    ): Boolean {
        if (manual5gOverride) return true
        if (!planSupports5gUnlimited || !state.isCellularActive) return false
        return when (state.generation) {
            RadioGeneration.FIVE_G_SA -> true
            RadioGeneration.FIVE_G_NSA -> when (verificationMode) {
                FiveGVerificationMode.STRICT_SA_ONLY -> false
                FiveGVerificationMode.NR_CELL_VERIFIED -> state.hasActiveNrCellSignal || state.isCarrierSignaledUnmetered
                FiveGVerificationMode.OS_ICON_ONLY -> true
            }
            else -> state.isCarrierSignaledUnmetered
        }
    }
}
