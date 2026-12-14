package com.recall.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import com.recall.app.ui.RecallRoot

class MainActivity : ComponentActivity() {

    /** Topic to open, set when the app is launched from a topic notification. */
    private val pendingTopic = mutableStateOf<Long?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) readIntent(intent)
        setContent {
            RecallRoot(
                pendingTopic = pendingTopic.value,
                onTopicConsumed = { pendingTopic.value = null },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readIntent(intent)
    }

    private fun readIntent(intent: Intent?) {
        val id = intent?.getLongExtra(EXTRA_TOPIC_ID, -1L) ?: -1L
        if (id > 0) pendingTopic.value = id
    }

    companion object {
        const val EXTRA_TOPIC_ID = "com.recall.app.extra.TOPIC_ID"
    }
}
