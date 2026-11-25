package com.pico.theelectricfactory.vibelab.content

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.foundation.haptic.controllerHapticFeedback
import com.pico.spatial.ui.foundation.hover.spatialHoverEffect
import com.pico.spatial.ui.foundation.layout.offset
import com.pico.theelectricfactory.vibelab.R
import com.pico.theelectricfactory.vibelab.game.Difficulty
import com.pico.theelectricfactory.vibelab.theme.FredokaFontFamily
import com.pico.theelectricfactory.vibelab.theme.NotoSansScFontFamily
import com.pico.theelectricfactory.vibelab.theme.NunitoFontFamily

/*
 * The single place the panels' look is defined.
 *
 * Nothing below is specific to one panel: every panel is a [GlassPanel], and the rows inside it are
 * [DifficultyCard], [ActionButton], [CompactButton] and [StatTile]. They all read the constants here. Change a value
 * or a modifier chain in this file and every panel in the app follows — that is the point. Panel files
 * hold content and nothing else.
 *
 * The panels are designed in their own pixels. [fig] turns those into dp so the numbers below can be
 * read straight off the design.
 */

// ---------------------------------------------------------------------------------------------
// Tokens
// ---------------------------------------------------------------------------------------------

/** One design pixel in dp: the 720 px Menu and Win panels come out at 560 dp. */
private const val DESIGN_SCALE = 560f / 720f

private fun fig(px: Float): Dp = (px * DESIGN_SCALE).dp

private fun figSp(px: Float) = (px * DESIGN_SCALE).sp

/** The Menu and Win panels share one width so they line up when placed on top of one another. */
internal val PANEL_WIDTH = fig(720f)

/** The in-game panel is narrower: it only carries two numbers and a button. */
internal val HUD_PANEL_WIDTH = fig(540f)

/** How far a button or card stands off the panel: just enough to read as lifted. */
internal val FLOATING_CARD_Z_OFFSET = 8.dp

/** How far an icon or a label stands off the button it is on, on top of the button's own lift. */
private val CONTENT_Z_OFFSET = 4.dp

/** How long a panel takes to fade in or out. The Stage keeps a panel on until this has passed. */
internal const val PANEL_FADE_MS = 300

private val PANEL_SHAPE = RoundedCornerShape(fig(56f))
private val CARD_SHAPE = RoundedCornerShape(fig(32f))
private val CHIP_SHAPE = RoundedCornerShape(fig(20f))

// Fully opaque: the panels stand in front of the wall, and any see-through shows the cubes behind.
private val PANEL_BACKGROUND =
    Brush.verticalGradient(listOf(Color(0xFF2D1D74), Color(0xFF1A1047)))
private val PANEL_BORDER = Color.White.copy(alpha = 0.28f)

private val CARD_BORDER = Color.White.copy(alpha = 0.08f)
private val CARD_DEPTH_SHADOW = Color(0xFF0B0626).copy(alpha = 0.6f)

private val TEXT_WHITE = Color.White
private val TEXT_SOFT = Color(0xFFC9BEF2)
private val TEXT_LABEL = Color(0xFFA99BD9)


/**
 * How the panels' text is set in one language. English is the design as drawn. Chinese gets its own
 * face, since Fredoka and Nunito have no Chinese characters, and three adjustments so it reads as well:
 * - small text is never set under [minSize] design px: one Chinese character carries a whole word in
 *   dense strokes, and the design's tiniest caption sizes run them together;
 * - letter spacing is cut to [tracking] of the design's: the wide tracking of the design's capitals
 *   pulls Chinese text apart into loose characters;
 * - display text is one weight bolder, as Noto Sans SC is lighter than Fredoka at the same weight.
 */
private class PanelType(
    val display: FontFamily,
    val displayWeight: FontWeight,
    val body: FontFamily,
    val minSize: Float,
    val tracking: Float,
)

private val ENGLISH_TYPE = PanelType(FredokaFontFamily, FontWeight.SemiBold, NunitoFontFamily, minSize = 0f, tracking = 1f)
private val CHINESE_TYPE = PanelType(NotoSansScFontFamily, FontWeight.Bold, NotoSansScFontFamily, minSize = 16f, tracking = 0.25f)

