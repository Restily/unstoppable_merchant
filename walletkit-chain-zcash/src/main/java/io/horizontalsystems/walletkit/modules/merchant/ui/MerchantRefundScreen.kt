package io.horizontalsystems.walletkit.modules.merchant.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import io.horizontalsystems.marketkit.models.Token
import io.horizontalsystems.walletkit.R
import io.horizontalsystems.walletkit.helpers.HudHelper
import io.horizontalsystems.walletkit.modules.enteraddress.EnterAddressScreen
import io.horizontalsystems.walletkit.modules.merchant.MerchantRefundViewModel
import io.horizontalsystems.walletkit.modules.merchant.RefundResult
import io.horizontalsystems.walletkit.modules.nav3.HSNavigation
import io.horizontalsystems.walletkit.modules.send.v2.SendV2Page
import kotlinx.coroutines.launch

@Composable
internal fun MerchantRefundScreen(
    viewModel: MerchantRefundViewModel,
    navigation: HSNavigation,
    token: Token,
    initialAddress: String?,
    onReady: (SendV2Page.Prefill) -> Unit,
) {
    val view = LocalView.current
    val coroutineScope = rememberCoroutineScope()
    var isPreparing by remember { mutableStateOf(false) }

    EnterAddressScreen(
        navigation = navigation,
        token = token,
        title = merchantTitle(stringResource(R.string.Merchant_Refund)),
        buttonTitle = stringResource(R.string.Button_Next),
        allowNull = false,
        initialAddress = initialAddress,
        description = viewModel.uiState.dueZatoshi?.let { stringResource(R.string.Merchant_RefundInfo, formatZec(it)) },
    ) { address, risky, owner ->
        if (address == null || isPreparing) return@EnterAddressScreen
        isPreparing = true
        coroutineScope.launch {
            try {
                when (val result = viewModel.prepare(address.hex)) {
                    is RefundResult.Ready ->
                        onReady(SendV2Page.Prefill(address, risky, owner, result.amount, result.memo, isLocked = true))

                    is RefundResult.Problem -> HudHelper.showErrorMessage(view, result.message())
                }
            } finally {
                isPreparing = false
            }
        }
    }
}

private fun RefundResult.Problem.message(): Int = when (this) {
    RefundResult.NotShielded -> R.string.Merchant_RefundNotShielded
    RefundResult.OwnAddress -> R.string.Merchant_RefundOwnAddress
    RefundResult.NotSpendable -> R.string.Merchant_RefundNotSpendable
    RefundResult.TooSmall -> R.string.Merchant_RefundTooSmall
    RefundResult.Failed -> R.string.Merchant_RefundFailed
}
