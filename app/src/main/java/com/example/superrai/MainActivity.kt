package com.example.superrai

package com.demo.inputflinger

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.util.Log
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import androidx.viewpager2.adapter.FragmentStateAdapter
import androidx.viewpager2.widget.ViewPager2
import com.demo.inputflinger.data.InputButton
import com.demo.inputflinger.data.InputCoordinateManager
import com.demo.inputflinger.data.InputEventLogger
import com.demo.inputflinger.data.InputType
import com.demo.inputflinger.fragments.*
import com.demo.inputflinger.views.CoordinateVisualizationView
import com.google.android.material.tabs.TabLayout
import com.google.android.material.tabs.TabLayoutMediator
import kotlinx.coroutines.*
import timber.log.Timber
import java.text.SimpleDateFormat
import java.util.*

/**
 * Main Activity for JNI InputFlinger Configuration Demo
 * Demonstrates dynamic input coordinate mapping through JNI bridge
 */
class MainActivity : AppCompatActivity() {

    companion object {
        private const val TAG = "InputFlingerDemo"
        private const val PERMISSION_REQUEST_CODE = 100
        private const val REQUIRED_PERMISSION = "android.permission.CONFIGURE_INPUT_COORDINATES"

        // Load native library
        init {
            try {
                System.loadLibrary("inputflinger_jni")
                Timber.d("Native library loaded successfully")
            } catch (e: UnsatisfiedLinkError) {
                Timber.e(e, "Failed to load native library")
            }
        }
    }

    // JNI Native Methods
    private external fun nativeInitializeInputFlinger(): Boolean
    private external fun nativeUpdateButtonCoords(button: Int, x: Float, y: Float): Boolean
    private external fun nativeUpdateTriggerCoords(trigger: Int, x: Float, y: Float): Boolean
    private external fun nativeGetButtonCoords(button: Int): FloatArray?
    private external fun nativeGetTriggerCoords(trigger: Int): FloatArray?
    private external fun nativeGetInputLatency(): Float
    private external fun nativeSetDebugMode(enabled: Boolean)
    private external fun nativeCleanup()

    // UI Components
    private lateinit var coordinateView: CoordinateVisualizationView
    private lateinit var statusText: TextView
    private lateinit var latencyText: TextView
    private lateinit var eventLogText: TextView
    private lateinit var recordButton: Button
    private lateinit var resetButton: Button
    private lateinit var tabLayout: TabLayout
    private lateinit var viewPager: ViewPager2

    // Data Management
    private val inputCoordinateManager = InputCoordinateManager()
    private val eventLogger = InputEventLogger()
    private var isRecording = false
    private var jniInitialized = false

    // Coroutine Jobs
    private var recordingJob: Job? = null
    private var latencyMonitoringJob: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Initialize Timber for logging
        if (BuildConfig.DEBUG) {
            Timber.plant(Timber.DebugTree())
        }

        setContentView(R.layout.activity_main)

        initializeViews()
        checkPermissions()
        setupJNI()
        setupEventHandlers()
        setupTabNavigation()

