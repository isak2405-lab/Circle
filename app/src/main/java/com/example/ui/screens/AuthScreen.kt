package com.example.ui.screens

import android.app.Activity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.remote.OrbynCloudRepository
import com.example.ui.CircleViewModel
import com.example.ui.theme.OrbynTheme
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
    val activity = context as? Activity
    val coroutineScope = rememberCoroutineScope()

    var preferredHandle by remember { mutableStateOf("") }
    var isSigningIn by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // Attempt silent Credential Manager sign-in once on launch when available
    LaunchedEffect(cloudRepository, activity) {
        if (cloudRepository != null && activity != null && cloudRepository.auth.currentUser == null) {
            isSigningIn = true
            val result = cloudRepository.attemptAutoSignIn(activity)
            isSigningIn = false
            result.onFailure {
                // Silent auto sign-in may have no authorized account yet; wait for button tap
            }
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
        focusedContainerColor = colors.cardSurface,
        unfocusedContainerColor = colors.cardSurface
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvas)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_circle_logo),
                contentDescription = "ORBYN Logo",
                tint = Color.Unspecified,
                modifier = Modifier.size(72.dp)
            )

            Spacer(modifier = Modifier.height(14.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "orbyn",
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-1.2).sp,
                        fontSize = 36.sp
                    ),
                    color = colors.primaryText
                )
                Text(
                    text = ".",
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontWeight = FontWeight.Black,
                        fontSize = 36.sp
                    ),
                    color = colorScheme.primary
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "Your inner orbit. Less noise. Closer circle.",
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.Medium,
                    fontSize = 14.sp
                ),
                color = colors.secondaryText,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(28.dp))

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = colors.cardSurface,
                border = BorderStroke(1.dp, colors.divider),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = colors.selectedContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Shield,
                                contentDescription = null,
                                tint = colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = stringResource(id = R.string.google_signin_subtitle),
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = colors.onSelectedContainer,
                                    lineHeight = 18.sp
                                )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    OutlinedTextField(
                        value = preferredHandle,
                        onValueChange = { preferredHandle = it.lowercase().filter { ch -> ch.isLetterOrDigit() || ch == '_' || ch == '.' || ch == '-' } },
                        label = { Text("Preferred @handle (optional for new circle)") },
                        placeholder = { Text("e.g. alexvance", color = colors.placeholderText) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.AlternateEmail,
                                contentDescription = null,
                                tint = colors.secondaryText
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = authInputColors,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.primaryText),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_handle_input")
                    )

                    if (errorMessage != null) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = errorMessage ?: "",
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onErrorContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    Button(
                        onClick = {
                            if (cloudRepository != null && activity != null) {
                                errorMessage = null
                                isSigningIn = true
                                coroutineScope.launch {
                                    val res = cloudRepository.signInWithGoogle(
                                        activity = activity,
                                        preferredHandle = preferredHandle
                                    )
                                    isSigningIn = false
                                    res.onFailure { exc ->
                                        errorMessage = exc.localizedMessage
                                            ?: "Google Sign-In did not complete. Please try again."
                                    }
                                }
                            } else {
                                val fallbackHandle = preferredHandle.ifBlank { "alexvance" }
                                viewModel?.login("$fallbackHandle@gmail.com", fallbackHandle)
                            }
                        },
                        enabled = !isSigningIn,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colorScheme.primary,
                            contentColor = colorScheme.onPrimary
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("google_login_button")
                    ) {
                        if (isSigningIn) {
                            CircularProgressIndicator(
                                color = colorScheme.onPrimary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("Connecting to ORBYN...")
                        } else {
                            Text(
                                text = stringResource(id = R.string.continue_with_google),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp
                                )
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "12-person Close Circle limit • Private by design",
                style = MaterialTheme.typography.labelSmall,
                color = colors.secondaryText,
                textAlign = TextAlign.Center
            )
        }
    }
}
