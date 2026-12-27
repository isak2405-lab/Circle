package com.example.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.remote.OrbynCloudRepository
import com.example.data.remote.UserProfileDoc
import com.example.ui.theme.OrbynTheme
import kotlinx.coroutines.launch

@Composable
fun WelcomeSetupDialog(
    profile: UserProfileDoc,
    cloudRepository: OrbynCloudRepository,
    onDone: (notice: String) -> Unit,
    onSkip: () -> Unit
) {
    val colors = OrbynTheme.colors
    val colorScheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()

    var name by remember(profile.uid) { mutableStateOf(profile.name) }
    var handle by remember(profile.uid) { mutableStateOf(profile.username) }
    var isSaving by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val cleanName = name.trim()
    val cleanHandle = OrbynCloudRepository.sanitizeHandleInput(handle)
    val handleInvalid = !OrbynCloudRepository.isValidHandle(cleanHandle)

    val inputColors = OutlinedTextFieldDefaults.colors(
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

    AlertDialog(
        onDismissRequest = { if (!isSaving) onSkip() },
        containerColor = colors.cardSurface,
        shape = RoundedCornerShape(22.dp),
        title = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AsyncImage(
                    model = profile.avatarUrl,
                    contentDescription = profile.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .border(2.dp, colorScheme.primary, CircleShape)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Welcome to ORBYN!",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = colors.primaryText,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Confirm how friends will see you in your circle.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryText,
                    textAlign = TextAlign.Center
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(60) },
                    label = { Text("Your name") },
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
                    colors = inputColors,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.primaryText),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("welcome_name_input")
                )

                OutlinedTextField(
                    value = handle,
                    onValueChange = {
                        handle = OrbynCloudRepository.sanitizeHandleInput(it)
                        errorText = null
                    },
                    label = { Text("Your username") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.AlternateEmail,
                            contentDescription = null,
                            tint = if (handleInvalid) colorScheme.error else colors.secondaryText
                        )
                    },
                    supportingText = {
                        Text(
                            text = if (handleInvalid) {
                                "Please use at least 2 letters or numbers."
                            } else {
                                "Friends can invite you with @$cleanHandle"
                            },
                            color = if (handleInvalid) colorScheme.error else colors.secondaryText,
                            style = MaterialTheme.typography.labelSmall
                        )
                    },
                    isError = handleInvalid,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    shape = RoundedCornerShape(12.dp),
                    colors = inputColors,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.primaryText),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("welcome_handle_input")
                )

                if (errorText != null) {
                    Text(
                        text = errorText ?: "",
                        color = colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (handleInvalid) {
                        errorText = "Please choose a username with at least 2 letters or numbers."
                        return@Button
                    }
                    val finalName = cleanName.ifBlank { profile.name }
                    if (finalName == profile.name && cleanHandle == profile.username) {
                        onDone("You're all set as @$cleanHandle!")
                        return@Button
                    }
                    isSaving = true
                    errorText = null
                    scope.launch {
                        val res = cloudRepository.updateProfile(
                            name = finalName,
                            username = cleanHandle,
                            bio = profile.bio,
                            avatarUrl = profile.avatarUrl,
                            statusText = profile.statusText
                        )
                        isSaving = false
                        res.onSuccess {
                            onDone("You're all set as @$cleanHandle!")
                        }.onFailure { err ->
                            errorText = err.localizedMessage ?: "Couldn't save that username. Please try another."
                        }
                    }
                },
                enabled = !isSaving,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("welcome_save_button")
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        color = colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Saving...")
                } else {
                    Text(
                        text = "Start using ORBYN",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    )
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onSkip,
                enabled = !isSaving,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("welcome_skip_button")
            ) {
                Text("Maybe later", color = colors.secondaryText)
            }
        }
    )
}
