package com.example.booknest3

import com.google.firebase.Timestamp

data class Draft(
    val id: String = "",
    val title: String = "",
    val description: String = "",
    val lastModified: Timestamp? = null,
    val coverImageUrl: String? = null // This was the missing field
)
