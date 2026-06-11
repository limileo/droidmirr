package com.localreceiver.screenshare

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions

class MainActivity : AppCompatActivity() {
    private lateinit var statusDot: View
    private lateinit var statusTitle: TextView
    private lateinit var statusDetail: TextView
    private lateinit var titleText: TextView
    private lateinit var scanButton: TextView
    private lateinit var footerText: TextView
    private lateinit var receiverLabel: TextView
    private lateinit var receiverValue: TextView
    private lateinit var sessionLabel: TextView
    private lateinit var sessionValue: TextView
    private lateinit var resolutionLabel: TextView
    private lateinit var smoothButton: TextView
    private lateinit var standardButton: TextView
    private lateinit var highButton: TextView
    private lateinit var languageButton: TextView
    private lateinit var startButton: TextView
    private lateinit var stopButton: TextView
    private lateinit var projectionManager: MediaProjectionManager

    private var currentPairing: PairingInfo? = null
    private var selectedQuality: String = QUALITY_STANDARD
    private var selectedLanguage: String = LANGUAGE_EN
    private var isSharing = false

    private val captureLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val pairing = currentPairing ?: return@registerForActivityResult
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            ScreenShareService.start(
                context = this,
                pairing = pairing.copy(quality = selectedQuality),
                resultCode = result.resultCode,
                data = result.data!!
            )
            isSharing = true
            updateUi()
        } else {
            statusTitle.text = text("permissionDenied")
            statusDetail.text = text("permissionDetail")
        }
    }

    private val scanLauncher = registerForActivityResult(ScanContract()) { result ->
        if (result.contents != null) {
            runCatching { PairingInfo.fromJson(result.contents) }
                .onSuccess { fillPairing(it) }
                .onFailure { toast(text("invalidQr")) }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        projectionManager = getSystemService(MediaProjectionManager::class.java)
        window.statusBarColor = SURFACE
        window.navigationBarColor = SURFACE
        setContentView(buildContentView())
        updateUi()
        requestOptionalPermissions()
    }

    private fun buildContentView(): View {
        val scrollView = ScrollView(this).apply {
            setBackgroundColor(SURFACE)
            isFillViewport = true
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), statusBarInset() + dp(24), dp(22), dp(22))
        }
        scrollView.addView(
            root,
            ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )

        val header = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            orientation = LinearLayout.HORIZONTAL
        }
        val appIcon = ImageView(this).apply {
            setImageResource(R.mipmap.ic_launcher)
        }
        header.addView(appIcon, LinearLayout.LayoutParams(dp(38), dp(38)))
        header.addView(space(dp(12), 1))
        titleText = TextView(this).apply {
            setTextColor(TEXT_PRIMARY)
            textSize = 22f
            typeface = Typeface.DEFAULT_BOLD
            includeFontPadding = false
        }
        header.addView(titleText, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        header.addView(space(dp(10), 1))
        languageButton = TextView(this).apply {
            gravity = Gravity.CENTER
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            minWidth = dp(54)
            minHeight = dp(34)
            setOnClickListener {
                selectedLanguage = if (selectedLanguage == LANGUAGE_ZH) LANGUAGE_EN else LANGUAGE_ZH
                applyLanguage()
            }
        }
        header.addView(languageButton, LinearLayout.LayoutParams(dp(54), dp(34)))
        root.addView(header)

        root.addView(space(1, dp(28)))
        root.addView(statusBlock())
        root.addView(space(1, dp(18)))

        scanButton = actionButton(
            text = "",
            backgroundColor = ACCENT,
            textColor = Color.rgb(4, 24, 12)
        ) { scanQr() }
        root.addView(scanButton)

        root.addView(space(1, dp(22)))
        root.addView(infoSection())
        root.addView(space(1, dp(18)))
        root.addView(qualitySection())
        root.addView(space(1, dp(22)))

        startButton = actionButton(
            text = "",
            backgroundColor = ACCENT,
            textColor = Color.rgb(4, 24, 12)
        ) { startSharing() }
        root.addView(startButton)

        root.addView(space(1, dp(12)))
        stopButton = actionButton(
            text = "",
            backgroundColor = DANGER,
            textColor = Color.WHITE
        ) { stopSharing() }
        root.addView(stopButton)

        root.addView(space(1, dp(18)))
        footerText = TextView(this).apply {
            setTextColor(TEXT_MUTED)
            textSize = 13f
            gravity = Gravity.CENTER
        }
        root.addView(footerText)

        applyLanguage()

        return scrollView
    }

    private fun statusBlock(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(8), dp(10), dp(8), dp(10))

            statusDot = View(this@MainActivity).apply {
                background = oval(ACCENT)
            }
            addView(statusDot, LinearLayout.LayoutParams(dp(14), dp(14)))
            addView(space(1, dp(12)))

            statusTitle = TextView(this@MainActivity).apply {
                setTextColor(TEXT_PRIMARY)
                textSize = 26f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                includeFontPadding = false
            }
            addView(statusTitle)

            addView(space(1, dp(8)))
            statusDetail = TextView(this@MainActivity).apply {
                setTextColor(TEXT_MUTED)
                textSize = 15f
                gravity = Gravity.CENTER
            }
            addView(statusDetail)
        }
    }

    private fun infoSection(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val receiverRow = infoRow()
            receiverLabel = receiverRow.label
            receiverValue = receiverRow.value
            addView(receiverRow.row, itParams())
            addView(space(1, dp(12)))
            val sessionRow = infoRow()
            sessionLabel = sessionRow.label
            sessionValue = sessionRow.value
            addView(sessionRow.row, itParams())
        }
    }

    private fun infoRow(): InfoRowViews {
        val labelView = TextView(this).apply {
            setTextColor(TEXT_DIM)
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            letterSpacing = 0.08f
        }
        val value = TextView(this).apply {
            text = "-"
            setTextColor(TEXT_PRIMARY)
            textSize = 16f
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.MIDDLE
        }
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = rounded(PANEL, dp(8))
            addView(labelView)
            addView(space(1, dp(5)))
            addView(value)
        }
        return InfoRowViews(row, labelView, value)
    }

    private fun qualitySection(): LinearLayout {
        val section = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        resolutionLabel = TextView(this).apply {
            setTextColor(TEXT_DIM)
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            letterSpacing = 0.08f
        }
        section.addView(resolutionLabel)
        section.addView(space(1, dp(8)))

        val toggle = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(4), dp(4), dp(4), dp(4))
            background = stroke(PANEL, BORDER, dp(8), 1)
        }
        smoothButton = qualityButton(QUALITY_SMOOTH)
        standardButton = qualityButton(QUALITY_STANDARD)
        highButton = qualityButton(QUALITY_HIGH)
        toggle.addView(smoothButton, LinearLayout.LayoutParams(0, dp(42), 1f))
        toggle.addView(space(dp(4), 1))
        toggle.addView(standardButton, LinearLayout.LayoutParams(0, dp(42), 1f))
        toggle.addView(space(dp(4), 1))
        toggle.addView(highButton, LinearLayout.LayoutParams(0, dp(42), 1f))
        section.addView(toggle)
        return section
    }

    private fun qualityButton(quality: String): TextView {
        return TextView(this).apply {
            gravity = Gravity.CENTER
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            setOnClickListener {
                if (isSharing) return@setOnClickListener
                selectedQuality = quality
                currentPairing = currentPairing?.copy(quality = quality)
                updateQualityButtons()
            }
        }
    }

    private fun actionButton(
        text: String,
        backgroundColor: Int,
        textColor: Int,
        onClick: () -> Unit
    ): TextView {
        return TextView(this).apply {
            this.text = text
            gravity = Gravity.CENTER
            textSize = 17f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(textColor)
            background = rounded(backgroundColor, dp(8))
            minHeight = dp(54)
            setOnClickListener { onClick() }
        }
    }

    private fun scanQr() {
        val options = ScanOptions()
            .setDesiredBarcodeFormats(ScanOptions.QR_CODE)
            .setPrompt(text("scanReceiverQr"))
            .setBeepEnabled(false)
            .setOrientationLocked(true)
            .setCaptureActivity(QrScanActivity::class.java)
        scanLauncher.launch(options)
    }

    private fun startSharing() {
        val pairing = currentPairing
        if (pairing == null) {
            toast(text("pairFirst"))
            return
        }
        currentPairing = pairing.copy(quality = selectedQuality)
        captureLauncher.launch(projectionManager.createScreenCaptureIntent())
    }

    private fun stopSharing() {
        ScreenShareService.stop(this)
        isSharing = false
        updateUi()
    }

    private fun fillPairing(pairing: PairingInfo) {
        currentPairing = pairing
        selectedQuality = pairing.quality
        isSharing = false
        updateUi()
    }

    private fun updateUi() {
        val pairing = currentPairing
        when {
            isSharing -> {
                statusDot.background = oval(ACCENT)
                statusTitle.text = text("sharingTitle")
                statusDetail.text = text("sharingDetail")
            }
            pairing != null -> {
                statusDot.background = oval(ACCENT)
                statusTitle.text = text("readyTitle")
                statusDetail.text = text("readyDetail")
            }
            else -> {
                statusDot.background = oval(Color.rgb(80, 89, 102))
                statusTitle.text = text("waitingTitle")
                statusDetail.text = text("waitingDetail")
            }
        }

        receiverValue.text = pairing?.wsUrl?.replace("ws://", "")?.removeSuffix("/signal") ?: "-"
        sessionValue.text = pairing?.sessionId ?: "-"
        startButton.isEnabled = pairing != null && !isSharing
        startButton.alpha = if (startButton.isEnabled) 1f else 0.45f
        stopButton.isEnabled = isSharing
        stopButton.alpha = if (stopButton.isEnabled) 1f else 0.35f
        updateQualityButtons()
    }

    private fun updateQualityButtons() {
        smoothButton.text = text("smooth")
        standardButton.text = text("standard")
        highButton.text = text("high")
        listOf(
            smoothButton to QUALITY_SMOOTH,
            standardButton to QUALITY_STANDARD,
            highButton to QUALITY_HIGH
        ).forEach { (button, quality) ->
            val selected = selectedQuality == quality
            button.background = rounded(if (selected) ACCENT else Color.TRANSPARENT, dp(6))
            button.setTextColor(if (selected) Color.rgb(4, 24, 12) else TEXT_MUTED)
            button.isEnabled = !isSharing
            button.alpha = if (button.isEnabled) 1f else 0.55f
        }
    }

    private fun applyLanguage() {
        titleText.text = text("appTitle")
        scanButton.text = text("scanQr")
        startButton.text = text("startSharing")
        stopButton.text = text("stop")
        footerText.text = text("footer")
        receiverLabel.text = text("receiver").uppercase()
        sessionLabel.text = text("session").uppercase()
        resolutionLabel.text = text("resolution").uppercase()
        updateLanguageButtons()
        updateUi()
    }

    private fun updateLanguageButtons() {
        languageButton.text = if (selectedLanguage == LANGUAGE_ZH) "ZH" else "EN"
        languageButton.background = rounded(PANEL, dp(8))
        languageButton.setTextColor(TEXT_PRIMARY)
    }

    private fun requestOptionalPermissions() {
        val permissions = buildList {
            add(Manifest.permission.CAMERA)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }.toTypedArray()

        if (permissions.isNotEmpty()) {
            ActivityCompat.requestPermissions(this, permissions, 100)
        }
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    private fun itParams(): LinearLayout.LayoutParams {
        return LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
    }

    private fun space(width: Int, height: Int): View {
        return View(this).apply {
            layoutParams = LinearLayout.LayoutParams(width, height)
        }
    }

    private fun rounded(color: Int, radius: Int): GradientDrawable {
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = radius.toFloat()
        }
    }

    private fun stroke(color: Int, strokeColor: Int, radius: Int, strokeWidth: Int): GradientDrawable {
        return GradientDrawable().apply {
            setColor(color)
            setStroke(dp(strokeWidth), strokeColor)
            cornerRadius = radius.toFloat()
        }
    }

    private fun oval(color: Int): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(color)
        }
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }

    private fun statusBarInset(): Int {
        val resourceId = resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (resourceId > 0) resources.getDimensionPixelSize(resourceId) else 0
    }

    private fun text(key: String): String {
        val zh = selectedLanguage == LANGUAGE_ZH
        return when (key) {
            "appTitle" -> "Droidmirr Screen"
            "scanQr" -> if (zh) "扫描二维码" else "Scan QR"
            "receiver" -> if (zh) "接收地址" else "Receiver"
            "session" -> if (zh) "会话" else "Session"
            "resolution" -> if (zh) "清晰度" else "Resolution"
            "smooth" -> if (zh) "流畅" else "Smooth"
            "standard" -> if (zh) "普通" else "Standard"
            "high" -> if (zh) "高清" else "High"
            "startSharing" -> if (zh) "开始共享" else "Start sharing"
            "stop" -> if (zh) "停止" else "Stop"
            "footer" -> if (zh) "扫描 Mac 端二维码后开始共享。" else "Scan the receiver QR code on your Mac, then start sharing."
            "waitingTitle" -> if (zh) "等待接收端" else "Waiting for receiver"
            "waitingDetail" -> if (zh) "扫描 Mac app 中的二维码。" else "Scan the QR code from the Mac app."
            "readyTitle" -> if (zh) "可以开始共享" else "Ready to share"
            "readyDetail" -> if (zh) "接收端已配对，准备好后开始。" else "Receiver paired. Start when you are ready."
            "sharingTitle" -> if (zh) "共享已启动" else "Sharing active"
            "sharingDetail" -> if (zh) "保持 Mac 接收端打开，连接就绪后会显示画面。" else "Keep the Mac receiver open. Video appears when the connection is ready."
            "permissionDenied" -> if (zh) "权限被拒绝" else "Permission denied"
            "permissionDetail" -> if (zh) "需要屏幕录制权限才能共享。" else "Screen capture permission is required to share."
            "invalidQr" -> if (zh) "无效的接收端二维码" else "Invalid receiver QR code"
            "pairFirst" -> if (zh) "请先配对接收端" else "Pair with the receiver first"
            "scanReceiverQr" -> if (zh) "扫描接收端二维码" else "Scan receiver QR"
            else -> key
        }
    }

    private data class InfoRowViews(
        val row: LinearLayout,
        val label: TextView,
        val value: TextView
    )
}

private val SURFACE = Color.rgb(16, 18, 20)
private val PANEL = Color.rgb(34, 40, 50)
private val BORDER = Color.rgb(60, 69, 82)
private val ACCENT = Color.rgb(16, 218, 94)
private val DANGER = Color.rgb(239, 68, 68)
private val TEXT_PRIMARY = Color.rgb(244, 247, 251)
private val TEXT_MUTED = Color.rgb(170, 180, 192)
private val TEXT_DIM = Color.rgb(127, 139, 153)
private const val LANGUAGE_EN = "en"
private const val LANGUAGE_ZH = "zh"