private fun AppLanguage.type(): PanelType =
    when (this) {
        AppLanguage.English -> ENGLISH_TYPE
        AppLanguage.Chinese -> CHINESE_TYPE
    }

/** Titles and labels on buttons and cards, in the panels' language. */
@Composable
@ReadOnlyComposable
private fun display(size: Float, language: AppLanguage = LocalAppLanguage.current): TextStyle {
    val type = language.type()
    return TextStyle(
        fontFamily = type.display,
        fontWeight = type.displayWeight,
        fontSize = figSp(maxOf(size, type.minSize)),
    )
}

/** Eyebrows, subtitles and captions, in the panels' language. */
@Composable
@ReadOnlyComposable
private fun body(
    size: Float,
    weight: FontWeight = FontWeight.Bold,
    spacing: Float = 0f,
    language: AppLanguage = LocalAppLanguage.current,
): TextStyle {
    val type = language.type()
    return TextStyle(
        fontFamily = type.body,
        fontWeight = weight,
        fontSize = figSp(maxOf(size, type.minSize)),
        letterSpacing = (spacing * type.tracking * DESIGN_SCALE).sp,
    )
}

/** Numbers on their own — times, counts — which look the same in every language. */
private fun number(size: Float) =
    TextStyle(fontFamily = FredokaFontFamily, fontWeight = FontWeight.SemiBold, fontSize = figSp(size))

// ---------------------------------------------------------------------------------------------
// Panel
// ---------------------------------------------------------------------------------------------

/**
 * The surface every panel is built on: a near-opaque dark violet, so the text keeps its contrast
 * over any room, with a light edge.
 *
 * The recipe, in this order: `clip` first so the fill and the edge follow the rounded corners, then
 * the fill, then the border, then `padding` so the content clears the edge.
 *
 * [decoration] is drawn over the panel, outside the flow of [content], for things that sit at fixed
 * spots on it, such as the confetti on the Win panel.
 */
@Composable
internal fun GlassPanel(
    modifier: Modifier = Modifier,
    width: Dp = PANEL_WIDTH,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    decoration: @Composable BoxScope.() -> Unit = {},
    content: @Composable () -> Unit,
) {
    Box(
        modifier =
            modifier
                .width(width)
                .clip(PANEL_SHAPE)
                .background(PANEL_BACKGROUND)
                .border(fig(3f), PANEL_BORDER, PANEL_SHAPE)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(fig(40f), fig(40f), fig(40f), fig(44f)),
            verticalArrangement = Arrangement.spacedBy(fig(16f)),
            horizontalAlignment = horizontalAlignment,
        ) {
            content()
        }
        decoration()
    }
}

/**
 * Fades [content] in when [visible] turns true and out when it turns false. It always enters from
 * invisible, so a panel that is on show from the start fades in too.
 *
 * Only the content fades: the Stage must keep the panel's entity enabled for [PANEL_FADE_MS] after
 * [visible] goes false, or the fade-out never gets seen.
 */
@Composable
internal fun FadeInOut(visible: Boolean, content: @Composable () -> Unit) {
    val alpha = remember { Animatable(0f) }
    LaunchedEffect(visible) { alpha.animateTo(if (visible) 1f else 0f, tween(PANEL_FADE_MS)) }
    // Read in the layer block, so each frame of the fade redraws the panel and does not recompose it.
    Box(Modifier.graphicsLayer { this.alpha = alpha.value }) { content() }
}

/**
 * A panel's heading and an optional line under it. The game's name is not repeated here: the 3D title
 * always stands right above the panels.
 */
@Composable
internal fun PanelHeader(title: String, subtitle: String? = null) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(bottom = fig(8f)),
        verticalArrangement = Arrangement.spacedBy(fig(6f)),
    ) {
        Text(text = title, style = display(44f), color = TEXT_WHITE)
        if (subtitle != null) Text(text = subtitle, style = body(22f), color = TEXT_SOFT)
    }
}

/** A thin rule between a panel's choices and its action. */
@Composable
internal fun PanelDivider() {
    Box(Modifier.fillMaxWidth().height(fig(2f)).background(Color.White.copy(alpha = 0.1f)))
}

