package top.deepcommunity.app.core.designsystem.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/** Size by role so a media tile, card, and floating sheet don't all look alike. */
internal object DeepCorners {
    val ControlRadius = 14.dp
    val MediaRadius = 12.dp
    val CardRadius = 20.dp
    val PanelRadius = 28.dp

    val Detail = RoundedCornerShape(8.dp)
    val Media = RoundedCornerShape(MediaRadius)
    val Control = RoundedCornerShape(ControlRadius)
    val Card = RoundedCornerShape(CardRadius)
    val Panel = RoundedCornerShape(PanelRadius)
    val Sheet = RoundedCornerShape(topStart = PanelRadius, topEnd = PanelRadius)
    val Pill = CircleShape

    val Material = Shapes(extraSmall = Detail, small = Media, medium = Control, large = Card, extraLarge = Panel)
}
