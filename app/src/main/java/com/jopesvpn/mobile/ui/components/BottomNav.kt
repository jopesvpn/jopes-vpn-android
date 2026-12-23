package com.jopesvpn.mobile.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jopesvpn.mobile.ui.theme.GlassState
import com.jopesvpn.mobile.ui.theme.JopesColors
import com.jopesvpn.mobile.ui.theme.glass
import kotlinx.coroutines.launch

enum class AppTab(val title: String, val icon: ImageVector) {
    Home("Главная", Icons.Rounded.Home),
    Servers("Серверы", Icons.Rounded.Public),
    Plan("Тариф", Icons.Rounded.WorkspacePremium),
    Settings("Меню", Icons.Rounded.Tune),
}

const val BOTTOM_NAV_HEIGHT_DP = 64
const val BOTTOM_NAV_INSET_DP = 12
const val BOTTOM_NAV_CONTENT_PADDING_DP = BOTTOM_NAV_HEIGHT_DP + BOTTOM_NAV_INSET_DP + 28

@Composable
fun BottomNav(
    selected: AppTab,
    onSelect: (AppTab) -> Unit,
    glass: GlassState,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val palette = JopesColors.palette
    val tabs = AppTab.entries
    val selectedIndex = tabs.indexOf(selected)
    val density = LocalDensity.current
    val pillWidth = 76.dp
    val pillOffset by animateDpAsState(
        targetValue = pillWidth * selectedIndex,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
        label = "navPill",
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(BOTTOM_NAV_HEIGHT_DP.dp)
                .shadow(20.dp, RoundedCornerShape(32.dp), clip = false, ambientColor = Color.Black, spotColor = Color.Black)
                .glass(glass, RoundedCornerShape(32.dp), blurRadius = 26.dp)
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        listOf(
                            if (palette.isLight) Color.White.copy(alpha = 0.8f) else Color.White.copy(alpha = 0.18f),
                            if (palette.isLight) Color.Black.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.04f),
                        )
                    ),
                    shape = RoundedCornerShape(32.dp),
                )
                .padding(4.dp),
        ) {
            Box(
                modifier = Modifier
                    .offset(x = pillOffset)
                    .width(pillWidth)
                    .height(BOTTOM_NAV_HEIGHT_DP.dp - 8.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(palette.brandTint)
                    .border(1.dp, palette.brandBorder, RoundedCornerShape(28.dp))
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                tabs.forEach { tab ->
                    NavItem(
                        tab = tab,
                        selected = tab == selected,
                        onClick = {
                            if (tab != selected) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelect(tab)
                        },
                        modifier = Modifier.width(pillWidth),
                    )
                }
            }
        }
    }
}

@Composable
private fun NavItem(tab: AppTab, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val palette = JopesColors.palette
    val scope = rememberCoroutineScope()
    val bounce = remember { Animatable(1f) }
    val tint by animateColorAsState(
        targetValue = if (selected) palette.brand else palette.textSecondary,
        animationSpec = tween(180),
        label = "navTint",
    )
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.06f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 420f),
        label = "navIconScale",
    )
    Column(
        modifier = modifier
            .height(BOTTOM_NAV_HEIGHT_DP.dp - 8.dp)
            .clip(RoundedCornerShape(28.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    scope.launch {
                        bounce.animateTo(0.9f, tween(70))
                        bounce.animateTo(1.06f, spring(dampingRatio = 0.55f, stiffness = 420f))
                        bounce.animateTo(1f, spring(dampingRatio = 0.7f, stiffness = 420f))
                    }
                    onClick()
                },
            )
            .padding(horizontal = 2.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = tab.icon,
            contentDescription = tab.title,
            tint = tint,
            modifier = Modifier
                .size(22.dp)
                .graphicsLayer {
                    scaleX = iconScale * bounce.value
                    scaleY = iconScale * bounce.value
                },
        )
        Box(Modifier.height(3.dp))
        Text(
            text = tab.title,
            color = tint,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
