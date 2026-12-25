package com.coveninja.cove.ui.components.media.action

import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import com.coveninja.cove.ui.CoveColors
import com.coveninja.cove.ui.icons.IconifyIcon

/** Half-star targets are separate accessible actions. Hover never writes a rating. */
@Composable fun RatingButton(modifier:Modifier=Modifier,currentRating:Double?=null,onStatusSelected:(Double?)->Unit) {
    var preview by remember(currentRating) { mutableStateOf<Double?>(null) }
    val shown=preview ?: currentRating
    Column(modifier,verticalArrangement=Arrangement.spacedBy(2.dp)) {
        Row(verticalAlignment=Alignment.CenterVertically) {
            repeat(5) { star ->
                Box(Modifier.size(32.dp,36.dp)) {
                    IconifyIcon("mingcute:star-line",Modifier.size(28.dp).align(Alignment.Center),tint=MaterialTheme.colorScheme.onSurfaceVariant)
                    val fill=((shown ?: 0.0)-star).coerceIn(0.0,1.0)
                    IconifyIcon("mingcute:star-fill",Modifier.size(28.dp).align(Alignment.Center)
                        .drawWithContent { clipRect(right=size.width*fill.toFloat()) { this@drawWithContent.drawContent() } },tint=CoveColors.Status.Rating)
                    Row(Modifier.fillMaxSize()) {
                        repeat(2) { half ->
                            val value=star+(half+1)/2.0
                            val interaction=remember { MutableInteractionSource() }
                            val hovered by interaction.collectIsHoveredAsState()
                            val focused by interaction.collectIsFocusedAsState()
                            val keyboardFocus=focused && LocalInputModeManager.current.inputMode==InputMode.Keyboard
                            LaunchedEffect(hovered) {if(hovered)preview=value else if(preview==value)preview=null}
                            Box(Modifier.weight(1f).fillMaxHeight().hoverable(interaction)
                                .border(1.dp,if(keyboardFocus)MaterialTheme.colorScheme.tertiary else androidx.compose.ui.graphics.Color.Transparent,androidx.compose.foundation.shape.RoundedCornerShape(6.dp))
                                .clickable(interactionSource=interaction,indication=null,role=Role.Button,onClickLabel="Rate $value stars") {onStatusSelected(value)}
                                .semantics {contentDescription="Rate $value stars";selected=currentRating==value})
                        }
                    }
                }
            }
        }
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            Text(when {shown==null->"Not rated";shown==0.0->"0 (legacy)";else->shown.toString().removeSuffix(".0").replace('.',',')},style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurface)
            TextButton(onClick={onStatusSelected(null)},enabled=currentRating!=null,contentPadding=PaddingValues(horizontal=4.dp,vertical=0.dp),modifier=Modifier.height(28.dp)) {Text("Remove rating",style=MaterialTheme.typography.labelSmall)}
        }
    }
}
