package io.horizontalsystems.walletkit.modules.intro

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.horizontalsystems.walletkit.R
import io.horizontalsystems.walletkit.ui.compose.ComposeAppTheme
import io.horizontalsystems.walletkit.ui.compose.WalletUi
import io.horizontalsystems.walletkit.ui.compose.components.SliderIndicator
import io.horizontalsystems.walletkit.ui.compose.components.body_grey
import io.horizontalsystems.walletkit.ui.compose.components.title3_leah
import io.horizontalsystems.walletkit.uiv3.components.controls.HSButton
import kotlinx.coroutines.launch

@Composable
fun IntroScreen() {
    val viewModel = viewModel<IntroViewModel>(factory = IntroModule.Factory())
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState { viewModel.slides.size }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ComposeAppTheme.colors.tyler)
            .safeDrawingPadding()
            .padding(bottom = WalletUi.gutter),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        HorizontalPager(
            modifier = Modifier.weight(1f),
            state = pagerState,
        ) { index ->
            IntroSlide(viewModel.slides[index])
        }
        SliderIndicator(total = pagerState.pageCount, current = pagerState.currentPage)
        HSButton(
            modifier = Modifier.fillMaxWidth().padding(horizontal = WalletUi.gutter),
            title = stringResource(R.string.Button_Next),
            onClick = {
                if (pagerState.currentPage + 1 < pagerState.pageCount) {
                    scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                } else {
                    viewModel.onStartClicked()
                }
            },
        )
    }
}

@Composable
private fun IntroSlide(slide: IntroModule.IntroSliderData) {
    val image = if (isSystemInDarkTheme()) slide.imageDark else slide.imageLight
    BoxWithConstraints(
        modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        val artworkSize = minOf(maxWidth, maxHeight * 0.48f, 280.dp)
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Image(
                modifier = Modifier.size(artworkSize),
                painter = painterResource(image),
                contentDescription = null,
            )
            Spacer(Modifier.height(4.dp))
            title3_leah(text = stringResource(slide.title), textAlign = TextAlign.Center)
            body_grey(text = stringResource(slide.subtitle), textAlign = TextAlign.Center)
        }
    }
}
