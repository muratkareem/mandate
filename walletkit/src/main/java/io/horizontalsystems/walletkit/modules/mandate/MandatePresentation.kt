package io.horizontalsystems.walletkit.modules.mandate

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import io.horizontalsystems.walletkit.R
import io.horizontalsystems.walletkit.ui.compose.ComposeAppTheme
import io.horizontalsystems.walletkit.ui.compose.WalletUi
import java.math.BigDecimal
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
internal fun MandateHome() {
    val colors = ComposeAppTheme.colors
    MandateContours()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        MandateHeading(R.string.Mandate_HomeHeading)
        MandateBody(R.string.Mandate_HomeBody)
    }
    Text(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.lawrence, WalletUi.control)
            .padding(horizontal = WalletUi.gutter, vertical = 12.dp),
        text = stringResource(R.string.Mandate_Demo),
        color = colors.grey,
        style = ComposeAppTheme.typography.subhead,
    )
}

@Composable
internal fun MandateImport() {
    val colors = ComposeAppTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .border(WalletUi.hairline, colors.line, WalletUi.panel)
            .background(colors.lawrence, WalletUi.panel)
            .padding(WalletUi.gutter),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            modifier = Modifier.size(WalletUi.iconSize),
            painter = painterResource(R.drawable.file_24),
            contentDescription = null,
            tint = colors.jacob,
        )
        MandateHeading(R.string.Mandate_ImportHeading)
        MandateBody(R.string.Mandate_ImportBody)
    }
}

@Composable
internal fun MandateVerified(review: MandatePaymentReview) {
    MandateStatus(R.string.Mandate_Verified, R.drawable.shield_check_filled_24, ComposeAppTheme.colors.remus)
    MandateAmount(review.payment)
    MandateApprovals(review)
}

@Composable
internal fun MandateRejected(@StringRes reason: Int) {
    val colors = ComposeAppTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.lucian.copy(alpha = 0.08f), WalletUi.panel)
            .border(WalletUi.hairline, colors.lucian.copy(alpha = 0.42f), WalletUi.panel)
            .padding(WalletUi.gutter),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        MandateStatus(R.string.Mandate_Rejected, R.drawable.warning_octagon_24, colors.lucian)
        Text(
            text = stringResource(reason),
            style = ComposeAppTheme.typography.headline1,
            color = colors.leah,
        )
    }
}

@Composable
internal fun MandatePrepared(review: MandatePaymentReview) {
    val payment = review.payment
    val colors = ComposeAppTheme.colors
    MandateStatus(R.string.Mandate_Prepared, R.drawable.file_24, colors.jacob)
    MandateAmount(payment)
    SelectionContainer {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            MandateField(R.string.Mandate_Recipient, payment.recipient, identifier = true)
            MandateField(R.string.Mandate_Network, stringResource(R.string.Mandate_Mainnet))
            MandateField(R.string.Mandate_Expires, mandateExpiry.format(Instant.ofEpochSecond(payment.expiresAt)))
            if (payment.memo.isNotEmpty()) MandateField(R.string.Mandate_Memo, payment.memo)
            MandateApprovals(review)
            MandateField(R.string.Mandate_Reference, payment.id, identifier = true)
        }
    }
}

private val mandateExpiry = DateTimeFormatter.ofPattern("d MMM uuuu, HH:mm:ss 'UTC'", Locale.ENGLISH)
    .withZone(ZoneOffset.UTC)

@Composable
private fun MandateAmount(payment: MandatePayload) {
    val colors = ComposeAppTheme.colors
    val amount = BigDecimal.valueOf(payment.amountZatoshi, 8).stripTrailingZeros().toPlainString()
    SelectionContainer {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.lawrence, WalletUi.panel)
                .border(WalletUi.hairline, colors.line, WalletUi.panel)
                .padding(WalletUi.gutter),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(stringResource(R.string.Mandate_Amount), color = colors.grey, style = ComposeAppTheme.typography.subhead)
            Text("$amount ZEC", color = colors.leah, style = ComposeAppTheme.typography.title1)
            Text(payment.purpose, color = colors.leah, style = ComposeAppTheme.typography.bodyR)
        }
    }
}

