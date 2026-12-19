package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Backspace
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PureWhite
import com.example.ui.theme.ShuttleTheme

const val FIXED_SUZUKI_VEHICLE_MODEL = "سوزوكي إسبريسو (Suzuki S-Presso)"

private val EGYPT_TRAFFIC_ARABIC_LETTERS = listOf(
    "أ", "ب", "ج", "د", "ر", "س", "ص", "ط",
    "ع", "ف", "ق", "ك", "ل", "م", "ن", "ه", "و", "ي"
)

fun isPlateArabicLetter(c: Char): Boolean {
    return (c in '\u0621'..'\u064A') || c == 'أ' || c == 'إ' || c == 'آ' || c == 'ى' || c == 'ة'
}

data class EgyptianPlateParts(
    val letters: List<String> = emptyList(),
    val digits: String = ""
)

fun parseEgyptianPlate(raw: String): EgyptianPlateParts {
    val letters = raw.filter(::isPlateArabicLetter).map { it.toString() }.take(4)
    val digits = raw.filter(Char::isDigit).take(4)
    return EgyptianPlateParts(letters = letters, digits = digits)
}

fun formatEgyptianPlate(letters: List<String>, digits: String): String {
    val cleanLetters = letters.mapNotNull { token ->
        token.firstOrNull(::isPlateArabicLetter)?.toString()
    }.take(4)
    val cleanDigits = digits.filter(Char::isDigit).take(4)
    if (cleanLetters.isEmpty() && cleanDigits.isBlank()) return ""
    return listOf(cleanLetters.joinToString(" "), cleanDigits)
        .filter { it.isNotBlank() }
        .joinToString(" ")
}

fun isValidEgyptianPlate(raw: String): Boolean {
    val parts = parseEgyptianPlate(raw)
    return parts.letters.size in 2..4 && parts.digits.length in 3..4
}

