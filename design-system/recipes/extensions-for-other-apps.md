# Extensions: components the source app doesn't have, in its style

The music app has no checkboxes in rows, line or donut charts, calendars or quick-add bars. Task, notes, fitness and finance apps need them. These recipes build each one only from this kit's tokens (roles, smooth shapes, RoundedSans, springs, haptic levels) so they look native next to the documented components.

These are **new designs**, not copies of the source. They follow the rules in [porting-guide.md §4](porting-guide.md).

Shared helpers assumed: `ShapeCache` ([shape.md](../foundations/shape.md)), `getSegmentedItemShape`, `rememberFlexFont` ([typography.md](../foundations/typography.md)), `Modifier.pressScale` ([motion-and-haptics.md](../foundations/motion-and-haptics.md)).

---

## 1. Expressive checkbox (shape-morph check)

Unchecked: 26dp rounded square (8dp) with a 2dp `outline` border. Checked: fills `primary`, morphs to a circle (`MaterialShapes.Cookie9Sided` for a playful variant), check icon scales in. Spring `MediumBouncy/StiffnessMedium`. Haptic: `Confirm` when checking, `VirtualKey` when unchecking.

```kotlin
@Composable
fun ExpressiveCheck(checked: Boolean, onToggle: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val p by animateFloatAsState(if (checked) 1f else 0f,
        spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium), label = "check")
    val corner = lerp(8.dp, 13.dp, p.coerceIn(0f, 1f))
    Box(
        modifier
            .size(26.dp)
            .clip(RoundedCornerShape(corner))
            .background(lerp(Color.Transparent, cs.primary, p.coerceIn(0f, 1f)))
            .border(lerp(2.dp, 0.dp, p.coerceIn(0f, 1f)), cs.outline, RoundedCornerShape(corner))
            .toggleable(checked, role = Role.Checkbox) {
                haptics.performHapticFeedback(if (it) HapticFeedbackType.Confirm else HapticFeedbackType.VirtualKey)
                onToggle(it)
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Rounded.Check, null, tint = cs.onPrimary,
            modifier = Modifier.size(18.dp).graphicsLayer { scaleX = p; scaleY = p; alpha = p.coerceIn(0f, 1f) })
    }
}
```

## 2. Task row (built on the selectable row)

