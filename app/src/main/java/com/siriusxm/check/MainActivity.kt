package com.siriusxm.check

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MainAppScreen()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainAppScreen() {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val coroutineScope = rememberCoroutineScope()

    // Settings state
    var themeIndex by remember { mutableStateOf(SettingsPreferences.loadThemeIndex(context)) }
    var fontType by remember { mutableStateOf(SettingsPreferences.loadFontType(context)) }
    var buttonFontSize by remember { mutableStateOf(SettingsPreferences.loadButtonFontSize(context)) }
    var verboseDebugging by remember { mutableStateOf(SettingsPreferences.loadVerbose(context)) }
    var animateGradient by remember { mutableStateOf(SettingsPreferences.loadAnimateGradient(context)) }

    val currentTheme = Themes.allThemes.getOrElse(themeIndex) { Themes.ClassicBlue }

    // Screen states
    var radioIdInput by remember { mutableStateOf("") }
    var diagnosticLogs by remember { mutableStateOf(listOf("System initialized. Ready for check/request.")) }
    var historyList by remember { mutableStateOf(HistoryManager.getHistory(context)) }
    var historyVisible by remember { mutableStateOf(true) }
    var showSettingsDialog by remember { mutableStateOf(false) }

    // Popup states
    var popupResult by remember { mutableStateOf<SubscriptionResult?>(null) }
    var showSuccessPopup by remember { mutableStateOf(false) }
    var showFailurePopup by remember { mutableStateOf(false) }
    var failureMessage by remember { mutableStateOf("") }

    // Draggable positions & sizes
    var checkOffset by remember { mutableStateOf(SettingsPreferences.loadCheckButtonOffset(context)) }
    val checkSizeSaved = SettingsPreferences.loadCheckButtonSize(context)
    var checkWidth by remember { mutableStateOf(checkSizeSaved.first.dp) }
    var checkHeight by remember { mutableStateOf(checkSizeSaved.second.dp) }

    var signalOffset by remember { mutableStateOf(SettingsPreferences.loadSignalButtonOffset(context)) }
    val signalSizeSaved = SettingsPreferences.loadSignalButtonSize(context)
    var signalWidth by remember { mutableStateOf(signalSizeSaved.first.dp) }
    var signalHeight by remember { mutableStateOf(signalSizeSaved.second.dp) }

    var historyOffset by remember { mutableStateOf(SettingsPreferences.loadHistoryOffset(context)) }
    var cardOffset by remember { mutableStateOf(SettingsPreferences.loadCardOffset(context)) }
    val cardSizeSaved = SettingsPreferences.loadCardSize(context)
    var cardWidth by remember { mutableStateOf(cardSizeSaved.first.dp) }
    var cardHeight by remember { mutableStateOf(cardSizeSaved.second.dp) }
    var adjustingItem by remember { mutableStateOf<String?>(null) }

    fun logMessage(msg: String) {
        if (verboseDebugging) {
            diagnosticLogs = diagnosticLogs + msg
        }
    }

    fun performCheck() {
        val id = radioIdInput.trim().uppercase()
        if (id.isEmpty()) {
            failureMessage = "Please enter a valid RadioID or VIN."
            showFailurePopup = true
            return
        }

        logMessage("Checking subscription for: $id")
        coroutineScope.launch {
            val result = SxmApiClient.checkSubscription(id, verboseDebugging) { msg ->
                logMessage(msg)
            }
            popupResult = result
            HistoryManager.addHistory(context, id, result.planName, result.endDate)
            historyList = HistoryManager.getHistory(context)

            if (result.isActive) {
                showSuccessPopup = true
            } else {
                failureMessage = "No Subscription Active"
                showFailurePopup = true
            }
        }
    }

    fun requestSignal() {
        val id = radioIdInput.trim().uppercase()
        if (id.isEmpty()) {
            failureMessage = "Please enter a valid RadioID or VIN to request signal."
            showFailurePopup = true
            return
        }

        logMessage("Requesting signal for $id -> copying to clipboard & opening refresh web page.")
        clipboardManager.setText(AnnotatedString(id))
        
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(SxmApiClient.getSignalUrl("com", id)))
            context.startActivity(intent)
            logMessage("Opened browser for signal refresh.")
        } catch (e: Exception) {
            logMessage("Failed to open browser: ${e.message}")
        }
    }

    MaterialTheme(
        colorScheme = lightColorScheme(
            background = currentTheme.background,
            surface = currentTheme.surface,
            primary = currentTheme.primary,
            secondary = currentTheme.secondary
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(currentTheme.background)
                .clickable(enabled = adjustingItem != null) { adjustingItem = null }
                .padding(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Adjustment Mode Banner
                if (adjustingItem != null) {
                    Surface(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                        color = Color(0xFFFFD700),
                        shape = RoundedCornerShape(8.dp),
                        shadowElevation = 4.dp
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "⚠️ Adjustment Mode: Hold & drag to move. Use yellow handle to resize.",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold, color = Color.Black)
                            )
                            Button(
                                onClick = { adjustingItem = null },
                                colors = ButtonDefaults.buttonColors(containerColor = Color.Black),
                                modifier = Modifier.height(32.dp)
                            ) {
                                Text("Done", color = Color.White, fontSize = 12.sp)
                            }
                        }
                    }
                }
                // Header with "SiriusXM" and Settings Gear
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "SiriusXM",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontFamily = fontType.fontFamily,
                            color = currentTheme.textPrimary
                        )
                    )
                    IconButton(onClick = { showSettingsDialog = true }) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Settings",
                            tint = currentTheme.primary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // 3D Graphics / Interactive Card (Resizable & Movable)
                ThreeDGraphicsCard(
                    theme = currentTheme,
                    fontType = fontType,
                    offset = cardOffset,
                    width = cardWidth,
                    height = cardHeight,
                    adjustingItem = adjustingItem,
                    onEnterAdjustment = { adjustingItem = "card" },
                    onDrag = { dragAmount -> cardOffset += dragAmount },
                    onDragEnd = { SettingsPreferences.saveCardState(context, cardOffset.x, cardOffset.y, cardWidth.value, cardHeight.value) },
                    onResize = { dragAmount ->
                        cardWidth = (cardWidth + (dragAmount.x / 2).dp).coerceIn(200.dp, 500.dp)
                        cardHeight = (cardHeight + (dragAmount.y / 2).dp).coerceIn(60.dp, 200.dp)
                    },
                    onResizeEnd = { SettingsPreferences.saveCardState(context, cardOffset.x, cardOffset.y, cardWidth.value, cardHeight.value) }
                )

                Spacer(modifier = Modifier.height(16.dp))

                // RadioID / VIN Input Field (Smart Contrast for Dark vs Light Themes)
                val inputBgColor = currentTheme.background
                val isInputBgDark = (inputBgColor.red * 0.299f + inputBgColor.green * 0.587f + inputBgColor.blue * 0.114f) < 0.5f
                val inputTextColor = if (isInputBgDark) Color.White else Color(0xFF1E293B)
                val inputSubTextColor = if (isInputBgDark) Color(0xFFB0BEC5) else Color(0xFF64748B)

                OutlinedTextField(
                    value = radioIdInput,
                    onValueChange = { newVal ->
                        // Force uppercase alphanumeric
                        radioIdInput = newVal.uppercase().filter { it.isLetterOrDigit() }
                    },
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = inputTextColor,
                        fontFamily = fontType.fontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    label = { Text("RadioID or VIN", fontFamily = fontType.fontFamily, color = inputSubTextColor) },
                    placeholder = { Text("Ex. 8 or 11 AlphaNumeric", fontFamily = fontType.fontFamily, color = inputSubTextColor.copy(alpha = 0.7f)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = inputTextColor,
                        unfocusedTextColor = inputTextColor,
                        focusedBorderColor = currentTheme.primary,
                        unfocusedBorderColor = currentTheme.textSecondary,
                        focusedLabelColor = currentTheme.primary,
                        unfocusedLabelColor = inputSubTextColor
                    )
                )

                Spacer(modifier = Modifier.height(20.dp))

                val checkBrush = rememberAnimatedButtonBrush(currentTheme.primary, animateGradient)
                val signalBrush = rememberAnimatedButtonBrush(currentTheme.secondary, animateGradient)

                // Separated Action Boxes (Check Subscription & Request Signal)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Check Subscription Box
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(checkOffset.x.roundToInt(), checkOffset.y.roundToInt()) }
                            .size(width = checkWidth, height = checkHeight)
                            .then(
                                if (adjustingItem == "check") {
                                    Modifier.border(BorderStroke(3.dp, Color(0xFFFFD700)), shape = RoundedCornerShape(14.dp))
                                } else {
                                    Modifier
                                }
                            )
                            .clip(RoundedCornerShape(14.dp))
                            .background(checkBrush)
                            .pointerInput(adjustingItem) {
                                if (adjustingItem == "check") {
                                    detectDragGestures(
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            checkOffset += dragAmount
                                        },
                                        onDragEnd = {
                                            SettingsPreferences.saveCheckButtonState(context, checkOffset.x, checkOffset.y, checkWidth.value, checkHeight.value)
                                        }
                                    )
                                } else {
                                    awaitEachGesture {
                                        val down = awaitFirstDown(requireUnconsumed = false)
                                        val held = withTimeoutOrNull(1000L) {
                                            var released = false
                                            while (!released) {
                                                val event = awaitPointerEvent()
                                                if (event.changes.none { it.pressed }) {
                                                    released = true
                                                }
                                            }
                                            false
                                        }
                                        if (held == null) {
                                            down.consume()
                                            adjustingItem = "check"
                                        } else {
                                            performCheck()
                                        }
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Check\nSubscription",
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = buttonFontSize.sp,
                                fontFamily = fontType.fontFamily,
                                color = Color.White
                            )
                        )
                        if (adjustingItem == "check") {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .size(24.dp)
                                    .background(Color.Yellow, shape = RoundedCornerShape(4.dp))
                                    .pointerInput(Unit) {
                                        detectDragGestures(
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                checkWidth = (checkWidth + (dragAmount.x / 2).dp).coerceIn(120.dp, 280.dp)
                                                checkHeight = (checkHeight + (dragAmount.y / 2).dp).coerceIn(60.dp, 140.dp)
                                            },
                                            onDragEnd = {
                                                SettingsPreferences.saveCheckButtonState(context, checkOffset.x, checkOffset.y, checkWidth.value, checkHeight.value)
                                            }
                                        )
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = "Resize", tint = Color.Black, modifier = Modifier.size(14.dp))
                            }
                        }
                    }

                    // Request Signal Box
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(signalOffset.x.roundToInt(), signalOffset.y.roundToInt()) }
                            .size(width = signalWidth, height = signalHeight)
                            .then(
                                if (adjustingItem == "signal") {
                                    Modifier.border(BorderStroke(3.dp, Color(0xFFFFD700)), shape = RoundedCornerShape(14.dp))
                                } else {
                                    Modifier
                                }
                            )
                            .clip(RoundedCornerShape(14.dp))
                            .background(signalBrush)
                            .pointerInput(adjustingItem) {
                                if (adjustingItem == "signal") {
                                    detectDragGestures(
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            signalOffset += dragAmount
                                        },
                                        onDragEnd = {
                                            SettingsPreferences.saveSignalButtonState(context, signalOffset.x, signalOffset.y, signalWidth.value, signalHeight.value)
                                        }
                                    )
                                } else {
                                    awaitEachGesture {
                                        val down = awaitFirstDown(requireUnconsumed = false)
                                        val held = withTimeoutOrNull(1000L) {
                                            var released = false
                                            while (!released) {
                                                val event = awaitPointerEvent()
                                                if (event.changes.none { it.pressed }) {
                                                    released = true
                                                }
                                            }
                                            false
                                        }
                                        if (held == null) {
                                            down.consume()
                                            adjustingItem = "signal"
                                        } else {
                                            requestSignal()
                                        }
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Request Signal\n( Web )",
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = buttonFontSize.sp,
                                fontFamily = fontType.fontFamily,
                                color = Color.White
                            )
                        )
                        if (adjustingItem == "signal") {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .size(24.dp)
                                    .background(Color.Yellow, shape = RoundedCornerShape(4.dp))
                                    .pointerInput(Unit) {
                                        detectDragGestures(
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                signalWidth = (signalWidth + (dragAmount.x / 2).dp).coerceIn(120.dp, 280.dp)
                                                signalHeight = (signalHeight + (dragAmount.y / 2).dp).coerceIn(60.dp, 140.dp)
                                            },
                                            onDragEnd = {
                                                SettingsPreferences.saveSignalButtonState(context, signalOffset.x, signalOffset.y, signalWidth.value, signalHeight.value)
                                            }
                                        )
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = "Resize", tint = Color.Black, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Recent History Area (Draggable when held for 1 second)
                Box(
                    modifier = Modifier
                        .offset { IntOffset(historyOffset.x.roundToInt(), historyOffset.y.roundToInt()) }
                        .then(
                            if (adjustingItem == "history") {
                                Modifier.border(BorderStroke(3.dp, Color(0xFFFFD700)), shape = RoundedCornerShape(12.dp))
                            } else {
                                Modifier
                            }
                        )
                        .pointerInput(adjustingItem) {
                            if (adjustingItem == "history") {
                                detectDragGestures(
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        historyOffset += dragAmount
                                    },
                                    onDragEnd = {
                                        SettingsPreferences.saveHistoryOffset(context, historyOffset.x, historyOffset.y)
                                    }
                                )
                            } else {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    val held = withTimeoutOrNull(1000L) {
                                        var released = false
                                        while (!released) {
                                            val event = awaitPointerEvent()
                                            if (event.changes.none { it.pressed }) {
                                                released = true
                                            }
                                        }
                                        false
                                    }
                                    if (held == null) {
                                        down.consume()
                                        adjustingItem = "history"
                                    }
                                }
                            }
                        }
                        .fillMaxWidth()
                ) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = currentTheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Recent History",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = fontType.fontFamily,
                                        color = currentTheme.textPrimary
                                    )
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    TextButton(
                                        onClick = { historyVisible = !historyVisible },
                                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = if (historyVisible) "Hide" else "Unhide",
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                            softWrap = false,
                                            fontFamily = fontType.fontFamily
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(4.dp))
                                    IconButton(
                                        onClick = {
                                            HistoryManager.clearHistory(context)
                                            historyList = emptyList()
                                            logMessage("Cleared recent history.")
                                        },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = "Clear History",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }

                            AnimatedVisibility(visible = historyVisible) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    if (historyList.isEmpty()) {
                                        Text(
                                            text = "No recent checks yet.",
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontFamily = fontType.fontFamily,
                                                color = currentTheme.textSecondary
                                            ),
                                            modifier = Modifier.padding(vertical = 8.dp)
                                        )
                                    } else {
                                        // Header Row for Recent History
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 10.dp, vertical = 4.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "RadioID/VIN",
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 12.sp,
                                                    fontFamily = fontType.fontFamily,
                                                    color = currentTheme.textSecondary
                                                )
                                            )
                                            Text(
                                                text = "Expiry Date",
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 12.sp,
                                                    fontFamily = fontType.fontFamily,
                                                    color = currentTheme.textSecondary
                                                )
                                            )
                                        }

                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(max = 200.dp)
                                                .verticalScroll(rememberScrollState())
                                        ) {
                                            historyList.forEach { item ->
                                                Card(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(vertical = 2.dp)
                                                        .clickable {
                                                            radioIdInput = item.id
                                                            logMessage("Loaded ID ${item.id} from history.")
                                                        },
                                                    colors = CardDefaults.cardColors(containerColor = currentTheme.background)
                                                ) {
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Text(
                                                            text = item.id,
                                                            style = MaterialTheme.typography.bodySmall.copy(
                                                                fontWeight = FontWeight.Bold,
                                                                fontSize = 12.sp,
                                                                fontFamily = FontFamily.Monospace,
                                                                color = currentTheme.primary
                                                            )
                                                        )
                                                        Text(
                                                            text = formatEndDateToYmd(item.endDate),
                                                            style = MaterialTheme.typography.bodySmall.copy(
                                                                fontSize = 12.sp,
                                                                fontFamily = fontType.fontFamily,
                                                                color = currentTheme.textSecondary
                                                            )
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
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Diagnostic Terminal Display for Verbose Debugging Output
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF0F172A))
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Diagnostic Terminal",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    color = Color(0xFF38BDF8)
                                )
                            )
                            IconButton(
                                onClick = { diagnosticLogs = listOf("Terminal cleared.") },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Clear,
                                    contentDescription = "Clear Terminal",
                                    tint = Color(0xFF94A3B8),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(150.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            Column {
                                diagnosticLogs.forEach { log ->
                                    Text(
                                        text = "> $log",
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 11.sp,
                                            color = Color(0xFFE2E8F0)
                                        ),
                                        modifier = Modifier.padding(vertical = 1.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Settings Dialog
            if (showSettingsDialog) {
                SettingsDialog(
                    currentThemeIndex = themeIndex,
                    currentFontType = fontType,
                    currentButtonFontSize = buttonFontSize,
                    currentVerbose = verboseDebugging,
                    currentAnimateGradient = animateGradient,
                    onDismiss = { showSettingsDialog = false },
                    onSave = { newTheme, newFont, newSize, newVerbose, newAnimate ->
                        themeIndex = newTheme
                        fontType = newFont
                        buttonFontSize = newSize
                        verboseDebugging = newVerbose
                        animateGradient = newAnimate

                        SettingsPreferences.saveTheme(context, newTheme)
                        SettingsPreferences.saveFontType(context, newFont.name)
                        SettingsPreferences.saveButtonFontSize(context, newSize)
                        SettingsPreferences.saveVerbose(context, newVerbose)
                        SettingsPreferences.saveAnimateGradient(context, newAnimate)
                        showSettingsDialog = false
                        logMessage("Settings updated successfully.")
                    }
                )
            }

            // Professional Success Popup Box
            if (showSuccessPopup && popupResult != null) {
                ProfessionalSuccessDialog(
                    result = popupResult!!,
                    theme = currentTheme,
                    onDismiss = { showSuccessPopup = false }
                )
            }

            // Unsuccessful Popup Box
            if (showFailurePopup) {
                ProfessionalFailureDialog(
                    message = failureMessage,
                    theme = currentTheme,
                    onDismiss = { showFailurePopup = false }
                )
            }
        }
    }
}

@Composable
fun ThreeDGraphicsCard(
    theme: AppTheme,
    fontType: FontType,
    offset: Offset,
    width: Dp,
    height: Dp,
    adjustingItem: String?,
    onEnterAdjustment: () -> Unit,
    onDrag: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onResize: (Offset) -> Unit,
    onResizeEnd: () -> Unit
) {
    Box(
        modifier = Modifier
            .offset { IntOffset(offset.x.roundToInt(), offset.y.roundToInt()) }
            .size(width = width, height = height)
            .then(
                if (adjustingItem == "card") {
                    Modifier.border(BorderStroke(3.dp, Color(0xFFFFD700)), shape = RoundedCornerShape(16.dp))
                } else {
                    Modifier
                }
            )
            .pointerInput(adjustingItem) {
                if (adjustingItem == "card") {
                    detectDragGestures(
                        onDrag = { change, dragAmount ->
                            change.consume()
                            onDrag(dragAmount)
                        },
                        onDragEnd = { onDragEnd() }
                    )
                } else {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val held = withTimeoutOrNull(1000L) {
                            var released = false
                            while (!released) {
                                val event = awaitPointerEvent()
                                if (event.changes.none { it.pressed }) {
                                    released = true
                                }
                            }
                            false
                        }
                        if (held == null) {
                            down.consume()
                            onEnterAdjustment()
                        }
                    }
                }
            }
            .clip(RoundedCornerShape(16.dp))
            .background(theme.surface)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        colors = listOf(theme.primary.copy(alpha = 0.2f), theme.secondary.copy(alpha = 0.2f))
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Subscription Verification",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontFamily = fontType.fontFamily,
                        color = theme.textPrimary,
                        fontSize = 14.sp
                    ),
                    maxLines = 1,
                    softWrap = false,
                    textAlign = TextAlign.Center
                )
            }
        }
        if (adjustingItem == "card") {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(24.dp)
                    .background(Color.Yellow, shape = RoundedCornerShape(4.dp))
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDrag = { change, dragAmount ->
                                change.consume()
                                onResize(dragAmount)
                            },
                            onDragEnd = { onResizeEnd() }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Edit, contentDescription = "Resize", tint = Color.Black, modifier = Modifier.size(14.dp))
            }
        }
    }
}