        Timber.i("MainActivity created successfully")
    }

    private fun initializeViews() {
        coordinateView = findViewById(R.id.coordinate_view)
        statusText = findViewById(R.id.status_text)
        latencyText = findViewById(R.id.latency_text)
        eventLogText = findViewById(R.id.event_log_text)
        recordButton = findViewById(R.id.record_button)
        resetButton = findViewById(R.id.reset_button)
        tabLayout = findViewById(R.id.tab_layout)
        viewPager = findViewById(R.id.view_pager)

        Timber.d("Views initialized")
    }

    private fun checkPermissions() {
        if (ContextCompat.checkSelfPermission(this, REQUIRED_PERMISSION)
            != PackageManager.PERMISSION_GRANTED) {

            ActivityCompat.requestPermissions(
                this,
                arrayOf(REQUIRED_PERMISSION),
                PERMISSION_REQUEST_CODE
            )

            Timber.d("Requesting permissions")
        } else {
            Timber.d("Permissions already granted")
        }
    }

    private fun setupJNI() {
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                Timber.d("Initializing JNI bridge...")
                jniInitialized = nativeInitializeInputFlinger()

                withContext(Dispatchers.Main) {
                    val status = if (jniInitialized) {
                        "JNI Connected"
                    } else {
                        "JNI Connection Failed"
                    }

                    updateStatus(status)
                    Timber.i("JNI initialization result: $jniInitialized")

                    if (jniInitialized) {
                        nativeSetDebugMode(BuildConfig.DEBUG)
                        startLatencyMonitoring()
                        initializeDefaultCoordinates()
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    updateStatus("JNI Error: ${e.message}")
                    Timber.e(e, "JNI initialization failed")
                }
            }
        }
    }

    private fun initializeDefaultCoordinates() {
        lifecycleScope.launch(Dispatchers.IO) {
            InputButton.values().forEach { button ->
                val success = when (button.type) {
                    InputType.BUTTON -> nativeUpdateButtonCoords(
                        button.code,
                        button.defaultX,
                        button.defaultY
                    )
                    InputType.TRIGGER -> nativeUpdateTriggerCoords(
                        button.code,
                        button.defaultX,
                        button.defaultY
                    )
                }

                if (success) {
                    inputCoordinateManager.updateCoordinate(
                        button,
                        button.defaultX,
                        button.defaultY
                    )
                }
            }

            withContext(Dispatchers.Main) {
                coordinateView.resetCoordinates()
                Timber.d("Default coordinates initialized")
            }
        }
    }

    private fun setupEventHandlers() {
        recordButton.setOnClickListener {
            toggleRecording()
        }

        resetButton.setOnClickListener {
            resetCoordinates()
        }

        coordinateView.setOnCoordinateChangeListener { button, x, y ->
            updateCoordinate(button, x, y)
        }

        Timber.d("Event handlers setup complete")
    }

    private fun setupTabNavigation() {
        val adapter = InputFlingerPagerAdapter(this)
        viewPager.adapter = adapter

        TabLayoutMediator(tabLayout, viewPager) { tab, position ->
            tab.text = when (position) {
                0 -> "Coordinates"
                1 -> "Live Monitor"
                2 -> "Performance"
                3 -> "JNI Bridge"
                else -> "Tab $position"
            }
        }.attach()

        Timber.d("Tab navigation setup complete")
    }

    private fun toggleRecording() {
        isRecording = !isRecording
        recordButton.text = if (isRecording) "Stop Recording" else "Start Recording"

        if (isRecording) {
            startInputEventMonitoring()
        } else {
            stopInputEventMonitoring()
        }

        Timber.i("Recording toggled: $isRecording")
    }

    private fun startInputEventMonitoring() {
        recordingJob?.cancel()
        recordingJob = lifecycleScope.launch(Dispatchers.IO) {
            while (isActive && isRecording && jniInitialized) {
                try {
                    // Simulate input events for demo
                    val randomButton = InputButton.values().random()
                    val coords = inputCoordinateManager.getCoordinate(randomButton)

                    val event = com.demo.inputflinger.data.InputEvent(
                        button = randomButton,
                        x = coords.x + (Math.random() * 10 - 5).toFloat(),
                        y = coords.y + (Math.random() * 10 - 5).toFloat(),
                        timestamp = System.currentTimeMillis(),
                        latency = nativeGetInputLatency()
                    )

                    eventLogger.addEvent(event)

                    withContext(Dispatchers.Main) {
                        coordinateView.highlightButton(randomButton)
                        updateEventLog()
                    }

                    delay(800)
                } catch (e: Exception) {
                    Timber.e(e, "Error in input event monitoring")
                    break
                }
            }
        }
    }

    private fun stopInputEventMonitoring() {
        recordingJob?.cancel()
        recordingJob = null
        Timber.d("Input event monitoring stopped")
    }

    private fun startLatencyMonitoring() {
        latencyMonitoringJob?.cancel()
        latencyMonitoringJob = lifecycleScope.launch(Dispatchers.IO) {
            while (isActive && jniInitialized) {
                try {
                    val latency = nativeGetInputLatency()

                    withContext(Dispatchers.Main) {
                        latencyText.text = "${String.format("%.1f", latency)}ms"
                    }

                    delay(100)
                } catch (e: Exception) {
                    Timber.e(e, "Error in latency monitoring")
                    break
                }
            }
        }
    }

    private fun updateCoordinate(button: InputButton, x: Float, y: Float) {
        if (!jniInitialized) {
            Timber.w("JNI not initialized, cannot update coordinate")
            return
        }

        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val success = when (button.type) {
                    InputType.BUTTON -> nativeUpdateButtonCoords(button.code, x, y)
                    InputType.TRIGGER -> nativeUpdateTriggerCoords(button.code, x, y)
                }

                if (success) {
                    inputCoordinateManager.updateCoordinate(button, x, y)

                    withContext(Dispatchers.Main) {
                        coordinateView.updateCoordinate(button, x, y)
                        logCoordinateChange(button, x, y)
                    }

                    Timber.d("Coordinate updated: ${button.name} to ($x, $y)")
                } else {
                    Timber.w("Failed to update coordinate for ${button.name}")
                }
            } catch (e: Exception) {
                Timber.e(e, "Error updating coordinate")
            }
        }
    }

    private fun resetCoordinates() {
        inputCoordinateManager.resetToDefaults()
        coordinateView.resetCoordinates()

        // Update native coordinates
        lifecycleScope.launch(Dispatchers.IO) {
            InputButton.values().forEach { button ->
                val coords = inputCoordinateManager.getCoordinate(button)

                try {
                    when (button.type) {
                        InputType.BUTTON -> nativeUpdateButtonCoords(button.code, coords.x, coords.y)
                        InputType.TRIGGER -> nativeUpdateTriggerCoords(button.code, coords.x, coords.y)
                    }
                } catch (e: Exception) {
                    Timber.e(e, "Error resetting coordinate for ${button.name}")
                }
            }
        }

        Timber.i("Coordinates reset to defaults")
    }

    private fun updateStatus(status: String) {
        statusText.text = status
        val color = if (status.contains("Connected")) {
            ContextCompat.getColor(this, android.R.color.holo_green_dark)
        } else {
            ContextCompat.getColor(this, android.R.color.holo_red_dark)
        }
        statusText.setTextColor(color)
    }

    private fun updateEventLog() {
        val recentEvents = eventLogger.getRecentEvents(5)
        val logText = recentEvents.joinToString("\n") { event ->
            val timestamp = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
                .format(Date(event.timestamp))
            "$timestamp: ${event.button.name} (${event.x.toInt()}, ${event.y.toInt()}) - ${String.format("%.1f", event.latency)}ms"
        }
        eventLogText.text = logText
    }

    private fun logCoordinateChange(button: InputButton, x: Float, y: Float) {
        val timestamp = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
        val logEntry = "$timestamp: Updated ${button.name} to (${x.toInt()}, ${y.toInt()})"

        val currentLog = eventLogText.text.toString()
        eventLogText.text = if (currentLog.length > 500) {
            "$logEntry\n${currentLog.substring(0, 400)}"
        } else {
            "$logEntry\n$currentLog"
        }
    }

    override fun onDestroy() {
        super.onDestroy()

        // Cancel all coroutine jobs
        recordingJob?.cancel()
        latencyMonitoringJob?.cancel()
        isRecording = false

        // Cleanup JNI resources
        if (jniInitialized) {
            try {
                nativeCleanup()
            } catch (e: Exception) {
                Timber.e(e, "Error cleaning up JNI resources")
            }
        }

        Timber.i("MainActivity destroyed")
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)

        if (requestCode == PERMISSION_REQUEST_CODE) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                Toast.makeText(this, "Permission granted", Toast.LENGTH_SHORT).show()
                Timber.i("Required permission granted")
            } else {
                Toast.makeText(this, "Permission required for coordinate configuration", Toast.LENGTH_LONG).show()
                Timber.w("Required permission denied")
            }
        }
    }
}

/**
 * ViewPager2 Adapter for tab navigation
 */
class InputFlingerPagerAdapter(activity: FragmentActivity) : FragmentStateAdapter(activity) {

    override fun getItemCount(): Int = 4

    override fun createFragment(position: Int): Fragment {
        return when (position) {
            0 -> CoordinateConfigFragment()
            1 -> LiveMonitoringFragment()
            2 -> PerformanceFragment()
            3 -> JNIBridgeFragment()
            else -> Fragment()
        }
    }
}