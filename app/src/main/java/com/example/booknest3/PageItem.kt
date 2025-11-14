package com.example.booknest3

import android.text.Html

data class PageItem(
    val id: String = "",
    val pageNumber: Int = 0,
    // Add the 'content' parameter that was missing
    val content: String = ""
) {
    // This will now AUTOMATICALLY calculate the word count from the content.
    val wordCount: Int
        get() {
            // First, decode the HTML to plain text
            val plainText = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N) {
                Html.fromHtml(this.content, Html.FROM_HTML_MODE_LEGACY).toString().trim()
            } else {
                @Suppress("DEPRECATION")
                Html.fromHtml(this.content).toString().trim()
            }
            // Then, count the words
            return if (plainText.isEmpty()) 0 else plainText.split(Regex("\\s+")).size
        }
}

