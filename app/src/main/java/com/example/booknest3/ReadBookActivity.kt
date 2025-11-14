package com.example.booknest3

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity

class ReadBookActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.read_book)

        if (savedInstanceState == null) {
            val bookId = intent.getStringExtra("BOOK_ID")
            val fragment = ReadBookFragment().apply {
                arguments = Bundle().apply {
                    putString("BOOK_ID", bookId)
                }
            }
            supportFragmentManager.beginTransaction()
                .replace(R.id.fragment_container, fragment)
                .commit()
        }
    }
}