/** The win message: gold, with a hard shadow under it like the buttons have. */
@Composable
internal fun WinTitle(text: String) {
    Text(
        text = text,
        style =
            display(84f)
                .copy(
                    brush = Brush.verticalGradient(listOf(Color(0xFFFFF0A0), Color(0xFFFFB800))),
                    shadow = Shadow(Color(0xFFC77700), Offset(0f, 6f), blurRadius = 0f),
                ),
    )
}

/** The line under [WinTitle]. */
@Composable
internal fun WinSubtitle(text: String) {
    Text(text = text, style = body(24f), color = TEXT_SOFT)
}

/** Empty room at the top of the Win panel, where the star hangs. */
@Composable
internal fun HeroSpace() {
    Spacer(Modifier.height(fig(132f)))
}

// ---------------------------------------------------------------------------------------------
// Shared drawing
// ---------------------------------------------------------------------------------------------

/** The hard, unblurred shadow under a chunky control: the shape again, [depth] lower, in [color]. */
private fun Modifier.depthShadow(radius: Dp, color: Color, depth: Dp): Modifier = drawBehind {
    drawRoundRect(
        color = color,
        topLeft = Offset(0f, depth.toPx()),
        size = size,
        cornerRadius = CornerRadius(radius.toPx()),
    )
}

/** A soft halo around the shape, built from a few widening, fainter copies of it. */
private fun Modifier.glow(radius: Dp, color: Color): Modifier = drawBehind {
    val steps = 4
    for (i in steps downTo 1) {
        val grow = fig(6f).toPx() * i
        drawRoundRect(
            color = color.copy(alpha = color.alpha * 0.22f),
            topLeft = Offset(-grow, -grow),
            size = Size(size.width + grow * 2, size.height + grow * 2),
            cornerRadius = CornerRadius(radius.toPx() + grow),
        )
    }
}

/**
 * Everything a tappable thing on a panel shares: the controller's hover highlight, the press, and the
 * rumble.
 *
 * Tap works with no input plumbing anywhere: PICO OS delivers controller/hand ray hits on the Stage as
 * ordinary pointer events, and each `AttachmentPanel` is a real `ComposeView`, so from here on it is
 * plain Compose click handling. PICO OS composites the hover highlight outside the app process, so any
 * interactor — ray, hand, eye — triggers it without the app ever learning where the user is looking.
 * [spatialHoverEffect] goes before `clickable` so it covers the same area the click does.
 */
@Composable
private fun Modifier.tappable(onClick: () -> Unit): Modifier {
    val interactionSource = remember { MutableInteractionSource() }
    return spatialHoverEffect()
        .clickable(
            interactionSource = interactionSource,
            indication = LocalIndication.current,
            role = Role.Button,
            onClick = onClick,
        )
        .controllerHapticFeedback(interactionSource = interactionSource)
}

