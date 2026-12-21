package com.campusweb.app.ui.login

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.campusweb.app.R
import com.campusweb.app.data.remote.AmritaCampus
import com.campusweb.app.data.remote.AmritaCampuses
import com.campusweb.app.ui.components.BubblyCard
import com.campusweb.app.ui.components.BubblyIconBadge
import com.campusweb.app.ui.theme.RetroBorder
import com.campusweb.app.ui.theme.RetroEmerald
import com.campusweb.app.ui.theme.RetroEmeraldContainer
import com.campusweb.app.ui.theme.RetroGold
import com.campusweb.app.ui.theme.RetroMintWhite
import com.campusweb.app.ui.theme.RetroPanelHigh
import com.campusweb.app.ui.theme.RetroSageGray
import com.campusweb.app.ui.theme.RetroVoid
import com.campusweb.app.ui.theme.StatusCritical
import com.campusweb.app.ui.theme.StatusCriticalContainer

@Composable
fun LoginScreen(
    modifier: Modifier = Modifier,
    viewModel: LoginViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Spacer(modifier = Modifier.height(4.dp))

        // Centered Kampus Kapsule pill brand emblem
        Surface(
            shape = CircleShape,
            color = RetroPanelHigh,
            border = BorderStroke(
                1.25.dp,
                Brush.horizontalGradient(listOf(RetroEmerald, RetroGold))
            )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(RetroEmerald, RetroGold))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Medication,
                        contentDescription = null,
                        tint = RetroVoid,
                        modifier = Modifier.size(15.dp)
                    )
                }
                Text(
                    text = "Kampus Kapsule",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = RetroGold
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (state.step == LoginStep.SELECT_CAMPUS) {
            CampusSelectionStep(
                selectedCampus = state.selectedCampus,
                errorMessage = state.errorMessage,
                onSelectCampus = viewModel::selectCampus,
                onContinue = viewModel::continueToCredentials
            )
        } else {
            CredentialsStep(
                state = state,
                onBack = viewModel::backToCampusSelection,
                onUsernameChange = viewModel::onUsernameChange,
                onPasswordChange = viewModel::onPasswordChange,
                onBackendUrlChange = viewModel::onBackendUrlChange,
                onSignIn = viewModel::signIn
            )
        }

        Text(
            text = "Independent student companion app (not officially affiliated with Amrita Vishwa Vidyapeetham). Passwords are never saved on this device or server — only a temporary encrypted session token is stored.",
            style = MaterialTheme.typography.labelSmall,
            color = RetroSageGray,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 8.dp)
        )

        Spacer(modifier = Modifier.height(10.dp))
    }
}

