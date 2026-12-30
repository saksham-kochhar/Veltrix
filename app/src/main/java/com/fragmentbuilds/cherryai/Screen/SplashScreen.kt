package com.fragmentbuilds.cherryai.Screen

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.fragmentbuilds.cherryai.Authstate
import com.fragmentbuilds.cherryai.R
import com.fragmentbuilds.cherryai.cherryAiViewModel
import kotlinx.coroutines.delay


/**
 * The cherry logo as an outline only (no fill), fading off and on like the
 * ChatGPT launch screen. Artwork: res/drawable/ic_logo_outline.png.
 */
@Composable
fun BlinkingOutlineLogo(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "logoBlink")
    val alpha by transition.animateFloat(
        initialValue = 0.06f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "logoBlinkAlpha",
    )
    Image(
        painter = painterResource(R.drawable.ic_logo_outline),
        contentDescription = null,
        modifier = modifier.alpha(alpha),
    )
}

@Composable
fun SplashScreen() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            // Follows the app theme (light / dark / system), same colour as the app's pages.
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center,
    ) {
        BlinkingOutlineLogo(modifier = Modifier.size(150.dp))
    }
}

/**
 * Shows the splash on cold start until the saved session has been restored
 * (auth state leaves Loading). Shown at least [MIN_SPLASH_MS] so it never
 * flashes, and never longer than [MAX_SPLASH_MS] so a slow network can't trap
 * the user on it. Later Loading states (e.g. during sign-in) don't bring it back.
 */
@Composable
fun SplashGate(
    viewModel: cherryAiViewModel,
    content: @Composable () -> Unit,
) {
    val authState by viewModel.authstate.observeAsState(Authstate.Loading)
    var minTimePassed by remember { mutableStateOf(false) }
    var timedOut by remember { mutableStateOf(false) }
    var sessionResolved by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        delay(MIN_SPLASH_MS)
        minTimePassed = true
        delay(MAX_SPLASH_MS - MIN_SPLASH_MS)
        timedOut = true
    }
    LaunchedEffect(authState) {
        if (authState !is Authstate.Loading) sessionResolved = true
    }

    val showSplash = !(minTimePassed && (sessionResolved || timedOut))

    Box(modifier = Modifier.fillMaxSize()) {
        content()
        AnimatedVisibility(
            visible = showSplash,
            exit = fadeOut(animationSpec = tween(250)),
        ) {
            SplashScreen()
        }
    }
}

private const val MIN_SPLASH_MS = 1_200L
private const val MAX_SPLASH_MS = 5_000L
