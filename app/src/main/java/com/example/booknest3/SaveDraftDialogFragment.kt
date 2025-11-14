package com.example.booknest3

import android.app.AlertDialog
import android.app.Dialog
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.os.bundleOf
import androidx.fragment.app.DialogFragment
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage

class SaveDraftDialogFragment : DialogFragment() {

    private lateinit var draftId: String
    private var selectedCoverImageUri: Uri? = null

    // Views from the dialog
    private lateinit var coverImageViewInDialog: ImageView
    private lateinit var titleInput: EditText
    private lateinit var descriptionInput: EditText

    // Firebase instances
    private val db = FirebaseFirestore.getInstance()
    private val storage = FirebaseStorage.getInstance()
    private val auth = FirebaseAuth.getInstance()

    // Launcher for picking the cover image
    private lateinit var pickCoverImageLauncher: ActivityResultLauncher<String>

    companion object {
        const val TAG = "SaveDraftDialog"
        const val REQUEST_KEY = "draftDetailsSaved" // Key for the result
        private const val ARG_DRAFT_ID = "DRAFT_ID"

        fun newInstance(draftId: String): SaveDraftDialogFragment {
            val args = Bundle()
            args.putString(ARG_DRAFT_ID, draftId)
            val fragment = SaveDraftDialogFragment()
            fragment.arguments = args
            return fragment
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        arguments?.let {
            draftId = it.getString(ARG_DRAFT_ID) ?: ""
        }

        // Initialize the launcher
        pickCoverImageLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
            uri?.let {
                selectedCoverImageUri = it
                coverImageViewInDialog.setImageURI(it)
            }
        }
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val dialogView = LayoutInflater.from(context).inflate(R.layout.dialog_save_draft, null)

        // Initialize views from the dialog's layout
        titleInput = dialogView.findViewById(R.id.book_title_input)
        descriptionInput = dialogView.findViewById(R.id.description_input)
        val saveButton = dialogView.findViewById<Button>(R.id.save_button)
        val cancelButton = dialogView.findViewById<Button>(R.id.cancel_button)
        val uploadButton = dialogView.findViewById<ImageButton>(R.id.upload_cover_button)
        coverImageViewInDialog = dialogView.findViewById(R.id.cover_image_view)

        val dialog = AlertDialog.Builder(requireContext())
            .setView(dialogView)
            .create()

        uploadButton.setOnClickListener {
            pickCoverImageLauncher.launch("image/*")
        }

        cancelButton.setOnClickListener {
            dialog.dismiss()
        }

        saveButton.setOnClickListener {
            val title = titleInput.text.toString().trim()
            val description = descriptionInput.text.toString().trim()

            if (title.isEmpty()) {
                titleInput.error = "Title cannot be empty"
                return@setOnClickListener
            }

            saveDraftDetails(title, description, dialog)
        }

        return dialog
    }

    private fun saveDraftDetails(title: String, description: String, dialog: AlertDialog) {
        val userId = auth.currentUser?.uid ?: return
        if (draftId.isEmpty()) return

        Toast.makeText(context, "Saving...", Toast.LENGTH_SHORT).show()

        if (selectedCoverImageUri != null) {
            // Upload image first
            val imageRef = storage.reference.child("users/$userId/draft_covers/$draftId.jpg")
            imageRef.putFile(selectedCoverImageUri!!)
                .onSuccessTask { imageRef.downloadUrl }
                .addOnSuccessListener { downloadUrl ->
                    val draftUpdates = mapOf(
                        "title" to title,
                        "description" to description,
                        "coverImageUrl" to downloadUrl.toString()
                    )
                    updateFirestoreDraft(draftUpdates, dialog)
                }
                .addOnFailureListener {
                    Toast.makeText(context, "Cover image upload failed.", Toast.LENGTH_SHORT).show()
                }
        } else {
            // No image, just save text data
            val draftUpdates = mapOf("title" to title, "description" to description)
            updateFirestoreDraft(draftUpdates, dialog)
        }
    }

    private fun updateFirestoreDraft(updates: Map<String, Any>, dialog: AlertDialog) {
        val userId = auth.currentUser?.uid ?: return
        if (draftId.isEmpty()) return

        db.collection("users").document(userId).collection("drafts").document(draftId)
            .update(updates)
            .addOnSuccessListener {
                Toast.makeText(context, "Draft details saved!", Toast.LENGTH_SHORT).show()
                // --- THIS IS THE FIX ---
                // Send a result back to the parent fragment to let it know the save was successful.
                parentFragmentManager.setFragmentResult(REQUEST_KEY, bundleOf("status" to "success"))
                // ---------------------
                dialog.dismiss()
            }
            .addOnFailureListener {
                Toast.makeText(context, "Failed to save draft details.", Toast.LENGTH_SHORT).show()
            }
    }
}
