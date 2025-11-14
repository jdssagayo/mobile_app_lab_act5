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

    // For the Publish Dialog
    private lateinit var pickCoverImageLauncher: ActivityResultLauncher<String>
    private var selectedCoverImageUri: Uri? = null
    private lateinit var coverImagePreview: ImageView
    private lateinit var uploadPlaceholder: LinearLayout

    // Firebase
    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private val storage = FirebaseStorage.getInstance()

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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        arguments?.let {
            draftId = it.getString(ARG_DRAFT_ID) ?: ""
        }

        pickCoverImageLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
            uri?.let {
                selectedCoverImageUri = it
                coverImagePreview.setImageURI(it)
                coverImagePreview.visibility = View.VISIBLE
                uploadPlaceholder.visibility = View.GONE
            }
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
        if (context == null) return
        val dialogView = LayoutInflater.from(context).inflate(R.layout.dialog_publish_book, null)
        val dialog = AlertDialog.Builder(requireContext()).setView(dialogView).create()

        val exportNowButton: Button = dialogView.findViewById(R.id.export_now_button)
        val cancelButton: Button = dialogView.findViewById(R.id.cancel_publish_button)
        val closeDialogButton: ImageButton = dialogView.findViewById(R.id.close_dialog_button)
        val bookCoverUploadArea: View = dialogView.findViewById(R.id.book_cover_upload_area)
        val titleInput: EditText = dialogView.findViewById(R.id.book_title_input_publish)
        val authorInput: EditText = dialogView.findViewById(R.id.author_name_input_publish)
        val descriptionInput: EditText = dialogView.findViewById(R.id.book_description_input)
        coverImagePreview = dialogView.findViewById(R.id.cover_image_preview)
        uploadPlaceholder = dialogView.findViewById(R.id.upload_placeholder)

        bookCoverUploadArea.setOnClickListener { pickCoverImageLauncher.launch("image/*") }
        exportNowButton.setOnClickListener {
            val title = titleInput.text.toString().trim()
            val author = authorInput.text.toString().trim()
            val description = descriptionInput.text.toString().trim()

            if (title.isEmpty()) {
                titleInput.error = "Book title is required"
                return@setOnClickListener
            }
            if (author.isEmpty()) {
                authorInput.error = "Author name is required"
                return@setOnClickListener
            }
            publishBook(title, author, description, dialog)
        }
        cancelButton.setOnClickListener { dialog.dismiss() }
        closeDialogButton.setOnClickListener { dialog.dismiss() }
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.show()
    }

    private fun publishBook(title: String, author: String, description: String, dialog: AlertDialog) {
        val userId = auth.currentUser?.uid ?: return
        if (draftId.isEmpty()) return
        Toast.makeText(context, "Publishing...", Toast.LENGTH_LONG).show()

        db.collection("users").document(userId).collection("drafts").document(draftId)
            .collection("pages").document("main_content").get()
            .addOnSuccessListener { pageSnapshot ->

                val contentHtml = if (pageSnapshot.exists()) pageSnapshot.getString("content") ?: "" else ""
                val decodedHtml = URLDecoder.decode(contentHtml, StandardCharsets.UTF_8.toString())
                val plainText = Html.fromHtml(decodedHtml, Html.FROM_HTML_MODE_LEGACY).toString()

                val bookData = hashMapOf<String, Any>(
                    "title" to title, "author" to author, "authorId" to userId,
                    "description" to description, "content" to plainText,
                    "publishedAt" to FieldValue.serverTimestamp()
                )

                if (selectedCoverImageUri != null) {
                    val imageRef = storage.reference.child("published_books/${System.currentTimeMillis()}_cover.jpg")
                    imageRef.putFile(selectedCoverImageUri!!)
                        .onSuccessTask { imageRef.downloadUrl }
                        .addOnSuccessListener { downloadUrl ->
                            bookData["coverImageUrl"] = downloadUrl.toString()
                            saveBookToFirestore(bookData, dialog)
                        }
                        .addOnFailureListener { Toast.makeText(context, "Cover image upload failed.", Toast.LENGTH_SHORT).show() }
                } else {
                    saveBookToFirestore(bookData, dialog)
                }
            }
            .addOnFailureListener { Toast.makeText(context, "Could not retrieve draft content.", Toast.LENGTH_SHORT).show() }
    }

    private fun saveBookToFirestore(bookData: Map<String, Any>, dialog: AlertDialog) {
        db.collection("books").add(bookData)
            .addOnSuccessListener {
                Toast.makeText(context, "Book Published Successfully!", Toast.LENGTH_LONG).show()
                dialog.dismiss()
            }
            .addOnFailureListener { Toast.makeText(context, "Failed to publish book.", Toast.LENGTH_SHORT).show() }
    }

    // --- THIS IS THE CORRECTED FUNCTION ---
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
                // FIX IS HERE: We must decode the HTML before giving it to the PageItem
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
}
