package com.moviclub.app.core.designsystem.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.moviclub.app.R
import com.moviclub.app.core.theme.MoviClubTheme

/** Logotipo vetorial do MoviClub desenhado em [Canvas] usando um grid normalizado de 96x96. */
@Composable
fun MoviClubLogo(
    modifier: Modifier = Modifier,
    size: Dp = 96.dp
) {
    val appName = stringResource(id = R.string.app_name)
    val legColor = MaterialTheme.colorScheme.onSurface
    val accentColor = MaterialTheme.colorScheme.secondary

    Surface(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = appName },
        shape = RoundedCornerShape(size * 0.28f),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(size * 0.16f),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val scale = this.size.minDimension / 96f
                val offsetX = (this.size.width - 96f * scale) / 2f
                val offsetY = (this.size.height - 96f * scale) / 2f
                fun sx(x: Float) = offsetX + x * scale
                fun sy(y: Float) = offsetY + y * scale

                val leftLeg = Path().apply {
                    moveTo(sx(18f), sy(72f))
                    lineTo(sx(30f), sy(24f))
                    lineTo(sx(42f), sy(24f))
                    lineTo(sx(30f), sy(72f))
                    close()
                }
                val rightLeg = Path().apply {
                    moveTo(sx(54f), sy(72f))
                    lineTo(sx(66f), sy(24f))
                    lineTo(sx(78f), sy(24f))
                    lineTo(sx(66f), sy(72f))
                    close()
                }
                val centerChevron = Path().apply {
                    moveTo(sx(34f), sy(24f))
                    lineTo(sx(46f), sy(24f))
                    lineTo(sx(52f), sy(50f))
                    lineTo(sx(62f), sy(24f))
                    lineTo(sx(72f), sy(24f))
                    lineTo(sx(54f), sy(68f))
                    lineTo(sx(45f), sy(68f))
                    close()
                }
                val paceBar = Path().apply {
                    moveTo(sx(18f), sy(76f))
                    lineTo(sx(42f), sy(76f))
                    lineTo(sx(40f), sy(81f))
                    lineTo(sx(16f), sy(81f))
                    close()
                }

                drawPath(path = leftLeg, color = legColor)
                drawPath(path = rightLeg, color = legColor)
                drawPath(path = centerChevron, color = accentColor)
                drawPath(path = paceBar, color = accentColor)
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun MoviClubLogoPreview() {
    MoviClubTheme(darkTheme = false) {
        MoviClubLogo(modifier = Modifier.padding(16.dp))
    }
}

@Preview(showBackground = true)
@Composable
private fun MoviClubLogoDarkPreview() {
    MoviClubTheme(darkTheme = true) {
        MoviClubLogo(modifier = Modifier.padding(16.dp))
    }
}