@Composable
private fun CampusSelectionStep(
    selectedCampus: AmritaCampus?,
    errorMessage: String?,
    onSelectCampus: (AmritaCampus) -> Unit,
    onContinue: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = "Which campus are you from?",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.ExtraBold,
            color = RetroMintWhite,
            textAlign = TextAlign.Center
        )
        Text(
            text = "Select your Amrita campus to connect to the right AUMS login portal.",
            style = MaterialTheme.typography.bodySmall,
            color = RetroSageGray,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 10.dp)
        )
    }

    BubblyCard(
        borderColor = RetroEmerald,
        backgroundColor = RetroPanelHigh,
        cornerRadius = 26.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AmritaCampuses.all.forEach { campus ->
                val isSelected = selectedCampus?.name == campus.name
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            if (isSelected) RetroEmeraldContainer else RetroVoid.copy(alpha = 0.45f)
                        )
                        .border(
                            width = if (isSelected) 1.6.dp else 1.dp,
                            color = if (isSelected) RetroEmerald else RetroBorder,
                            shape = RoundedCornerShape(16.dp)
                        )
                        .clickable { onSelectCampus(campus) }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    BubblyIconBadge(
                        icon = if (isSelected) Icons.Rounded.School else Icons.Rounded.LocationOn,
                        tint = if (isSelected) RetroGold else RetroEmerald,
                        size = 34.dp,
                        iconSize = 18.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = campus.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isSelected) RetroGold else RetroMintWhite
                        )
                        Text(
                            text = campus.hostLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = RetroSageGray
                        )
                    }
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Selected",
                            tint = RetroEmerald,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            AnimatedVisibility(visible = errorMessage != null) {
                ErrorBanner(message = errorMessage.orEmpty())
            }

            Spacer(modifier = Modifier.height(4.dp))

            Button(
                onClick = onContinue,
                enabled = selectedCampus != null,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = RetroEmerald,
                    contentColor = RetroVoid,
                    disabledContainerColor = RetroEmerald.copy(alpha = 0.35f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Text(
                    text = if (selectedCampus != null) "Continue to ${selectedCampus.name}" else "Select a Campus",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.sp
                )
                Spacer(Modifier.size(8.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun CredentialsStep(
    state: LoginUiState,
    onBack: () -> Unit,
    onUsernameChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onBackendUrlChange: (String) -> Unit,
    onSignIn: () -> Unit
) {
    var passwordVisible by remember { mutableStateOf(false) }
    var showServerSettings by remember { mutableStateOf(false) }
    val campus = state.selectedCampus

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = RetroEmerald,
        unfocusedBorderColor = RetroBorder,
        focusedLabelColor = RetroEmerald,
        unfocusedLabelColor = RetroSageGray,
        cursorColor = RetroGold,
        focusedTextColor = RetroMintWhite,
        unfocusedTextColor = RetroMintWhite
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = "${campus?.name ?: "Amrita"} AUMS Login",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.ExtraBold,
            color = RetroMintWhite,
            textAlign = TextAlign.Center
        )
        Text(
            text = campus?.hostLabel ?: "Sign in with your university roll number & password",
            style = MaterialTheme.typography.bodySmall,
            color = RetroEmerald,
            textAlign = TextAlign.Center
        )
    }

    BubblyCard(
        borderColor = RetroEmerald,
        backgroundColor = RetroPanelHigh,
        cornerRadius = 26.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.School,
                        contentDescription = null,
                        tint = RetroGold,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = campus?.name ?: "",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = RetroGold
                    )
                }
                TextButton(onClick = onBack, enabled = !state.isLoading) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = null,
                        tint = RetroEmerald,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.size(4.dp))
                    Text("Change Campus", color = RetroEmerald, fontWeight = FontWeight.SemiBold)
                }
            }

            OutlinedTextField(
                value = state.username,
                onValueChange = onUsernameChange,
                label = { Text("AUMS Username / Roll No.") },
                leadingIcon = {
                    Icon(Icons.Rounded.Person, contentDescription = null, tint = RetroEmerald)
                },
                singleLine = true,
                enabled = !state.isLoading,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Next
                ),
                shape = RoundedCornerShape(18.dp),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = state.password,
                onValueChange = onPasswordChange,
                label = { Text("Password") },
                leadingIcon = {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = RetroEmerald)
                },
                trailingIcon = {
                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                        Icon(
                            imageVector = if (passwordVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = if (passwordVisible) "Hide password" else "Show password",
                            tint = RetroSageGray
                        )
                    }
                },
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                singleLine = true,
                enabled = !state.isLoading,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { onSignIn() }),
                shape = RoundedCornerShape(18.dp),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(RetroVoid.copy(alpha = 0.55f))
                    .border(1.dp, RetroBorder, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                BubblyIconBadge(
                    icon = Icons.Rounded.Security,
                    tint = RetroGold,
                    size = 30.dp,
                    iconSize = 15.dp
                )
                Column {
                    Text(
                        text = "Stateless Session · Zero Password Storage",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = RetroMintWhite
                    )
                    Text(
                        text = "Only your temporary encrypted session ID is kept on device.",
                        style = MaterialTheme.typography.labelSmall,
                        color = RetroSageGray
                    )
                }
            }

            AnimatedVisibility(visible = state.errorMessage != null) {
                ErrorBanner(message = state.errorMessage.orEmpty())
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { showServerSettings = !showServerSettings }
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Backend Server Settings",
                    style = MaterialTheme.typography.labelLarge,
                    color = RetroGold,
                    fontWeight = FontWeight.Bold
                )
                Icon(
                    imageVector = if (showServerSettings) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = RetroGold
                )
            }

            AnimatedVisibility(visible = showServerSettings) {
                OutlinedTextField(
                    value = state.backendUrl,
                    onValueChange = onBackendUrlChange,
                    label = { Text("Backend URL") },
                    supportingText = { Text("Emulator default: http://10.0.2.2:8000/", color = RetroSageGray) },
                    leadingIcon = {
                        Icon(Icons.Rounded.Dns, contentDescription = null, tint = RetroGold)
                    },
                    singleLine = true,
                    enabled = !state.isLoading,
                    shape = RoundedCornerShape(16.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Button(
                onClick = onSignIn,
                enabled = !state.isLoading,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = RetroEmerald,
                    contentColor = RetroVoid,
                    disabledContainerColor = RetroEmerald.copy(alpha = 0.45f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                if (state.isLoading) {
                    CircularProgressIndicator(
                        color = RetroVoid,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.size(10.dp))
                    Text(
                        text = "Authenticating with AUMS…",
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.4.sp
                    )
                } else {
                    Text(
                        text = "Sign In & Sync Portal",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp,
                        letterSpacing = 0.4.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun ErrorBanner(message: String) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = StatusCriticalContainer,
        border = BorderStroke(1.dp, StatusCritical.copy(alpha = 0.7f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Warning,
                contentDescription = null,
                tint = StatusCritical,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = StatusCritical,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