@Composable
fun SettingsDialog(
    currentThemeIndex: Int,
    currentFontType: FontType,
    currentButtonFontSize: Float,
    currentVerbose: Boolean,
    currentAnimateGradient: Boolean,
    onDismiss: () -> Unit,
    onSave: (Int, FontType, Float, Boolean, Boolean) -> Unit
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    var selectedTheme by remember { mutableStateOf(currentThemeIndex) }
    var selectedFont by remember { mutableStateOf(currentFontType) }
    var fontSize by remember { mutableStateOf(currentButtonFontSize) }
    var verbose by remember { mutableStateOf(currentVerbose) }
    var animateGrad by remember { mutableStateOf(currentAnimateGradient) }
    var importStatus by remember { mutableStateOf("") }

    val isDark = Themes.allThemes.getOrNull(selectedTheme)?.background?.run { (red * 0.299f + green * 0.587f + blue * 0.114f) < 0.5f } ?: true
    val dialogContainerColor = if (isDark) Color(0xFF1E293B) else Color(0xFFFFFFFF)
    val dialogTextColor = if (isDark) Color(0xFFF8FAFC) else Color(0xFF1E293B)

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = dialogContainerColor)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "Settings & Customization",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, color = dialogTextColor)
                )
                Spacer(modifier = Modifier.height(16.dp))

                // Theme Selection
                Text("Select Theme (${Themes.allThemes.size} Themes):", fontWeight = FontWeight.SemiBold, color = dialogTextColor)
                Spacer(modifier = Modifier.height(8.dp))
                Themes.allThemes.forEachIndexed { index, theme ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedTheme = index }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selectedTheme == index,
                            onClick = { selectedTheme = index },
                            colors = RadioButtonDefaults.colors(selectedColor = dialogTextColor, unselectedColor = dialogTextColor.copy(alpha = 0.7f))
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(theme.name, color = dialogTextColor)
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Font Typescript / Family Dropdown Select
                Text("Font Typescript / Family:", fontWeight = FontWeight.SemiBold, color = dialogTextColor)
                Spacer(modifier = Modifier.height(8.dp))

                var fontDropdownExpanded by remember { mutableStateOf(false) }

                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { fontDropdownExpanded = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = dialogTextColor)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = selectedFont.displayName,
                                fontFamily = selectedFont.fontFamily,
                                color = dialogTextColor,
                                fontWeight = FontWeight.SemiBold
                            )
                            Icon(
                                imageVector = Icons.Default.ArrowDropDown,
                                contentDescription = "Select Font",
                                tint = dialogTextColor
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = fontDropdownExpanded,
                        onDismissRequest = { fontDropdownExpanded = false },
                        modifier = Modifier
                            .fillMaxWidth(0.85f)
                            .background(dialogContainerColor)
                    ) {
                        FontType.values().forEach { font ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = font.displayName,
                                        fontFamily = font.fontFamily,
                                        color = dialogTextColor,
                                        fontWeight = if (selectedFont == font) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                onClick = {
                                    selectedFont = font
                                    fontDropdownExpanded = false
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Button Font Size
                Text("Button Font Size: ${fontSize.toInt()} sp", fontWeight = FontWeight.SemiBold, color = dialogTextColor)
                Slider(
                    value = fontSize,
                    onValueChange = { fontSize = it },
                    valueRange = 10f..30f,
                    steps = 14
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Verbose Debugging Checkbox
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = verbose,
                        onCheckedChange = { verbose = it },
                        colors = CheckboxDefaults.colors(checkedColor = dialogTextColor, uncheckedColor = dialogTextColor.copy(alpha = 0.7f))
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Enable Verbose Debugging Terminal", fontWeight = FontWeight.Medium, color = dialogTextColor)
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Animate Button Gradient Checkbox
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = animateGrad,
                        onCheckedChange = { animateGrad = it },
                        colors = CheckboxDefaults.colors(checkedColor = dialogTextColor, uncheckedColor = dialogTextColor.copy(alpha = 0.7f))
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Animate Button Color Gradient", fontWeight = FontWeight.Medium, color = dialogTextColor)
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Export / Import Settings & Theme
                Text("Theme & Settings Export / Import:", fontWeight = FontWeight.SemiBold, color = dialogTextColor)
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Button(
                        onClick = {
                            val json = SettingsPreferences.exportSettings(context)
                            clipboardManager.setText(AnnotatedString(json))
                            importStatus = "Settings exported to clipboard!"
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        Text("Export")
                    }
                    Button(
                        onClick = {
                            val clipboardText = clipboardManager.getText()?.text
                            if (!clipboardText.isNullOrBlank()) {
                                val success = SettingsPreferences.importSettings(context, clipboardText)
                                if (success) {
                                    importStatus = "Imported successfully! Restarting..."
                                    (context as? android.app.Activity)?.recreate()
                                } else {
                                    importStatus = "Import failed: Invalid format."
                                }
                            } else {
                                importStatus = "Clipboard is empty."
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                    ) {
                        Text("Import")
                    }
                }
                if (importStatus.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(importStatus, fontSize = 12.sp, color = if (importStatus.contains("success", true) || importStatus.contains("exported", true)) Color(0xFF10B981) else Color(0xFFEF4444))
                }

                Spacer(modifier = Modifier.height(24.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", color = dialogTextColor)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(onClick = { onSave(selectedTheme, selectedFont, fontSize, verbose, animateGrad) }) {
                        Text("Save Settings")
                    }
                }
            }
        }
    }
}

fun formatEndDateToYmd(rawDate: String): String {
    if (rawDate.isBlank() || rawDate.equals("Unknown", ignoreCase = true)) return "Unknown"
    
    val isoMatch = Regex("(\\d{4}-\\d{2}-\\d{2})").find(rawDate)
    if (isoMatch != null) return isoMatch.groupValues[1]

    val usMatch = Regex("(\\d{1,2})/(\\d{1,2})/(20\\d{2})").find(rawDate)
    if (usMatch != null) {
        val (m, d, y) = usMatch.destructured
        val monthPadded = m.padStart(2, '0')
        val dayPadded = d.padStart(2, '0')
        return "$y-$monthPadded-$dayPadded"
    }

    return rawDate.take(10)
}

@Composable
fun ProfessionalSuccessDialog(result: SubscriptionResult, theme: AppTheme, onDismiss: () -> Unit) {
    val isCardDark = (theme.surface.red * 0.299f + theme.surface.green * 0.587f + theme.surface.blue * 0.114f) < 0.5f
    val titleColor = if (isCardDark) Color(0xFF34D399) else Color(0xFF065F46)
    val labelColor = if (isCardDark) Color(0xFFCBD5E1) else Color(0xFF64748B)
    val valueColor = if (isCardDark) Color(0xFFFFFFFF) else Color(0xFF1E293B)

    val cleanEndDate = formatEndDateToYmd(result.endDate)

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = theme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.Start
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "Success",
                        tint = Color(0xFF10B981),
                        modifier = Modifier.size(44.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Active Subscription Found!",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            color = titleColor,
                            fontSize = 18.sp
                        ),
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Line 1: RadioID/VIN:    Status:
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "RadioID/VIN:",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            color = labelColor,
                            fontSize = 14.sp
                        )
                    )
                    Text(
                        text = "Status:",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            color = labelColor,
                            fontSize = 14.sp
                        )
                    )
                }

                // Line 2: DEMO0001    Active
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = result.radioId,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = valueColor,
                            fontSize = 14.sp
                        )
                    )
                    Text(
                        text = "Active",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF10B981),
                            fontSize = 14.sp
                        )
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Line 3: Plan Name:
                Text(
                    text = "Plan Name:",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        color = labelColor,
                        fontSize = 14.sp
                    )
                )

                // Line 4: OEM Trial - Platinum - 3mo - DMI  [TRIAL]
                Text(
                    text = result.planName,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = valueColor,
                        fontSize = 14.sp
                    )
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Line 5: End Date :
                Text(
                    text = "End Date :",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        color = labelColor,
                        fontSize = 14.sp
                    )
                )

                // Line 6: 2027-01-14
                Text(
                    text = cleanEndDate,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = valueColor,
                        fontSize = 14.sp
                    )
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Line 7: Market :   Canada
                Row(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Market :   ",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            color = labelColor,
                            fontSize = 14.sp
                        )
                    )
                    Text(
                        text = result.market,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = valueColor,
                            fontSize = 14.sp
                        )
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                Button(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = theme.primary)
                ) {
                    Text("Close", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 14.sp)
                }
            }
        }
    }
}

