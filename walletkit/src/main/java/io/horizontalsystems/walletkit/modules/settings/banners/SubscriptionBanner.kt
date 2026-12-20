package io.horizontalsystems.walletkit.modules.settings.banners

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import io.horizontalsystems.subscriptions.core.UserSubscriptionManager
import io.horizontalsystems.walletkit.R
import io.horizontalsystems.walletkit.core.ViewModelUiState
import io.horizontalsystems.walletkit.ui.compose.ComposeAppTheme
import io.horizontalsystems.walletkit.ui.compose.WalletUi
import kotlinx.coroutines.launch

@Composable
fun SubscriptionBanner(onClick: () -> Unit) {
    val viewModel = viewModel<SubscriptionBannerViewModel>()
    SubscriptionBannerView(
        onClick = onClick,
        hasFreeTrial = viewModel.uiState.hasFreeTrial
    )
}

@Composable
fun SubscriptionBannerView(
    onClick: () -> Unit,
    hasFreeTrial: Boolean
) {

    val colors = ComposeAppTheme.colors
    Row(
        modifier = Modifier
            .padding(horizontal = WalletUi.gutter)
            .fillMaxWidth()
            .clip(WalletUi.panel)
            .background(colors.lawrence)
            .border(WalletUi.hairline, colors.line, WalletUi.panel)
            .clickable(onClick = onClick)
            .padding(horizontal = WalletUi.gutter, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = stringResource(R.string.SettingsBanner_Premium),
                style = ComposeAppTheme.typography.headline2,
                color = colors.leah,
            )
            Text(
                text = stringResource(R.string.SettingsBanner_PremiumBannerDescription),
                style = ComposeAppTheme.typography.subheadR,
                color = colors.grey,
            )
            if (hasFreeTrial) {
                Text(
                    text = stringResource(R.string.SettingsBanner_PremiumTryFee),
                    style = ComposeAppTheme.typography.captionSB,
                    color = colors.jacob,
                )
            }
        }
        Icon(
            modifier = Modifier.size(20.dp),
            painter = painterResource(R.drawable.arrow_m_right_24),
            contentDescription = null,
            tint = colors.grey,
        )
    }
}

@Preview
@Composable
fun Preview_SubscriptionBanner() {
    ComposeAppTheme {
        SubscriptionBanner(
            onClick = {},
        )
    }
}

class SubscriptionBannerViewModel : ViewModelUiState<SubscriptionBannerUiState>() {
    private var hasFreeTrial = false

    init {
        viewModelScope.launch {
            hasFreeTrial = UserSubscriptionManager.hasFreeTrial()
            emitState()
        }
    }

    override fun createState() = SubscriptionBannerUiState(
        hasFreeTrial = hasFreeTrial
    )

}

data class SubscriptionBannerUiState(
    val hasFreeTrial: Boolean
)