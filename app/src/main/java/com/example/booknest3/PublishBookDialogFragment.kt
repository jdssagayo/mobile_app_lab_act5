package com.example.booknest3

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore // <-- FIX: This is now on its own correct line
import android.util.Base64
import android.util.Log
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.cardview.widget.CardView
import androidx.fragment.app.DialogFragment
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import java.io.ByteArrayOutputStream
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import kotlin.concurrent.thread

class PublishBookDialogFragment : DialogFragment() {

    // Views
    private lateinit var bookTitleInput: EditText
    private lateinit var authorNameInput: EditText
    private lateinit var bookDescriptionInput: EditText
    private lateinit var coverImagePreview: ImageView
    private lateinit var uploadPlaceholder: LinearLayout
    private lateinit var bookCoverUploadArea: CardView

    // Data
    private var imageUri: Uri? = null
    private var draftId: String? = null

    // Firebase
    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    private val pickImage = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.data?.let {
                imageUri = it
                coverImagePreview.setImageURI(imageUri)
                coverImagePreview.visibility = View.VISIBLE
                uploadPlaceholder.visibility = View.GONE
            }
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        draftId = arguments?.getString(ARG_DRAFT_ID)
        return inflater.inflate(R.layout.dialog_publish_book, container, false)
    }

    override fun onStart() {
        super.onStart()
        dialog?.window?.let {
            it.setLayout((resources.displayMetrics.widthPixels * 0.90).toInt(), WindowManager.LayoutParams.WRAP_CONTENT)
            it.setGravity(Gravity.CENTER)
            it.setBackgroundDrawableResource(android.R.color.transparent)
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        bookTitleInput = view.findViewById(R.id.book_title_input_publish)
        authorNameInput = view.findViewById(R.id.author_name_input_publish)
        bookDescriptionInput = view.findViewById(R.id.book_description_input)
        coverImagePreview = view.findViewById(R.id.cover_image_preview)
        uploadPlaceholder = view.findViewById(R.id.upload_placeholder)
        bookCoverUploadArea = view.findViewById(R.id.book_cover_upload_area)

        arguments?.getString(ARG_BOOK_TITLE)?.let { bookTitleInput.setText(it) }

        bookCoverUploadArea.setOnClickListener {
            val galleryIntent = Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
            pickImage.launch(galleryIntent)
        }
        view.findViewById<View>(R.id.close_dialog_button).setOnClickListener { dismiss() }
        view.findViewById<View>(R.id.cancel_publish_button).setOnClickListener { dismiss() }
        view.findViewById<View>(R.id.export_now_button).setOnClickListener { onPublishClicked() }
    }

    private fun onPublishClicked() {
        val title = bookTitleInput.text.toString().trim()
        val author = authorNameInput.text.toString().trim()
        val description = bookDescriptionInput.text.toString().trim()
        val userId = auth.currentUser?.uid

        if (title.isEmpty() || author.isEmpty() || imageUri == null) {
            Toast.makeText(requireContext(), "Title, author, and cover image are required.", Toast.LENGTH_LONG).show()
            return
        }

        if (userId == null || draftId == null) {
            Toast.makeText(requireContext(), "An unexpected error occurred. Please sign in and try again.", Toast.LENGTH_SHORT).show()
            return
        }

        Toast.makeText(requireContext(), "Publishing...", Toast.LENGTH_SHORT).show()

        thread { // Run image processing on a background thread
            try {
                val inputStream = requireContext().contentResolver.openInputStream(imageUri!!)
                var imageBytes = inputStream?.readBytes()
                inputStream?.close()

                if (imageBytes == null) {
                    activity?.runOnUiThread {
                        Toast.makeText(requireContext(), "Failed to read image file.", Toast.LENGTH_SHORT).show()
                    }
                    return@thread
                }

                if (imageBytes.size > 1048576) { // Check if image exceeds 1MB
                    imageBytes = resizeImageToUnder1MB(imageBytes)
                }

                if (imageBytes.size > 1048576) { // Final check after compression
                    activity?.runOnUiThread {
                        Toast.makeText(requireContext(), "Image is still too large after compression.", Toast.LENGTH_LONG).show()
                    }
                    return@thread
                }

                fetchDraftContentAndPublish(userId, title, author, description, imageBytes)

            } catch (e: Exception) {
                activity?.runOnUiThread {
                    Toast.makeText(requireContext(), "Error processing image: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun resizeImageToUnder1MB(bytes: ByteArray): ByteArray {
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        var quality = 90
        var compressedBytes: ByteArray

        do {
            val stream = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, stream)
            compressedBytes = stream.toByteArray()
            quality -= 5
        } while (compressedBytes.size > 1048576 && quality > 10)

        return compressedBytes
    }

    private fun fetchDraftContentAndPublish(userId: String, title: String, author: String, description: String, imageBytes: ByteArray) {
        db.collection("users").document(userId).collection("drafts").document(draftId!!)
            .collection("pages").document("main_content").get()
            .addOnSuccessListener { contentDocument ->
                val encodedContent = contentDocument?.getString("content") ?: ""
                val fullContent = if (encodedContent.isNotEmpty()) URLDecoder.decode(encodedContent, StandardCharsets.UTF_8.toString()) else ""
                publishBook(title, author, description, fullContent, imageBytes)
            }
            .addOnFailureListener { e ->
                activity?.runOnUiThread {
                    Toast.makeText(requireContext(), "Failed to fetch draft content: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
    }

    private fun publishBook(title: String, author: String, description: String, content: String, imageBytes: ByteArray) {
        val userId = auth.currentUser?.uid ?: return
        val coverImageBase64 = Base64.encodeToString(imageBytes, Base64.DEFAULT)

        val bookData = hashMapOf(
            "title" to title,
            "author" to author,
            "description" to description,
            "authorId" to userId,
            "content" to content,
            "coverBase64" to coverImageBase64, // Matches the Firebase rule
            "publishedAt" to FieldValue.serverTimestamp()
        )

        db.collection("books").add(bookData)
            .addOnSuccessListener { bookRef ->
                Log.d("PublishSuccess", "Book published with ID: ${bookRef.id}")
                activity?.runOnUiThread {
                    Toast.makeText(context, "Book published successfully!", Toast.LENGTH_SHORT).show()
                    (activity as? MainActivity)?.navigateToHome()
                    dismiss()
                }
                deleteDraftInBackground(userId, draftId!!)
            }
            .addOnFailureListener { e ->
                Log.e("PublishFailure", "Error publishing book", e)
                activity?.runOnUiThread {
                    Toast.makeText(context, "Publishing failed: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
    }

    private fun deleteDraftInBackground(userId: String, draftId: String) {
        val draftRef = db.collection("users").document(userId).collection("drafts").document(draftId)

        draftRef.collection("pages").document("main_content").delete().addOnCompleteListener {
            draftRef.delete().addOnFailureListener { e ->
                Log.e("DeleteDraft", "Failed to delete draft document after publishing.", e)
            }
        }
    }

    companion object {
        private const val ARG_DRAFT_ID = "draft_id"
        private const val ARG_BOOK_TITLE = "book_title"

        fun newInstance(draftId: String, bookTitle: String): PublishBookDialogFragment {
            return PublishBookDialogFragment().apply {
                arguments = Bundle().apply {
                    putString(ARG_DRAFT_ID, draftId)
                    putString(ARG_BOOK_TITLE, bookTitle)
                }
            }
        }
    }
}