@Composable
private fun MandateApprovals(review: MandatePaymentReview) {
    val colors = ComposeAppTheme.colors
    val segmentShape = RoundedCornerShape(2.dp)
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.Mandate_Approvals),
            style = ComposeAppTheme.typography.subhead,
            color = colors.grey,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            repeat(review.committeeSize) { slot ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(5.dp)
                        .background(if (slot < review.approvalCount) colors.remus else colors.line, segmentShape),
                )
            }
        }
        Text(
            text = stringResource(R.string.Mandate_VerifiedCount, review.approvalCount, review.committeeSize),
            style = ComposeAppTheme.typography.headline2,
            color = colors.leah,
        )
        Text(
            text = stringResource(R.string.Mandate_Threshold, MandatePolicy.REQUIRED_APPROVALS),
            style = ComposeAppTheme.typography.subhead,
            color = colors.grey,
        )
        Text(review.approvers, color = colors.grey, style = ComposeAppTheme.typography.subheadR)
    }
}

@Composable
private fun MandateStatus(@StringRes label: Int, @DrawableRes icon: Int, color: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = color,
        )
        Text(
            text = stringResource(label),
            color = color,
            style = ComposeAppTheme.typography.headline2,
            modifier = Modifier.semantics { heading() },
        )
    }
}

@Composable
private fun MandateField(@StringRes label: Int, value: String, identifier: Boolean = false) {
    val colors = ComposeAppTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(stringResource(label), color = colors.grey, style = ComposeAppTheme.typography.subhead)
        Text(
            text = value,
            color = colors.leah,
            style = if (identifier) {
                ComposeAppTheme.typography.subheadR.copy(fontFamily = FontFamily.Monospace)
            } else {
                ComposeAppTheme.typography.bodyR
            },
        )
    }
}

@Composable
private fun MandateHeading(@StringRes label: Int) {
    Text(
        text = stringResource(label),
        style = ComposeAppTheme.typography.title3,
        color = ComposeAppTheme.colors.leah,
        modifier = Modifier.semantics { heading() },
    )
}

@Composable
private fun MandateBody(@StringRes copy: Int) {
    Text(
        text = stringResource(copy),
        style = ComposeAppTheme.typography.bodyR,
        color = ComposeAppTheme.colors.grey,
    )
}

@Composable
private fun MandateContours() {
    val colors = ComposeAppTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(136.dp)
            .background(colors.lawrence, WalletUi.panel)
            .border(WalletUi.hairline, colors.line, WalletUi.panel)
            .drawWithCache {
                val contour = Path().apply {
                    moveTo(19f, 71f)
                    cubicTo(29f, 48f, 24f, 19f, 71f, 19f)
                    cubicTo(103f, 19f, 127f, 0f, 152f, 21f)
                    cubicTo(174f, 40f, 140f, 51f, 167f, 68f)
                    cubicTo(199f, 87f, 175f, 116f, 145f, 119f)
                    cubicTo(104f, 123f, 101f, 104f, 76f, 116f)
                    cubicTo(46f, 132f, 6f, 105f, 19f, 71f)
                    close()
                }
                val scale = size.height / 148f
                val origin = Offset(size.width / 2f - 98f * scale, 5f * scale)
                onDrawBehind {
                    withTransform({
                        translate(origin.x, origin.y)
                        scale(scale, scale, Offset.Zero)
                    }) {
                        repeat(8) { index ->
                            val inset = 1f - index * 0.075f
                            withTransform({
                                translate(index * 1.25f, index * 0.55f)
                                scale(inset, inset, Offset(98f, 68f))
                            }) {
                                drawPath(
                                    path = contour,
                                    color = colors.jacob.copy(alpha = 0.32f + index * 0.065f),
                                    style = Stroke(width = 0.85f / (scale * inset)),
                                )
                            }
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(R.drawable.shield_24),
            contentDescription = null,
            tint = colors.jacob,
            modifier = Modifier.size(30.dp),
        )
    }
}
