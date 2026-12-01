/*
 * SPDX-FileCopyrightText: 2025 Simone Esposito
 * SPDX-License-Identifier: Apache-2.0
 */

package com.esposito.batteryinfo.ui.activities

import android.content.BroadcastReceiver
import android.content.Context
import android.content.res.ColorStateList
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.os.PowerManager
import android.util.Log
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.LinearLayoutManager
import com.esposito.batteryinfo.R
import com.esposito.batteryinfo.databinding.ActivityHomeBinding
import com.esposito.batteryinfo.ui.adapters.BatteryDetailAdapter
import com.esposito.batteryinfo.ui.models.BatteryDetailItem
import com.esposito.batteryinfo.ui.models.BatteryDetailValueTone
import com.esposito.batteryinfo.ui.models.BatteryInfo
import com.esposito.batteryinfo.ui.viewmodels.BatteryViewModel
import com.esposito.batteryinfo.utils.BatteryUtils
import com.esposito.batteryinfo.utils.ThermalColorCategory
import com.esposito.batteryinfo.utils.ThermalUtils
import com.esposito.batteryinfo.utils.UiUtils
import com.google.android.material.card.MaterialCardView
import java.io.Closeable
import java.util.Locale
import kotlin.math.abs

class MainActivity : AppCompatActivity() {
    
