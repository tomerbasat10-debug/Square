package dev.lelonio.square.ui.tv

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusEventModifierNode
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.FocusRequesterModifierNode
import androidx.compose.ui.focus.requestFocus
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.focus.FocusState
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.KeyInputModifierNode
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.layout
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.requireLayoutCoordinates
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.relocation.bringIntoView
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import dev.lelonio.square.ui.theme.LocalLightTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The corner of a ring round something that names no shape of its own. */
val TvRingShape: Shape = RoundedCornerShape(14.dp)

/**
 * Where the remote is, seen from across the room: a bright rim of glass round
 * the element, a soft light outside it, and the element a little larger.
 *
 * Goes before whatever makes the element focusable. [onMenu] is what a long
 * press does with a finger, on the remote's menu button.
 */
fun Modifier.tvFocus(
    shape: Shape = TvRingShape,
    scale: Float = 1.05f,
    onMenu: (() -> Unit)? = null,
): Modifier = if (!Tv.active) this else then(TvFocusElement(shape, scale, onMenu))

private data class TvFocusElement(
    val shape: Shape,
    val scale: Float,
    val onMenu: (() -> Unit)?,
) : ModifierNodeElement<TvFocusNode>() {
    override fun create() = TvFocusNode(shape, scale, onMenu)
    override fun update(node: TvFocusNode) {
        node.shape = shape
        node.scale = scale
        node.onMenu = onMenu
        node.invalidateDraw()
    }
}

internal class TvFocusNode(
    var shape: Shape,
    var scale: Float,
    var onMenu: (() -> Unit)?,
) : Modifier.Node(),
    FocusRequesterModifierNode,
    FocusEventModifierNode,
    DrawModifierNode,
    LayoutModifierNode,
    KeyInputModifierNode,
    GlobalPositionAwareModifierNode,
    CompositionLocalConsumerModifierNode {

    private val lit = Animatable(0f)
    private var follow: Job? = null
    var focused = false
        private set

    /** Something inside it has the focus: the dots of a song's row. */
    private var inside = false

    private var page: TvLast? = null

    override fun onAttach() {
        page = currentValueOf(LocalTvPlace)?.also { it.nodes += this }
    }

    override fun onDetach() {
        page?.nodes?.remove(this)
        page = null
    }

    fun middle(): Offset? {
        if (!isAttached) return null
        val at = requireLayoutCoordinates().takeIf { it.isAttached } ?: return null
        return at.positionInRoot() + Offset(at.size.width / 2f, at.size.height / 2f)
    }

    /** The focus back on it; false once it has gone from the page. */
    fun take(): Boolean = isAttached && requestFocus()

    override fun onFocusEvent(focusState: FocusState) {
        inside = focusState.hasFocus && !focusState.isFocused
        if (focused == focusState.isFocused) return
        focused = focusState.isFocused
        if (!isAttached) return
        if (focused) page?.now = this
        coroutineScope.launch { lit.animateTo(if (focused) 1f else 0f, RingSpring) }
    }

    /**
     * Moved while the remote is on it, as a song is to the head of its row once
     * played: the row stays where it was, so the card is gone after.
     */
    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        if (!focused) return
        follow?.cancel()
        follow = coroutineScope.launch {
            // Not while the row is still on its way.
            delay(350)
            val at = requireLayoutCoordinates().takeIf { focused && it.isAttached } ?: return@launch
            val seen = at.boundsInRoot()
            // Under the sidebar, which lies over the rows' ends, is out of sight too.
            val rail = with(currentValueOf(LocalDensity)) { TvRailRoom.toPx() }
            val hidden = if (currentValueOf(LocalLayoutDirection) == LayoutDirection.Rtl) {
                seen.right - (at.findRootCoordinates().size.width - rail)
            } else {
                rail - seen.left
            }
            val lost = page != null && hidden > 0f
            if (lost || seen.width < at.size.width * 0.9f || seen.height < at.size.height * 0.9f) bringIntoView()
        }
    }

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) {
            // Over its neighbours, or the next cover cuts the ring.
            placeable.placeWithLayer(0, 0, zIndex = if (focused) 1f else 0f) {
                val by = if (placeable.width > WideRow.toPx()) 1f else 1f + (scale - 1f) * lit.value
                scaleX = by
                scaleY = by
                // A card grows from its top. From its middle its top rose above
                // its neighbours', and down went to one of them that a longer
                // title had made taller, for being lower, and not to the next row.
                if (placeable.height > TallCard.toPx()) transformOrigin = TransformOrigin(0.5f, 0f)
            }
        }
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        // A row as wide as its list or its card is cut by it on both sides, so
        // its ring goes inside.
        drawRing(shape, lit.value, currentValueOf(LocalLightTheme), inside = size.width > WideRow.toPx())
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        // What stands inside a row, its dots, is not to the right of it as the
        // arrows see it, so they would never get there.
        if (event.type == KeyEventType.KeyDown && (focused || inside)) {
            val rtl = currentValueOf(LocalLayoutDirection) == LayoutDirection.Rtl
            val into = if (rtl) Key.DirectionLeft else Key.DirectionRight
            val out = if (rtl) Key.DirectionRight else Key.DirectionLeft
            val focus = currentValueOf(LocalFocusManager)
            if (focused && event.key == into && focus.moveFocus(FocusDirection.Enter)) return true
            if (inside && event.key == out && focus.moveFocus(FocusDirection.Exit)) return true
        }
        // OK held down: left to the system, its repeats go in to what is inside
        // the row, while the row is being long-pressed.
        if (focused && event.type == KeyEventType.KeyDown && event.nativeKeyEvent.repeatCount > 0 &&
            (event.key == Key.DirectionCenter || event.key == Key.Enter || event.key == Key.NumPadEnter)
        ) {
            return true
        }
        val menu = onMenu ?: return false
        if (event.key != Key.Menu) return false
        if (event.type == KeyEventType.KeyUp) menu()
        return true
    }

    override fun onPreKeyEvent(event: KeyEvent): Boolean = false
}

