package mega.privacy.android.app.appstate

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import mega.privacy.android.app.R

/**
 * Screen shown while the app state loads after the system splash screen is dismissed.
 *
 * It uses the same background, logo and logo size as `Theme.Mega.Starting`, so that the change
 * from the system splash screen to this screen is not visible. It reads the resources instead of
 * the app theme because the system splash screen also uses the resource configuration.
 */
@Composable
internal fun AppLoadingScreen(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colorResource(R.color.color_background_pageBackground)),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(R.drawable.ic_splash_logo),
            contentDescription = null,
            modifier = Modifier.size(288.dp),
        )
    }
}

@Preview
@Preview(uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun AppLoadingScreenPreview() {
    AppLoadingScreen()
}

