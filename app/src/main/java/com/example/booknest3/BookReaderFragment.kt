package com.example.booknest3

import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.viewpager2.widget.ViewPager2
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query

class BookReaderFragment : Fragment() {

    private lateinit var viewPager: ViewPager2
    private val db = FirebaseFirestore.getInstance()
    private var bookId: String? = null

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        bookId = arguments?.getString("BOOK_ID")
        return inflater.inflate(R.layout.fragment_book_reader, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        viewPager = view.findViewById(R.id.book_content_pager)
        bookId?.let { fetchPages(it) }
    }

    private fun fetchPages(bookId: String) {
        db.collection("books").document(bookId).collection("pages")
            .orderBy("pageNumber", Query.Direction.ASCENDING)
            .get()
            .addOnSuccessListener { documents ->
                if (documents != null && !documents.isEmpty) {
                    val pages = documents.toObjects(Page::class.java)
                    val pageContentList = pages.map { it.content ?: "" } // Extracting string content
                    
                    // Adapter is created only after data is fetched
                    val textPageAdapter = TextPageAdapter(requireActivity(), pageContentList)
                    viewPager.adapter = textPageAdapter

                } else {
                    Log.d("BookReaderFragment", "No pages found for this book.")
                }
            }
            .addOnFailureListener { exception ->
                Log.w("BookReaderFragment", "Error getting documents: ", exception)
            }
    }
}
