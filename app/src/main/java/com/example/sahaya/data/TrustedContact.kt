package com.example.sahaya.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "trusted_contacts")
data class TrustedContact(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val displayName: String,
    val phoneNumber: String,
    val nicknamesJson: String = "[]",
    val isEmergency: Boolean = false,
    val isPrimaryWidgetTile: Boolean = false
)
