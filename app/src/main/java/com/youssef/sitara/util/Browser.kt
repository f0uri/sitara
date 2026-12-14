package com.youssef.sitara.util

import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * Opens a player address in the phone's own browser. No title and no extra are attached: the
 * browser tab carries the provider's page and nothing about this app.
 */
object Browser {
    fun open(context: Context, url: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
    }
}
