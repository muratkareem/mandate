package io.horizontalsystems.walletkit.modules.mandate

import io.horizontalsystems.marketkit.models.BlockchainType
import io.horizontalsystems.walletkit.core.App
import io.horizontalsystems.walletkit.core.IAdapter
import io.horizontalsystems.walletkit.entities.Wallet
import kotlinx.coroutines.CancellationException

internal suspend fun estimateMandateProposal(wallet: Wallet, payment: MandateBoundPayment): MandateSdkProposal? {
    val adapter = App.adapterManager.getAdapterForWallet<IAdapter>(wallet) ?: return null
    if (wallet != activeZcashWallet() || wallet.token.blockchainType != BlockchainType.Zcash ||
        payment.payload.network != "mainnet" || App.lockGate.isLocked) return null
    val source = adapter as? MandateUnsignedProposalSource ?: return null
    return try {
        if (wallet != activeZcashWallet() || adapter !== App.adapterManager.getAdapterForWallet<IAdapter>(wallet)) return null
        val result = source.prepareMandateProposal(payment.payload.amountZatoshi, payment.payload.recipient, payment.payload.memo)
        if (wallet != activeZcashWallet() || adapter !== App.adapterManager.getAdapterForWallet<IAdapter>(wallet) ||
            App.lockGate.isLocked) null else result
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }
}