@Composable
fun ProfessionalFailureDialog(message: String, theme: AppTheme, onDismiss: () -> Unit) {
    val isCardDark = (theme.surface.red * 0.299f + theme.surface.green * 0.587f + theme.surface.blue * 0.114f) < 0.5f
    val titleColor = if (isCardDark) Color(0xFFFBBF24) else Color(0xFF92400E)
    val bodyColor = if (isCardDark) Color(0xFFF8FAFC) else Color(0xFF1E293B)

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = theme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = "Inactive",
                    tint = Color(0xFFD97706),
                    modifier = Modifier.size(56.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Subscription Notice",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        color = titleColor
                    ),
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium.copy(color = bodyColor),
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(24.dp))
                Button(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = theme.primary)
                ) {
                    Text("OK", fontWeight = FontWeight.Bold, color = Color.White)
                }
            }
        }
    }
}

@Composable
fun DetailsRow(label: String, value: String, labelColor: Color, valueColor: Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = FontWeight.SemiBold,
                color = labelColor
            )
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = FontWeight.Bold,
                color = valueColor
            )
        )
    }
}

@Composable
fun rememberAnimatedButtonBrush(baseColor: Color, enabled: Boolean): Brush {
    if (!enabled) return Brush.linearGradient(listOf(baseColor, baseColor))

    val infiniteTransition = rememberInfiniteTransition(label = "ButtonGradient")
    val progress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "GradientProgress"
    )

    val color1 = androidx.compose.ui.graphics.lerp(baseColor, Color.White, progress * 0.35f)
    val color2 = androidx.compose.ui.graphics.lerp(baseColor, Color.Black, (1f - progress) * 0.25f)

    return Brush.linearGradient(
        colors = listOf(color1, baseColor, color2)
    )
}
