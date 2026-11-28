package com.gymslut.app.core.designsystem.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.gymslut.app.core.designsystem.GeistSansFontFamily
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.preferences.ThemeMode

/**
 * Wordmark tipográfico oficial da marca: `gymslut.` em Geist Sans ExtraBold (800),
 * com `gym` em alto contraste neutro e `slut.` em acento primário.
 */
@Composable
fun GymSlutWordmark(
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 22.sp
) {
    val neutralColor = MaterialTheme.colorScheme.onBackground
    val accentColor = MaterialTheme.colorScheme.primary
    val text = buildAnnotatedString {
        withStyle(SpanStyle(color = neutralColor)) {
            append("gym")
        }
        withStyle(SpanStyle(color = accentColor)) {
            append("slut.")
        }
    }

    Text(
        text = text,
        modifier = modifier.semantics { contentDescription = "Gym Slut" },
        fontFamily = GeistSansFontFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = fontSize,
        letterSpacing = (-0.04f * fontSize.value).sp,
        maxLines = 1
    )
}

@Preview(name = "Wordmark Dark", showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun GymSlutWordmarkDarkPreview() {
    GymSlutTheme(themeMode = ThemeMode.DARK) {
        GymSlutWordmark()
    }
}

@Preview(name = "Wordmark Light", showBackground = true, backgroundColor = 0xFFFAFAFA)
@Composable
private fun GymSlutWordmarkLightPreview() {
    GymSlutTheme(themeMode = ThemeMode.LIGHT) {
        GymSlutWordmark()
    }
}