Take `SelectableRow` from [lists-cards-and-media.md](../components/lists-cards-and-media.md#enhancedsonglistitem) and change three slots:

| Slot | Task version |
|---|---|
| Art (50dp) | `ExpressiveCheck` centred in a 50dp box (or a project-color 12dp square plus check) |
| Subtitle | `"Project · Due Fri"`. Overdue → `error` color for the date part (use `buildAnnotatedString`) |
| Trailing | priority dot (8dp circle: high = `error`, medium = `tertiary`, low = `outlineVariant`) then the 36dp more button |

On completion: title gets `TextDecoration.LineThrough` and alpha 0.5 (`tween(220)`), then the row leaves the list with `animateItem()` after ~600ms, so the user sees the check first. Offer undo with the DismissUndoBar ([navigation-and-chrome.md](../components/navigation-and-chrome.md)).

## 3. Quick-add bar

A pill text field docked above the floating bottom chrome (same place and padding as the mini player). Container `surfaceContainerHigh`, `ShapeCache.smoothPill`, height 56dp, shadow 6dp. Leading `Icons.Rounded.Add` in a 40dp `primaryContainer` circle; trailing send button appears when text is non-empty (`AnimatedVisibility(scaleIn + fadeIn)`), `FilledIconButton` `primary`. Under it, a `LazyRow` of smart chips (Today, Tomorrow, #project, !priority) using the smooth filter chip from [controls-sheets-and-dialogs.md](../components/controls-sheets-and-dialogs.md).

```kotlin
@Composable
fun QuickAddBar(text: String, onText: (String) -> Unit, onSubmit: () -> Unit, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    Surface(modifier.fillMaxWidth().height(56.dp), shape = ShapeCache.smoothPill,
        color = cs.surfaceContainerHigh, shadowElevation = 6.dp) {
        Row(Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clip(CircleShape).background(cs.primaryContainer), Alignment.Center) {
                Icon(Icons.Rounded.Add, null, tint = cs.onPrimaryContainer)
            }
            BasicTextField(
                value = text, onValueChange = onText, singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = cs.onSurface),
                cursorBrush = SolidColor(cs.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onSubmit() }),
                modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                decorationBox = { inner ->
                    if (text.isEmpty()) Text("Add a task", style = MaterialTheme.typography.bodyLarge,
                        color = cs.onSurfaceVariant.copy(alpha = 0.6f))
                    inner()
                },
            )
            AnimatedVisibility(text.isNotBlank(), enter = scaleIn() + fadeIn(), exit = scaleOut() + fadeOut()) {
                FilledIconButton(onClick = onSubmit, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.Send, "Add")
                }
            }
        }
    }
}
```

## 4. Week strip (calendar row)

Seven equal cells in a `surfaceContainerLow` card (`ShapeCache.smooth24`, 12dp padding). Each cell: weekday letter (`labelSmall`, `onSurfaceVariant`) over the day number (`titleMedium` SemiBold) in a 40dp circle. Today: number in `primary`. Selected: circle `primaryContainer`, morphing in with `spring(MediumBouncy, StiffnessMedium)` scale 0.6 → 1. Dots under days with items (4dp, `tertiary`). Swipe horizontally (`HorizontalPager`) for other weeks; haptic `SegmentTick` per selection.

## 5. Line / area chart

Same visual language as the bar charts in [data-viz-and-decorative.md](../components/data-viz-and-decorative.md): no axes lines, light gridlines (`outlineVariant` at 0.4, 1dp, dashed 4/4), labels in condensed Roboto Flex 10–12sp `onSurfaceVariant`, stroke `primary` 3dp round caps, area fill a vertical gradient `primary` 0.28 → 0. The path draws in with `tween(900, EmphasizedDecelerate)` using `PathMeasure`.

```kotlin
@Composable
fun AreaChart(values: List<Float>, modifier: Modifier = Modifier.fillMaxWidth().height(160.dp)) {
    val cs = MaterialTheme.colorScheme
    val reveal = remember { Animatable(0f) }
    LaunchedEffect(values) { reveal.snapTo(0f); reveal.animateTo(1f, tween(900, easing = CubicBezierEasing(0.2f, 0.85f, 0.7f, 1f))) }
    Canvas(modifier) {
        if (values.size < 2) return@Canvas
        val max = (values.maxOrNull() ?: 1f).coerceAtLeast(1e-3f)
        val stepX = size.width / (values.size - 1)
        val pts = values.mapIndexed { i, v -> Offset(i * stepX, size.height * (1f - v / max) * 0.9f + size.height * 0.05f) }
        repeat(4) { k ->  // gridlines
            val y = size.height * (k + 1) / 5f
            drawLine(cs.outlineVariant.copy(alpha = 0.4f), Offset(0f, y), Offset(size.width, y), 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx())))
        }
        val line = Path().apply {      // smooth curve with horizontal cubic handles
            moveTo(pts[0].x, pts[0].y)
            for (i in 1 until pts.size) {
                val a = pts[i - 1]; val b = pts[i]; val mx = (a.x + b.x) / 2
                cubicTo(mx, a.y, mx, b.y, b.x, b.y)
            }
        }
        val pm = PathMeasure().apply { setPath(line, false) }
        val partial = Path().also { pm.getSegment(0f, pm.length * reveal.value, it, true) }
        val area = Path().apply { addPath(partial); lineTo(size.width * reveal.value, size.height); lineTo(0f, size.height); close() }
        drawPath(area, Brush.verticalGradient(listOf(cs.primary.copy(alpha = 0.28f), Color.Transparent)))
        drawPath(partial, cs.primary, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}
```

## 6. Progress ring / donut

Track `surfaceContainerHighest`, arc `primary` (segments in the donut rotate `primary`, `secondary`, `tertiary`, `primaryContainer`...), stroke 12–16dp round caps, 4° gap between segments, starting at -90°. Center value with `rememberFlexFont(weight = 760, width = 118f)` in `headlineMedium`, caption `labelMedium onSurfaceVariant`. Sweep animates `spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessLow)`. For a celebratory 100%, briefly morph a `MaterialShapes.Sunny` badge behind the number.

```kotlin
@Composable
fun ProgressRing(progress: Float, label: String, modifier: Modifier = Modifier.size(140.dp), stroke: Dp = 14.dp) {
    val cs = MaterialTheme.colorScheme
    val p by animateFloatAsState(progress.coerceIn(0f, 1f), spring(0.8f, Spring.StiffnessLow), label = "ring")
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val s = stroke.toPx(); val inset = s / 2
            val arcSize = Size(size.width - s, size.height - s)
            drawArc(cs.surfaceContainerHighest, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(s))
            drawArc(cs.primary, -90f, 360f * p, false, Offset(inset, inset), arcSize, style = Stroke(s, cap = StrokeCap.Round))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("${(p * 100).roundToInt()}%", style = MaterialTheme.typography.headlineMedium,
                fontFamily = rememberFlexFont(760, 118f), color = cs.onSurface)
            Text(label, style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
        }
    }
}
```

## 7. Date / time picking

Use the reminder-style option sheet ([controls-sheets-and-dialogs.md](../components/controls-sheets-and-dialogs.md), the timer options sheet) for presets (Later today, Tomorrow, Next week, Custom). "Custom" opens M3 `DatePickerDialog` / `TimePicker` with `shape = ShapeCache.smooth28` and `containerColor = surfaceContainerHigh`. Show the chosen date as a tonal chip (`secondaryContainer`, `smoothPill`, leading `Icons.Rounded.Event`).

## 8. Badges and counters

| Badge | Spec |
|---|---|
| Count on a nav item | M3 `Badge` `error` / `onError`, `labelSmall` |
| Count pill in a header | `primaryContainer`, `smoothPill`, padding 8×2dp, `labelMedium` Bold, number swaps with `AnimatedContent(slideInVertically + fadeIn togetherWith slideOutVertically + fadeOut)` |
| Status tag | `tertiaryContainer` / `onTertiaryContainer`, `smooth8`, padding 6×2dp, `labelSmall` |

## 9. Rich text / editor surface (notes apps)

Full-bleed `surface`, 24dp horizontal padding, title in `headlineMedium` SemiBold (`BasicTextField`), body `bodyLarge` with 1.5 line height. Formatting toolbar floats above the keyboard (`imePadding()`): pill `surfaceContainerHigh`, `smoothPill`, shadow 6dp, 40dp icon toggle buttons with M3 Expressive `IconToggleButton` shapes (circle → rounded square when checked).

## 10. Onboarding permission for notifications/alarms

Reuse the permission page from [settings-and-onboarding.md](../patterns/settings-and-onboarding.md) with `Icons.Rounded.NotificationsActive` / `Alarm` in a `MaterialShapes.Sunny` badge.