/** The chip a card or button carries its icon (or number) in. */
@Composable
private fun IconChip(size: Dp, background: Brush, content: @Composable () -> Unit) {
    Box(
        modifier = Modifier.offset(z = CONTENT_Z_OFFSET).size(size).clip(CHIP_SHAPE).background(background),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
private fun ChipIcon(resId: Int, size: Dp) {
    Icon(
        painter = painterResource(resId),
        contentDescription = null,
        modifier = Modifier.size(size),
        tint = Color.Unspecified,
    )
}

private fun gradient(top: Long, bottom: Long) =
    Brush.verticalGradient(listOf(Color(top), Color(bottom)))

// ---------------------------------------------------------------------------------------------
// Difficulty
// ---------------------------------------------------------------------------------------------

/** What colours a difficulty: its chip, its depth shadow and the pips that show how hard it is. */
private class DifficultyLook(val chipTop: Long, val chipBottom: Long, val pip: Long)

private fun Difficulty.look(): DifficultyLook =
    when (this) {
        Difficulty.Easy -> DifficultyLook(0xFF22E07A, 0xFF0E9F52, 0xFF22E07A)
        Difficulty.Medium -> DifficultyLook(0xFFFFB800, 0xFFC77700, 0xFFFFB800)
        Difficulty.Hard -> DifficultyLook(0xFFFF3D7F, 0xFFC2185B, 0xFFFF3D7F)
    }

private val SELECTED_EDGE = Color(0xFFFFB800)

/**
 * One row of the difficulty choice. The pair-count chip and the pips say how hard it is without
 * relying on colour, and the ring on the right is the radio: filled and ticked on the current choice.
 */
@Composable
internal fun DifficultyCard(level: Difficulty, selected: Boolean, onClick: () -> Unit) {
    val look = level.look()
    Row(
        modifier =
            Modifier.fillMaxWidth()
                // At least the design's height; taller only if a translation needs a second line.
                .heightIn(min = fig(120f))
                // Real depth: the card sits proud of the panel's surface.
                .offset(z = FLOATING_CARD_Z_OFFSET)
                .then(if (selected) Modifier.glow(fig(32f), SELECTED_EDGE.copy(alpha = 0.35f)) else Modifier)
                .depthShadow(
                    fig(32f),
                    if (selected) Color(0xFFC77700).copy(alpha = 0.9f) else CARD_DEPTH_SHADOW,
                    fig(6f),
                )
                .clip(CARD_SHAPE)
                .background(if (selected) gradient(0xFF3A2A86, 0xFF2C1F6E) else gradient(0xFF33257A, 0xFF2A1E68))
                .then(if (selected) Modifier.background(SELECTED_EDGE.copy(alpha = 0.22f)) else Modifier)
                .border(
                    if (selected) fig(4f) else fig(2f),
                    if (selected) SELECTED_EDGE else CARD_BORDER,
                    CARD_SHAPE,
                )
                .tappable(onClick)
                .padding(start = fig(20f), end = fig(28f)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(fig(24f)),
    ) {
        Box(
            modifier =
                Modifier.offset(z = CONTENT_Z_OFFSET)
                    .size(fig(80f))
                    .depthShadow(fig(24f), Color(look.chipBottom), fig(5f))
                    .clip(RoundedCornerShape(fig(24f)))
                    .background(gradient(look.chipTop, look.chipBottom)),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(text = "${level.pairs}", style = number(38f), color = TEXT_WHITE)
                Text(
                    text = text(R.string.difficulty_pairs_label),
                    style = body(13f, FontWeight.Black, spacing = 1.3f),
                    color = Color.White.copy(alpha = 0.9f),
                )
            }
        }
        Column(
            modifier = Modifier.weight(1f).offset(z = CONTENT_Z_OFFSET),
            verticalArrangement = Arrangement.spacedBy(fig(2f)),
        ) {
            Text(text = level.label(), style = display(34f), color = TEXT_WHITE)
            Text(
                text = text(R.string.difficulty_details, level.pairs, level.columns, level.rows),
                style = body(21f),
                color = TEXT_SOFT,
            )
        }
        Row(
            modifier = Modifier.offset(z = CONTENT_Z_OFFSET),
            horizontalArrangement = Arrangement.spacedBy(fig(6f)),
        ) {
            repeat(3) { index ->
                Box(
                    Modifier.width(fig(10f))
                        .height(fig(28f))
                        .clip(RoundedCornerShape(fig(5f)))
                        .background(
                            if (index <= level.ordinal) Color(look.pip) else Color.White.copy(alpha = 0.15f)
                        )
                )
            }
        }
        Box(
            modifier =
                Modifier.offset(z = CONTENT_Z_OFFSET)
                    .size(fig(44f))
                    .clip(CircleShape)
                    .then(if (selected) Modifier.background(SELECTED_EDGE) else Modifier)
                    .border(
                        fig(3f),
                        if (selected) Color.Transparent else Color.White.copy(alpha = 0.3f),
                        CircleShape,
                    ),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) ChipIcon(R.drawable.ic_check, fig(30f))
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Buttons
// ---------------------------------------------------------------------------------------------

/**
 * The kinds of [CompactButton]: [Secondary] for moving around (settings, back, the menu) and [Danger]
 * for leaving (quit). Each one carries its own colours and icon, so the same action looks the same on
 * every panel.
 */
internal enum class ButtonKind(val edge: Color, val label: Color, val icon: Int, val tintIcon: Boolean) {
    Secondary(edge = Color.White.copy(alpha = 0.16f), label = TEXT_SOFT, icon = R.drawable.ic_home, tintIcon = true),
    Danger(
        edge = Color(0xFFFF4D6D).copy(alpha = 0.35f),
        label = Color(0xFFFF8FA3),
        icon = R.drawable.ic_exit,
        tintIcon = false,
    ),
}

/**
 * The panel's main action — one per panel, always this gold button: start, play again, got it. Every
 * other action is a [CompactButton]. Prefer these over SpatialUI's `Button`, which reads as a flat
 * control next to the panel's chunky cards.
 *
 * Order in the chain matters: the depth shadow goes first, outside the `clip`, so the clip does not
 * cut it off; then the fill follows the rounded corners; then [tappable] covers the same area as the
 * button.
 */
@Composable
internal fun ActionButton(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: Int = R.drawable.ic_play,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                // At least the design's height; taller only if a translation needs a second line.
                .heightIn(min = fig(108f))
                .offset(z = FLOATING_CARD_Z_OFFSET)
                .depthShadow(fig(32f), Color(0xFFC77700), fig(8f))
                .clip(CARD_SHAPE)
                .background(gradient(0xFFFFE36B, 0xFFFFB800))
                .tappable(onClick)
                .padding(start = fig(24f), end = fig(32f)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(fig(20f)),
    ) {
        IconChip(fig(60f), gradient(0xFF7B4DFF, 0xFF4A22C9)) { ChipIcon(icon, fig(34f)) }
        Column(modifier = Modifier.weight(1f).padding(vertical = fig(12f)).offset(z = CONTENT_Z_OFFSET)) {
            Text(text = title, style = display(32f), color = Color(0xFF3A189E))
            Text(text = subtitle, style = body(20f), color = Color(0xFF6B4A00))
        }
    }
}

/**
 * Every action that is not the panel's main one, kept quiet so it never competes with the
 * [ActionButton]: low, with no subtitle, a faint fill and a thin edge, and its icon and label in the
 * kind's colour. They always sit in a [ButtonRow], so they line up the same way on every panel.
 */
@Composable
internal fun CompactButton(
    kind: ButtonKind,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: Int = kind.icon,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = fig(72f))
                .offset(z = CONTENT_Z_OFFSET)
                .clip(CARD_SHAPE)
                .background(Color.White.copy(alpha = 0.05f))
                .border(fig(2f), kind.edge, CARD_SHAPE)
                .tappable(onClick)
                .padding(horizontal = fig(20f), vertical = fig(10f)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(fig(12f), Alignment.CenterHorizontally),
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            modifier = Modifier.size(fig(28f)),
            tint = if (kind.tintIcon) kind.label else Color.Unspecified,
        )
        Text(text = title, style = body(24f, FontWeight.ExtraBold), color = kind.label)
    }
}

/** The row of [CompactButton]s under a panel's main action; each takes `Modifier.weight(1f)`, so one alone fills it. */
@Composable
internal fun ButtonRow(content: @Composable RowScope.() -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(fig(20f)), content = content)
}

// ---------------------------------------------------------------------------------------------
// Settings
// ---------------------------------------------------------------------------------------------

/** The small caps label over one setting, in the same style as a stat's label. */
@Composable
internal fun SettingLabel(text: String) {
    Text(
        text = text,
        style = body(18f, FontWeight.Black, spacing = 2.16f),
        color = TEXT_LABEL,
        modifier = Modifier.padding(top = fig(8f)),
    )
}

/** How many steps a volume has between silent and full. */
private const val VOLUME_STEPS = 10

/**
 * A volume, from 0 to 1, in [VOLUME_STEPS] steps: a minus and a plus chip either side of a row of
 * bars, the lit ones showing the level, and the level in figures. Tapping a bar sets the volume to it
 * (tapping the lowest lit one again turns it off), so it works with one tap from any distance —
 * no dragging a small knob with a ray.
 */
@Composable
internal fun VolumeControl(level: Float, onChange: (Float) -> Unit) {
    val steps = (level * VOLUME_STEPS).roundToInt().coerceIn(0, VOLUME_STEPS)
    fun set(step: Int) = onChange(step.coerceIn(0, VOLUME_STEPS).toFloat() / VOLUME_STEPS)
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .offset(z = FLOATING_CARD_Z_OFFSET)
                .clip(CARD_SHAPE)
                .background(gradient(0xFF2A1E68, 0xFF221756))
                .border(fig(2f), CARD_BORDER, CARD_SHAPE)
                .padding(fig(16f)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(fig(14f)),
    ) {
        StepChip("−") { set(steps - 1) }
        Row(
            modifier = Modifier.weight(1f).offset(z = CONTENT_Z_OFFSET),
            horizontalArrangement = Arrangement.spacedBy(fig(6f)),
            verticalAlignment = Alignment.Bottom,
        ) {
            repeat(VOLUME_STEPS) { i ->
                val lit = i < steps
                Box(
                    Modifier.weight(1f)
                        // The bars climb a little, like a volume meter.
                        .height(fig(26f + i * 3f))
                        .clip(RoundedCornerShape(fig(8f)))
                        .background(
                            if (lit) Brush.verticalGradient(listOf(Color(0xFFA6F75A), Color(0xFF22E07A)))
                            else SolidColor(Color.White.copy(alpha = 0.12f))
                        )
                        .tappable { set(if (i == 0 && steps == 1) 0 else i + 1) }
                )
            }
        }
        StepChip("+") { set(steps + 1) }
        Text(
            text = "${steps * (100 / VOLUME_STEPS)}%",
            style = number(30f).copy(fontFeatureSettings = "tnum"),
            color = TEXT_WHITE,
            modifier = Modifier.width(fig(92f)).offset(z = CONTENT_Z_OFFSET),
        )
    }
}

/** A round − or + button beside a volume. */
@Composable
private fun StepChip(sign: String, onClick: () -> Unit) {
    Box(
        modifier =
            Modifier.offset(z = CONTENT_Z_OFFSET)
                .size(fig(60f))
                .depthShadow(fig(20f), Color(0xFF2E1494), fig(4f))
                .clip(CHIP_SHAPE)
                .background(gradient(0xFF7B4DFF, 0xFF5530D6))
                .tappable(onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = sign, style = number(40f), color = TEXT_WHITE)
    }
}

/** One numbered step of the how-to-play instructions. */
@Composable
internal fun HowToStep(number: Int, text: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(fig(20f)),
    ) {
        Box(
            modifier =
                Modifier.offset(z = CONTENT_Z_OFFSET)
                    .size(fig(52f))
                    .depthShadow(fig(16f), Color(0xFFC77700), fig(4f))
                    .clip(CHIP_SHAPE)
                    .background(TAG_BACKGROUND),
            contentAlignment = Alignment.Center,
        ) {
            Text(text = "$number", style = number(30f), color = TAG_TEXT)
        }
        Text(text = text, style = body(22f), color = TEXT_WHITE, modifier = Modifier.weight(1f))
    }
}

