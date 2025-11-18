package com.example.booknest3

import android.util.Base64
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide

// This adapter now uses the central 'Book' data class defined in Book.kt
class BookAdapter(
    private val onBookClick: (Book) -> Unit
) : ListAdapter<Book, BookAdapter.BookViewHolder>(BookDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): BookViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_book, parent, false)
        return BookViewHolder(view)
    }

    override fun onBindViewHolder(holder: BookViewHolder, position: Int) {
        val book = getItem(position)
        holder.bind(book, onBookClick)
    }

    class BookViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val coverImageView: ImageView = itemView.findViewById(R.id.book_cover_image)
        private val titleTextView: TextView = itemView.findViewById(R.id.book_title_text)
        private val authorTextView: TextView = itemView.findViewById(R.id.book_author_text)

        fun bind(book: Book, onBookClick: (Book) -> Unit) {
            titleTextView.text = book.title
            authorTextView.text = book.author

            // ** THE DEFINITIVE FIX: Handles both URL and Base64 **
            val imageUrl = book.coverImageUrl
            val imageBase64 = book.coverBase64

            if (!imageUrl.isNullOrEmpty()) {
                Glide.with(itemView.context)
                    .load(imageUrl)
                    .placeholder(R.drawable.ic_book_placeholder)
                    .error(R.drawable.ic_book_placeholder)
                    .into(coverImageView)
            } else if (!imageBase64.isNullOrEmpty()) {
                try {
                    val imageBytes = Base64.decode(imageBase64, Base64.DEFAULT)
                    Glide.with(itemView.context)
                        .load(imageBytes)
                        .placeholder(R.drawable.ic_book_placeholder)
                        .error(R.drawable.ic_book_placeholder)
                        .into(coverImageView)
                } catch (e: IllegalArgumentException) {
                    coverImageView.setImageResource(R.drawable.ic_book_placeholder)
                }
            } else {
                coverImageView.setImageResource(R.drawable.ic_book_placeholder)
            }

            itemView.setOnClickListener { onBookClick(book) }
        }
    }
}

class BookDiffCallback : DiffUtil.ItemCallback<Book>() {
    override fun areItemsTheSame(oldItem: Book, newItem: Book): Boolean {
        return oldItem.id == newItem.id
    }

    override fun areContentsTheSame(oldItem: Book, newItem: Book): Boolean {
        return oldItem == newItem
    }
}