/** Wider than this it is a row, not a card or a button. */
private val WideRow = 360.dp

/** Taller than this it is a card, among others in a row, and not a button. */
private val TallCard = 90.dp

private val RingSpring = spring<Float>(dampingRatio = 0.8f, stiffness = Spring.StiffnessMedium)

/** The rim and its light: strokes only, so it costs a weak GPU next to nothing. */
internal fun DrawScope.drawRing(shape: Shape, strength: Float, light: Boolean, inside: Boolean = false) {
    if (strength <= 0.01f) return
    val ink = if (light) Color.Black else Color.White
    val line = 2.5.dp.toPx()
    fun stroke(gap: Float, width: Float, alpha: Float) {
        val outer = Size(size.width + gap * 2, size.height + gap * 2)
        val outline = shape.createOutline(outer, layoutDirection, this)
        translate(-gap, -gap) {
            drawOutline(outline, ink.copy(alpha = alpha * strength), style = Stroke(width))
        }
    }
    if (inside) {
        val outline = shape.createOutline(size, layoutDirection, this)
        drawOutline(outline, ink.copy(alpha = 0.10f * strength))
        stroke(gap = -line / 2, width = line, alpha = 0.95f)
        return
    }
    stroke(gap = 5.dp.toPx(), width = 5.dp.toPx(), alpha = 0.14f)
    stroke(gap = 2.dp.toPx(), width = line, alpha = 0.95f)
}

/**
 * The ring for everything that shows a press with the theme's own ripple: on a
 * television the ripple's tint of a tenth is not to be seen from a sofa.
 */
