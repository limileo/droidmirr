package com.localreceiver.screenshare

import android.os.Bundle
import android.view.View
import com.journeyapps.barcodescanner.CaptureActivity
import com.journeyapps.barcodescanner.DecoratedBarcodeView

class QrScanActivity : CaptureActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        findViewById<View>(R.id.cancelScanButton)?.setOnClickListener {
            setResult(RESULT_CANCELED)
            finish()
        }
    }

    override fun initializeContent(): DecoratedBarcodeView {
        setContentView(R.layout.activity_qr_scan)
        return findViewById(R.id.zxing_barcode_scanner)
    }
}