// ---------------------------------------------------------------------------------------------
// Language
// ---------------------------------------------------------------------------------------------

/**
 * Settings side by side in one row, so a short control does not take a row of its own and the panel
 * stays short (a wrapped panel's window is capped in height). Each one is a [SettingCell].
 */
@Composable
internal fun SettingsRow(content: @Composable RowScope.() -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(fig(24f)), content = content)
}

/** One setting in a [SettingsRow]: its label over its control. */
@Composable
internal fun RowScope.SettingCell(label: String, content: @Composable () -> Unit) {
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(fig(16f))) {
        SettingLabel(label)
        content()
    }
}

/**
 * The language choice: a small pill with one segment per language, the current one filled gold like
 * the "new record" tag. Each segment is written in its own language and face, so a player who cannot
 * read the current one still finds theirs.
 */
@Composable
internal fun LanguageToggle(selected: AppLanguage, onSelect: (AppLanguage) -> Unit) {
    PillToggle(
        options = AppLanguage.entries.map { language -> text(language.toggleLabel) to language },
        selected = selected,
        onSelect = onSelect,
    )
}

/** An on/off setting, in the same pill as the language: ON and OFF, the current one filled gold. */
@Composable
internal fun OnOffToggle(on: Boolean, onChange: (Boolean) -> Unit) {
    PillToggle(
        options = listOf(text(R.string.toggle_on) to true, text(R.string.toggle_off) to false),
        selected = on,
        onSelect = onChange,
        labelLanguage = { null },
    )
}

