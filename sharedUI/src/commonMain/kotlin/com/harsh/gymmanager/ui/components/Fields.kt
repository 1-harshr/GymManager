package com.harsh.gymmanager.ui.components

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.material3.Surface
import gymmanager.sharedui.generated.resources.*
import org.jetbrains.compose.resources.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.harsh.gymmanager.ui.format.formatFull
import com.harsh.gymmanager.ui.icons.MyGymIcons
import com.harsh.gymmanager.ui.theme.MyGymRadius
import com.harsh.gymmanager.ui.theme.MyGymSpace
import com.harsh.gymmanager.ui.theme.MyGymTheme
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

@Composable
private fun FieldLabel(label: String, optional: Boolean) {
    Row(horizontalArrangement = Arrangement.spacedBy(MyGymSpace.xs)) {
        Text(label, style = MyGymTheme.typography.caption.copy(fontWeight = MyGymTheme.typography.bodyStrong.fontWeight))
        if (optional) Text(stringResource(Res.string.optional), style = MyGymTheme.typography.caption, color = MyGymTheme.colors.inkMuted)
    }
}

@Composable
private fun FieldError(error: String?) {
    if (error != null) Text(error, style = MyGymTheme.typography.caption, color = MyGymTheme.colors.statusDue)
}

/**
 * A labelled input on a filled ground. A [prefix] such as "₹" turns it into an amount field.
 * The keyboard's Next moves to the following field (or closes the keyboard when there's none);
 * give the last field of a form [ImeAction.Done].
 */
@Composable
fun MyGymTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    optional: Boolean = false,
    error: String? = null,
    placeholder: String? = null,
    prefix: String? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    capitalization: KeyboardCapitalization = KeyboardCapitalization.None,
    singleLine: Boolean = true,
    imeAction: ImeAction = if (singleLine) ImeAction.Next else ImeAction.Default,
    /** E.g. [androidx.compose.ui.text.input.PasswordVisualTransformation] to hide what's typed. */
    visualTransformation: VisualTransformation = VisualTransformation.None,
    /** Called when the keyboard's Done is pressed, after it closes. */
    onDone: () -> Unit = {},
    /** For a field whose row already says what it is: [label] is then only read out by screen readers. */
    hideLabel: Boolean = false,
) {
    val colors = MyGymTheme.colors
    val typography = MyGymTheme.typography
    val interaction = remember { MutableInteractionSource() }
    val focusManager = LocalFocusManager.current
    val focused by interaction.collectIsFocusedAsState()
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (!hideLabel) FieldLabel(label, optional)
        BasicTextField(
            modifier = if (hideLabel) Modifier.semantics { contentDescription = label } else Modifier,
            value = value,
            onValueChange = onValueChange,
            singleLine = singleLine,
            minLines = if (singleLine) 1 else 3,
            textStyle = typography.body.copy(color = colors.ink),
            cursorBrush = SolidColor(colors.ink),
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType, capitalization = capitalization, imeAction = imeAction),
            keyboardActions = KeyboardActions(
                onNext = { if (!focusManager.moveFocus(FocusDirection.Next)) focusManager.clearFocus() },
                onDone = {
                    focusManager.clearFocus()
                    onDone()
                },
            ),
            // An amount field shows Indian commas as it's typed; what's stored stays plain digits.
            visualTransformation = if (prefix == "₹" && visualTransformation == VisualTransformation.None) RupeeGrouping else visualTransformation,
            interactionSource = interaction,
            decorationBox = { inner ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .fieldGround(focused = focused, error = error != null)
                        .padding(horizontal = MyGymSpace.lg, vertical = 14.dp),
                    verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(MyGymSpace.sm),
                ) {
                    if (prefix != null) Text(prefix, style = typography.title.copy(fontFamily = typography.stat.fontFamily), color = colors.inkMuted)
                    Box(Modifier.weight(1f)) {
                        if (value.isEmpty() && placeholder != null) Text(placeholder, style = typography.body, color = colors.inkMuted)
                        inner()
                    }
                }
            },
        )
        FieldError(error)
    }
}

@Composable
private fun Modifier.fieldGround(focused: Boolean, error: Boolean): Modifier {
    val colors = MyGymTheme.colors
    val ring = when {
        error -> colors.statusDue
        focused -> colors.ink
        else -> null
    }
    val filled = background(colors.surfaceSunken, MyGymRadius.fieldShape)
    return if (ring != null) filled.border(2.dp, ring, MyGymRadius.fieldShape) else filled
}

/**
 * A date field that opens the date picker. Optional dates get a clear button once set. Dates after
 * [latest] can't be picked; with no value yet, the picker opens on [openAt]'s month.
 */
