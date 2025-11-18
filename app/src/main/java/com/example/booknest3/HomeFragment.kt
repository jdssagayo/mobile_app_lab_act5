package com.example.booknest3

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.core.widget.addTextChangedListener
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query

class HomeFragment : Fragment() {

    // Views
    private lateinit var searchBar: EditText
    private lateinit var continueReadingRecycler: RecyclerView
    private lateinit var recommendRecycler: RecyclerView
    private lateinit var greetingTextView: TextView

    // Adapters
    private lateinit var continueReadingAdapter: BookAdapter
    private lateinit var recommendAdapter: BookAdapter

    // Firebase
    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    // Data
    private var allRecommendedBooks = listOf<Book>()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.home, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Initialize Views
        searchBar = view.findViewById(R.id.search_bar)
        continueReadingRecycler = view.findViewById(R.id.continue_reading_recycler)
        recommendRecycler = view.findViewById(R.id.recommend_recycler)
        greetingTextView = view.findViewById(R.id.greeting)
        val notificationButton: ImageView = view.findViewById(R.id.notification_bell)

        // Setup UI and Load Data
        setupGreeting()
        setupRecyclerViews()
        setupSearchAndNotifications(notificationButton)
        loadContinueReadingBooks()
        loadRecommendedBooks()

        view.findViewById<SwipeRefreshLayout>(R.id.swipe_refresh_layout).setOnRefreshListener {
            loadContinueReadingBooks()
            loadRecommendedBooks()
            view.findViewById<SwipeRefreshLayout>(R.id.swipe_refresh_layout).isRefreshing = false
        }
    }

    private fun setupGreeting() {
        val user = auth.currentUser
        val greeting = if (user != null && !user.displayName.isNullOrEmpty()) {
            "Hi ${user.displayName},"
        } else {
            "Hi there,"
        }
        greetingTextView.text = greeting
    }

    private fun setupRecyclerViews() {
        // Adapter for "Continue Reading"
        continueReadingAdapter = BookAdapter { book -> openBookDetails(book.id) }
        continueReadingRecycler.layoutManager = LinearLayoutManager(context, LinearLayoutManager.HORIZONTAL, false)
        continueReadingRecycler.adapter = continueReadingAdapter

        // Adapter for "Recommend For You"
        recommendAdapter = BookAdapter { book -> openBookDetails(book.id) }
        recommendRecycler.layoutManager = GridLayoutManager(context, 2)
        // ** THE DEFINITIVE FIX: Corrected the typo **
        recommendRecycler.adapter = recommendAdapter
    }

    private fun setupSearchAndNotifications(notificationButton: ImageView) {
        searchBar.addTextChangedListener { text ->
            performSearch(text.toString())
        }

        notificationButton.setOnClickListener {
            Toast.makeText(context, "Notifications clicked!", Toast.LENGTH_SHORT).show()
        }
    }

    private fun loadContinueReadingBooks() {
        db.collection("books")
            .orderBy("publishedAt", Query.Direction.DESCENDING)
            .limit(5)
            .get()
            .addOnSuccessListener { documents ->
                val books = documents.mapNotNull { doc -> doc.toObject(Book::class.java)?.copy(id = doc.id) }
                continueReadingAdapter.submitList(books)
            }
    }

    private fun loadRecommendedBooks() {
        db.collection("books")
            .orderBy("publishedAt", Query.Direction.DESCENDING)
            .get()
            .addOnSuccessListener { documents ->
                val books = documents.mapNotNull { doc -> doc.toObject(Book::class.java)?.copy(id = doc.id) }
                allRecommendedBooks = books
                recommendAdapter.submitList(allRecommendedBooks)
            }
    }

    private fun performSearch(query: String?) {
        val filteredList = if (query.isNullOrBlank()) {
            allRecommendedBooks
        } else {
            allRecommendedBooks.filter { book ->
                book.title.contains(query, ignoreCase = true) ||
                        book.author.contains(query, ignoreCase = true)
            }
        }
        recommendAdapter.submitList(filteredList)
    }

    private fun openBookDetails(bookId: String) {
        val fragment = BookDetailsFragment().apply {
            arguments = Bundle().apply { putString("BOOK_ID", bookId) }
        }
        parentFragmentManager.beginTransaction()
            .replace(R.id.fragment_container, fragment)
            .addToBackStack(null)
            .commit()
    }
}
