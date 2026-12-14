package com.local.ldacsetter

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.card.MaterialCardView
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.android.material.materialswitch.MaterialSwitch

class MainActivity : AppCompatActivity() {

    private lateinit var cardsContainer: LinearLayout
    private lateinit var masterSwitch: MaterialSwitch

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) renderProfiles()
        else Toast.makeText(this, "Требуется разрешение Bluetooth!", Toast.LENGTH_LONG).show()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#121212"))
        }

        val mainColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(48, 48, 48, 32)
            setBackgroundColor(Color.parseColor("#1E1E1E"))
        }

        val titleText = TextView(this).apply {
            text = "LDAC Auto Setter"
            textSize = 20f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }

        masterSwitch = MaterialSwitch(this).apply {
            isChecked = LdacManager.isMasterEnabled(this@MainActivity)
            setOnCheckedChangeListener { _, isChecked ->
                LdacManager.setMasterEnabled(this@MainActivity, isChecked)
                val msg = if (isChecked) "Фоновая служба включена" else "Фоновая служба отключена"
                Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show()
            }
        }

        topBar.addView(titleText)
        topBar.addView(masterSwitch)
        mainColumn.addView(topBar)

        val scrollView = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }

        cardsContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 24, 32, 200)
        }
        scrollView.addView(cardsContainer)
        mainColumn.addView(scrollView)
        root.addView(mainColumn)

        val fab = FloatingActionButton(this).apply {
            setImageResource(android.R.drawable.ic_input_add)
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM or Gravity.END
            ).apply {
                setMargins(0, 0, 48, 48)
            }
            setOnClickListener { showAddDeviceDialog() }
        }
        root.addView(fab)

        setContentView(root)

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT)
            != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            renderProfiles()
        }
    }

    private fun renderProfiles() {
        cardsContainer.removeAllViews()
        val profiles = LdacManager.getProfiles(this)

        if (profiles.isEmpty()) {
            val emptyHint = TextView(this).apply {
                text = "Нет сохранённых профилей.\nНажмите «+», чтобы выбрать гарнитуру."
                textSize = 15f
                setTextColor(Color.GRAY)
                gravity = Gravity.CENTER
                setPadding(32, 120, 32, 32)
            }
            cardsContainer.addView(emptyHint)
            return
        }

        for (profile in profiles) {
            cardsContainer.addView(createProfileCard(profile, profiles))
        }
    }
    private fun createProfileCard(
        profile: DeviceProfile,
        allProfiles: MutableList<DeviceProfile>
    ): MaterialCardView {
        val card = MaterialCardView(this).apply {
            radius = 32f
            cardElevation = 4f
            setCardBackgroundColor(Color.parseColor("#242424"))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                setMargins(0, 0, 0, 28)
            }
        }

        val cardContent = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 32, 40, 28)
        }

        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val infoCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }

        val nameView = TextView(this).apply {
            text = profile.name
            textSize = 18f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
        }

        val macView = TextView(this).apply {
            text = profile.mac
            textSize = 13f
            setTextColor(Color.parseColor("#AAAAAA"))
        }

        infoCol.addView(nameView)
        infoCol.addView(macView)

        val deviceSwitch = MaterialSwitch(this).apply {
            isChecked = profile.enabled
            setOnCheckedChangeListener { _, isChecked ->
                profile.enabled = isChecked
                LdacManager.saveProfiles(this@MainActivity, allProfiles)
                if (isChecked) {
                    LdacManager.applyConfigForDevice(this@MainActivity, profile.mac, profile.mode)
                }
            }
        }

        headerRow.addView(infoCol)
        headerRow.addView(deviceSwitch)
        cardContent.addView(headerRow)

        val toggleGroup = MaterialButtonToggleGroup(this).apply {
            isSingleSelection = true
            isSelectionRequired = true
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                setMargins(0, 28, 0, 16)
            }
        }

        val btn606 = MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
            id = 100
            text = "48/24 (606)"
            textSize = 11f
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val btn48 = MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
            id = 101
            text = "48/24 (909)"
            textSize = 11f
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val btn96 = MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
            id = 102
            text = "96/24 (990)"
            textSize = 11f
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }

        toggleGroup.addView(btn606)
        toggleGroup.addView(btn48)
        toggleGroup.addView(btn96)

        val checkedId = when (profile.mode) {
            0 -> 100
            2 -> 102
            else -> 101
        }
        toggleGroup.check(checkedId)

        toggleGroup.addOnButtonCheckedListener { _, id, isChecked ->
            if (isChecked) {
                val newMode = when (id) {
                    100 -> 0
                    102 -> 2
                    else -> 1
                }
                profile.mode = newMode
                LdacManager.saveProfiles(this@MainActivity, allProfiles)
                if (profile.enabled && LdacManager.isMasterEnabled(this@MainActivity)) {
                    LdacManager.applyConfigForDevice(this@MainActivity, profile.mac, newMode) { applied ->
                        if (applied) {
                            Toast.makeText(this@MainActivity, "Применено к ${profile.name}", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
        }
        cardContent.addView(toggleGroup)

        val deleteBtn = MaterialButton(this, null, com.google.android.material.R.attr.borderlessButtonStyle).apply {
            text = "Delete"
            setTextColor(Color.parseColor("#FF6B6B"))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                gravity = Gravity.END
            }
            setOnClickListener {
                allProfiles.remove(profile)
                LdacManager.saveProfiles(this@MainActivity, allProfiles)
                renderProfiles()
            }
        }
        cardContent.addView(deleteBtn)

        card.addView(cardContent)
        return card
    }

    @SuppressLint("MissingPermission")
    private fun showAddDeviceDialog() {
        val btManager = getSystemService(BluetoothManager::class.java)
        val bondedDevices = btManager?.adapter?.bondedDevices?.toList() ?: emptyList()
        val existingMacs = LdacManager.getProfiles(this).map { it.mac.uppercase() }.toSet()

        val availableDevices = bondedDevices.filter { !existingMacs.contains(it.address.uppercase()) }

        if (availableDevices.isEmpty()) {
            Toast.makeText(this, "Нет новых спаренных Bluetooth-устройств", Toast.LENGTH_SHORT).show()
            return
        }

        val labels = availableDevices.map { "${it.name ?: "Unknown"}\n(${it.address})" }.toTypedArray()

        AlertDialog.Builder(this)
            .setTitle("Выберите гарнитуру")
            .setItems(labels) { _, which ->
                val selected = availableDevices[which]
                val profiles = LdacManager.getProfiles(this)
                val newProfile = DeviceProfile(
                    mac = selected.address,
                    name = selected.name ?: "Bluetooth Audio",
                    enabled = true,
                    mode = 1
                )
                profiles.add(newProfile)
                LdacManager.saveProfiles(this, profiles)
                renderProfiles()

                if (LdacManager.isMasterEnabled(this)) {
                    LdacManager.applyConfigForDevice(this, newProfile.mac, newProfile.mode)
                }
            }
            .setNegativeButton("Отмена", null)
            .show()
    }
}

