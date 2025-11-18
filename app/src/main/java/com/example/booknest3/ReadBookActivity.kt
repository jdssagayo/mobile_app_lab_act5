package com.example.booknest3

import android.os.Bundle
import android.text.Html
import android.text.TextPaint
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import com.google.firebase.firestore.FirebaseFirestore

class ReadBookActivity : AppCompatActivity() {

    private lateinit var viewPager: ViewPager2
    private lateinit var toolbar: Toolbar
    private val db = FirebaseFirestore.getInstance()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_read_book)

        viewPager = findViewById(R.id.pager)
        toolbar = findViewById(R.id.toolbar)
        setSupportActionBar(toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        toolbar.setNavigationOnClickListener { onBackPressedDispatcher.onBackPressed() }

        val bookId = intent.getStringExtra("BOOK_ID_ARG")
        if (bookId == null) {
            Toast.makeText(this, "Error: Book not found.", Toast.LENGTH_LONG).show()
            finish()
            return
        }

        loadBookContent(bookId)
    }

    private fun loadBookContent(bookId: String) {
        db.collection("books").document(bookId).get()
            .addOnSuccessListener { document ->
                if (document != null && document.exists()) {
                    val title = document.getString("title") ?: "Book"
                    val content = document.getString("content") ?: ""

                    supportActionBar?.title = title
                    
                    val pages = paginateContent(content)
                    viewPager.adapter = BookPageAdapter(pages)

                } else {
                    Toast.makeText(this, "Error: Could not load book content.", Toast.LENGTH_SHORT).show()
                }
            }
            .addOnFailureListener { 
                Toast.makeText(this, "Error: Failed to fetch book.", Toast.LENGTH_SHORT).show()
            }
    }

    private fun paginateContent(content: String): List<String> {
        val pages = mutableListOf<String>()
        val charsPerPage = 800 
        var i = 0
        while (i < content.length) {
            val end = (i + charsPerPage).coerceAtMost(content.length)
            pages.add(content.substring(i, end))
            i += charsPerPage
        }
        return pages
    }
}

class BookPageAdapter(private val pages: List<String>) : RecyclerView.Adapter<BookPageAdapter.PageViewHolder>() {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PageViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_text_page, parent, false)
        return PageViewHolder(view)
    }

    override fun onBindViewHolder(holder: PageViewHolder, position: Int) {
        holder.bind(pages[position])
    }

    override fun getItemCount(): Int = pages.size

    class PageViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val pageTextView: TextView = itemView.findViewById(R.id.page_text_view)

        fun bind(pageText: String) {
            // ** THE DEFINITIVE FIX for rendering HTML **
            pageTextView.text = Html.fromHtml(pageText, Html.FROM_HTML_MODE_LEGACY)
        }
    }
}
