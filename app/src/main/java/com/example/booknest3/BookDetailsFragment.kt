package com.example.booknest3

import android.app.Activity
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.util.Base64
import android.util.Log
import android.view.LayoutInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.RatingBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.Toolbar
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.google.android.material.button.MaterialButton
import com.google.android.material.snackbar.Snackbar
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.ktx.toObject
import com.google.firebase.firestore.ktx.toObjects
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.DecimalFormat
import kotlin.concurrent.thread

class BookDetailsFragment : Fragment() {

    // Firebase
    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    // Views
    private lateinit var toolbar: Toolbar
    private lateinit var bookmarkButton: MaterialButton
    private lateinit var averageRatingValue: TextView
    private lateinit var averageRatingStars: RatingBar
    private lateinit var totalRatingsCount: TextView
    private lateinit var userRatingBar: RatingBar
    private lateinit var writeReviewLink: TextView
    private lateinit var reviewsRecyclerView: RecyclerView
    private lateinit var progress5Stars: ProgressBar
    private lateinit var progress4Stars: ProgressBar
    private lateinit var progress3Stars: ProgressBar
    private lateinit var progress2Stars: ProgressBar
    private lateinit var progress1Star: ProgressBar

    // Adapter
    private lateinit var reviewAdapter: ReviewAdapter

    // State
    private var bookId: String? = null
    private var isBookmarked = false
    private var downloadMenuItem: MenuItem? = null

