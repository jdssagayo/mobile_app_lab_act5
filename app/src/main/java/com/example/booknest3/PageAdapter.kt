package com.example.booknest3

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView

class PageAdapter(
    private val onDeleteClick: (PageItem) -> Unit
) : ListAdapter<PageItem, PageAdapter.PageViewHolder>(PageDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PageViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_page, parent, false)
        return PageViewHolder(view)
    }

    override fun onBindViewHolder(holder: PageViewHolder, position: Int) {
        val page = getItem(position)
        holder.bind(page, onDeleteClick)
    }

    class PageViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val titleTextView: TextView = itemView.findViewById(R.id.page_title_text)
        private val wordCountTextView: TextView = itemView.findViewById(R.id.page_word_count_text)
        private val deleteButton: ImageButton = itemView.findViewById(R.id.delete_page_button)

        fun bind(page: PageItem, onDeleteClick: (PageItem) -> Unit) {
            titleTextView.text = "Page ${page.pageNumber}"
            wordCountTextView.text = "${page.wordCount} words"
            deleteButton.setOnClickListener { onDeleteClick(page) }
        }
    }
}

class PageDiffCallback : DiffUtil.ItemCallback<PageItem>() {
    override fun areItemsTheSame(oldItem: PageItem, newItem: PageItem): Boolean {
        return oldItem.id == newItem.id
    }

    override fun areContentsTheSame(oldItem: PageItem, newItem: PageItem): Boolean {
        return oldItem == newItem
    }
}
