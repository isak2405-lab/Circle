package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.remote.OrbynCloudRepository
import com.example.data.remote.findActivity
import com.example.ui.CircleViewModel
import com.example.ui.theme.OrbynTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@Composable
fun AuthScreen(
    viewModel: CircleViewModel? = null,
    cloudRepository: OrbynCloudRepository? = null,
    modifier: Modifier = Modifier
) {
    val colors = OrbynTheme.colors
    val colorScheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var displayName by remember { mutableStateOf("") }
    var preferredHandle by remember { mutableStateOf("") }
    var showCustomize by remember { mutableStateOf(false) }
    var isAutoChecking by remember { mutableStateOf(false) }
    var isSigningIn by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var autoSignInJob by remember { mutableStateOf<Job?>(null) }
    val errorDetailState = cloudRepository?.lastAuthErrorDetail?.collectAsState()
    val errorDetail = errorDetailState?.value

    val handleIsNonEmpty = preferredHandle.isNotBlank()
    val handleIsInvalid = handleIsNonEmpty && !OrbynCloudRepository.isValidHandle(preferredHandle)

    // Silently check for an already-authorized Google account without blocking the button.
    LaunchedEffect(cloudRepository) {
        if (cloudRepository != null && cloudRepository.auth.currentUser == null) {
            isAutoChecking = true
            val job = launch {
                try {
                    cloudRepository.attemptAutoSignIn(context)
                } finally {
                    isAutoChecking = false
                }
            }
            autoSignInJob = job
        }
    }

    val authInputColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = colors.primaryText,
        unfocusedTextColor = colors.primaryText,
        focusedLabelColor = colorScheme.primary,
        unfocusedLabelColor = colors.secondaryText,
        focusedBorderColor = colorScheme.primary,
        unfocusedBorderColor = colors.divider,
        cursorColor = colorScheme.primary,
        focusedContainerColor = colors.canvas,
        unfocusedContainerColor = colors.canvas,
        errorBorderColor = colorScheme.error,
        errorLabelColor = colorScheme.error
    )

    val triggerSignIn: () -> Unit = {
        if (handleIsInvalid) {
            showCustomize = true
            errorMessage = "Please use at least 2 letters or numbers for your username."
        } else {
            errorMessage = null
            autoSignInJob?.cancel()
            autoSignInJob = null
            isAutoChecking = false

            if (cloudRepository != null) {
                val activity = context.findActivity()
                if (activity == null) {
                    errorMessage = "Couldn't open Google Sign-In. Please restart ORBYN and try again."
                } else {
                    isSigningIn = true
                    coroutineScope.launch {
                        try {
                            val res = cloudRepository.signInWithGoogle(
                                context = activity,
                                preferredHandle = preferredHandle,
                                preferredDisplayName = displayName
                            )
                            res.onFailure { exc ->
                                errorMessage = exc.localizedMessage
                                    ?: "We couldn't finish signing you in. Please try again."
                            }
                        } finally {
                            isSigningIn = false
                        }
                    }
                }
            } else if (viewModel != null) {
                val fallbackHandle = preferredHandle.ifBlank { "alexvance" }
                viewModel.login("$fallbackHandle@gmail.com", fallbackHandle)
            } else {
                errorMessage = "Sign-in is temporarily unavailable. Please restart ORBYN."
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvas)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 24.dp, vertical = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 440.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Soft welcoming halo around the ORBYN logo
            Box(
                modifier = Modifier
                    .size(92.dp)
                    .clip(CircleShape)
                    .background(colors.selectedContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_circle_logo),
                    contentDescription = "ORBYN Logo",
                    tint = Color.Unspecified,
                    modifier = Modifier.size(64.dp)
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = stringResource(id = R.string.auth_welcome_title),
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp
                ),
                color = colors.primaryText,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = stringResource(id = R.string.auth_welcome_tagline),
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 15.sp,
                    lineHeight = 22.sp
                ),
                color = colors.secondaryText,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(18.dp))

            // Friendly feature highlight pills
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                HighlightPill(icon = Icons.Default.Lock, label = "Private")
                HighlightPill(icon = Icons.Default.Groups, label = "Max 12")
                HighlightPill(icon = Icons.Default.AutoAwesome, label = "No ads")
            }

            Spacer(modifier = Modifier.height(26.dp))

            // Main single-tap sign-in card
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = colors.cardSurface,
                border = BorderStroke(1.dp, colors.divider),
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Button(
                        onClick = triggerSignIn,
                        enabled = !isSigningIn,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colorScheme.primary,
                            contentColor = colorScheme.onPrimary
                        ),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("google_login_button")
                    ) {
                        if (isSigningIn) {
                            CircularProgressIndicator(
                                color = colorScheme.onPrimary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "Getting your circle ready...",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.sp
                                )
                            )
                        } else {
                            Text(
                                text = stringResource(id = R.string.continue_with_google),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp
                                )
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = stringResource(id = R.string.google_signin_subtitle),
                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                        color = colors.secondaryText,
                        textAlign = TextAlign.Center
                    )

                    if (isAutoChecking && !isSigningIn) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            CircularProgressIndicator(
                                color = colorScheme.primary,
                                strokeWidth = 1.5.dp,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(id = R.string.auth_auto_checking),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.secondaryText
                            )
                        }
                    }

                    if (errorMessage != null) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = colorScheme.errorContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_error_banner")
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(verticalAlignment = Alignment.Top) {
                                    Icon(
                                        imageVector = Icons.Default.ErrorOutline,
                                        contentDescription = null,
                                        tint = colorScheme.onErrorContainer,
                                        modifier = Modifier
                                            .size(18.dp)
                                            .padding(top = 1.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = errorMessage ?: "",
                                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                                        color = colorScheme.onErrorContainer,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (!errorDetail.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = errorDetail,
                                            style = MaterialTheme.typography.labelSmall.copy(lineHeight = 15.sp),
                                            color = colorScheme.onErrorContainer.copy(alpha = 0.85f),
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(
                                            onClick = {
                                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                                clipboard?.setPrimaryClip(ClipData.newPlainText("ORBYN Sign-In Error", errorDetail))
                                                Toast.makeText(context, "Error details copied", Toast.LENGTH_SHORT).show()
                                            },
                                            modifier = Modifier.testTag("copy_auth_error_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.ContentCopy,
                                                contentDescription = "Copy error details",
                                                tint = colorScheme.onErrorContainer,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(color = colors.divider)

                    // Optional expandable customize section so returning users have zero clutter
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { showCustomize = !showCustomize }
                            .padding(horizontal = 4.dp, vertical = 10.dp)
                            .testTag("auth_customize_toggle"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(id = R.string.auth_customize_prompt),
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.Medium
                                ),
                                color = colors.primaryText
                            )
                            if (!showCustomize && (displayName.isNotBlank() || preferredHandle.isNotBlank())) {
                                val summary = listOfNotNull(
                                    displayName.trim().takeIf { it.isNotBlank() },
                                    preferredHandle.trim().takeIf { it.isNotBlank() }?.let { "@$it" }
                                ).joinToString(" • ")
                                Text(
                                    text = summary,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colorScheme.primary
                                )
                            }
                        }
                        Icon(
                            imageVector = if (showCustomize) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = if (showCustomize) "Hide options" else "Show options",
                            tint = colors.secondaryText
                        )
                    }

                    AnimatedVisibility(
                        visible = showCustomize,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = displayName,
                                onValueChange = { displayName = it.take(60) },
                                label = { Text(stringResource(id = R.string.auth_display_name_label)) },
                                placeholder = {
                                    Text(
                                        stringResource(id = R.string.auth_display_name_placeholder),
                                        color = colors.placeholderText
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Person,
                                        contentDescription = null,
                                        tint = colors.secondaryText
                                    )
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Words,
                                    imeAction = ImeAction.Next
                                ),
                                shape = RoundedCornerShape(12.dp),
                                colors = authInputColors,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.primaryText),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_name_input")
                            )

                            OutlinedTextField(
                                value = preferredHandle,
                                onValueChange = {
                                    preferredHandle = OrbynCloudRepository.sanitizeHandleInput(it)
                                    if (errorMessage != null && !handleIsInvalid) {
                                        errorMessage = null
                                    }
                                },
                                label = { Text(stringResource(id = R.string.auth_handle_label)) },
                                placeholder = {
                                    Text(
                                        stringResource(id = R.string.auth_handle_placeholder),
                                        color = colors.placeholderText
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.AlternateEmail,
                                        contentDescription = null,
                                        tint = if (handleIsInvalid) colorScheme.error else colors.secondaryText
                                    )
                                },
                                supportingText = {
                                    Text(
                                        text = if (handleIsInvalid) {
                                            stringResource(id = R.string.auth_handle_invalid)
                                        } else if (preferredHandle.isNotBlank()) {
                                            "You'll join as @$preferredHandle"
                                        } else {
                                            stringResource(id = R.string.auth_handle_helper)
                                        },
                                        color = when {
                                            handleIsInvalid -> colorScheme.error
                                            preferredHandle.isNotBlank() -> colorScheme.primary
                                            else -> colors.secondaryText
                                        },
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                isError = handleIsInvalid,
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                shape = RoundedCornerShape(12.dp),
                                colors = authInputColors,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.primaryText),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_handle_input")
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = stringResource(id = R.string.auth_footer_note),
                style = MaterialTheme.typography.labelSmall,
                color = colors.secondaryText,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun HighlightPill(
    icon: ImageVector,
    label: String
) {
    val colors = OrbynTheme.colors
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = colors.selectedContainer
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colorScheme.primary,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = colors.onSelectedContainer
            )
        }
    }
}
