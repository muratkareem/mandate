package io.horizontalsystems.walletkit.modules.mandate

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.horizontalsystems.walletkit.R
import io.horizontalsystems.walletkit.ui.compose.ComposeAppTheme
import io.horizontalsystems.walletkit.ui.compose.WalletUi
import io.horizontalsystems.walletkit.ui.compose.components.HsDivider
import java.math.BigDecimal
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
internal fun ColumnScope.MandateHome() {
    val type = ComposeAppTheme.typography
    val colors = ComposeAppTheme.colors
    Spacer(Modifier.weight(1f))
    val markSize = if (LocalDensity.current.fontScale > 1.2f) 140.dp else 172.dp
    MandateMark(Modifier.align(Alignment.CenterHorizontally).size(markSize))
    Spacer(Modifier.height(WalletUi.sectionSpace))
    Text(
        stringResource(R.string.Mandate_HomeHeading),
        modifier = Modifier.semantics { heading() }.fillMaxWidth(),
        style = type.title3.copy(fontSize = 28.sp, lineHeight = 33.sp),
        textAlign = TextAlign.Center,
        color = colors.leah,
    )
    Text(
        stringResource(R.string.Mandate_HomeBody),
        modifier = Modifier.padding(top = 12.dp).fillMaxWidth(),
        style = type.bodyR.copy(lineHeight = 23.sp),
        textAlign = TextAlign.Center,
        color = colors.grey,
    )
    Spacer(Modifier.weight(1.5f))
    PaymentNote(R.string.Mandate_CommitteeQuorum)
}

@Composable
internal fun ColumnScope.MandateImport() {
    val colors = ComposeAppTheme.colors
    val type = ComposeAppTheme.typography
    Spacer(Modifier.weight(1f))
    Icon(
        painter = painterResource(R.drawable.file_24),
        contentDescription = null,
        tint = colors.jacob,
        modifier = Modifier.size(40.dp),
    )
    Text(stringResource(R.string.Mandate_ImportHeading), color = colors.leah,
        style = type.title3, modifier = Modifier.padding(top = 20.dp).semantics { heading() })
    Text(stringResource(R.string.Mandate_ImportBody), color = colors.grey,
        style = type.bodyR.copy(lineHeight = 24.sp), modifier = Modifier.padding(top = 12.dp))
    Spacer(Modifier.weight(2f))
    PaymentNote(R.string.Mandate_FileInfo)
}

@Composable
internal fun ColumnScope.MandateVerified(review: MandatePaymentReview) {
    val colors = ComposeAppTheme.colors
    val gap = if (LocalDensity.current.fontScale > 1.2f) 14.dp else WalletUi.sectionSpace
    Column(verticalArrangement = Arrangement.spacedBy(gap)) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            MandateStatus(R.string.Mandate_Verified, colors.remus)
            MandateAmount(review.payment, showSeal = true)
        }
        HsDivider()
        Committee(review)
    }
    Spacer(Modifier.weight(1f))
    PaymentNote(R.string.Mandate_Unsent)
}

@Composable
private fun PaymentNote(@StringRes label: Int) {
    Text(
        stringResource(label),
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        textAlign = TextAlign.Center,
        style = ComposeAppTheme.typography.subhead,
        color = ComposeAppTheme.colors.grey,
    )
}

@Composable
internal fun ColumnScope.MandateRejected(@StringRes reason: Int) {
    val colors = ComposeAppTheme.colors
    Spacer(Modifier.weight(1f))
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(painterResource(R.drawable.warning_outline_24), contentDescription = null, tint = colors.lucian)
            MandateStatus(R.string.Mandate_Rejected, colors.lucian)
        }
        Text(stringResource(reason), color = colors.leah, style = ComposeAppTheme.typography.title3)
    }
    Spacer(Modifier.weight(2f))
    PaymentNote(R.string.Mandate_Unsent)
}

@Composable
internal fun MandatePrepared(review: MandatePaymentReview) {
    val payment = review.payment
    val colors = ComposeAppTheme.colors
    MandateStatus(R.string.Mandate_Prepared, colors.jacob)
    Spacer(Modifier.height(8.dp))
    MandateTerms(payment) { Committee(review, Modifier.padding(top = 8.dp)) }
}

@Composable
internal fun MandateTerms(payment: MandatePayload, approvals: @Composable () -> Unit = {}) {
    val identifier = ComposeAppTheme.typography.identifier.copy(textDirection = TextDirection.Ltr)
    SelectionContainer {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            MandateAmount(payment)
            HsDivider()
            MandateField(R.string.Mandate_Recipient, payment.recipient, identifier)
            if (payment.memo.isNotEmpty()) MandateField(R.string.Mandate_Memo, payment.memo)
            MandateField(R.string.Mandate_Network, stringResource(R.string.Mandate_Mainnet))
            MandateField(R.string.Mandate_Expires, mandateExpiry.format(Instant.ofEpochSecond(payment.expiresAt)))
            HsDivider()
            approvals()
            MandateField(R.string.Mandate_CommitteeId, payment.committee, identifier.copy(fontSize = 14.sp))
            MandateField(R.string.Mandate_Reference, payment.id, identifier.copy(fontSize = 14.sp))
        }
    }
}