object TvIndication : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = Node(interactionSource)
    override fun hashCode(): Int = 7
    override fun equals(other: Any?): Boolean = other === this

    private class Node(private val source: InteractionSource) :
        Modifier.Node(), DrawModifierNode, CompositionLocalConsumerModifierNode {
        private val lit = Animatable(0f)

        override fun onAttach() {
            coroutineScope.launch {
                source.interactions.collect { event ->
                    when (event) {
                        is FocusInteraction.Focus -> launch { lit.animateTo(1f, RingSpring) }
                        is FocusInteraction.Unfocus -> launch { lit.animateTo(0f, RingSpring) }
                    }
                }
            }
        }

        override fun ContentDrawScope.draw() {
            drawContent()
            // Inside the bounds: many of these are clipped to their own shape.
            if (lit.value <= 0.01f) return
            val ink = if (currentValueOf(LocalLightTheme)) Color.Black else Color.White
            drawRect(ink.copy(alpha = 0.16f * lit.value))
            val line = 2.5.dp.toPx()
            val outline = TvRingShape.createOutline(
                Size(size.width - line, size.height - line), layoutDirection, this,
            )
            translate(line / 2, line / 2) {
                drawOutline(outline, ink.copy(alpha = 0.95f * lit.value), style = Stroke(line))
            }
        }
    }
}

/**
 * Passed over by the remote: the area round a sheet that shuts it when touched,
 * and the ones that only stop a touch from going through. Goes before their
 * `clickable`; what is inside them can still be reached.
 */
fun Modifier.tvSkips(): Modifier =
    if (!Tv.active) this else focusProperties { canFocus = false }

/** What the remote was last on, on a page. */
internal class TvLast(
    /** Where on the screen it was, for a page made again: its lists come back as they stood. */
    private val spot: FloatArray,
) {
    /** What has it now, however it got there: as something over the page shuts, the system hands it to the first thing it finds. */
    var now: TvFocusNode? = null

    /** What had it at the last press, which is where the listener left it. */
    private var last: TvFocusNode? = null
    val nodes = mutableSetOf<TvFocusNode>()

    fun take(): Boolean {
        if (last?.take() == true) return true
        if (spot[0] < 0f) return false
        val near = nodes.mapNotNull { node -> node.middle()?.let { node to (it - Offset(spot[0], spot[1])).getDistance() } }
            .minByOrNull { it.second } ?: return false
        return near.second < 160f && near.first.take()
    }

    /** The first of the page as it is read from right to left: the system goes by the left edge whatever the language. */
    fun start(): Boolean = nodes
        .mapNotNull { node -> node.middle()?.let { node to it } }
        .sortedWith(compareBy({ (it.second.y / 80f).toInt() }, { -it.second.x }))
        .any { it.first.take() }

    fun note() {
        val at = now?.takeIf { it.focused }?.also { last = it }?.middle() ?: return
        spot[0] = at.x
        spot[1] = at.y
    }
}

private val LocalTvPlace = androidx.compose.runtime.staticCompositionLocalOf<TvLast?> { null }

/** Where the remote goes, between the pages and what opens over them. */
object TvFocus {
    /** The sidebar has it. */
    var inSidebar by mutableStateOf(false)

    /** Something in the app has it. Lost, whatever is in front takes it back. */
    var held by mutableStateOf(false)

    /** Asked for by the sidebar: the page already in front is to have it. */
    var pageAsked by mutableIntStateOf(0)

    /** The sidebar, whichever of its places is lit. */
    val sidebar = FocusRequester()

    /** The player's play button, which the remote lands on as it opens. */
    val play = FocusRequester()

    /** The words of the song playing; see [TvLines]. */
    val words = FocusRequester()

    /** The player's way out, first of the buttons at its top. */
    val close = FocusRequester()

    /** The sheets, menus and players holding the remote, the last one opened last. */
    internal val traps = mutableStateListOf<Any>()

    /** When the remote was last pressed; see MainActivity. */
    var pressedAt = 0L

    /** Whether it was last pressed on something. */
    var pressedOk = false

    /** Whether it was last pressed sideways, which is the only way into the sidebar. */
    var pressedSideways = false

    /**
     * The listener went to the sidebar, while a page was still arriving, and
     * has chosen nothing there yet: no page takes the remote from it.
     */
    val sidebarIsTheirs: Boolean get() = inSidebar && !pressedOk

    val covered: Boolean get() = traps.isNotEmpty()
}