    private val writeReviewLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == Activity.RESULT_OK) { bookId?.let { id -> loadRatingsAndReviews(id) } }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        bookId = arguments?.getString("BOOK_ID")
        return inflater.inflate(R.layout.book_details, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        if (bookId == null) { parentFragmentManager.popBackStack(); return }

        initializeViews(view)
        setupRecyclerView()

        loadBookDetails(bookId!!, view)
        loadRatingsAndReviews(bookId!!)
        checkIfBookmarked(bookId!!)
        checkIfBookIsDownloaded(bookId!!)
        setupToolbar()
        setupClickListeners(bookId!!)
    }

    private fun initializeViews(view: View) {
        toolbar = view.findViewById(R.id.toolbar)
        bookmarkButton = view.findViewById(R.id.bookmark_button)
        averageRatingValue = view.findViewById(R.id.average_rating_value)
        averageRatingStars = view.findViewById(R.id.average_rating_stars)
        totalRatingsCount = view.findViewById(R.id.total_ratings_count)
        userRatingBar = view.findViewById(R.id.user_rating_bar)
        writeReviewLink = view.findViewById(R.id.write_review_link)
        reviewsRecyclerView = view.findViewById(R.id.reviews_recycler_view)
        progress5Stars = view.findViewById(R.id.progress_5_stars)
        progress4Stars = view.findViewById(R.id.progress_4_stars)
        progress3Stars = view.findViewById(R.id.progress_3_stars)
        progress2Stars = view.findViewById(R.id.progress_2_stars)
        progress1Star = view.findViewById(R.id.progress_1_star)
    }

    private fun setupRecyclerView() {
        reviewAdapter = ReviewAdapter { review, action -> handleReviewOption(review, action) }
        reviewsRecyclerView.layoutManager = LinearLayoutManager(context)
        reviewsRecyclerView.adapter = reviewAdapter
        reviewsRecyclerView.isNestedScrollingEnabled = false
    }

    private fun handleReviewOption(review: Review, action: String) {
        if (action == "delete") {
            showDeleteConfirmationDialog(review)
        } else {
            val intent = Intent(requireActivity(), WriteReviewActivity::class.java).apply {
                putExtra("BOOK_ID", bookId)
                if (action == "edit") {
                    putExtra("EXISTING_COMMENT", review.comment)
                    putExtra("EXISTING_RATING", review.rating.toFloat())
                }
            }
            writeReviewLauncher.launch(intent)
        }
    }

    private fun showDeleteConfirmationDialog(review: Review) {
        AlertDialog.Builder(requireContext())
            .setTitle("Delete Review")
            .setMessage("Are you sure you want to delete this review?")
            .setPositiveButton("Delete") { _, _ ->
                bookId?.let { bId ->
                    db.collection("books").document(bId).collection("reviews").document(review.userId).delete()
                        .addOnSuccessListener { loadRatingsAndReviews(bId) }
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun setupClickListeners(bookId: String) {
        bookmarkButton.setOnClickListener { toggleBookmarkState(bookId) }
        view?.findViewById<MaterialButton>(R.id.start_reading_button)?.setOnClickListener {
            val intent = Intent(requireContext(), ReadBookActivity::class.java).apply {
                putExtra("BOOK_ID_ARG", bookId)
            }
            startActivity(intent)
        }
        writeReviewLink.setOnClickListener { handleReviewOption(Review(userId = auth.currentUser!!.uid), "create") }
        userRatingBar.setOnTouchListener { _, _ -> handleReviewOption(Review(userId = auth.currentUser!!.uid), "create"); true }
    }

    private fun loadBookDetails(bookId: String, view: View) {
        db.collection("books").document(bookId).get().addOnSuccessListener { document ->
            if (document != null && document.exists()) {
                val book = document.toObject<Book>()
                view.findViewById<TextView>(R.id.book_title).text = book?.title
                view.findViewById<TextView>(R.id.book_author).text = book?.author
                view.findViewById<TextView>(R.id.book_description).text = book?.description

                val coverImageView = view.findViewById<ImageView>(R.id.book_cover_image)
                val imageUrl = book?.coverImageUrl
                val imageBase64 = book?.coverBase64

                if (!imageUrl.isNullOrEmpty()) {
                    Glide.with(this).load(imageUrl).into(coverImageView)
                } else if (!imageBase64.isNullOrEmpty()) {
                    try {
                        val imageBytes = Base64.decode(imageBase64, Base64.DEFAULT)
                        Glide.with(this).load(imageBytes).into(coverImageView)
                    } catch (e: IllegalArgumentException) { }
                }
            }
        }
    }

    private fun loadRatingsAndReviews(bookId: String) {
        db.collection("books").document(bookId).collection("reviews").orderBy("timestamp", Query.Direction.DESCENDING).limit(20).get()
            .addOnSuccessListener { reviewSnapshot ->
                if (reviewSnapshot == null || reviewSnapshot.isEmpty) {
                    reviewAdapter.submitList(emptyList())
                    updateRatingsSummaryUI(emptyList())
                    loadCurrentUserRating()
                    return@addOnSuccessListener
                }
                val fetchedReviews = reviewSnapshot.toObjects<Review>()
                val userIds = fetchedReviews.map { it.userId }.distinct().filter { it.isNotEmpty() }

                if (userIds.isEmpty()) {
                    reviewAdapter.submitList(fetchedReviews)
                    updateRatingsSummaryUI(fetchedReviews)
                    loadCurrentUserRating()
                    return@addOnSuccessListener
                }

                db.collection("users").whereIn(FieldPath.documentId(), userIds).get()
                    .addOnSuccessListener { userSnapshot ->
                        val userMap = userSnapshot.associate { it.id to (it.getString("username") to it.getString("photoUrl")) }
                        fetchedReviews.forEach { review ->
                            userMap[review.userId]?.let {
                                review.username = it.first ?: "Unknown"
                                review.userProfileUrl = it.second
                            }
                        }
                        reviewAdapter.submitList(fetchedReviews)
                        updateRatingsSummaryUI(fetchedReviews)
                        loadCurrentUserRating()
                    }
            }
    }

    private fun loadCurrentUserRating() {
        val userId = auth.currentUser?.uid ?: return
        bookId?.let {
            db.collection("books").document(it).collection("reviews").document(userId).get()
                .addOnSuccessListener { userReviewDoc ->
                    userRatingBar.rating = if (userReviewDoc.exists()) userReviewDoc.getDouble("rating")?.toFloat() ?: 0f else 0f
                }
        }
    }

    private fun updateRatingsSummaryUI(reviews: List<Review>) {
        if (reviews.isEmpty()) {
            averageRatingValue.text = "0.0"
            averageRatingStars.rating = 0f
            totalRatingsCount.text = "0 ratings"
            return
        }

        val totalReviews = reviews.size
        val average = reviews.sumOf { it.rating } / totalReviews
        val ratingCounts = IntArray(5)
        reviews.forEach { val ratingIndex = it.rating.toInt() - 1; if (ratingIndex in 0..4) ratingCounts[ratingIndex]++ }

        averageRatingValue.text = DecimalFormat("#.##").format(average)
        averageRatingStars.rating = average.toFloat()
        totalRatingsCount.text = "$totalReviews ratings"

        progress5Stars.progress = if(totalReviews > 0) (ratingCounts[4] * 100) / totalReviews else 0
        progress4Stars.progress = if(totalReviews > 0) (ratingCounts[3] * 100) / totalReviews else 0
        progress3Stars.progress = if(totalReviews > 0) (ratingCounts[2] * 100) / totalReviews else 0
        progress2Stars.progress = if(totalReviews > 0) (ratingCounts[1] * 100) / totalReviews else 0
        progress1Star.progress = if(totalReviews > 0) (ratingCounts[0] * 100) / totalReviews else 0
    }

    private fun setupToolbar() {
        downloadMenuItem = toolbar.menu.findItem(R.id.action_download)
        toolbar.setOnMenuItemClickListener { menuItem ->
            when (menuItem.itemId) {
                R.id.action_download -> { bookId?.let { downloadBook(it, view!!) }; true }
                else -> false
            }
        }
    }

    private fun checkIfBookIsDownloaded(bookId: String) {
        val bookFile = File(requireContext().filesDir, "downloads/$bookId.json")
        downloadMenuItem?.isEnabled = !bookFile.exists()
        downloadMenuItem?.icon?.alpha = if (bookFile.exists()) 130 else 255
    }

    private fun downloadBook(bookId: String, view: View) {
        downloadMenuItem?.isEnabled = false
        Snackbar.make(view, "Downloading book...", Snackbar.LENGTH_LONG).show()
        thread { 
            db.collection("books").document(bookId).get()
                .addOnSuccessListener { bookDoc ->
                    if (bookDoc.exists()) {
                        val bookDetails = bookDoc.data!!
                        db.collection("books").document(bookId).collection("pages").orderBy("pageNumber").get()
                            .addOnSuccessListener { pagesSnapshot ->
                                val pages = pagesSnapshot.documents.map { it.data!! }
                                saveBookToFile(bookId, bookDetails, pages)
                            }
                    }
                }
        }
    }

    private fun saveBookToFile(bookId: String, bookDetails: Map<String, Any>, pages: List<Map<String, Any>>) {
        try {
            val jsonObject = JSONObject(bookDetails)
            jsonObject.put("pages", JSONArray(pages))
            val downloadDir = File(requireContext().filesDir, "downloads")
            if (!downloadDir.exists()) downloadDir.mkdirs()
            val bookFile = File(downloadDir, "$bookId.json")
            bookFile.writeText(jsonObject.toString(4))
            activity?.runOnUiThread {
                Snackbar.make(requireView(), "Download complete!", Snackbar.LENGTH_LONG).show()
                checkIfBookIsDownloaded(bookId)
            }
        } catch (e: Exception) {
             activity?.runOnUiThread {
                Snackbar.make(requireView(), "Error: Failed to save file.", Snackbar.LENGTH_LONG).show()
             }
        }
    }

    private fun checkIfBookmarked(bookId: String) {
        val userId = auth.currentUser?.uid ?: return
        db.collection("users").document(userId).collection("bookmarks").document(bookId).get()
            .addOnSuccessListener { document ->
                isBookmarked = document.exists()
                updateBookmarkButtonState()
            }
    }

    private fun toggleBookmarkState(bookId: String) {
        val userId = auth.currentUser?.uid ?: return
        val bookmarkRef = db.collection("users").document(userId).collection("bookmarks").document(bookId)
        if (isBookmarked) {
            bookmarkRef.delete().addOnSuccessListener { 
                isBookmarked = false
                updateBookmarkButtonState()
            }
        } else {
            db.collection("books").document(bookId).get().addOnSuccessListener { bookDoc ->
                val book = bookDoc.toObject<Book>()
                val bookmarkData = hashMapOf(
                    "title" to book?.title, "author" to book?.author, "coverImageUrl" to book?.coverImageUrl
                )
                bookmarkRef.set(bookmarkData).addOnSuccessListener { 
                    isBookmarked = true
                    updateBookmarkButtonState() 
                }
            }
        }
    }

    private fun updateBookmarkButtonState() {
        val bookmarkedColor = Color.parseColor("#00796B")
        if (isBookmarked) {
            bookmarkButton.text = "Bookmarked"
            bookmarkButton.iconTint = ColorStateList.valueOf(bookmarkedColor)
        } else {
            bookmarkButton.text = "Bookmark"
            bookmarkButton.iconTint = ColorStateList.valueOf(Color.GRAY)
        }
    }
}
