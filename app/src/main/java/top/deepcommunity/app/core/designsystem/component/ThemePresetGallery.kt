package top.deepcommunity.app.core.designsystem.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import top.deepcommunity.app.core.designsystem.component.GlyphIcon as Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import top.deepcommunity.app.core.common.AppAccent
import top.deepcommunity.app.core.common.AppThemePreset
import top.deepcommunity.app.core.common.ThemePresetFamily
import top.deepcommunity.app.core.common.PresetGlowInk
import top.deepcommunity.app.core.common.themePresets
import top.deepcommunity.app.core.common.Pulse
import top.deepcommunity.app.core.common.effectiveAccent
import top.deepcommunity.app.core.common.communityMaterial
import top.deepcommunity.app.core.common.givePulse
import top.deepcommunity.app.core.common.presetGalleryColumns
import top.deepcommunity.app.core.designsystem.theme.DeepCorners
import top.deepcommunity.app.core.designsystem.theme.DeepMotion
import top.deepcommunity.app.core.designsystem.theme.DeepTheme

@Composable
internal fun ThemePresetGallery(selected: AppThemePreset, classicAccent: AppAccent, onSelect: (AppThemePreset) -> Unit) {
    val dark = DeepTheme.extended.dark
    val text = DeepTheme.extended.textSecondary
    val feedback = LocalHapticFeedback.current
    val families = ThemePresetFamily.entries
    var familyIndex by rememberSaveable { mutableIntStateOf(selected.family.ordinal) }
    val visiblePresets = remember(familyIndex) {
        themePresets(families.getOrElse(familyIndex) { selected.family })
    }
    Column(Modifier.fillMaxWidth().padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("主题预设", Modifier.semantics { heading() }, style = MaterialTheme.typography.titleSmall)
        Text("页面底色随深浅模式，主题色点亮按键和玻璃反光。", style = MaterialTheme.typography.bodySmall, color = text)
        GlassTabs(tabs = families.map { it.title },
            selectedIndex = familyIndex.coerceIn(families.indices), onSelect = { familyIndex = it })
        BoxWithConstraints(Modifier.fillMaxWidth().selectableGroup()) {
            val columns = presetGalleryColumns(maxWidth.value, LocalDensity.current.fontScale)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                visiblePresets.chunked(columns).forEach { choices ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        choices.forEach { preset ->
                            ThemePreviewCard(preset, dark, classicAccent, active = selected == preset,
                                modifier = Modifier.weight(1f)) {
                                if (preset != selected) {
                                    feedback.givePulse(Pulse.Selection)
                                    onSelect(preset)
                                }
                            }
                        }
                        repeat(columns - choices.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemePreviewCard(
    preset: AppThemePreset, dark: Boolean, classicAccent: AppAccent, active: Boolean,
    modifier: Modifier = Modifier, onClick: () -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val point = rememberGlassContact(source)
    val pressed by source.collectIsPressedAsState()
    val amount = animateFloatAsState(if (pressed) 1f else 0f, DeepMotion.press(pressed), label = "theme-preview-light")
    val colors = MaterialTheme.colorScheme
    val line = if (active) colors.primary.copy(alpha = .68f) else DeepTheme.extended.border
    val material = remember(preset, dark) { communityMaterial(preset, dark) }
    val ink = Color(effectiveAccent(preset, classicAccent).argb(dark))
    val glow = preset.interactionGlow(dark, effectiveAccent(preset, classicAccent))
    val swatch = glow?.let { Color(it) } ?: ink
    val swatchInk = if (glow != null) Color(PresetGlowInk) else Color(if (dark) material.base else material.face)
    val surface = Color(material.face)
    val wash = rememberCommunityWash(material)
    Column(modifier.clip(DeepCorners.Control).background(colors.surface)
        .border(if (active) 1.dp else .6.dp, line, DeepCorners.Control)
        .selectable(selected = active, interactionSource = source, indication = null,
            role = Role.RadioButton, onClick = onClick)
        .heightIn(min = 105.dp)
        .glassContactLight(dark, { point.value }, { amount.value }).padding(7.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(Modifier.fillMaxWidth().height(47.dp).clip(DeepCorners.Control).background(wash)
            .glassFaceLighting(GlassPlane.Panel, dark, opticalGain = .39f)) {
            Box(Modifier.align(Alignment.CenterStart).padding(start = 8.dp).fillMaxWidth(.55f)
                .height(26.dp).clip(DeepCorners.Control)
                .background(lerp(surface, Color(material.elevated), .22f))
                .glassPigmentedFace(GlassPigment.Selected, dark, enabled = glow != null,
                    color = glow?.let { Color(it) })
                .border(.5.dp, ink.copy(alpha = .22f), DeepCorners.Control)
                .padding(6.dp), contentAlignment = Alignment.TopStart) {
                Spacer(Modifier.fillMaxWidth(.66f).height(3.dp).background(ink.copy(alpha = .67f), DeepCorners.Pill))
            }
            Box(Modifier.align(Alignment.CenterEnd).padding(end = 8.dp).size(25.dp)
                .background(swatch, DeepCorners.Pill), contentAlignment = Alignment.Center) {
                ThemeCheckGlyph(active, swatchInk, Modifier.size(15.dp))
            }
        }
        Row(Modifier.padding(horizontal = 2.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(preset.title, modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold)
            if (active) Text("当前", color = colors.primary, style = MaterialTheme.typography.labelSmall)
        }
        Text(preset.subtitle, modifier = Modifier.padding(horizontal = 2.dp),
            style = MaterialTheme.typography.labelSmall, color = DeepTheme.extended.textSecondary)
    }
}
