package com.example.booknest3

import com.google.firebase.firestore.ServerTimestamp
import java.util.Date

// This is the single, definitive data class for a Review.
data class Review(
    val userId: String = "",
    var username: String = "", // Made it a var so it can be updated after fetching
    var userProfileUrl: String? = null,
    val rating: Double = 0.0,
    val comment: String = "",
    @ServerTimestamp val timestamp: Date? = null
)
