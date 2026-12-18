package com.example.ui.components

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.viewinterop.AndroidView
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoView

/**
 * Hosts Mozilla GeckoView inside Jetpack Compose and binds the active tab's RAM-only GeckoSession.
 */
@Composable
fun GeckoViewContainer(
    session: GeckoSession,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val geckoView = remember(context) {
        GeckoView(context).apply {
            coverUntilFirstPaint(0xFF080A0F.toInt())
        }
    }

    DisposableEffect(geckoView, session) {
        if (geckoView.session !== session) {
            geckoView.releaseSession()
            geckoView.setSession(session)
        }
        onDispose {
            if (geckoView.session === session) {
                geckoView.releaseSession()
            }
        }
    }

    AndroidView(
        factory = { geckoView },
        update = { view ->
            if (view.session !== session) {
                view.releaseSession()
                view.setSession(session)
            }
        },
        modifier = modifier
            .fillMaxSize()
            .testTag("geckoview_surface")
    )
}