/**
 * The pill both toggles are made of: one segment per option, the selected one filled gold. Each
 * label is set in [labelLanguage]'s face; by default, the language an option is itself.
 */
@Composable
private fun <T> PillToggle(
    options: List<Pair<String, T>>,
    selected: T,
    onSelect: (T) -> Unit,
    labelLanguage: (T) -> AppLanguage? = { it as? AppLanguage },
) {
    Row(
        modifier =
            Modifier.offset(z = FLOATING_CARD_Z_OFFSET)
                .clip(CircleShape)
                .background(Color(0xFF140C33))
                .border(fig(2f), CARD_BORDER, CircleShape)
                .padding(fig(4f)),
        horizontalArrangement = Arrangement.spacedBy(fig(4f)),
    ) {
        options.forEach { (label, option) ->
            val isSelected = option == selected
            val language = labelLanguage(option)
            Text(
                text = label,
                style = body(18f, FontWeight.Black, spacing = 1.8f, language = language ?: LocalAppLanguage.current),
                color = if (isSelected) TAG_TEXT else TEXT_SOFT,
                modifier =
                    Modifier.offset(z = CONTENT_Z_OFFSET)
                        .clip(CircleShape)
                        .then(if (isSelected) Modifier.background(TAG_BACKGROUND) else Modifier)
                        .tappable { onSelect(option) }
                        .padding(fig(18f), fig(6f)),
            )
        }
    }
}

