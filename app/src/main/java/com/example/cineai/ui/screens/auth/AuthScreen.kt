package com.example.cineai.ui.screens.auth

import androidx.compose.animation.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cineai.R
import com.example.cineai.data.CineContainer
import com.example.cineai.theme.*
import com.example.cineai.util.LegalDocuments
import com.example.cineai.util.LegalDocumentViewerDialog
import kotlinx.coroutines.launch

@Composable
fun AuthScreen(
    onLoginSuccess: () -> Unit,
    modifier: Modifier = Modifier
) {
    val coroutineScope = rememberCoroutineScope()
    val authRepo = CineContainer.authRepository

    var selectedTab by remember { mutableIntStateOf(0) } // 0: Sign In, 1: Sign Up
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var displayName by remember { mutableStateOf("") }
    var ageText by remember { mutableStateOf("") }
    var acceptedTerms by remember { mutableStateOf(false) }
    var parentalConsent by remember { mutableStateOf(false) }
    var legalDialogData by remember { mutableStateOf<Pair<String, String>?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(false) }

    if (legalDialogData != null) {
        LegalDocumentViewerDialog(
            title = legalDialogData?.first ?: "",
            content = legalDialogData?.second ?: "",
            onDismiss = { legalDialogData = null }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(CineBackground)
            .statusBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Logo & Cinematic Header
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(top = 16.dp, bottom = 16.dp)
        ) {
            Image(
                painter = painterResource(R.drawable.cinemora_logo),
                contentDescription = "Cinemora Logo",
                modifier = Modifier.size(84.dp)
            )

            Text(
                text = stringResource(R.string.auth_title),
                color = Color.White,
                fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold
            )

            Text(
                text = stringResource(R.string.auth_subtitle),
                color = CineTextMuted,
                fontSize = 14.sp,
                textAlign = TextAlign.Center
            )
        }

        if (errorMessage != null) {
            Card(
                colors = CardDefaults.cardColors(containerColor = CinemaRed.copy(alpha = 0.15f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = CinemaRed, modifier = Modifier.size(18.dp))
                    Text(
                        text = errorMessage ?: "",
                        color = CinemaRed,
                        fontSize = 12.sp,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }



        // Email / Password Card
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = CineSurfaceVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Tabs: Sign In / Sign Up
                PrimaryTabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = CineSurfaceHigh,
                    contentColor = CinemaGold,
                    modifier = Modifier.clip(RoundedCornerShape(10.dp))
                ) {
                    Tab(
                        selected = (selectedTab == 0),
                        onClick = { selectedTab = 0; errorMessage = null },
                        text = { Text("Sign In", fontWeight = FontWeight.Bold, fontSize = 13.sp) }
                    )
                    Tab(
                        selected = (selectedTab == 1),
                        onClick = { selectedTab = 1; errorMessage = null },
                        text = { Text("Sign Up", fontWeight = FontWeight.Bold, fontSize = 13.sp) }
                    )
                }

                if (selectedTab == 1) {
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { if (it.length <= 18) displayName = it },
                        label = { Text(stringResource(R.string.auth_display_name_label)) },
                        placeholder = { Text("Your filmmaker or display name", color = CineTextMuted) },
                        supportingText = {
                            Text(
                                text = "${displayName.length} / 18 characters",
                                color = if (displayName.length == 18) CinemaGold else CineTextMuted,
                                fontSize = 11.sp
                            )
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CinemaGold,
                            unfocusedBorderColor = CineBorder,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }

                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text(stringResource(R.string.auth_email_label)) },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Next
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CinemaGold,
                        unfocusedBorderColor = CineBorder,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(stringResource(R.string.auth_password_label)) },
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(
                                imageVector = if (passwordVisible) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                contentDescription = if (passwordVisible) "Hide password" else "Show password",
                                tint = if (passwordVisible) CinemaGold else CineTextMuted
                            )
                        }
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = if (selectedTab == 1) ImeAction.Next else ImeAction.Done
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CinemaGold,
                        unfocusedBorderColor = CineBorder,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                if (selectedTab == 1) {
                    val parsedAge = ageText.toIntOrNull() ?: 0
                    val isMinor = parsedAge in 13..17

                    // Age Field with validation
                    OutlinedTextField(
                        value = ageText,
                        onValueChange = { if (it.length <= 3 && it.all { ch -> ch.isDigit() }) ageText = it },
                        label = { Text("Your Age * (Minimum 13 Years)") },
                        placeholder = { Text("e.g. 18", color = CineTextMuted) },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CinemaGold,
                            unfocusedBorderColor = CineBorder,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )

                    // Parental consent for minors (13-17)
                    if (isMinor) {
                        Surface(
                            color = CinemaAmber.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(8.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, CinemaAmber.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = parentalConsent,
                                    onCheckedChange = { parentalConsent = it },
                                    colors = CheckboxDefaults.colors(checkedColor = CinemaAmber, checkmarkColor = Color.Black)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "I confirm that my parent or legal guardian has permitted me to use CineMora (ages 13–17).",
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    lineHeight = 15.sp,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    // Terms and Conditions & Privacy Policy Consent Checkbox
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top
                    ) {
                        Checkbox(
                            checked = acceptedTerms,
                            onCheckedChange = { acceptedTerms = it },
                            colors = CheckboxDefaults.colors(checkedColor = CinemaGold, checkmarkColor = Color.Black)
                        )
                        Spacer(Modifier.width(6.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "I agree to CineMora's Terms & Conditions, Privacy Policy, and Community Guidelines.",
                                color = Color.White,
                                fontSize = 12.sp,
                                lineHeight = 16.sp
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(top = 4.dp)
                            ) {
                                Text(
                                    text = "Terms",
                                    color = CinemaGold,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.clickable {
                                        legalDialogData = "Terms & Conditions" to LegalDocuments.TERMS_AND_CONDITIONS
                                    }
                                )
                                Text(text = "•", color = CineTextMuted, fontSize = 11.sp)
                                Text(
                                    text = "Privacy",
                                    color = CinemaGold,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.clickable {
                                        legalDialogData = "Privacy Policy" to LegalDocuments.PRIVACY_POLICY
                                    }
                                )
                                Text(text = "•", color = CineTextMuted, fontSize = 11.sp)
                                Text(
                                    text = "Guidelines",
                                    color = CinemaGold,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.clickable {
                                        legalDialogData = "Community Guidelines" to LegalDocuments.COMMUNITY_GUIDELINES
                                    }
                                )
                            }
                        }
                    }
                }

                Button(
                    onClick = {
                        if (email.isBlank() || password.isBlank()) {
                            errorMessage = "Please enter email and password"
                            return@Button
                        }
                        if (selectedTab == 1) {
                            if (displayName.trim().length < 2 || displayName.trim().length > 18) {
                                errorMessage = "Display name must be between 2 and 18 characters"
                                return@Button
                            }
                            val parsedAge = ageText.toIntOrNull()
                            if (parsedAge == null || parsedAge < 13 || parsedAge > 120) {
                                errorMessage = "You must be at least 13 years old to create a CineMora account"
                                return@Button
                            }
                            if (parsedAge in 13..17 && !parentalConsent) {
                                errorMessage = "Parental or guardian permission is required for ages 13 to 17"
                                return@Button
                            }
                            if (!acceptedTerms) {
                                errorMessage = "You must accept the Terms & Conditions and Privacy Policy to register"
                                return@Button
                            }
                        }
                        isLoading = true
                        coroutineScope.launch {
                            val result = if (selectedTab == 0) {
                                authRepo.signInWithEmail(email.trim(), password)
                            } else {
                                val parsedAge = ageText.toIntOrNull() ?: 18
                                authRepo.signUpWithEmail(
                                    email = email.trim(),
                                    password = password,
                                    displayName = displayName.trim(),
                                    age = parsedAge,
                                    hasAcceptedTerms = acceptedTerms,
                                    parentalConsentConfirmed = if (parsedAge < 18) parentalConsent else false
                                )
                            }
                            isLoading = false
                            if (result.isSuccess) {
                                onLoginSuccess()
                            } else {
                                errorMessage = result.exceptionOrNull()?.localizedMessage ?: "Authentication error"
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CinemaGold,
                        contentColor = Color.Black
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    enabled = !isLoading
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(color = Color.Black, modifier = Modifier.size(20.dp))
                    } else {
                        Text(
                            text = if (selectedTab == 0) stringResource(R.string.auth_email_signin) else stringResource(R.string.auth_email_signup),
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }
                }
            }
        }
    }
}
