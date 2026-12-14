package com.youssef.sitara.ui.gate

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.youssef.sitara.R
import com.youssef.sitara.ui.theme.IosFonts
import com.youssef.sitara.ui.theme.SitaraButton
import com.youssef.sitara.ui.theme.hueGradient
import com.youssef.sitara.ui.theme.sitaraColors
import com.youssef.sitara.ui.theme.tapClickable

/**
 * The 18+ gate. It renders before anything else and nothing behind it is built until it is
 * passed: no catalogue request, no image, no player. The confirmation is remembered, and
 * Settings can bring this screen back.
 */
@Composable
fun GateScreen(onAccept: () -> Unit) {
    val colors = sitaraColors()
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(84.dp)
                .clip(CircleShape)
                .background(hueGradient("sitara")),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stringResource(R.string.gate_mark),
                color = Color.White,
                fontSize = 34.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = IosFonts
            )
        }
        Spacer(Modifier.height(22.dp))
        Text(
            text = stringResource(R.string.app_name),
            color = colors.ink,
            fontSize = 34.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = IosFonts
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.gate_age_line),
            color = colors.acc,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            fontFamily = IosFonts,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(18.dp))
        Text(
            text = stringResource(R.string.gate_body),
            color = colors.mute,
            fontSize = 14.sp,
            fontFamily = IosFonts,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(26.dp))
        SitaraButton(
            text = stringResource(R.string.gate_accept),
            onClick = onAccept
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = stringResource(R.string.gate_exit),
            color = colors.mute,
            fontSize = 14.sp,
            fontFamily = IosFonts,
            modifier = Modifier
                .clip(CircleShape)
                .tapClickable { (context as? Activity)?.finish() }
                .padding(horizontal = 16.dp, vertical = 8.dp)
        )
        Spacer(Modifier.height(26.dp))
        Text(
            text = stringResource(R.string.gate_provider),
            color = colors.mute,
            fontSize = 11.sp,
            fontFamily = IosFonts,
            textAlign = TextAlign.Center
        )
    }
}
