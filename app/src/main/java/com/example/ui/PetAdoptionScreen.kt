package com.example.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AVAILABLE_PET_OPTIONS
import com.example.data.PetOption
import com.example.data.PetProfile
import com.example.ui.theme.DeepNavyText
import com.example.ui.theme.GrassGreen
import com.example.ui.theme.MutedSlateText
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.SkyBlueLight
import com.example.ui.theme.SunnyYellow
import com.example.ui.theme.SunnyYellowLight
import com.example.ui.theme.SunshineOrange

@Composable
fun PetAdoptionScreen(
    existingPet: PetProfile?,
    kioskStatus: com.example.kiosk.KioskStatus,
    onPowerOffAndLock: () -> Unit,
    onOpenAdminAuth: () -> Unit,
    onConfirmPet: (name: String, emoji: String, speciesName: String) -> Unit
) {
    val initialOption = remember(existingPet) {
        AVAILABLE_PET_OPTIONS.firstOrNull { it.emoji == existingPet?.petEmoji }
            ?: AVAILABLE_PET_OPTIONS.first()
    }
    var selectedOption by remember { mutableStateOf(initialOption) }
    var petNameInput by remember {
        mutableStateOf(existingPet?.petName ?: initialOption.defaultCuteName)
    }

    val previewScale by animateFloatAsState(
        targetValue = 1.12f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "petPreviewBounce"
    )

    val onSelectOption: (PetOption) -> Unit = { option ->
        val wasDefaultName = AVAILABLE_PET_OPTIONS.any {
            it.defaultCuteName.equals(petNameInput.trim(), ignoreCase = true)
        }
        selectedOption = option
        if (wasDefaultName || petNameInput.isBlank()) {
            petNameInput = option.defaultCuteName
        }
    }

    val onConfirm: () -> Unit = {
        val finalName = petNameInput.trim().ifBlank { selectedOption.defaultCuteName }
        onConfirmPet(finalName, selectedOption.emoji, selectedOption.speciesName)
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.Center
        ) {
            val isTablet = maxWidth >= 600.dp

            if (isTablet) {
                // Canonical Two-Pane Tablet Layout
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 1040.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 32.dp, vertical = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    KioskControlTopStrip(
                        kioskStatus = kioskStatus,
                        onPowerOffAndLock = onPowerOffAndLock,
                        onOpenAdminAuth = onOpenAdminAuth
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(28.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                    // Left Pane: Big Pet Preview Showcase Card
                    Card(
                        shape = RoundedCornerShape(32.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(3.dp, SunnyYellow),
                        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
                        modifier = Modifier.weight(0.45f)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(164.dp)
                                    .scale(previewScale)
                                    .clip(CircleShape)
                                    .background(SunnyYellowLight),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = selectedOption.emoji,
                                    fontSize = 92.sp
                                )
                            }

                            Surface(
                                shape = RoundedCornerShape(50),
                                color = SkyBlueLight
                            ) {
                                Text(
                                    text = "${selectedOption.speciesName} • ${petNameInput.ifBlank { selectedOption.defaultCuteName }}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = DeepNavyText,
                                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                                )
                            }

                            Text(
                                text = "Chọn Thú Cưng Của Bé 🐾",
                                style = MaterialTheme.typography.headlineLarge,
                                color = DeepNavyText,
                                textAlign = TextAlign.Center
                            )

                            Text(
                                text = "Xem video học tiếng Anh để nhận Bánh 🧁 cho thú cưng ăn và lớn lên nhé!",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MutedSlateText,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    // Right Pane: Pet Avatar Grid + Name Input + Confirm Button
                    Column(
                        modifier = Modifier.weight(0.55f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        PetAvatarPickerGrid(
                            selectedOption = selectedOption,
                            cardWidth = 128.dp,
                            emojiFontSize = 48,
                            onSelectOption = onSelectOption
                        )

                        PetNameInputCard(
                            petNameInput = petNameInput,
                            onPetNameChange = { if (it.length <= 18) petNameInput = it }
                        )

                        ConfirmAdoptionButton(
                            displayName = petNameInput.ifBlank { selectedOption.defaultCuteName },
                            onConfirm = onConfirm
                        )
                    }
                }
                }
            } else {
                // Compact Phone Single-Column Layout
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 540.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    KioskControlTopStrip(
                        kioskStatus = kioskStatus,
                        onPowerOffAndLock = onPowerOffAndLock,
                        onOpenAdminAuth = onOpenAdminAuth
                    )
                    Box(
                        modifier = Modifier
                            .size(120.dp)
                            .scale(previewScale)
                            .clip(CircleShape)
                            .background(SunnyYellowLight),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = selectedOption.emoji,
                            fontSize = 68.sp
                        )
                    }

                    Text(
                        text = "Chọn Thú Cưng Của Bé 🐾",
                        style = MaterialTheme.typography.headlineLarge,
                        color = DeepNavyText,
                        textAlign = TextAlign.Center
                    )

                    Text(
                        text = "Xem video học tiếng Anh để nhận Bánh 🧁 cho thú cưng ăn và lớn lên nhé!",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MutedSlateText,
                        textAlign = TextAlign.Center
                    )

                    PetAvatarPickerGrid(
                        selectedOption = selectedOption,
                        cardWidth = 104.dp,
                        emojiFontSize = 40,
                        onSelectOption = onSelectOption
                    )

                    PetNameInputCard(
                        petNameInput = petNameInput,
                        onPetNameChange = { if (it.length <= 18) petNameInput = it }
                    )

                    ConfirmAdoptionButton(
                        displayName = petNameInput.ifBlank { selectedOption.defaultCuteName },
                        onConfirm = onConfirm
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PetAvatarPickerGrid(
    selectedOption: PetOption,
    cardWidth: Dp,
    emojiFontSize: Int,
    onSelectOption: (PetOption) -> Unit
) {
    FlowRow(
        maxItemsInEachRow = 3,
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        AVAILABLE_PET_OPTIONS.forEachIndexed { index, option ->
            val isSelected = option.emoji == selectedOption.emoji
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isSelected) SunnyYellowLight else Color.White
                ),
                border = BorderStroke(
                    width = if (isSelected) 3.dp else 1.5.dp,
                    color = if (isSelected) SunshineOrange else Color(0xFFDCE2EC)
                ),
                elevation = CardDefaults.cardElevation(
                    defaultElevation = if (isSelected) 6.dp else 1.dp
                ),
                modifier = Modifier
                    .width(cardWidth)
                    .clip(RoundedCornerShape(24.dp))
                    .clickable { onSelectOption(option) }
                    .testTag("pet_option_$index")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp, horizontal = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(text = option.emoji, fontSize = emojiFontSize.sp)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = option.speciesName,
                        style = MaterialTheme.typography.labelLarge,
                        color = DeepNavyText,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PetNameInputCard(
    petNameInput: String,
    onPetNameChange: (String) -> Unit
) {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.5.dp, SkyBlue.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            OutlinedTextField(
                value = petNameInput,
                onValueChange = onPetNameChange,
                label = { Text("Đặt tên cho thú cưng") },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = SunshineOrange,
                    unfocusedBorderColor = SkyBlue
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pet_name_input")
            )

            Spacer(modifier = Modifier.height(10.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("Milo", "Bông", "Rex", "Kem", "Đậu").forEach { suggested ->
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (petNameInput == suggested) SunnyYellow else SkyBlueLight,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { onPetNameChange(suggested) }
                    ) {
                        Text(
                            text = suggested,
                            style = MaterialTheme.typography.labelLarge,
                            fontSize = 13.sp,
                            color = DeepNavyText,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ConfirmAdoptionButton(
    displayName: String,
    onConfirm: () -> Unit
) {
    Button(
        onClick = onConfirm,
        shape = RoundedCornerShape(24.dp),
        colors = ButtonDefaults.buttonColors(containerColor = GrassGreen),
        contentPadding = PaddingValues(vertical = 16.dp, horizontal = 24.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("confirm_pet_button")
    ) {
        Icon(
            imageVector = Icons.Default.Check,
            contentDescription = null,
            tint = Color.White
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "Bắt Đầu Nuôi $displayName & Học Ngay! 🧁",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
    }
}