@Composable
fun EgyptianPlatePreviewCard(
    plateNumber: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "egyptian_plate_picker_trigger"
) {
    val colors = ShuttleTheme.colors
    val parts = remember(plateNumber) { parseEgyptianPlate(plateNumber) }
    val valid = isValidEgyptianPlate(plateNumber)

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = colors.cardSurface,
        border = BorderStroke(
            width = if (valid) 1.8.dp else 1.3.dp,
            color = if (valid) colors.accentBlue else if (colors.isDark) colors.blueBorder else colors.headingInk.copy(alpha = 0.65f)
        ),
        shadowElevation = if (valid) 2.dp else 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(9.dp))
                    .background(colors.accentBlue)
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "مصر • EGYPT",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = PureWhite
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(
                            imageVector = if (valid) Icons.Outlined.CheckCircle else Icons.Outlined.Edit,
                            contentDescription = "تعديل لوحة المرور",
                            tint = PureWhite,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (valid) "اضغط للتعديل" else "اضغط لإدخال اللوحة",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = PureWhite
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (parts.letters.isEmpty() && parts.digits.isBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.subtleSurface)
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = "اختر (2–4 حروف عربية) + (3–4 أرقام)",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = colors.subtleSurface,
                        border = BorderStroke(1.dp, colors.borderLight),
                        modifier = Modifier.weight(1.25f)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp, horizontal = 8.dp)
                        ) {
                            Text(
                                text = parts.digits.ifBlank { "---" },
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                                color = if (parts.digits.isNotBlank()) colors.headingInk else colors.textSecondary,
                                maxLines = 1
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1.65f)
                    ) {
                        val displaySlots = parts.letters.ifEmpty { listOf("؟", "؟", "؟") }
                        displaySlots.forEach { ch ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = colors.blueTintSoft,
                                border = BorderStroke(1.dp, colors.blueBorder),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(vertical = 12.dp)
                                ) {
                                    Text(
                                        text = ch,
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                                        color = colors.headingInk,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EgyptianPlatePickerDialog(
    initialPlate: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val colors = ShuttleTheme.colors
    val initialParts = remember(initialPlate) { parseEgyptianPlate(initialPlate) }

    var letterCount by remember(initialPlate) {
        mutableIntStateOf(initialParts.letters.size.takeIf { it in 2..4 } ?: 3)
    }
    var digitCount by remember(initialPlate) {
        mutableIntStateOf(initialParts.digits.length.takeIf { it in 3..4 } ?: 3)
    }
    val letterSlots = remember(initialPlate) {
        mutableStateListOf<String>().apply {
            repeat(4) { idx ->
                add(initialParts.letters.getOrNull(idx).orEmpty())
            }
        }
    }
    var activeLetterIndex by remember { mutableIntStateOf(0) }
    var digitsText by remember(initialPlate) {
        mutableStateOf(initialParts.digits)
    }

    val activeLetters = (0 until letterCount).map { letterSlots[it] }
    val allLettersFilled = activeLetters.all { it.length == 1 && isPlateArabicLetter(it[0]) }
    val cleanDigits = digitsText.filter(Char::isDigit).take(digitCount)
    val digitsFilled = cleanDigits.length == digitCount
    val canConfirm = allLettersFilled && digitsFilled

    val formattedPreview = formatEgyptianPlate(activeLetters, cleanDigits)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.cardSurface,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "تكوين لوحة المرور المصرية",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = colors.headingInk
                )
                Text(
                    text = "اختر عدد الحروف (2 إلى 4) والأرقام (3 أو 4)",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                // Live Egyptian plate preview
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = colors.subtleSurface,
                    border = BorderStroke(1.5.dp, colors.accentBlue),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(PrimaryBlue)
                                .padding(vertical = 4.dp)
                        ) {
                            Text(
                                text = "مصر • EGYPT",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = PureWhite
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = colors.cardSurface,
                                border = BorderStroke(1.dp, colors.borderLight),
                                modifier = Modifier.weight(1.1f)
                            ) {
                                Text(
                                    text = cleanDigits.padEnd(digitCount, '•'),
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                                    color = if (digitsFilled) colors.headingInk else colors.textSecondary,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp)
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.weight(1.7f)
                            ) {
                                (0 until letterCount).forEach { idx ->
                                    val isFocused = activeLetterIndex == idx
                                    val slotVal = letterSlots[idx]
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (isFocused) colors.blueTint else colors.cardSurface,
                                        border = BorderStroke(
                                            if (isFocused) 2.dp else 1.dp,
                                            if (isFocused) colors.accentBlue else colors.borderLight
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                            .clickable { activeLetterIndex = idx }
                                            .testTag("plate_letter_slot_$idx")
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(vertical = 10.dp)
                                        ) {
                                            Text(
                                                text = slotVal.ifBlank { "ـ" },
                                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                                                color = if (slotVal.isNotBlank()) colors.headingInk else colors.textSecondary,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Letter count selector (2, 3, or 4)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "عدد حروف اللوحة",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = colors.headingInk
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        listOf(2 to "حرفان (2)", 3 to "3 حروف", 4 to "4 حروف").forEach { (count, label) ->
                            FilterChip(
                                selected = letterCount == count,
                                onClick = {
                                    letterCount = count
                                    if (activeLetterIndex >= count) activeLetterIndex = count - 1
                                },
                                label = {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = colors.blueTint,
                                    selectedLabelColor = colors.accentBlue
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("plate_letter_count_$count")
                            )
                        }
                    }
                }

                // Digit count selector (3 or 4)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "عدد أرقام اللوحة",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = colors.headingInk
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        listOf(3 to "3 أرقام", 4 to "4 أرقام").forEach { (count, label) ->
                            FilterChip(
                                selected = digitCount == count,
                                onClick = {
                                    digitCount = count
                                    digitsText = digitsText.filter(Char::isDigit).take(count)
                                },
                                label = {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        maxLines = 1
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = colors.blueTint,
                                    selectedLabelColor = colors.accentBlue
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("plate_digit_count_$count")
                            )
                        }
                    }
                }

                // Digits input field
                OutlinedTextField(
                    value = cleanDigits,
                    onValueChange = { raw ->
                        digitsText = raw.filter(Char::isDigit).take(digitCount)
                    },
                    label = { Text("أرقام اللوحة ($digitCount أرقام)") },
                    placeholder = { Text(if (digitCount == 4) "مثال: 4821" else "مثال: 321") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.accentBlue,
                        unfocusedBorderColor = colors.borderLight
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("plate_digits_input")
                )

                // Arabic traffic letters grid
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "اختر الحرف رقم ${activeLetterIndex + 1} من حروف المرور:",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = colors.headingInk
                        )
                        IconButton(
                            onClick = {
                                if (letterSlots[activeLetterIndex].isNotBlank()) {
                                    letterSlots[activeLetterIndex] = ""
                                } else if (activeLetterIndex > 0) {
                                    activeLetterIndex -= 1
                                    letterSlots[activeLetterIndex] = ""
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Backspace,
                                contentDescription = "مسح الحرف",
                                tint = colors.errorAccent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    EGYPT_TRAFFIC_ARABIC_LETTERS.chunked(6).forEach { rowLetters ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            rowLetters.forEach { letter ->
                                val isSelectedInActiveSlot = letterSlots[activeLetterIndex] == letter
                                Surface(
                                    onClick = {
                                        letterSlots[activeLetterIndex] = letter
                                        if (activeLetterIndex < letterCount - 1) {
                                            activeLetterIndex += 1
                                        }
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isSelectedInActiveSlot) colors.accentBlue else colors.subtleSurface,
                                    border = BorderStroke(
                                        1.dp,
                                        if (isSelectedInActiveSlot) colors.accentBlue else colors.borderLight
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .height(44.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = letter,
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = if (isSelectedInActiveSlot) PureWhite else colors.headingInk
                                        )
                                    }
                                }
                            }
                            // Fill remaining space in row if chunk size < 6
                            repeat(6 - rowLetters.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(formattedPreview) },
                enabled = canConfirm,
                modifier = Modifier.testTag("plate_picker_confirm_button")
            ) {
                Text(
                    text = "تأكيد اللوحة",
                    color = if (canConfirm) colors.accentBlue else colors.textSecondary,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء", color = colors.textSecondary)
            }
        }
    )
}