/**
 * Asks for the focus until something is there to take it: a page is drawn
 * before its content has arrived. Given up once the listener has gone
 * somewhere on their own: to the sidebar, or, for a page, [anywhere]. A page
 * can say no while it hands the focus on to one of its cards, and asking on
 * took it back from what the listener had opened since.
 */
private suspend fun FocusRequester.takeWhenReady(tries: Int = 60, anywhere: Boolean = false) {
    val from = android.os.SystemClock.uptimeMillis()
    repeat(tries) {
        if (TvFocus.sidebarIsTheirs) return
        if (TvFocus.held && TvFocus.pressedAt > from && (anywhere || TvFocus.inSidebar)) return
        if (runCatching { requestFocus() }.getOrDefault(false)) return
        delay(100)
    }
}

/** Back to [spot] once the listener is [there] again. */
@Composable
fun TvReturn(spot: FocusRequester, there: Boolean) {
    if (!Tv.active) return
    var away by remember { mutableStateOf(false) }
    LaunchedEffect(there) {
        if (!there) away = true else if (away) spot.takeWhenReady(tries = 10)
    }
}

/** Focus on arrival, for a panel that opens in the place of what opened it. */
@Composable
fun Modifier.tvArrives(): Modifier {
    if (!Tv.active) return this
    val spot = remember { FocusRequester() }
    LaunchedEffect(spot) { spot.takeWhenReady(tries = 10) }
    return focusRequester(spot)
}

/**
 * A page of the app, as the remote sees it: takes the focus as it arrives, and
 * gives it back to the card it was on when the listener comes back to it.
 */
@Composable
fun TvPage(
    key: Any?,
    inFront: Boolean = true,
    /** Whether something on it says [tvFirst], for the first time it is seen. */
    hasFirst: Boolean = false,
    content: @Composable () -> Unit,
) {
    if (!Tv.active) {
        content()
        return
    }
    val requester = remember { FocusRequester() }
    val first = remember { FocusRequester() }
    val spot = androidx.compose.runtime.saveable.rememberSaveable { floatArrayOf(-1f, -1f) }
    val place = remember { TvLast(spot) }
    var seen by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val open = inFront && !TvFocus.covered
    var holds by remember { mutableStateOf(false) }
    var asked by remember { mutableIntStateOf(TvFocus.pageAsked) }
    LaunchedEffect(key, open, TvFocus.pageAsked) {
        if (!open) return@LaunchedEffect
        // Its lists are filled as they are laid out: asked before that, the
        // card the listener left from is not there yet to be found again.
        repeat(4) { androidx.compose.runtime.withFrameNanos { } }
        if (TvFocus.sidebarIsTheirs) return@LaunchedEffect
        // Sent back by the sidebar, and by now something on the page has taken
        // it: the search field, as it turns into one to type in.
        val sentBack = asked != TvFocus.pageAsked
        asked = TvFocus.pageAsked
        if (sentBack && holds) return@LaunchedEffect
        if (hasFirst && !seen) {
            first.takeWhenReady(tries = 10)
            if (TvFocus.held && !TvFocus.inSidebar) seen = true else requester.takeWhenReady(anywhere = true)
        } else if (!place.take() && !(rtl && place.start())) {
            // Asked of the page only then: with the focus already somewhere on
            // it, it would leave it there.
            requester.takeWhenReady(anywhere = true)
        }
    }
    // What had it is gone: a list replaced by its results, a button that went
    // away once pressed.
    LaunchedEffect(open, TvFocus.held) {
        if (!open || TvFocus.held) return@LaunchedEffect
        delay(150)
        requester.takeWhenReady(anywhere = true)
    }
    Box(
        Modifier
            .onFocusChanged { holds = it.hasFocus }
            .focusRequester(requester)
            // Before the press that may take the page away.
            .onPreviewKeyEvent {
                if (it.type == KeyEventType.KeyDown) place.note()
                false
            }
            .towardsSidebar()
            .focusProperties {
                // The very card, and only without it the restorer's guess: that
                // one knows the list the card is in, not the card.
                onEnter = { if (!place.take()) requester.restoreFocusedChild() }
                onExit = { requester.saveFocusedChild() }
            }
            .focusRestorer()
            .focusGroup(),
        propagateMinConstraints = true,
    ) {
        androidx.compose.runtime.CompositionLocalProvider(
            LocalTvFirst provides first,
            LocalTvPlace provides place,
            content = content,
        )
    }
}

