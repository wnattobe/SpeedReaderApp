package com.speedreader.app.presentation.training.components

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun ResponsivePeripheralText(
    leftWords: String,
    centerWord: String,
    rightWords: String,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        val availableWidth = constraints.maxWidth.toFloat()
        val availableHeight = constraints.maxHeight.toFloat()
        val textMeasurer = rememberTextMeasurer()
        val density = LocalDensity.current.density
        
        val leftList = remember(leftWords) { leftWords.split(" ").filter { it.isNotBlank() } }
        val rightList = remember(rightWords) { rightWords.split(" ").filter { it.isNotBlank() } }
        
        val primaryColor = MaterialTheme.colorScheme.primary
        val onSurfaceColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)

        val resolved = remember(leftList, centerWord, rightList, availableWidth, availableHeight, density) {
            PeripheralLayoutCalculator.calculate(
                availableWidth = availableWidth,
                availableHeight = availableHeight,
                contentLeft = 0f,
                contentTop = 0f,
                leftWords = leftList,
                centerWord = centerWord,
                rightWords = rightList,
                initialFontSizeSp = 32f,
                density = density,
                measureTextSize = { text, sizeSp ->
                    val result = textMeasurer.measure(
                        text,
                        TextStyle(fontSize = sizeSp.sp, fontWeight = FontWeight.Normal)
                    ).size
                    Pair(result.width.toFloat(), result.height.toFloat())
                },
                measureCenterTextSize = { text, sizeSp ->
                    val result = textMeasurer.measure(
                        text,
                        TextStyle(fontSize = sizeSp.sp, fontWeight = FontWeight.Bold)
                    ).size
                    Pair(result.width.toFloat(), result.height.toFloat())
                }
            )
        }

        Layout(
            content = {
                resolved.leftWords.forEach { wordBound ->
                    Text(
                        text = wordBound.word,
                        fontSize = resolved.fontSizeSp.sp,
                        color = onSurfaceColor,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                
                Text(
                    text = resolved.centerWord.word,
                    fontSize = resolved.fontSizeSp.sp,
                    fontWeight = FontWeight.Bold,
                    color = primaryColor,
                    maxLines = 1,
                    softWrap = false
                )
                
                resolved.rightWords.forEach { wordBound ->
                    Text(
                        text = wordBound.word,
                        fontSize = resolved.fontSizeSp.sp,
                        color = onSurfaceColor,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        ) { measurables, constraints ->
            // Measure all items without constraints because we already ensured they fit
            val placeables = measurables.map { it.measure(Constraints()) }

            layout(constraints.maxWidth, constraints.maxHeight) {
                var index = 0
                
                // Place left words
                resolved.leftWords.forEach { wordBound ->
                    val p = placeables[index++]
                    p.place(x = wordBound.rect.left.toInt(), y = wordBound.rect.top.toInt())
                }
                
                // Place center word
                val centerP = placeables[index++]
                centerP.place(x = resolved.centerWord.rect.left.toInt(), y = resolved.centerWord.rect.top.toInt())
                
                // Place right words
                resolved.rightWords.forEach { wordBound ->
                    val p = placeables[index++]
                    p.place(x = wordBound.rect.left.toInt(), y = wordBound.rect.top.toInt())
                }
            }
        }
    }
}
