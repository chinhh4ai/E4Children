package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.PetProfile
import com.example.ui.theme.BerryPink
import com.example.ui.theme.DeepNavyText
import com.example.ui.theme.GrassGreen
import com.example.ui.theme.GrassGreenLight
import com.example.ui.theme.LockedGrayBg
import com.example.ui.theme.LockedGrayBorder
import com.example.ui.theme.MutedSlateText
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.SkyBlueLight
import com.example.ui.theme.SunnyYellow
import com.example.ui.theme.SunnyYellowLight
import com.example.ui.theme.SunshineOrange

@Composable
fun LessonListScreen(
    uiState: KidVideoUiState,
    kioskStatus: com.example.kiosk.KioskStatus,
    allowedKioskApps: List<com.example.kiosk.KioskAppInfo> = emptyList(),
    allowedAppFeedbackMessage: String? = null,
    onLaunchAllowedKioskApp: (String) -> Unit = {},
    onPowerOffAndLock: () -> Unit,
    onOpenAdminAuth: () -> Unit,
    onSelectLesson: (LessonWithUnlockStatus) -> Unit,
    onSelectLevel: (String) -> Unit,
    onFeedPetCake: () -> Unit,
    onEditPet: () -> Unit,
    onDismissLockedPrompt: () -> Unit
) {
    val activeLevelStatus = uiState.levelStatuses.firstOrNull { it.levelName == uiState.selectedLevel }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            val isTablet = maxWidth >= 600.dp
            val isExpandedTablet = maxWidth >= 840.dp

            if (isTablet) {
                // Canonical Two-Pane Tablet Layout
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 1360.dp)
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    // Left Supporting Pane (Kiosk Bar + Pet Habitat + Continue Current Episode Hero Card)
                    Column(
                        modifier = Modifier
                            .width(if (isExpandedTablet) 360.dp else 300.dp)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        KioskControlTopStrip(
                            kioskStatus = kioskStatus,
                            onPowerOffAndLock = onPowerOffAndLock,
                            onOpenAdminAuth = onOpenAdminAuth
                        )

                        AllowedKioskAppsStrip(
                            allowedApps = allowedKioskApps,
                            requiredStudyMinutes = kioskStatus.requiredStudyMinutes,
                            rewardAppMinutes = kioskStatus.rewardAppMinutes,
                            feedbackMessage = allowedAppFeedbackMessage,
                            onLaunchApp = onLaunchAllowedKioskApp
                        )

                        uiState.petProfile?.let { pet ->
                            PetHabitatCard(
                                pet = pet,
                                reactionMessage = uiState.petReactionMessage,
                                totalStars = uiState.totalStarsEarned,
                                isTabletLayout = true,
                                onFeedCake = onFeedPetCake,
                                onEditPet = onEditPet
                            )
                        }

                        uiState.recommendedContinueLesson?.let { currentLesson ->
                            BigPlayNowHeroTile(
                                item = currentLesson,
                                onClick = { onSelectLesson(currentLesson) }
                            )
                        }
                    }

                    // Right Main Content Pane (Tier 1: Level Selector + Tier 2: Sequential Lesson List with Tier 3: Episode Progress)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        LevelSelectorRow(
                            levelStatuses = uiState.levelStatuses,
                            availableLevels = uiState.availableLevels,
                            selectedLevel = uiState.selectedLevel,
                            onSelectLevel = onSelectLevel
                        )

                        activeLevelStatus?.let { lvlStatus ->
                            LevelHierarchySummaryBanner(levelStatus = lvlStatus)
                        }

                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("lesson_list_column"),
                            contentPadding = PaddingValues(bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(
                                items = uiState.lessonsInSelectedLevel,
                                key = { it.lesson.id }
                            ) { item ->
                                SequentialLessonHierarchyCard(
                                    item = item,
                                    onClick = { onSelectLesson(item) }
                                )
                            }
                        }
                    }
                }
            } else {
                // Compact Phone Single-Feed Hierarchical Layout (Level => Lesson => Episode)
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 600.dp)
                        .testTag("lesson_list_column"),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // 0. Kiosk Control Bar (Lock Screen & Power Off + Admin Password Exit)
                    item {
                        KioskControlTopStrip(
                            kioskStatus = kioskStatus,
                            onPowerOffAndLock = onPowerOffAndLock,
                            onOpenAdminAuth = onOpenAdminAuth
                        )
                    }

                    // 0b. Whitelisted Kiosk Apps Strip (max 3 apps configured by Admin)
                    if (allowedKioskApps.isNotEmpty() || !allowedAppFeedbackMessage.isNullOrBlank()) {
                        item {
                            AllowedKioskAppsStrip(
                                allowedApps = allowedKioskApps,
                                requiredStudyMinutes = kioskStatus.requiredStudyMinutes,
                                rewardAppMinutes = kioskStatus.rewardAppMinutes,
                                feedbackMessage = allowedAppFeedbackMessage,
                                onLaunchApp = onLaunchAllowedKioskApp
                            )
                        }
                    }

                    // 1. Virtual Pet Habitat Card + Global Star Score
                    uiState.petProfile?.let { pet ->
                        item {
                            PetHabitatCard(
                                pet = pet,
                                reactionMessage = uiState.petReactionMessage,
                                totalStars = uiState.totalStarsEarned,
                                isTabletLayout = false,
                                onFeedCake = onFeedPetCake,
                                onEditPet = onEditPet
                            )
                        }
                    }

                    // 2. Tier 1: Level Selector Row (Starts at Level 1 -> Level 2 -> ... -> Level 6)
                    item {
                        LevelSelectorRow(
                            levelStatuses = uiState.levelStatuses,
                            availableLevels = uiState.availableLevels,
                            selectedLevel = uiState.selectedLevel,
                            onSelectLevel = onSelectLevel
                        )
                    }

                    // 3. Level Hierarchy Summary Banner
                    activeLevelStatus?.let { lvlStatus ->
                        item {
                            LevelHierarchySummaryBanner(levelStatus = lvlStatus)
                        }
                    }

                    // 4. Quick 1-Tap Play Current Unlocked Episode inside Current Lesson
                    uiState.recommendedContinueLesson?.let { currentLesson ->
                        item {
                            BigPlayNowHeroTile(
                                item = currentLesson,
                                onClick = { onSelectLesson(currentLesson) }
                            )
                        }
                    }

                    // 5. Tier 2 & Tier 3: Ordered Sequential Lessons (Lesson 1 -> Lesson 2 -> ...) with Episode Progress & Stars
                    items(
                        items = uiState.lessonsInSelectedLevel,
                        key = { it.lesson.id }
                    ) { item ->
                        SequentialLessonHierarchyCard(
                            item = item,
                            onClick = { onSelectLesson(item) }
                        )
                    }
                }
            }
        }
    }

    if (uiState.lockedPromptMessage != null) {
        AlertDialog(
            onDismissRequest = onDismissLockedPrompt,
            icon = {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(SunnyYellowLight),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = SunshineOrange,
                        modifier = Modifier.size(34.dp)
                    )
                }
            },
            title = {
                Text(
                    text = "⭐⭐ Học Tuần Tự: Level => Lesson => Episode",
                    style = MaterialTheme.typography.headlineMedium,
                    textAlign = TextAlign.Center,
                    color = DeepNavyText
                )
            },
            text = {
                Text(
                    text = uiState.lockedPromptMessage,
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                    color = DeepNavyText
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDismissLockedPrompt()
                        uiState.recommendedContinueLesson?.let { onSelectLesson(it) }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SunshineOrange),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("go_to_unlocked_lesson_button")
                ) {
                    Icon(imageVector = Icons.Default.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Học Episode đang mở ngay")
                }
            }
        )
    }
}