/**
 * The same for what stands in no row, a song of a list or a button: sideways is
 * the sidebar unless something is there on the same line.
 */
@Composable
private fun Modifier.towardsSidebar(): Modifier {
    val manager = LocalFocusManager.current
    val view = LocalView.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    return onKeyEvent { event ->
        if (event.key != (if (rtl) Key.DirectionRight else Key.DirectionLeft)) return@onKeyEvent false
        if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
        val before = android.graphics.Rect().also(view::getFocusedRect)
        manager.moveFocus(if (rtl) FocusDirection.Right else FocusDirection.Left)
        if (TvFocus.inSidebar) return@onKeyEvent true
        val after = android.graphics.Rect().also(view::getFocusedRect)
        val sameLine = after != before && after.top < before.bottom && before.top < after.bottom
        if (!sameLine) runCatching { TvFocus.sidebar.requestFocus() }
        true
    }
}

/**
 * Down to a list that also lies under this, the header it scrolls behind: the
 * arrows do not find it, since it begins above where they stand. To [first],
 * its first song, or to whatever it has where there is none.
 */
@Composable
fun Modifier.tvDownTo(first: FocusRequester, list: FocusRequester): Modifier {
    if (!Tv.active) return this
    val manager = LocalFocusManager.current
    return onKeyEvent { event ->
        if (event.key != Key.DirectionDown || event.type != KeyEventType.KeyDown) return@onKeyEvent false
        manager.moveFocus(FocusDirection.Down) ||
            runCatching { first.requestFocus() }.getOrDefault(false) ||
            runCatching { list.requestFocus() }.getOrDefault(false)
        true
    }
}

private val LocalTvFirst = androidx.compose.runtime.staticCompositionLocalOf<FocusRequester?> { null }

/** What the remote lands on as its page opens, where that is not the first thing on it. */
@Composable
fun Modifier.tvFirst(): Modifier = LocalTvFirst.current.let { if (it == null) this else focusRequester(it) }

/**
 * Out to the edges of the screen, under the sidebar: for the ground of a page,
 * whose colour would otherwise stop short of them.
 */
fun Modifier.tvBleed(): Modifier = if (!Tv.active) this else layout { measurable, constraints ->
    val before = TvRailRoom.roundToPx()
    val wide = constraints.maxWidth + before + TvEdge.roundToPx()
    val placed = measurable.measure(constraints.copy(minWidth = wide, maxWidth = wide))
    layout(constraints.maxWidth, placed.height) { placed.placeRelative(-before, 0) }
}

/** The room the sidebar takes, for a list that runs out under it; with [tvBleed]. */
fun tvSides(base: PaddingValues): PaddingValues = if (!Tv.active) base else object : PaddingValues {
    override fun calculateTopPadding() = base.calculateTopPadding()
    override fun calculateBottomPadding() = base.calculateBottomPadding()
    override fun calculateLeftPadding(layoutDirection: LayoutDirection) =
        base.calculateLeftPadding(layoutDirection) + if (layoutDirection == LayoutDirection.Ltr) TvRailRoom else TvEdge
    override fun calculateRightPadding(layoutDirection: LayoutDirection) =
        base.calculateRightPadding(layoutDirection) + if (layoutDirection == LayoutDirection.Ltr) TvEdge else TvRailRoom
}

/**
 * Holds the remote inside a sheet, a menu or the player while it is open, which
 * are all drawn in the app's own window: without this, the arrows walk on into
 * the page underneath.
 *
 * [first] is what the focus lands on; without it, the first thing that can.
 */
