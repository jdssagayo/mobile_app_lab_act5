package com.example.booknest3

import android.app.AlertDialog
import android.app.Dialog
import android.net.Uri
import android.os.Bundle
import android.util.Base64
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
import androidx.fragment.app.setFragmentResult
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class SaveDraftDialogFragment : DialogFragment() {

    private lateinit var draftId: String
    private var selectedCoverImageUri: Uri? = null

    // Views
    private lateinit var coverImageViewInDialog: ImageView
    private lateinit var titleInput: EditText
    private lateinit var descriptionInput: EditText

    // Firebase
    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    // Launcher for image picking
    private lateinit var pickCoverImageLauncher: ActivityResultLauncher<String>

    companion object {
        const val TAG = "SaveDraftDialog"
        private const val ARG_DRAFT_ID = "DRAFT_ID"

        fun newInstance(draftId: String): SaveDraftDialogFragment {
            return SaveDraftDialogFragment().apply {
                arguments = Bundle().apply { putString(ARG_DRAFT_ID, draftId) }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        arguments?.let { draftId = it.getString(ARG_DRAFT_ID) ?: "" }

        pickCoverImageLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
            uri?.let {
                selectedCoverImageUri = it
                coverImageViewInDialog.setImageURI(it)
            }
        }
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val dialogView = LayoutInflater.from(context).inflate(R.layout.dialog_save_draft, null)

        titleInput = dialogView.findViewById(R.id.book_title_input)
        descriptionInput = dialogView.findViewById(R.id.description_input)
        val saveButton = dialogView.findViewById<Button>(R.id.save_button)
        val cancelButton = dialogView.findViewById<Button>(R.id.cancel_button)
        val uploadButton = dialogView.findViewById<ImageButton>(R.id.upload_cover_button)
        coverImageViewInDialog = dialogView.findViewById(R.id.cover_image_view)

        val dialog = AlertDialog.Builder(requireContext()).setView(dialogView).create()

        uploadButton.setOnClickListener { pickCoverImageLauncher.launch("image/*") }
        cancelButton.setOnClickListener { dialog.dismiss() }
        saveButton.setOnClickListener { handleSave(dialog) }

        return dialog
    }

    private fun handleSave(dialog: AlertDialog) {
        val title = titleInput.text.toString().trim()
        val description = descriptionInput.text.toString().trim()

        if (title.isEmpty()) {
            titleInput.error = "Title cannot be empty"
            return
        }

        saveDraftDetails(title, description, dialog)
    }

    private fun saveDraftDetails(title: String, description: String, dialog: AlertDialog) {
        val userId = auth.currentUser?.uid ?: return
        if (draftId.isEmpty()) return

        Toast.makeText(context, "Saving...", Toast.LENGTH_SHORT).show()

        val updates = mutableMapOf<String, Any>(
            "title" to title,
            "description" to description
        )

        if (selectedCoverImageUri != null) {
            try {
                val inputStream = requireContext().contentResolver.openInputStream(selectedCoverImageUri!!)
                val imageBytes = inputStream?.readBytes()
                inputStream?.close()
                if (imageBytes != null) {
                    val imageBase64 = Base64.encodeToString(imageBytes, Base64.DEFAULT)
                    if (imageBase64.length > 1000000) {
                        Toast.makeText(context, "Image is too large. Please select an image under 1MB.", Toast.LENGTH_LONG).show()
                        return
                    }
                    updates["draftCoverBase64"] = imageBase64
                }
            } catch (e: Exception) {
                Toast.makeText(context, "Failed to process image.", Toast.LENGTH_SHORT).show()
                return // Stop if image processing fails
            }
        }
        
        updateFirestore(updates, dialog)
    }

    private fun updateFirestore(updates: Map<String, Any>, dialog: AlertDialog) {
        val userId = auth.currentUser?.uid ?: return

        db.collection("users").document(userId).collection("drafts").document(draftId)
            .update(updates)
            .addOnSuccessListener {
                Toast.makeText(context, "Draft details saved!", Toast.LENGTH_SHORT).show()
                setFragmentResult("draftDetailsSaved", bundleOf("status" to "success"))
                dialog.dismiss()
            }
            .addOnFailureListener { e ->
                Toast.makeText(context, "Failed to save draft details: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }
}
