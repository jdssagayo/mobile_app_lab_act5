package com.example.booknest3

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide

class DraftAdapter(
    private val onEditClick: (Draft) -> Unit,
    private val onDeleteClick: (Draft) -> Unit
) : ListAdapter<Draft, DraftAdapter.DraftViewHolder>(DraftDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): DraftViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_draft, parent, false)
        return DraftViewHolder(view)
    }

    override fun onBindViewHolder(holder: DraftViewHolder, position: Int) {
        val draft = getItem(position)
        holder.bind(draft, onEditClick, onDeleteClick)
    }

    class DraftViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val coverImageView: ImageView = itemView.findViewById(R.id.draft_cover_image)
        private val titleTextView: TextView = itemView.findViewById(R.id.draft_title_text)
        private val descriptionTextView: TextView = itemView.findViewById(R.id.draft_description_text)
        private val editButton: ImageButton = itemView.findViewById(R.id.edit_draft_button)
        private val deleteButton: ImageButton = itemView.findViewById(R.id.delete_draft_button)

        fun bind(draft: Draft, onEditClick: (Draft) -> Unit, onDeleteClick: (Draft) -> Unit) {
            titleTextView.text = draft.title
            descriptionTextView.text = draft.description

            // This will now work because Draft has coverImageUrl
            if (!draft.coverImageUrl.isNullOrEmpty()) {
                Glide.with(itemView.context)
                    .load(draft.coverImageUrl)
                    .placeholder(android.R.drawable.ic_menu_gallery)
                    .error(android.R.drawable.ic_dialog_alert)
                    .into(coverImageView)
            } else {
                coverImageView.setImageResource(android.R.drawable.ic_menu_gallery)
            }

            itemView.setOnClickListener { onEditClick(draft) }
            editButton.setOnClickListener { onEditClick(draft) }
            deleteButton.setOnClickListener { onDeleteClick(draft) }
        }
    }
}

class DraftDiffCallback : DiffUtil.ItemCallback<Draft>() {
    override fun areItemsTheSame(oldItem: Draft, newItem: Draft): Boolean {
        return oldItem.id == newItem.id
    }

    override fun areContentsTheSame(oldItem: Draft, newItem: Draft): Boolean {
        return oldItem == newItem
    }
}