@Composable
fun Modifier.tvTrap(active: Boolean = true, first: FocusRequester? = null): Modifier {
    if (!Tv.active || !active) return this
    val requester = remember { FocusRequester() }
    val token = remember { Any() }
    DisposableEffect(token) {
        TvFocus.traps.add(token)
        onDispose { TvFocus.traps.remove(token) }
    }
    val inFront = TvFocus.traps.lastOrNull() === token
    var opened by remember { mutableStateOf(false) }
    // It, and not only something in the app: what had the remote gone, as the
    // words of a song are when it ends, the system gives it to the first thing
    // it finds, and that is on the page underneath.
    var holds by remember { mutableStateOf(false) }
    var wasInFront by remember { mutableStateOf(false) }
    LaunchedEffect(inFront, holds) {
        val lost = wasInFront && inFront
        wasInFront = inFront
        if (!inFront || (opened && holds)) return@LaunchedEffect
        // Back from what stood over it, to what it was on; that gone, to where
        // it starts.
        (first.takeIf { !opened || lost } ?: requester).takeWhenReady()
        opened = true
    }
    return this
        .onFocusChanged { holds = it.hasFocus }
        .focusRequester(requester)
        .focusProperties {
            // Another one opening over it is let through.
            onExit = {
                requester.saveFocusedChild()
                if (TvFocus.traps.lastOrNull() === token) cancelFocusChange()
            }
        }
        .focusRestorer()
        .focusGroup()
}

/**
 * A row that remembers which of its cards the remote was on, and whose first
 * card has the sidebar beside it: left to itself the focus goes to whatever
 * else on the page stands a little further out, rows away.
 */
@Composable
fun Modifier.tvRow(): Modifier {
    if (!Tv.active) return this
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val row = remember { FocusRequester() }
    return focusProperties {
        onExit = {
            // Taken over from the restorer below, which would do it here.
            row.saveFocusedChild()
            if (requestedFocusDirection == (if (rtl) FocusDirection.Right else FocusDirection.Left) && !TvFocus.covered) {
                TvFocus.sidebar.requestFocus()
            }
        }
    }.focusRequester(row).focusRestorer().focusGroup()
}

/**
 * Not drawn while [hidden] under something that covers it whole. A box's GPU
 * paints every layer of the screen it is given, seen or not, and the page and
 * its room under the open player were most of what it had to do.
 */
fun Modifier.tvUnder(hidden: () -> Boolean): Modifier =
    if (!Tv.active) this else drawWithContent { if (!hidden()) drawContent() }

/** Out of the remote's reach while [hidden]; asked as it moves. Goes before the `clickable`. */
fun Modifier.tvHides(hidden: () -> Boolean): Modifier =
    if (!Tv.active) this else focusProperties { if (hidden()) canFocus = false }

/**
 * A slider under the remote: left and right move it by [step], faster the
 * longer they are held, and letting go is what lifting the finger is.
 */
@Composable
fun Modifier.tvSlider(
    value: () -> Float,
    range: ClosedFloatingPointRange<Float>,
    step: Float,
    onChange: (Float) -> Unit,
    onHold: () -> Unit = {},
    onFinished: () -> Unit = {},
): Modifier {
    if (!Tv.active) return this
    val latestValue by rememberUpdatedState(value)
    val latestChange by rememberUpdatedState(onChange)
    val latestHold by rememberUpdatedState(onHold)
    val latestFinished by rememberUpdatedState(onFinished)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    return this
        .tvFocus(RoundedCornerShape(percent = 50), scale = 1f)
        .onKeyEvent { event ->
            val forward = when (event.key) {
                Key.DirectionRight -> !rtl
                Key.DirectionLeft -> rtl
                else -> return@onKeyEvent false
            }
            if (event.type == KeyEventType.KeyDown) {
                val held = event.nativeKeyEvent.repeatCount
                if (held == 0) latestHold()
                val by = step * if (held > 20) 4f else if (held > 8) 2f else 1f
                latestChange((latestValue() + if (forward) by else -by).coerceIn(range))
            } else if (event.type == KeyEventType.KeyUp) {
                latestFinished()
            }
            true
        }
        .focusable()
}

