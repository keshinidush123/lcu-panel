package com.example.service

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Bundle

/**
 * 100% transparent helper activity with an isolated empty taskAffinity so requesting
 * system screen-capture consent for on-screen Smart Select never brings MainActivity
 * or the EdgeFlow app UI to the foreground.
 */
class ScreenCaptureActivity : Activity() {

    companion object {
        private const val REQ_MEDIA_PROJECTION = 8821
        const val EXTRA_PENDING_ACTION = "extra_pending_action"

        fun launch(context: Context, pendingAction: String? = null) {
            val intent = Intent(context, ScreenCaptureActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
                putExtra(EXTRA_PENDING_ACTION, pendingAction)
            }
            context.startActivity(intent)
        }
    }

    private var pendingAction: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
        pendingAction = intent?.getStringExtra(EXTRA_PENDING_ACTION)

        val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        @Suppress("DEPRECATION")
        startActivityForResult(mpm.createScreenCaptureIntent(), REQ_MEDIA_PROJECTION)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_MEDIA_PROJECTION) {
            if (resultCode == RESULT_OK && data != null) {
                EdgeOverlayService.deliverProjectionResult(this, resultCode, data, pendingAction)
            } else {
                EdgeOverlayService.notifyProjectionCancelled(this)
            }
        }
        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }
}
