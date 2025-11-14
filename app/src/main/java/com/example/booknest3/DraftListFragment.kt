package com.example.booknest3

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.ktx.toObject

class DraftListFragment : Fragment() {

    private lateinit var draftsRecyclerView: RecyclerView
    private lateinit var draftAdapter: DraftAdapter
    private lateinit var newDraftButton: Button

    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private var firestoreListener: ListenerRegistration? = null

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_draft_list, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        draftsRecyclerView = view.findViewById(R.id.drafts_recycler_view)
        newDraftButton = view.findViewById(R.id.new_draft_button)

        setupRecyclerView()
        setupClickListeners()
        listenForDrafts()
    }

    private fun setupRecyclerView() {
        draftAdapter = DraftAdapter(
            onEditClick = { draft -> navigateToEditor(draft.id) },
            onDeleteClick = { draft -> showDeleteConfirmationDialog(draft) }
        )
        draftsRecyclerView.layoutManager = LinearLayoutManager(context)
        draftsRecyclerView.adapter = draftAdapter
    }

    private fun setupClickListeners() {
        newDraftButton.setOnClickListener { createNewDraftAndNavigate() }
    }

    private fun listenForDrafts() {
        val userId = auth.currentUser?.uid ?: return

        val draftsRef = db.collection("users").document(userId)
            .collection("drafts").orderBy("lastModified", Query.Direction.DESCENDING)

        firestoreListener = draftsRef.addSnapshotListener { snapshot, error ->
            if (error != null || snapshot == null) {
                Toast.makeText(context, "Error fetching drafts", Toast.LENGTH_SHORT).show()
                return@addSnapshotListener
            }
            
            // Correctly map documents to Draft objects, including the ID
            val drafts = snapshot.documents.mapNotNull { doc ->
                doc.toObject<Draft>()?.copy(id = doc.id)
            }
            
            draftAdapter.submitList(drafts)
        }
    }

    private fun createNewDraftAndNavigate() {
        val userId = auth.currentUser?.uid ?: return
        val newDraftData = hashMapOf(
            "title" to "Untitled Draft",
            "description" to "",
            "authorId" to userId,
            "createdAt" to FieldValue.serverTimestamp(),
            "lastModified" to FieldValue.serverTimestamp()
        )

        db.collection("users").document(userId).collection("drafts")
            .add(newDraftData)
            .addOnSuccessListener { draftRef ->
                navigateToEditor(draftRef.id) // Navigate only after successful creation
            }
            .addOnFailureListener { 
                Toast.makeText(context, "Failed to create new draft", Toast.LENGTH_SHORT).show()
            }
    }

    private fun navigateToEditor(draftId: String) {
        val editDraftFragment = EditDraftFragment().apply {
            arguments = Bundle().apply {
                putString("DRAFT_ID", draftId)
            }
        }
        (activity as? MainActivity)?.replaceFragment(editDraftFragment)
    }

    private fun showDeleteConfirmationDialog(draft: Draft) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Delete Draft")
            .setMessage("Are you sure you want to delete '${draft.title}'? This action cannot be undone.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Delete") { _, _ ->
                deleteDraftFromFirestore(draft)
            }
            .show()
    }

    private fun deleteDraftFromFirestore(draft: Draft) {
        val userId = auth.currentUser?.uid ?: return
        db.collection("users").document(userId)
            .collection("drafts").document(draft.id)
            .delete()
            .addOnSuccessListener {
                Toast.makeText(context, "'${draft.title}' deleted", Toast.LENGTH_SHORT).show()
            }
            .addOnFailureListener {
                Toast.makeText(context, "Error deleting draft", Toast.LENGTH_SHORT).show()
            }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        firestoreListener?.remove()
    }
}
