package app.moneytap.wear.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import app.moneytap.wear.wearApp

class WearMainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val start = intent.getStringExtra(EXTRA_ROUTE)
        setContent { MoneyTapWear(wearApp.repo, start) }
    }

    companion object {
        /** "keypad", "voice", or "preset:<id>" — used by tiles and complications. */
        const val EXTRA_ROUTE = "route"
    }
}
