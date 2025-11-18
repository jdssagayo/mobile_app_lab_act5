package com.example.booknest3

import com.google.firebase.firestore.IgnoreExtraProperties

// This is the single, definitive data class for a Book.
// It includes all fields needed by any screen in the app.
@IgnoreExtraProperties
data class Book(
    val id: String = "",
    val title: String = "",
    val author: String = "",
    val description: String? = null, // **FIXED: Added the missing description field**
    val coverImageUrl: String? = null,
    val coverBase64: String? = null, // To support both types of image storage

    // Fields for bookmarks/progress, can be null if not applicable
    var chapter: String? = null,
    var snippet: String? = null,
    var page: Int? = null,
    var progress: Int? = null
)