    private lateinit var binding: ActivityHomeBinding
    private lateinit var batteryViewModel: BatteryViewModel
    private lateinit var detailAdapter: BatteryDetailAdapter
    private var currentBatteryInfo: BatteryInfo? = null
    private var thermalStatusLabel: String? = null
    private var thermalStatus: Int? = null
    private val silkInterpolator = AccelerateDecelerateInterpolator()
    
    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            updateBatteryInfo()
        }
    }

    private var thermalStatusSubscription: Closeable? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityHomeBinding.inflate(layoutInflater)
        setContentView(binding.root)

        WindowCompat.setDecorFitsSystemWindows(window, false)

        UiUtils.adjustStatusbarIconColor(window)

        applyWindowInsets()

        setupToolbar()

        batteryViewModel = ViewModelProvider(this)[BatteryViewModel::class.java]

        binding.cardBatterySettings.setOnClickListener {
            openBatterySettings()
        }

        setupRecyclerViews()
        setupObservers()
        updateBatteryInfo()
    }

    private fun applyWindowInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.nestedScrollView) { view, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            view.updatePadding(bottom = bars.bottom)
            insets
        }
    }

    private fun setupToolbar() {
        setSupportActionBar(binding.toolbar)
        supportActionBar?.apply {
            title = getString(R.string.app_name)
            setDisplayShowTitleEnabled(true)
        }

        binding.appBarLayout.addOnOffsetChangedListener { appBarLayout, verticalOffset ->
            val totalScrollRange = appBarLayout.totalScrollRange
            val percentage = abs(verticalOffset).toFloat() / totalScrollRange.toFloat()
            val interpolatedPercentage = silkInterpolator.getInterpolation(percentage)
            val interpolatedAlpha = (1.0f - interpolatedPercentage).coerceIn(0.0f, 1.0f)
            val scale = (1.0f - (interpolatedPercentage * 0.02f)).coerceIn(0.95f, 1.0f)
            val translationY = interpolatedPercentage * -8f

            binding.toolbar.alpha = interpolatedAlpha
            binding.toolbar.scaleX = scale
            binding.toolbar.scaleY = scale
            binding.toolbar.translationY = translationY
        }
    }
    
    private fun setupRecyclerViews() {
        detailAdapter = BatteryDetailAdapter()
        binding.recyclerDetailedInfo.apply {
            layoutManager = LinearLayoutManager(this@MainActivity)
            adapter = detailAdapter
        }
    }
    
    private fun setupObservers() {
        batteryViewModel.currentBatteryInfo.observe(this) { batteryInfo ->
            batteryInfo?.let {
                currentBatteryInfo = it
                updateUI(it)
            }
        }
    }
    
    private fun updateBatteryInfo() {
        val batteryInfo = BatteryUtils.getBatteryInfo(this)
        batteryInfo?.let {
            currentBatteryInfo = it
            batteryViewModel.updateBatteryInfo()
            updateUI(it)
        }
    }

    private fun updateUI(batteryInfo: BatteryInfo) {
        binding.txtBatteryLevel.text = getString(R.string.battery_level_percentage, batteryInfo.batteryLevel)
        binding.txtBatteryStatus.text = batteryInfo.batteryStatus
        binding.progressBattery.progress = batteryInfo.batteryLevel

        binding.imgBatteryIcon.setImageResource(UiUtils.getBatteryIcon(batteryInfo.batteryLevel, batteryInfo.isCharging))

        val timeRemainingMillis = when {
            batteryInfo.isCharging && batteryInfo.chargingTimeRemaining > 0 ->
                batteryInfo.chargingTimeRemaining
            !batteryInfo.isCharging && batteryInfo.estimatedTimeRemaining > 0 ->
                batteryInfo.estimatedTimeRemaining
            else -> -1L
        }
        val timeRemainingContainer = binding.txtTimeRemaining.parent as android.view.ViewGroup
        if (timeRemainingMillis > 0L) {
            binding.txtTimeRemaining.text = BatteryUtils.formatDuration(timeRemainingMillis)
            binding.txtTimeRemaining.visibility = View.VISIBLE
            timeRemainingContainer.visibility = View.VISIBLE
        } else {
            timeRemainingContainer.visibility = View.GONE
        }
        
        binding.txtHealthValue.text = getString(R.string.battery_level_percentage, batteryInfo.batteryHealthPercentage)
        binding.txtTemperatureValue.text = BatteryUtils.formatTemperature(batteryInfo.batteryTemperature)
        updateBatteryHealthSummary(batteryInfo.batteryHealthPercentage)
        updateTemperatureCardColors()

        updateBatteryHealthCard(batteryInfo.batteryHealthPercentage, batteryInfo.batteryDesignCapacity, batteryInfo.batteryCurrentCapacity)
        updateBatterySaverCard()
        updateBatteryWarning(batteryInfo.batteryLevel)
        updateDetailedInfo(batteryInfo)
    }

    private fun updateBatteryHealthSummary(healthPercentage: Int) {
        val isHealthy = healthPercentage >= 80
        val backgroundColor = if (isHealthy) R.color.status_good_container else R.color.status_error_container
        val contentColor = if (isHealthy) R.color.status_good_content else R.color.status_error_content
        binding.cardHealthSummary.setCardBackgroundColor(ContextCompat.getColor(this, backgroundColor))
        val color = ContextCompat.getColor(this, contentColor)
        binding.txtHealthValue.setTextColor(color)
        binding.txtHealthLabel.setTextColor(color)
        binding.imgHealthIcon.imageTintList = ColorStateList.valueOf(color)
    }

    private fun updateTemperatureCardColors() {
        val status = thermalStatus ?: return
        val colors = when (ThermalUtils.colorCategory(status)) {
            ThermalColorCategory.GOOD -> R.color.status_good_container to R.color.status_good_content
            ThermalColorCategory.CAUTION -> R.color.status_caution_container to R.color.status_caution_content
            ThermalColorCategory.HIGH -> R.color.status_error_container to R.color.status_error_content
        }
        binding.cardTemperature.setCardBackgroundColor(ContextCompat.getColor(this, colors.first))
        val contentColor = ContextCompat.getColor(this, colors.second)
        binding.txtTemperatureValue.setTextColor(contentColor)
        binding.txtTemperatureLabel.setTextColor(contentColor)
        binding.imgTemperatureIcon.imageTintList = ColorStateList.valueOf(contentColor)
    }

    private fun updateBatteryWarning(batteryLevel: Int) {
        val warningCard = findViewById<MaterialCardView>(R.id.cardBatteryWarning)
        
        if (batteryLevel <= 20) {
            warningCard?.visibility = View.VISIBLE
            val warningText = binding.txtBatteryWarningLvl
            warningText.text = getString(R.string.battery_level_low)
        } else {
            warningCard?.visibility = View.GONE
        }
    }
    
    private fun updateDetailedInfo(batteryInfo: BatteryInfo) {
        val detailItems = mutableListOf<BatteryDetailItem>().apply {
            add(BatteryDetailItem(getString(R.string.voltage), BatteryUtils.formatVoltage(batteryInfo.batteryVoltage), R.drawable.ic_bolt))
            add(BatteryDetailItem(getString(R.string.current_capacity), BatteryUtils.formatCapacity(batteryInfo.batteryCurrentCapacity), R.drawable.ic_battery_plus))
            add(BatteryDetailItem(getString(R.string.design_capacity), BatteryUtils.formatCapacity(batteryInfo.batteryDesignCapacity), R.drawable.ic_battery_outline))
            add(BatteryDetailItem(getString(R.string.technology), batteryInfo.batteryTechnology, R.drawable.ic_science))
            if (batteryInfo.isCharging) {
                add(BatteryDetailItem(getString(R.string.source), batteryInfo.chargingSource, R.drawable.ic_power))
                if (batteryInfo.chargingWattage > 0) {
                    add(BatteryDetailItem(getString(R.string.charging_speed), String.format(Locale.US, getString(R.string.charging_wattage_format), batteryInfo.chargingWattage), R.drawable.ic_pulse))
                }
            } else {
                if (batteryInfo.dischargeSpeed > 0) {
                    add(BatteryDetailItem(getString(R.string.discharge_speed), String.format(Locale.US, getString(R.string.charging_speed_format), batteryInfo.dischargeSpeed), R.drawable.ic_pulse))
                }
            }
            if (batteryInfo.cycleCount > 0) {
                add(BatteryDetailItem(getString(R.string.cycles), batteryInfo.cycleCount.toString(), R.drawable.ic_autorenew))
            }
            thermalStatusLabel?.let { statusLabel ->
                val valueTone = when (thermalStatus?.let(ThermalUtils::colorCategory)) {
                    ThermalColorCategory.GOOD -> BatteryDetailValueTone.GOOD
                    ThermalColorCategory.CAUTION -> BatteryDetailValueTone.CAUTION
                    ThermalColorCategory.HIGH -> BatteryDetailValueTone.ERROR
                    null -> BatteryDetailValueTone.DEFAULT
                }
                add(
                    BatteryDetailItem(
                        getString(R.string.thermal_status),
                        statusLabel,
                        R.drawable.ic_thermostat,
                        valueTone = valueTone
                    )
                )
            }
        }
        detailAdapter.submitList(detailItems)
    }

    private val updateHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private val updateRunnable = object : Runnable {
        override fun run() {
            updateBatteryInfo()
            updateHandler.postDelayed(this, 2000)
        }
    }

    override fun onResume() {
        super.onResume()
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
            addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
        }
        registerReceiver(batteryReceiver, filter)
        startThermalMonitoring()
        updateHandler.post(updateRunnable)
    }
    
    override fun onPause() {
        super.onPause()
        unregisterReceiver(batteryReceiver)
        stopThermalMonitoring()
        updateHandler.removeCallbacks(updateRunnable)
    }

    private fun startThermalMonitoring() {
        thermalStatusSubscription?.close()
        thermalStatusSubscription = ThermalUtils.observeThermalStatus(this) { status, statusLabel ->
            if (thermalStatus != status || thermalStatusLabel != statusLabel) {
                thermalStatus = status
                thermalStatusLabel = statusLabel
                updateTemperatureCardColors()
                currentBatteryInfo?.let(::updateDetailedInfo)
            }
        }
    }

    private fun stopThermalMonitoring() {
        thermalStatusSubscription?.close()
        thermalStatusSubscription = null
    }
    
    private fun openBatterySettings() {
        try {
            val intent = Intent().apply {
                setClassName("com.android.settings",
                    $$"com.android.settings.Settings$PowerUsageSummaryActivity"
                )
            }
            startActivity(intent)
        } catch (e: Exception) {
            Log.e("BatteryInfo", "Failed to open battery settings", e)
            Toast.makeText(this, getString(R.string.failed_to_open_battery_settings), Toast.LENGTH_SHORT).show()
        }
    }
    
    private fun updateBatterySaverCard() {
        val powerManager = getSystemService(POWER_SERVICE) as PowerManager
        val batterySaverCard = binding.cardBatterySaver
        if (powerManager.isPowerSaveMode) {
            batterySaverCard.visibility = View.VISIBLE
        } else {
            batterySaverCard.visibility = View.GONE
        }
    }
    
    private fun updateBatteryHealthCard(healthPercentage: Int, designCapacity: Int, currentCapacity: Int) {
        val batteryHealthCard = binding.cardBatteryHealth
        val isHealthDataFailed = healthPercentage <= 0 || (designCapacity <= 0 && currentCapacity != 0)
        if (healthPercentage < 80) {
            val txtBatteryHealthWarning = binding.txtBatteryHealthWarning
            batteryHealthCard.visibility = View.VISIBLE
            if (isHealthDataFailed) {
                txtBatteryHealthWarning.text = getString(R.string.battery_health_data_failed)
            } else {
                txtBatteryHealthWarning.text = getString(R.string.battery_assistance_required)
            }
        } else {
            batteryHealthCard.visibility = View.GONE
        }
    }
}