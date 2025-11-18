package com.example.booknest3

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.PopupMenu
import android.widget.RatingBar
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.google.firebase.auth.FirebaseAuth

class ReviewAdapter(
    private val onReviewAction: (Review, String) -> Unit
) : ListAdapter<Review, ReviewAdapter.ReviewViewHolder>(ReviewDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ReviewViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_review, parent, false)
        return ReviewViewHolder(view, onReviewAction)
    }

    override fun onBindViewHolder(holder: ReviewViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    class ReviewViewHolder(itemView: View, private val onReviewAction: (Review, String) -> Unit) : RecyclerView.ViewHolder(itemView) {
        // ** THE DEFINITIVE FIX: Using the correct IDs from item_review.xml **
        private val userProfileImage: ImageView = itemView.findViewById(R.id.user_avatar)
        private val usernameText: TextView = itemView.findViewById(R.id.user_name)
        private val ratingBar: RatingBar = itemView.findViewById(R.id.review_rating)
        private val commentText: TextView = itemView.findViewById(R.id.review_text)
        private val moreOptionsButton: ImageView = itemView.findViewById(R.id.more_options)

        fun bind(review: Review) {
            usernameText.text = review.username
            ratingBar.rating = review.rating.toFloat()
            commentText.text = review.comment

            // Show the 'more' button only for the current user's reviews
            if (review.userId == FirebaseAuth.getInstance().currentUser?.uid) {
                moreOptionsButton.visibility = View.VISIBLE
                moreOptionsButton.setOnClickListener { showPopupMenu(it, review) }
            } else {
                moreOptionsButton.visibility = View.GONE
            }

            // Load profile image
            if (!review.userProfileUrl.isNullOrEmpty()) {
                Glide.with(itemView.context)
                    .load(review.userProfileUrl)
                    .circleCrop()
                    .placeholder(R.drawable.default_profile)
                    .into(userProfileImage)
            } else {
                userProfileImage.setImageResource(R.drawable.default_profile)
            }
        }

        private fun showPopupMenu(view: View, review: Review) {
            val popup = PopupMenu(view.context, view)
            popup.menuInflater.inflate(R.menu.review_options_menu, popup.menu)
            popup.setOnMenuItemClickListener { item ->
                when (item.itemId) {
                    R.id.action_edit_review -> {
                        onReviewAction(review, "edit")
                        true
                    }
                    R.id.action_delete_review -> {
                        onReviewAction(review, "delete")
                        true
                    }
                    else -> false
                }
            }
            popup.show()
        }
    }
}

class ReviewDiffCallback : DiffUtil.ItemCallback<Review>() {
    override fun areItemsTheSame(oldItem: Review, newItem: Review): Boolean {
        return oldItem.userId == newItem.userId
    }

    override fun areContentsTheSame(oldItem: Review, newItem: Review): Boolean {
        return oldItem == newItem
    }
}
