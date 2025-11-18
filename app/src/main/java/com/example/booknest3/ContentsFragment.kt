package com.example.booknest3

import android.app.AlertDialog
import android.net.Uri
import android.os.Bundle
import android.text.Html
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.storage.FirebaseStorage
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

class ContentsFragment : Fragment() {

    private lateinit var draftId: String
    private var firestoreListener: ListenerRegistration? = null
    private lateinit var pageAdapter: PageAdapter

    // --- FIX: Add Firebase instances as class properties ---
    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    // ----------------------------------------------------

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        arguments?.let {
            draftId = it.getString(ARG_DRAFT_ID) ?: ""
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_contents, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupRecyclerView(view)
        setupClickListeners(view)

        if (draftId.isNotEmpty()) {
            listenForPageUpdates(view)
        }
    }

    private fun setupRecyclerView(view: View) {
        val pagesRecyclerView: RecyclerView = view.findViewById(R.id.pages_recycler_view)
        pageAdapter = PageAdapter { pageItem ->
            deletePage(pageItem)
        }
        pagesRecyclerView.layoutManager = LinearLayoutManager(context)
        pagesRecyclerView.adapter = pageAdapter
    }

    private fun setupClickListeners(view: View) {
        val closeButton: ImageButton = view.findViewById(R.id.close_contents_button)
        val newPageButton: Button = view.findViewById(R.id.new_page_button)
        val publishButton: Button = view.findViewById(R.id.publish_button)

        closeButton.setOnClickListener {
            (parentFragment as? EditDraftFragment)?.closeDrawer()
        }
        newPageButton.setOnClickListener {
            addNewPage()
        }
        publishButton.setOnClickListener {
            showPublishDialog()
        }
    }

    private fun showPublishDialog() {
        // We get the draft's current title to pre-fill the dialog.
        db.collection("users").document(auth.currentUser!!.uid).collection("drafts").document(draftId).get()
            .addOnSuccessListener {
                val currentTitle = it.getString("title") ?: "Untitled"
                // Now, show the dialog using the correct newInstance method.
                val dialog = PublishBookDialogFragment.newInstance(draftId, currentTitle)
                dialog.show(childFragmentManager, "PublishBookDialog")
            }
    }

    private fun listenForPageUpdates(view: View) {
        val totalWordsTextView: TextView = view.findViewById(R.id.total_words_text)
        val totalPagesTextView: TextView = view.findViewById(R.id.total_pages_text)

        firestoreListener = db.collection("users").document(auth.currentUser!!.uid).collection("drafts").document(draftId)
            .collection("pages").document("main_content")
            .addSnapshotListener { snapshot, e ->
                if (e != null || snapshot == null || !snapshot.exists()) {
                    totalPagesTextView.text = "0"
                    totalWordsTextView.text = "0 words"
                    pageAdapter.submitList(emptyList())
                    return@addSnapshotListener
                }

                val encodedHtml = snapshot.getString("content") ?: ""
                val decodedHtml = URLDecoder.decode(encodedHtml, StandardCharsets.UTF_8.toString())
                val pageItem = PageItem(id = snapshot.id, content = decodedHtml, pageNumber = 1)

                pageAdapter.submitList(listOf(pageItem))
                totalPagesTextView.text = "1"
                totalWordsTextView.text = "${pageItem.wordCount} words"
            }
    }

    private fun addNewPage() {
        Toast.makeText(context, "Adding new pages is disabled for this draft format.", Toast.LENGTH_SHORT).show()
    }

    private fun deletePage(pageItem: PageItem) {
        val userId = auth.currentUser?.uid ?: return
        db.collection("users").document(userId).collection("drafts").document(draftId)
            .collection("pages").document(pageItem.id).delete()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        firestoreListener?.remove()
    }

    companion object {
        private const val ARG_DRAFT_ID = "DRAFT_ID"
        fun newInstance(draftId: String): ContentsFragment {
            val fragment = ContentsFragment()
            val args = Bundle()
            args.putString(ARG_DRAFT_ID, draftId)
            fragment.arguments = args
            return fragment
        }
    }
}