private val mandateExpiry = DateTimeFormatter.ofPattern("d MMM uuuu, HH:mm:ss 'UTC'", Locale.ENGLISH)
    .withZone(ZoneOffset.UTC)

@Composable
private fun MandateAmount(payment: MandatePayload, showSeal: Boolean = false) {
    val colors = ComposeAppTheme.colors
    val type = ComposeAppTheme.typography
    val amount = BigDecimal.valueOf(payment.amountZatoshi, 8).stripTrailingZeros().toPlainString()
    val compact = amount.length > 6
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(
                text = buildAnnotatedString {
                    append(amount)
                    withStyle(type.unit.copy(color = colors.grey).toSpanStyle()) { append(" " + payment.asset) }
                },
                style = (if (compact) type.title3 else type.figure).copy(
                    textDirection = TextDirection.Ltr, fontFeatureSettings = "tnum",
                ),
                color = colors.leah,
                modifier = Modifier.weight(1f),
            )
            if (showSeal && amount.length <= 5 && LocalDensity.current.fontScale <= 1.2f) {
                MandateMark(Modifier.size(60.dp), verified = true)
            }
        }
        Text(payment.purpose, color = colors.leah, style = type.body)
    }
}

@Composable
private fun Committee(review: MandatePaymentReview, modifier: Modifier = Modifier) {
    Committee(review.members, review.signers, modifier)
}

@Composable
internal fun Committee(members: List<String>, signers: List<String>, modifier: Modifier = Modifier) {
    val colors = ComposeAppTheme.colors
    val type = ComposeAppTheme.typography
    Column(modifier) {
        Text(
            stringResource(R.string.Mandate_Approvals),
            style = type.section, color = colors.leah,
            modifier = Modifier.semantics { heading() },
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                stringResource(R.string.Mandate_VerifiedCount, signers.size, members.size),
                style = type.subheadSB, color = if (signers.size >= MandatePolicy.REQUIRED_APPROVALS) colors.remus else colors.grey,
                modifier = Modifier.padding(end = 8.dp),
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (signers.size >= MandatePolicy.REQUIRED_APPROVALS) {
                    Icon(
                        painter = painterResource(R.drawable.icon_check_1_24),
                        contentDescription = stringResource(R.string.Mandate_ThresholdMet),
                        modifier = Modifier.size(18.dp),
                        tint = colors.remus
                    )
                }
                Text(
                    stringResource(R.string.Mandate_Threshold, MandatePolicy.REQUIRED_APPROVALS),
                    style = type.subhead, color = colors.grey,
                )
            }
        }
        members.forEachIndexed { index, member ->
            val verified = member in signers
            val line = colors.line
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) {}
                    .drawBehind {
                        val x = if (layoutDirection == androidx.compose.ui.unit.LayoutDirection.Ltr) {
                            14.dp.toPx()
                        } else {
                            size.width - 14.dp.toPx()
                        }
                        val gap = 15.dp.toPx()
                        if (index > 0) drawLine(line, Offset(x, 0f), Offset(x, center.y - gap), 1.dp.toPx())
                        if (index < members.lastIndex) {
                            drawLine(line, Offset(x, center.y + gap), Offset(x, size.height), 1.dp.toPx())
                        }
                    }
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (verified) {
                    MandateMark(Modifier.size(28.dp), verified = true)
                } else {
                    val neutral = colors.andy
                    Spacer(Modifier.size(28.dp).drawBehind {
                        drawCircle(neutral, 9.dp.toPx(), style = Stroke(1.dp.toPx()))
                        drawLine(neutral, Offset(center.x - 4.dp.toPx(), center.y),
                            Offset(center.x + 4.dp.toPx(), center.y), 1.5.dp.toPx())
                    })
                }
                Text(member, modifier = Modifier.weight(1f), style = type.subhead, color = colors.leah)
                Text(
                    stringResource(if (verified) R.string.Mandate_Signed else R.string.Mandate_Absent),
                    style = type.subhead, color = if (verified) colors.remus else colors.grey,
                    textAlign = TextAlign.End, modifier = Modifier.widthIn(max = 120.dp),
                )
            }
        }
    }
}

@Composable
private fun MandateStatus(@StringRes label: Int, color: Color) {
    Text(
        stringResource(label),
        modifier = Modifier.semantics {
            heading()
            liveRegion = LiveRegionMode.Polite
        },
        style = ComposeAppTheme.typography.section,
        color = color,
    )
}

@Composable
private fun MandateField(
    @StringRes label: Int,
    value: String,
    style: TextStyle = ComposeAppTheme.typography.bodyR
) {
    val colors = ComposeAppTheme.colors
    val type = ComposeAppTheme.typography
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(label), color = colors.grey, style = type.subhead)
        Text(value, color = colors.leah, style = style)
    }
}

@Composable
internal fun DraftNotice() {
    Text(
        text = stringResource(R.string.Mandate_DraftNotice),
        modifier = Modifier.padding(top = WalletUi.sectionSpace),
        style = ComposeAppTheme.typography.subhead,
        color = ComposeAppTheme.colors.grey,
    )
}
