package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.ExpenseRedSoft
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavyElevated
import com.example.ui.theme.NavyPrimary

@Composable
fun LockScreen(
    hasPinConfigured: Boolean,
    biometricAvailable: Boolean,
    biometricEnabled: Boolean,
    pinError: String?,
    isChecking: Boolean,
    onCreatePin: (String) -> Unit,
    onVerifyPin: (String) -> Unit,
    onRequestBiometric: () -> Unit,
    onClearError: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    var enteredPin by remember { mutableStateOf("") }
    var pendingFirstPin by remember { mutableStateOf<String?>(null) }
    var localError by remember { mutableStateOf<String?>(null) }

    val isSetupConfirm = !hasPinConfigured && pendingFirstPin != null
    val displayedError = localError ?: pinError

    LaunchedEffect(hasPinConfigured, biometricAvailable, biometricEnabled) {
        if (hasPinConfigured && biometricAvailable && biometricEnabled) {
            onRequestBiometric()
        }
    }

    LaunchedEffect(pinError) {
        if (pinError != null) {
            enteredPin = ""
        }
    }

    fun submitCurrentPin() {
        if (isChecking) return
        if (enteredPin.length < 4) {
            localError = "Entrez au moins 4 chiffres."
            return
        }
        if (hasPinConfigured) {
            localError = null
            onVerifyPin(enteredPin)
        } else {
            val first = pendingFirstPin
            if (first == null) {
                pendingFirstPin = enteredPin
                enteredPin = ""
                localError = null
            } else if (first == enteredPin) {
                localError = null
                onCreatePin(enteredPin)
            } else {
                localError = "Les deux codes PIN ne correspondent pas."
                pendingFirstPin = null
                enteredPin = ""
            }
        }
    }

    fun appendDigit(digit: String) {
        if (enteredPin.length >= 6) return
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        localError = null
        onClearError()
        enteredPin += digit
    }

    fun deleteDigit() {
        if (enteredPin.isNotEmpty()) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            enteredPin = enteredPin.dropLast(1)
            localError = null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(NavyDeep, NavyPrimary, NavyElevated),
                ),
            )
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 420.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            // Subtle offline badge
            Surface(
                color = Color.White.copy(alpha = 0.08f),
                shape = RoundedCornerShape(99.dp),
                border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.35f)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = GoldBright,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = "100% local • Hors connexion",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = GoldBright,
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            // Brand logo
            Surface(
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(2.dp, GoldPrimary.copy(alpha = 0.7f)),
                shadowElevation = 12.dp,
                color = NavyDeep,
            ) {
                Image(
                    painter = painterResource(id = R.drawable.app_logo),
                    contentDescription = "Logo Wendmi Money Track",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(88.dp),
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "WENDMI",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 2.sp,
                ),
                color = Color.White,
            )
            Text(
                text = "MONEY TRACK",
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 3.sp,
                ),
                color = GoldPrimary,
            )

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = when {
                    !hasPinConfigured && !isSetupConfirm -> "Créez votre code PIN local"
                    isSetupConfirm -> "Confirmez votre code PIN"
                    else -> "Déverrouillage local requis"
                },
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = when {
                    !hasPinConfigured && !isSetupConfirm -> "Choisissez 4 à 6 chiffres pour sécuriser vos comptes"
                    isSetupConfirm -> "Saisissez à nouveau le même code"
                    else -> "Maîtrisez chaque franc CFA."
                },
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.7f),
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(22.dp))

            // Animated PIN dots (6 slots showing active entered count, min 4 highlighted)
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.testTag("pin_dots_row"),
            ) {
                val dotCount = maxOf(4, enteredPin.length)
                for (i in 0 until dotCount) {
                    val filled = i < enteredPin.length
                    val dotColor by animateColorAsState(
                        targetValue = when {
                            displayedError != null -> ExpenseRedSoft
                            filled -> GoldPrimary
                            else -> Color.White.copy(alpha = 0.25f)
                        },
                        label = "pin_dot_$i",
                    )
                    Box(
                        modifier = Modifier
                            .size(if (filled) 16.dp else 14.dp)
                            .clip(CircleShape)
                            .background(dotColor),
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Box(
                modifier = Modifier.height(22.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (displayedError != null) {
                    Text(
                        text = displayedError,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = ExpenseRedSoft,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Tactile Numeric Keypad
            val rows = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
            )
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                rows.forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                        row.forEach { digit ->
                            KeypadDigitButton(
                                digit = digit,
                                onClick = { appendDigit(digit) },
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    // Biometric slot or spacer
                    Box(
                        modifier = Modifier.size(68.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (hasPinConfigured && biometricAvailable) {
                            Surface(
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.1f),
                                border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .size(68.dp)
                                    .testTag("biometric_button")
                                    .clip(CircleShape)
                                    .clickable { onRequestBiometric() },
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Fingerprint,
                                        contentDescription = "Déverrouiller par biométrie",
                                        tint = GoldBright,
                                        modifier = Modifier.size(30.dp),
                                    )
                                }
                            }
                        }
                    }

                    KeypadDigitButton(
                        digit = "0",
                        onClick = { appendDigit("0") },
                    )

                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.06f),
                        modifier = Modifier
                            .size(68.dp)
                            .testTag("pin_backspace_button")
                            .clip(CircleShape)
                            .clickable { deleteDigit() },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Backspace,
                                contentDescription = "Effacer",
                                tint = Color.White.copy(alpha = 0.85f),
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            Button(
                onClick = { submitCurrentPin() },
                enabled = enteredPin.length >= 4 && !isChecking,
                colors = ButtonDefaults.buttonColors(
                    containerColor = GoldPrimary,
                    contentColor = NavyDeep,
                    disabledContainerColor = GoldPrimary.copy(alpha = 0.35f),
                    disabledContentColor = NavyDeep.copy(alpha = 0.6f),
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("unlock_submit_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = when {
                        !hasPinConfigured && !isSetupConfirm -> "Continuer"
                        isSetupConfirm -> "Enregistrer le PIN"
                        else -> "Déverrouiller"
                    },
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                )
            }
        }
    }
}

@Composable
private fun KeypadDigitButton(
    digit: String,
    onClick: () -> Unit,
) {
    Surface(
        shape = CircleShape,
        color = Color.White.copy(alpha = 0.1f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
        modifier = Modifier
            .size(68.dp)
            .testTag("pin_key_$digit")
            .clip(CircleShape)
            .clickable(onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = digit,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                ),
                color = Color.White,
            )
        }
    }
}