@Composable
private fun LevelHierarchySummaryBanner(
    levelStatus: LevelWithUnlockStatus
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = SkyBlueLight,
        border = BorderStroke(1.5.dp, SkyBlue.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${levelStatus.levelName} • Tiến độ: ${levelStatus.completedLessonsCount}/${levelStatus.totalLessonsCount} Lesson",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = DeepNavyText
                )
                Text(
                    text = "Bắt đầu từ Lesson 1 -> Episode 1 (Học đủ 2 lần mỗi Episode nhận 2 sao ⭐⭐ & mở Episode tiếp theo)",
                    style = MaterialTheme.typography.bodySmall,
                    fontSize = 11.sp,
                    color = MutedSlateText
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Surface(
                shape = RoundedCornerShape(50),
                color = SunnyYellow
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = null,
                        tint = SunshineOrange,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "${levelStatus.earnedStars} sao",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = DeepNavyText
                    )
                }
            }
        }
    }
}

@Composable
private fun PetHabitatCard(
    pet: PetProfile,
    reactionMessage: String?,
    totalStars: Int,
    isTabletLayout: Boolean,
    onFeedCake: () -> Unit,
    onEditPet: () -> Unit
) {
    val targetDp = if (isTabletLayout) (pet.avatarSizeDp + 16).dp else pet.avatarSizeDp.dp
    val animatedAvatarSize by animateDpAsState(
        targetValue = targetDp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "petAvatarGrowth"
    )

    Card(
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(2.5.dp, SunnyYellow),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("pet_habitat_card")
    ) {
        if (isTabletLayout) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = pet.petName,
                            style = MaterialTheme.typography.headlineMedium,
                            color = DeepNavyText
                        )
                        IconButton(
                            onClick = onEditPet,
                            modifier = Modifier
                                .size(36.dp)
                                .testTag("edit_pet_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Đổi thú cưng",
                                tint = MutedSlateText,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Surface(
                        color = SunnyYellow,
                        shape = RoundedCornerShape(50)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Star,
                                contentDescription = null,
                                tint = SunshineOrange,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Tổng: $totalStars ⭐",
                                style = MaterialTheme.typography.labelLarge,
                                color = DeepNavyText
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Box(
                    modifier = Modifier
                        .size(animatedAvatarSize.coerceIn(68.dp, 128.dp))
                        .clip(CircleShape)
                        .background(SunnyYellowLight)
                        .clickable { onFeedCake() },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = pet.petEmoji,
                        fontSize = ((pet.avatarSizeDp + 16) * 0.56f).sp
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "${pet.growthStageTitle} • Đã ăn ${pet.fedCakesTotal}/${pet.nextLevelTargetCakes} 🧁",
                    style = MaterialTheme.typography.labelLarge,
                    fontSize = 14.sp,
                    color = SunshineOrange,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(8.dp))

                LinearProgressIndicator(
                    progress = { pet.levelProgressFraction },
                    color = GrassGreen,
                    trackColor = GrassGreenLight,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(12.dp)
                        .clip(RoundedCornerShape(50))
                )

                Spacer(modifier = Modifier.height(14.dp))

                Button(
                    onClick = onFeedCake,
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (pet.availableCakes > 0) BerryPink else LockedGrayBg
                    ),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("feed_pet_button")
                ) {
                    Text(text = "🧁", fontSize = 22.sp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Cho ${pet.petName} ăn (${pet.availableCakes} bánh)",
                        style = MaterialTheme.typography.labelLarge,
                        fontSize = 14.sp,
                        color = if (pet.availableCakes > 0) Color.White else MutedSlateText
                    )
                }

                AnimatedVisibility(visible = !reactionMessage.isNullOrBlank()) {
                    Surface(
                        color = SkyBlueLight,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp)
                    ) {
                        Text(
                            text = reactionMessage.orEmpty(),
                            style = MaterialTheme.typography.labelLarge,
                            color = DeepNavyText,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        } else {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(animatedAvatarSize.coerceIn(52.dp, 108.dp))
                            .clip(CircleShape)
                            .background(SunnyYellowLight)
                            .clickable { onFeedCake() },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = pet.petEmoji,
                            fontSize = (pet.avatarSizeDp * 0.56f).sp
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = pet.petName,
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = DeepNavyText
                                )
                                IconButton(
                                    onClick = onEditPet,
                                    modifier = Modifier
                                        .size(32.dp)
                                        .testTag("edit_pet_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = "Đổi thú cưng",
                                        tint = MutedSlateText,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }

                            Surface(
                                color = SunnyYellow,
                                shape = RoundedCornerShape(50)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Star,
                                        contentDescription = null,
                                        tint = SunshineOrange,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "$totalStars ⭐",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = DeepNavyText
                                    )
                                }
                            }
                        }

                        Text(
                            text = "${pet.growthStageTitle} • Đã ăn ${pet.fedCakesTotal}/${pet.nextLevelTargetCakes} 🧁",
                            style = MaterialTheme.typography.labelLarge,
                            fontSize = 13.sp,
                            color = SunshineOrange
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        LinearProgressIndicator(
                            progress = { pet.levelProgressFraction },
                            color = GrassGreen,
                            trackColor = GrassGreenLight,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(RoundedCornerShape(50))
                        )
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Button(
                        onClick = onFeedCake,
                        shape = RoundedCornerShape(20.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (pet.availableCakes > 0) BerryPink else LockedGrayBg
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        modifier = Modifier.testTag("feed_pet_button")
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(text = "🧁", fontSize = 22.sp)
                            Text(
                                text = "Cho ăn (${pet.availableCakes})",
                                style = MaterialTheme.typography.labelLarge,
                                fontSize = 12.sp,
                                color = if (pet.availableCakes > 0) Color.White else MutedSlateText
                            )
                        }
                    }
                }

                AnimatedVisibility(visible = !reactionMessage.isNullOrBlank()) {
                    Surface(
                        color = SkyBlueLight,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp)
                    ) {
                        Text(
                            text = reactionMessage.orEmpty(),
                            style = MaterialTheme.typography.labelLarge,
                            color = DeepNavyText,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LevelSelectorRow(
    levelStatuses: List<LevelWithUnlockStatus>,
    availableLevels: List<String>,
    selectedLevel: String,
    onSelectLevel: (String) -> Unit
) {
    val statusesToRender = if (levelStatuses.isNotEmpty()) {
        levelStatuses
    } else {
        availableLevels.mapIndexed { idx, name ->
            LevelWithUnlockStatus(
                levelName = name,
                isUnlocked = idx == 0,
                isCompleted = false,
                completedLessonsCount = 0,
                totalLessonsCount = 0
            )
        }
    }

    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("level_selector_row")
    ) {
        itemsIndexed(statusesToRender) { index, status ->
            val level = status.levelName
            val isSelected = level == selectedLevel
            val isUnlocked = status.isUnlocked

            val containerColor = when {
                isSelected -> SkyBlue
                !isUnlocked -> LockedGrayBg
                status.isCompleted -> GrassGreenLight
                else -> Color.White
            }
            val borderColor = when {
                isSelected -> SkyBlue
                !isUnlocked -> LockedGrayBorder
                status.isCompleted -> GrassGreen
                else -> SkyBlue.copy(alpha = 0.45f)
            }
            val textColor = when {
                isSelected -> Color.White
                !isUnlocked -> MutedSlateText
                else -> DeepNavyText
            }

            Surface(
                shape = RoundedCornerShape(50),
                color = containerColor,
                border = BorderStroke(width = 2.dp, color = borderColor),
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable { onSelectLevel(level) }
                    .testTag("level_chip_$index")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (!isUnlocked) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "Khóa",
                            tint = MutedSlateText,
                            modifier = Modifier.size(16.dp)
                        )
                    } else if (status.isCompleted) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "Hoàn thành",
                            tint = if (isSelected) Color.White else GrassGreen,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = level,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = textColor
                    )
                    if (status.totalLessonsCount > 0) {
                        Text(
                            text = "(${status.completedLessonsCount}/${status.totalLessonsCount})",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isSelected) SunnyYellowLight else MutedSlateText
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BigPlayNowHeroTile(
    item: LessonWithUnlockStatus,
    onClick: () -> Unit
) {
    val lesson = item.lesson
    val currentEp = item.currentActiveEpisode
    val currentVideoOrder = currentEp?.videoOrder ?: 1
    val currentVideoWatchCount = currentEp?.watchCount ?: 0

    Card(
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = SunshineOrange),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .clickable { onClick() }
            .testTag("continue_current_video_button")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.24f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = lesson.badgeEmoji, fontSize = 30.sp)
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column {
                    Text(
                        text = "${lesson.levelName.uppercase()} • LESSON ${lesson.lessonOrder} • EPISODE $currentVideoOrder/${item.totalVideosCount}",
                        style = MaterialTheme.typography.labelLarge,
                        color = SunnyYellow
                    )
                    Text(
                        text = "Lesson ${lesson.lessonOrder}: ${lesson.title}",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TwoStarsRow(
                            watchCount = currentVideoWatchCount,
                            starSize = 18
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color.Black.copy(alpha = 0.22f)
                        ) {
                            Text(
                                text = "Episode $currentVideoOrder ($currentVideoWatchCount/2 lần) • ⭐ ${item.earnedStars}/${item.maxStars}",
                                style = MaterialTheme.typography.labelMedium,
                                fontSize = 11.sp,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            Surface(
                shape = CircleShape,
                color = Color.White,
                modifier = Modifier.size(52.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = "Phát ngay",
                        tint = SunshineOrange,
                        modifier = Modifier.size(34.dp)
                    )
                }
            }
        }
    }
}

/**
 * Sequential Lesson Card showing the 3-tier hierarchy:
 * - Level => Lesson (Lesson 1, Lesson 2, ...) => Episode (Episode 1..N)
 * - Displays accurate Lesson Star Score accumulated from each Episode's 2 watches (`earnedStars / maxStars`)
 *   and a preview of the Episodes inside this Lesson.
 */
@Composable
private fun SequentialLessonHierarchyCard(
    item: LessonWithUnlockStatus,
    onClick: () -> Unit
) {
    val lesson = item.lesson
    val isUnlocked = item.isUnlocked
    val isDoneAllEpisodes = lesson.isCompletedTwoWatches
    val currentEp = item.currentActiveEpisode
    val currentVideoOrder = currentEp?.videoOrder ?: 1
    val currentVideoWatchCount = currentEp?.watchCount ?: 0
    val cleanCurrentEpTitle = currentEp?.videoTitle
        ?.replace(Regex("""^\d{1,3}\.\s*"""), "")
        ?.ifBlank { "Episode $currentVideoOrder" }
        ?: "Episode $currentVideoOrder"

    val bgColor = when {
        !isUnlocked -> LockedGrayBg
        isDoneAllEpisodes -> GrassGreenLight
        else -> Color.White
    }
    val borderColor = when {
        !isUnlocked -> LockedGrayBorder
        isDoneAllEpisodes -> GrassGreen
        else -> SunshineOrange
    }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = bgColor),
        border = BorderStroke(2.2.dp, borderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isUnlocked) 3.dp else 0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable { onClick() }
            .testTag("lesson_card_${lesson.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top Row: Lesson Order Badge + Completed Episodes Count + Accumulated Lesson Star Score
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = when {
                            !isUnlocked -> Color(0xFFDCE2EC)
                            isDoneAllEpisodes -> GrassGreen
                            else -> SunshineOrange
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (!isUnlocked) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = "Khóa",
                                    tint = MutedSlateText,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            Text(
                                text = "Lesson ${lesson.lessonOrder}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isUnlocked) Color.White else MutedSlateText
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = when {
                            !isUnlocked -> Color(0xFFE2E7F0)
                            isDoneAllEpisodes -> GrassGreen
                            else -> SkyBlueLight
                        }
                    ) {
                        Text(
                            text = if (item.totalVideosCount > 1) {
                                "🎬 Episode: ${item.completedVideosCount}/${item.totalVideosCount}"
                            } else {
                                "🎬 Bắt đầu từ Episode 1"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontSize = 12.sp,
                            color = when {
                                !isUnlocked -> MutedSlateText
                                isDoneAllEpisodes -> Color.White
                                else -> DeepNavyText
                            },
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }

                // Lesson Star Score (accumulated from 2 watches per Episode)
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (isUnlocked) SunnyYellow else Color(0xFFE2E7F0)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = null,
                            tint = if (isUnlocked) SunshineOrange else MutedSlateText,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (item.totalVideosCount > 1) {
                                "${item.earnedStars}/${item.maxStars} ⭐"
                            } else {
                                "${item.earnedStars} ⭐"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (isUnlocked) DeepNavyText else MutedSlateText
                        )
                    }
                }
            }

            // Middle Row: Emoji Avatar + Lesson Title + Active Episode Info
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    !isUnlocked -> Color(0xFFE2E7F0)
                                    isDoneAllEpisodes -> Color.White
                                    else -> SunnyYellowLight
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isUnlocked) {
                            Text(text = lesson.badgeEmoji, fontSize = 28.sp)
                        } else {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                tint = MutedSlateText,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Lesson ${lesson.lessonOrder}: ${lesson.title}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isUnlocked) DeepNavyText else MutedSlateText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = when {
                                !isUnlocked -> {
                                    val prevLessonOrder = (lesson.lessonOrder - 1).coerceAtLeast(1)
                                    "🔒 Khóa • Cần hoàn thành tất cả Episode của Lesson $prevLessonOrder trước"
                                }
                                isDoneAllEpisodes -> {
                                    "✅ Đã hoàn thành tất cả ${item.totalVideosCount} Episode (+${item.earnedStars} ⭐)"
                                }
                                else -> {
                                    "▶ Đang học Episode $currentVideoOrder: $cleanCurrentEpTitle ($currentVideoWatchCount/2 lần)"
                                }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = when {
                                !isUnlocked -> MutedSlateText
                                isDoneAllEpisodes -> GrassGreen
                                else -> SunshineOrange
                            },
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                // Current Episode 2-Star Indicator or Lock
                if (isUnlocked) {
                    TwoStarsRow(
                        watchCount = if (isDoneAllEpisodes) 2 else currentVideoWatchCount,
                        starSize = 20
                    )
                }
            }

            // Bottom Row: Episode Progress Bar & Episode Preview Chips inside this Lesson
            if (isUnlocked && item.episodes.isNotEmpty()) {
                val progressFraction = (item.earnedStars.toFloat() / item.maxStars.coerceAtLeast(1))
                    .coerceIn(0f, 1f)
                LinearProgressIndicator(
                    progress = { progressFraction },
                    color = if (isDoneAllEpisodes) GrassGreen else SunshineOrange,
                    trackColor = if (isDoneAllEpisodes) GrassGreenLight else SunnyYellowLight,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(50))
                )

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(
                        items = item.episodes,
                        key = { it.episode.videoOrder }
                    ) { epStatus ->
                        val ep = epStatus.episode
                        val epUnlocked = epStatus.isUnlocked
                        val epDone = ep.isCompletedTwoWatches
                        val isCurrentEp = ep.videoOrder == currentVideoOrder
                        val epStars = when {
                            ep.watchCount >= 2 -> "⭐⭐"
                            ep.watchCount == 1 -> "⭐☆"
                            else -> "☆☆"
                        }

                        Surface(
                            shape = RoundedCornerShape(50),
                            color = when {
                                isCurrentEp -> SkyBlue
                                !epUnlocked -> LockedGrayBg
                                epDone -> GrassGreenLight
                                else -> SunnyYellowLight
                            },
                            border = BorderStroke(
                                1.dp,
                                when {
                                    isCurrentEp -> SkyBlue
                                    !epUnlocked -> LockedGrayBorder
                                    epDone -> GrassGreen
                                    else -> SunshineOrange
                                }
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (!epUnlocked) {
                                    Icon(
                                        imageVector = Icons.Default.Lock,
                                        contentDescription = null,
                                        tint = MutedSlateText,
                                        modifier = Modifier.size(11.dp)
                                    )
                                }
                                Text(
                                    text = "Ep ${ep.videoOrder} $epStars",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = when {
                                        isCurrentEp -> Color.White
                                        !epUnlocked -> MutedSlateText
                                        else -> DeepNavyText
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TwoStarsRow(
    watchCount: Int,
    starSize: Int
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(2) { index ->
            val earned = watchCount >= (index + 1)
            Surface(
                shape = CircleShape,
                color = if (earned) SunnyYellow else Color.Black.copy(alpha = 0.08f),
                modifier = Modifier.size((starSize + 8).dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (earned) Icons.Default.Star else Icons.Outlined.StarOutline,
                        contentDescription = null,
                        tint = if (earned) SunshineOrange else MutedSlateText,
                        modifier = Modifier.size(starSize.dp)
                    )
                }
            }
        }
    }
}
