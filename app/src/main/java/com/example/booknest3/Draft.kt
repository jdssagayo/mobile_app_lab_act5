package com.example.booknest3

// This data class now correctly includes the coverImageUrl
data class Draft(
    val id: String = "",
    val title: String = "Untitled",val description: String = "",
    val coverImageUrl: String? = null, // <-- THIS IS THE FIX
    val lastModified: com.google.firebase.Timestamp? = null
)
