package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "pet_profile")
data class PetProfile(
    @PrimaryKey val id: Int = 1,
    val petName: String,
    val petEmoji: String,
    val petSpeciesName: String,
    val availableCakes: Int = 2,
    val fedCakesTotal: Int = 0
) {
    val growthLevel: Int
        get() = when {
            fedCakesTotal >= 20 -> 5
            fedCakesTotal >= 12 -> 4
            fedCakesTotal >= 6 -> 3
            fedCakesTotal >= 2 -> 2
            else -> 1
        }

    val growthStageTitle: String
        get() = when (growthLevel) {
            1 -> "Cấp 1 • Bé Xíu 🥚"
            2 -> "Cấp 2 • Nhỏ Xinh 🌱"
            3 -> "Cấp 3 • Năng Động ⭐"
            4 -> "Cấp 4 • Khổng Lồ 👑"
            else -> "Cấp 5 • Siêu Thú Cưng ✨"
        }

    val nextLevelTargetCakes: Int
        get() = when (growthLevel) {
            1 -> 2
            2 -> 6
            3 -> 12
            4 -> 20
            else -> 30
        }

    val currentLevelStartCakes: Int
        get() = when (growthLevel) {
            1 -> 0
            2 -> 2
            3 -> 6
            4 -> 12
            else -> 20
        }

    val levelProgressFraction: Float
        get() {
            val span = (nextLevelTargetCakes - currentLevelStartCakes).coerceAtLeast(1)
            val currentInSpan = (fedCakesTotal - currentLevelStartCakes).coerceAtLeast(0)
            return (currentInSpan.toFloat() / span.toFloat()).coerceIn(0f, 1f)
        }

    val avatarSizeDp: Int
        get() = when (growthLevel) {
            1 -> 52
            2 -> 66
            3 -> 80
            4 -> 94
            else -> 108
        }
}

data class PetOption(
    val emoji: String,
    val speciesName: String,
    val defaultCuteName: String
)

val AVAILABLE_PET_OPTIONS = listOf(
    PetOption(emoji = "🐶", speciesName = "Cún Con", defaultCuteName = "Milo"),
    PetOption(emoji = "🐱", speciesName = "Mèo Con", defaultCuteName = "Bông"),
    PetOption(emoji = "🦖", speciesName = "Khủng Long", defaultCuteName = "Rex"),
    PetOption(emoji = "🐰", speciesName = "Thỏ Trắng", defaultCuteName = "Kem"),
    PetOption(emoji = "🐼", speciesName = "Gấu Trúc", defaultCuteName = "Po"),
    PetOption(emoji = "🦊", speciesName = "Cáo Nhỏ", defaultCuteName = "Cà Rốt")
)
