package com.repknot.app

import android.app.Application
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.util.Log
import com.repknot.data.CloudAccount
import com.repknot.data.CloudState
import com.repknot.data.SessionSync
import com.repknot.data.WorkoutDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class RepknotApplication : Application() {
    val current: CurrentSession by lazy { PrefsCurrentSession(this) }
    val settings by lazy { AppSettings(this) }
    val database by lazy { WorkoutDatabase.open(this) }
    val cloud by lazy {
        val allowed = BuildConfig.BUILD_TYPE != "coachLab" || android.os.Build.HARDWARE in setOf("ranchu", "goldfish")
        CloudAccount(if (allowed) BuildConfig.SUPABASE_URL else "", BuildConfig.SUPABASE_PUBLISHABLE_KEY)
    }
    val sync by lazy { SessionSync(cloud, database.sessions(), database.reference(), database.checkIns(), database.coachNotes()) { userId ->
        val prefs = getSharedPreferences("sync_account", MODE_PRIVATE)
        val owner = prefs.getString("user_id", null)
        if (owner == null) prefs.edit().putString("user_id", userId).commit() else owner == userId
    } }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        startCoachLab(this, scope)
        scope.launch { cloud.state.collect { if (it is CloudState.SignedIn) refresh() } }
        CheckInReminder.schedule(this)
        // A check-in saved for today makes an open reminder obsolete.
        scope.launch { database.checkIns().observeAll().collect { rows ->
            if (rows.any { it.checkedOn == java.time.LocalDate.now().toString() }) CheckInReminder.clear(this@RepknotApplication)
        } }
        val connectivity = getSystemService(ConnectivityManager::class.java)
        val validation = NetworkValidation<Network>()
        connectivity.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                if (validation.changed(network, capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED))) requestRefresh()
            }
            override fun onLost(network: Network) { validation.lost(network) }
        })
    }
    fun requestRefresh() {
        scope.launch { refresh() }
        refreshCoachLab()
    }
    private suspend fun refresh() {
        if (cloud.state.first() !is CloudState.SignedIn) return
        try { sync.refreshAndPush() } catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (e: Exception) { Log.w("RepknotSync", "Refresh failed; retaining local data", e) }
    }
}
