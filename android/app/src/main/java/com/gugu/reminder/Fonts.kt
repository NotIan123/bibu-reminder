package com.gugu.reminder

import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight

/**
 * Nunito (SIL OFL, see assets/licenses/Nunito-OFL.txt): a rounded face for numbers, matching
 * the SF Rounded digits on iOS. Variable font, so each weight is a variation of one file.
 */
@OptIn(ExperimentalTextApi::class)
val RoundedNumbers = FontFamily(
    listOf(400, 600, 700, 800, 900).map { w ->
        Font(R.font.nunito, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
    }
)