@Composable
fun DateField(
    value: LocalDate?,
    onValueChange: (LocalDate?) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    optional: Boolean = false,
    placeholder: String? = null,
    latest: LocalDate? = null,
    openAt: LocalDate? = null,
) {
    val colors = MyGymTheme.colors
    var picking by remember { mutableStateOf(false) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FieldLabel(label, optional)
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .fieldGround(focused = false, error = false)
                .clickable(onClickLabel = stringResource(Res.string.choose_field, label)) { picking = true }
                .padding(start = MyGymSpace.lg, end = MyGymSpace.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                value?.formatFull() ?: placeholder ?: stringResource(Res.string.choose_a_date),
                Modifier.weight(1f),
                style = MyGymTheme.typography.body,
                color = if (value == null) colors.inkMuted else colors.ink,
            )
            if (optional && value != null) {
                MyGymIconButton(
                    MyGymIcons.X, stringResource(Res.string.clear_field, label), onClick = { onValueChange(null) },
                    size = 36.dp, iconSize = 18.dp, container = colors.surfaceSunken, content = colors.inkMuted,
                )
            } else {
                Icon(MyGymIcons.Calendar, contentDescription = null, Modifier.size(20.dp), tint = colors.inkMuted)
            }
        }
    }
    if (picking) {
        MyGymDatePickerDialog(
            initial = value,
            latest = latest,
            openAt = openAt,
            onDismiss = { picking = false },
            onConfirm = { picking = false; onValueChange(it) },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyGymDatePickerDialog(
    initial: LocalDate?,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate) -> Unit,
    latest: LocalDate? = null,
    openAt: LocalDate? = null,
) {
    val colors = MyGymTheme.colors
    // The picker works in UTC midnight millis; convert at the edges only.
    fun LocalDate.millis() = atStartOfDayIn(TimeZone.UTC).toEpochMilliseconds()
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initial?.millis(),
        initialDisplayedMonthMillis = (initial ?: openAt)?.millis(),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = latest == null || utcTimeMillis <= latest.millis()
            override fun isSelectableYear(year: Int) = latest == null || year <= latest.year
        },
    )
    // Selection in ink, as everywhere else in the app.
    val pickerColors = DatePickerDefaults.colors(
        containerColor = colors.surface,
        selectedDayContainerColor = colors.ink,
        selectedDayContentColor = colors.onInk,
        selectedYearContainerColor = colors.ink,
        selectedYearContentColor = colors.onInk,
        todayDateBorderColor = colors.ink,
        todayContentColor = colors.ink,
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    state.selectedDateMillis?.let {
                        onConfirm(Instant.fromEpochMilliseconds(it).toLocalDateTime(TimeZone.UTC).date)
                    } ?: onDismiss()
                },
            ) { Text(stringResource(Res.string.done), color = colors.ink, style = MyGymTheme.typography.bodyStrong) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.cancel), color = colors.inkMuted, style = MyGymTheme.typography.bodyStrong) }
        },
        colors = pickerColors,
    ) {
        DatePicker(state = state, colors = pickerColors)
    }
}

/**
 * Values to fill a field with in one tap, most likely first. Callers leave out whatever the field
 * already holds, so every chip changes something. Tinted in the accent so they read as quick
 * fills, not as the filter chips on lists; they wrap rather than scroll, so none hide off-screen.
 * With [singleRow] they share one row in equal widths instead, shrinking their text to fit.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SuggestionChips(labels: List<String>, onPick: (Int) -> Unit, modifier: Modifier = Modifier, singleRow: Boolean = false) {
    if (labels.isEmpty()) return
    val colors = MyGymTheme.colors
    if (singleRow) {
        val base = MyGymTheme.typography.caption.copy(fontWeight = MyGymTheme.typography.bodyStrong.fontWeight)
        val measurer = rememberTextMeasurer()
        val density = LocalDensity.current
        BoxWithConstraints(modifier.fillMaxWidth()) {
            // One size for every chip, set by the widest label, so the row reads evenly.
            val gap = MyGymSpace.sm
            val textRoom = with(density) { ((maxWidth - gap * (labels.size - 1)) / labels.size - MyGymSpace.xs * 2).toPx() }
            val widest = labels.maxOf { measurer.measure(it, base, maxLines = 1).size.width }.toFloat()
            val scale = if (widest > textRoom) textRoom / widest else 1f
            val style = base.copy(fontSize = base.fontSize * scale)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                labels.forEachIndexed { index, label ->
                    Surface(
                        onClick = { onPick(index) }, modifier = Modifier.weight(1f), shape = MyGymRadius.pillShape,
                        color = colors.accentSoft, contentColor = colors.onAccentSoft,
                    ) {
                        Box(Modifier.heightIn(min = 32.dp).padding(horizontal = MyGymSpace.xs, vertical = 6.dp), contentAlignment = Alignment.Center) {
                            Text(label, style = style, maxLines = 1, softWrap = false, textAlign = TextAlign.Center)
                        }
                    }
                }
            }
        }
        return
    }
    FlowRow(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(MyGymSpace.sm),
        verticalArrangement = Arrangement.spacedBy(MyGymSpace.sm),
    ) {
        labels.forEachIndexed { index, label ->
            Surface(onClick = { onPick(index) }, shape = MyGymRadius.pillShape, color = colors.accentSoft, contentColor = colors.onAccentSoft) {
                Text(
                    label,
                    Modifier.heightIn(min = 32.dp).padding(horizontal = MyGymSpace.md, vertical = 6.dp),
                    style = MyGymTheme.typography.caption.copy(fontWeight = MyGymTheme.typography.bodyStrong.fontWeight),
                )
            }
        }
    }
}

/** Shows a typed amount with Indian commas (1,00,000) while what's stored stays plain digits. */
internal object RupeeGrouping : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        if (raw.length <= 3 || !raw.all(Char::isDigit)) return TransformedText(text, OffsetMapping.Identity)
        // A comma goes before these positions: before the last three digits, then every two.
        val commasBefore = buildSet {
            var i = raw.length - 3
            while (i > 0) { add(i); i -= 2 }
        }
        val out = buildString { raw.forEachIndexed { i, c -> if (i in commasBefore) append(','); append(c) } }
        val mapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int) = offset + commasBefore.count { it <= offset }
            override fun transformedToOriginal(offset: Int) = out.take(offset).count { it != ',' }
        }
        return TransformedText(AnnotatedString(out), mapping)
    }
}