/** A press of [key] the thing under the remote had no use for; [act] says whether it had one. */
fun Modifier.tvOnKey(key: Key, act: () -> Boolean): Modifier =
    if (!Tv.active) this else onKeyEvent { it.key == key && it.type == KeyEventType.KeyDown && act() }

private val TvHeldInk = Color.White

/**
 * Something moved up and down, among others beside it: OK takes hold of it, up
 * and down then move it a step, and OK, back or going on lets it go. Left to up
 * and down alone, nobody could walk past it. With [onCancel], back is that
 * instead of letting go.
 */
@Composable
fun Modifier.tvDial(
    onStep: (Int) -> Unit,
    onHold: (Boolean) -> Unit,
    shape: Shape = RoundedCornerShape(18.dp),
    onCancel: (() -> Unit)? = null,
): Modifier {
    if (!Tv.active) return this
    var held by remember { mutableStateOf(false) }
    val step by rememberUpdatedState(onStep)
    val hold by rememberUpdatedState(onHold)
    val cancel by rememberUpdatedState(onCancel)
    fun set(to: Boolean) {
        if (held == to) return
        held = to
        hold(to)
    }
    // Not as a key: Android hands back to whoever asked for it last, past
    // whatever has the focus, and the player had asked before this. Asked for
    // only while held, and so always the last.
    // Held and left, it is let go of as the player goes quiet.
    androidx.compose.runtime.LaunchedEffect(TvAmbient.shown) { if (TvAmbient.shown) set(false) }
    if (held) {
        androidx.activity.compose.BackHandler {
            val undo = cancel
            if (undo == null) set(false) else { held = false; undo() }
        }
    }
    return this
        .background(TvHeldInk.copy(alpha = if (held) 0.18f else 0f), shape)
        .tvFocus(shape, scale = 1f)
        .onFocusChanged { if (!it.isFocused) set(false) }
        .onKeyEvent { event ->
            val down = event.type == KeyEventType.KeyDown
            when (event.key) {
                Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                    if (down && event.nativeKeyEvent.repeatCount == 0) set(!held)
                    true
                }
                Key.DirectionUp, Key.DirectionDown -> {
                    if (held && down) step(if (event.key == Key.DirectionUp) 1 else -1)
                    held
                }
                else -> false
            }
        }
        .focusable()
}

/**
 * Keeps what the remote is on away from the edges as a list scrolls to it, so
 * the next one along is always in sight.
 */
@OptIn(ExperimentalFoundationApi::class)
object TvBringIntoView : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
        val room = (containerSize * 0.16f).coerceAtMost(((containerSize - size) / 2f).coerceAtLeast(0f))
        val end = offset + size
        return when {
            offset < room -> offset - room
            end > containerSize - room -> end - (containerSize - room)
            else -> 0f
        }
    }
}

/**
 * What the theme adds on a television: a focus that can be seen on everything
 * that has none of its own, and lists that keep it in from the edge.
 */
@OptIn(ExperimentalFoundationApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun TvTheme(ink: Color, content: @Composable () -> Unit) {
    if (!Tv.active) {
        content()
        return
    }
    // Material's own buttons draw their focus themselves, too faintly.
    val ripple = remember(ink) {
        androidx.compose.material3.RippleConfiguration(
            color = ink,
            rippleAlpha = androidx.compose.material.ripple.RippleAlpha(
                draggedAlpha = 0.16f,
                focusedAlpha = 0.34f,
                hoveredAlpha = 0.08f,
                pressedAlpha = 0.20f,
            ),
        )
    }
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.foundation.LocalIndication provides TvIndication,
        androidx.compose.material3.LocalRippleConfiguration provides ripple,
        androidx.compose.foundation.gestures.LocalBringIntoViewSpec provides TvBringIntoView,
        content = content,
    )
}

/** Round the whole app: knows whether anything in it has the focus. */
@Composable
fun TvRoot(content: @Composable () -> Unit) {
    if (!Tv.active) {
        content()
        return
    }
    Box(
        Modifier.onFocusChanged { TvFocus.held = it.hasFocus },
        propagateMinConstraints = true,
    ) { content() }
}
