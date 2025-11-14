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

class ReadBookFragment : Fragment() {

    private lateinit var viewPager: ViewPager2
    private val db = FirebaseFirestore.getInstance()
    private var bookId: String? = null

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        bookId = arguments?.getString("BOOK_ID")
        return inflater.inflate(R.layout.read_book, container, false)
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
                    val pageContentList = pages.map { it.content ?: "" }
                    
                    val textPageAdapter = TextPageAdapter(requireActivity(), pageContentList)
                    viewPager.adapter = textPageAdapter

                } else {
                    Log.d("ReadBookFragment", "No pages found for this book.")
                }
            }
            .addOnFailureListener { exception ->
                Log.w("ReadBookFragment", "Error getting documents: ", exception)
            }
    }
}