private val AppLanguage.toggleLabel: Int
    get() =
        when (this) {
            AppLanguage.English -> R.string.language_english
            AppLanguage.Chinese -> R.string.language_chinese
        }

// ---------------------------------------------------------------------------------------------
// Stats
// ---------------------------------------------------------------------------------------------

/** The read-only values a panel shows, each with its own icon, colour and label. */
internal enum class StatKind(
    @StringRes val label: Int,
    val icon: Int,
    val chipTop: Long,
    val chipBottom: Long,
    val valueSize: Float,
) {
    Pairs(R.string.stat_pairs, R.drawable.ic_cards, 0xFF22E07A, 0xFF0E9F52, 52f),
    Timer(R.string.stat_timer, R.drawable.ic_clock, 0xFF2BB3FF, 0xFF1477C2, 52f),
    Result(R.string.stat_your_time, R.drawable.ic_clock, 0xFFFFB800, 0xFFC77700, 52f),
    Best(R.string.stat_best, R.drawable.ic_clock, 0xFFCC00FF, 0xFFC70099, 52f),
}

private val BADGE_COLOR = Color(0xFF22E07A)

/** The "new record" tag: the same gold as the primary button, so it reads as good news. */
private val TAG_BACKGROUND = gradient(0xFFFFE36B, 0xFFFFB800)
private val TAG_TEXT = Color(0xFF3A189E)

/**
 * A read-only card showing one value under a small label. [progress], from 0 to 1, adds a bar under
 * the value; [badge] adds a pill at the end of the row, such as the level just played; [tag] adds a
 * gold pill right after the value, such as "new record".
 *
 * The value uses tabular figures so the timer does not jitter as its digits change.
 */
@Composable
internal fun StatTile(
    kind: StatKind,
    value: String,
    progress: Float? = null,
    badge: String? = null,
    tag: String? = null,
) {
    Column(
        modifier =
            Modifier.fillMaxWidth()
                .offset(z = FLOATING_CARD_Z_OFFSET)
                .clip(CARD_SHAPE)
                .background(gradient(0xFF2A1E68, 0xFF221756))
                .border(fig(2f), CARD_BORDER, CARD_SHAPE)
                .padding(fig(24f), fig(16f)),
        verticalArrangement = Arrangement.spacedBy(fig(16f)),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(fig(20f))) {
            Box(
                modifier =
                    Modifier.offset(z = CONTENT_Z_OFFSET)
                        .size(fig(64f))
                        .depthShadow(fig(20f), Color(kind.chipBottom), fig(4f))
                        .clip(CHIP_SHAPE)
                        .background(gradient(kind.chipTop, kind.chipBottom)),
                contentAlignment = Alignment.Center,
            ) {
                ChipIcon(kind.icon, fig(36f))
            }
            Column(modifier = Modifier.weight(1f).offset(z = CONTENT_Z_OFFSET)) {
                Text(text = text(kind.label), style = body(18f, FontWeight.Black, spacing = 2.16f), color = TEXT_LABEL)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(fig(16f)),
                ) {
                    Text(
                        text = value,
                        style = number(kind.valueSize).copy(fontFeatureSettings = "tnum"),
                        color = TEXT_WHITE,
                    )
                    if (tag != null) {
                        Text(
                            text = tag.uppercase(),
                            style = body(16f, FontWeight.Black, spacing = 1.6f),
                            color = TAG_TEXT,
                            modifier =
                                Modifier.offset(z = CONTENT_Z_OFFSET)
                                    .depthShadow(fig(999f), Color(0xFFC77700), fig(3f))
                                    .clip(CircleShape)
                                    .background(TAG_BACKGROUND)
                                    .padding(fig(14f), fig(6f)),
                        )
                    }
                }
            }
            if (badge != null) {
                Text(
                    text = badge.uppercase(),
                    style = body(18f, FontWeight.Black, spacing = 1.8f),
                    color = BADGE_COLOR,
                    modifier =
                        Modifier.offset(z = CONTENT_Z_OFFSET)
                            .clip(CircleShape)
                            .background(BADGE_COLOR.copy(alpha = 0.15f))
                            .border(fig(2f), BADGE_COLOR, CircleShape)
                            .padding(fig(16f), fig(8f)),
                )
            }
        }
        if (progress != null) {
            Box(Modifier.fillMaxWidth().height(fig(14f)).clip(CircleShape).background(Color(0xFF140C33))) {
                Box(
                    Modifier.fillMaxWidth(progress.coerceIn(0f, 1f))
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(Brush.horizontalGradient(listOf(Color(0xFF22E07A), Color(0xFFA6F75A))))
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Win decoration
// ---------------------------------------------------------------------------------------------

/** One piece of confetti: where its centre is on the 720 px Win panel, how it is turned, its colour. */
private class Confetti(val x: Float, val y: Float, val degrees: Float, val color: Long)

private val CONFETTI =
    listOf(
        Confetti(101f, 146f, 0f, 0xFF22E07A),
        Confetti(612.5f, 140.7f, -30f, 0xFFFF3D7F),
        Confetti(162.4f, 259.4f, 20f, 0xFF2BB3FF),
        Confetti(572.2f, 268.6f, -15f, 0xFFFFB800),
        Confetti(72.3f, 331.7f, -40f, 0xFFA259FF),
        Confetti(652.5f, 361.2f, 35f, 0xFFFFD43B),
    )

/**
 * The confetti colours, shared with the 3D confetti that falls over the wall on a win so the two read
 * as one celebration.
 */
internal val CONFETTI_COLORS: List<Long> = CONFETTI.map { it.color }

/** The star and the confetti around it, at fixed spots on the Win panel. */
@Composable
internal fun BoxScope.WinBurst() {
    Canvas(Modifier.matchParentSize()) {
        val half = Offset(fig(11f).toPx(), fig(6f).toPx())
        CONFETTI.forEach { piece ->
            val centre = Offset(fig(piece.x).toPx(), fig(piece.y).toPx())
            rotate(piece.degrees, pivot = centre) {
                drawRoundRect(
                    color = Color(piece.color),
                    topLeft = centre - half,
                    size = Size(half.x * 2, half.y * 2),
                    cornerRadius = CornerRadius(fig(4f).toPx()),
                )
            }
        }
    }
    // The star plus its glow, centred on the panel, smaller than the design's 300 px so the panel stays
    // short enough for its window.
    Icon(
        painter = painterResource(R.drawable.img_hero_star),
        contentDescription = null,
        modifier = Modifier.absoluteOffset(fig(235f), fig(-16f)).size(fig(250f)),
        tint = Color.Unspecified,
    )
}
