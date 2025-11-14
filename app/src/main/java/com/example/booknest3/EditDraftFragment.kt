package com.example.booknest3

import android.graphics.Color
import android.os.Bundle
import android.text.Html
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.view.GravityCompat
import androidx.drawerlayout.widget.DrawerLayout
import androidx.fragment.app.Fragment
import androidx.fragment.app.setFragmentResultListener
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.chip.Chip
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import jp.wasabeef.richeditor.RichEditor
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

class EditDraftFragment : Fragment() {

    // Views
    private lateinit var mEditor: RichEditor
    private lateinit var drawerLayout: DrawerLayout
    private lateinit var wordCountChip: Chip
    private lateinit var backButton: ImageView
    private lateinit var undoButton: ImageButton
    private lateinit var redoButton: ImageButton
    private lateinit var boldButton: ImageButton
    private lateinit var italicButton: ImageButton
    private lateinit var underlineButton: ImageButton
    private lateinit var textColorButton: ImageButton
    private lateinit var textSizeButton: ImageButton

    // Firebase & Backend
    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private var currentDraftId: String? = null
    private var currentFontSize = 3 // Default font size (1-7)

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        currentDraftId = arguments?.getString("DRAFT_ID")
        if (currentDraftId == null) {
            Toast.makeText(context, "Error: No draft selected.", Toast.LENGTH_LONG).show()
            parentFragmentManager.popBackStack()
            return null
        }
        return inflater.inflate(R.layout.fragment_edit_draft, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        initializeViews(view)
        setupClickListeners(view)
        setupEditor()
        loadDraftContent()

        setFragmentResultListener("draftDetailsSaved") { _, _ ->
            saveContent(true)
        }

        if (savedInstanceState == null) {
            val contentsFragment = ContentsFragment.newInstance(currentDraftId!!)
            // ** THIS IS THE CRITICAL FIX **
            childFragmentManager.beginTransaction()
                .replace(R.id.contents_container, contentsFragment) // Use the correct ID from your layout
                .commit()
        }
    }

    private fun initializeViews(view: View) {
        mEditor = view.findViewById(R.id.editor)
        drawerLayout = view.findViewById(R.id.drawer_layout)
        wordCountChip = view.findViewById(R.id.word_count)
        backButton = view.findViewById(R.id.back_button)
        undoButton = view.findViewById(R.id.undo_button)
        redoButton = view.findViewById(R.id.redo_button)
        boldButton = view.findViewById(R.id.button_bold)
        italicButton = view.findViewById(R.id.button_italic)
        underlineButton = view.findViewById(R.id.button_underline)
        textColorButton = view.findViewById(R.id.button_text_color)
        textSizeButton = view.findViewById(R.id.button_text_size)
    }

    private fun setupEditor() {
        mEditor.setPlaceholder("Start writing...")
        mEditor.setOnTextChangeListener { updateWordCount() }
    }

    private fun setupClickListeners(view: View) {
        val toolbar: MaterialToolbar = view.findViewById(R.id.toolbar)
        toolbar.setNavigationOnClickListener { drawerLayout.openDrawer(GravityCompat.START) }
        backButton.setOnClickListener { activity?.onBackPressedDispatcher?.onBackPressed() }

        toolbar.setOnMenuItemClickListener { menuItem ->
            when (menuItem.itemId) {
                R.id.action_save -> {
                    handleSaveAction()
                    true
                }
                else -> false
            }
        }

        // --- All button functionalities are now implemented. ---
        undoButton.setOnClickListener { mEditor.undo() }
        redoButton.setOnClickListener { mEditor.redo() }
        boldButton.setOnClickListener { mEditor.setBold() }
        italicButton.setOnClickListener { mEditor.setItalic() }
        underlineButton.setOnClickListener { mEditor.setUnderline() }
        textColorButton.setOnClickListener { showColorPicker() }
        textSizeButton.setOnClickListener { cycleTextSize() }
    }

    private fun handleSaveAction() {
        val userId = auth.currentUser?.uid ?: return
        val draftId = currentDraftId ?: return

        db.collection("users").document(userId).collection("drafts").document(draftId).get()
            .addOnSuccessListener { document ->
                val isFirstTimeSaving = document.getString("title") == "Untitled Draft"
                if (isFirstTimeSaving) {
                    SaveDraftDialogFragment.newInstance(draftId)
                        .show(childFragmentManager, SaveDraftDialogFragment.TAG)
                } else {
                    saveContent(true)
                }
            }
            .addOnFailureListener { 
                saveContent(true)
                Toast.makeText(context, "Couldn\'t verify draft status. Saved content.", Toast.LENGTH_SHORT).show()
            }
    }

    private fun showColorPicker() {
        val colors = arrayOf("Black", "Red", "Green", "Blue")
        val colorValues = intArrayOf(Color.BLACK, Color.RED, Color.GREEN, Color.BLUE)

        AlertDialog.Builder(requireContext())
            .setTitle("Choose Text Color")
            .setItems(colors) { _, which -> mEditor.setTextColor(colorValues[which]) }
            .show()
    }

    private fun cycleTextSize() {
        currentFontSize++
        if (currentFontSize > 7) currentFontSize = 1
        mEditor.setFontSize(currentFontSize)
        Toast.makeText(context, "Font Size: $currentFontSize", Toast.LENGTH_SHORT).show()
    }

    private fun updateWordCount() {
        val htmlText = mEditor.html ?: ""
        val plainText = Html.fromHtml(htmlText, Html.FROM_HTML_MODE_LEGACY).toString().trim()
        val wordCount = if (plainText.isEmpty()) 0 else plainText.split(Regex("\\s+")).size
        wordCountChip.text = "$wordCount words"
    }

    fun saveContent(showToast: Boolean = false) {
        val userId = auth.currentUser?.uid ?: return
        val draftId = currentDraftId ?: return
        val rawHtml = mEditor.html ?: ""
        val encodedHtml = URLEncoder.encode(rawHtml, StandardCharsets.UTF_8.toString())

        val pageRef = db.collection("users").document(userId).collection("drafts").document(draftId)
            .collection("pages").document("main_content")

        pageRef.set(mapOf("content" to encodedHtml)).addOnSuccessListener {
            if (showToast) {
                Toast.makeText(context, "Draft Saved!", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun loadDraftContent() {
        val userId = auth.currentUser?.uid ?: return
        val draftId = currentDraftId ?: return
        db.collection("users").document(userId).collection("drafts").document(draftId)
            .collection("pages").document("main_content").get()
            .addOnSuccessListener { document ->
                if (document != null && document.exists()) {
                    val encodedHtml = document.getString("content") ?: ""
                    if (encodedHtml.isNotEmpty()) {
                        val decodedHtml = URLDecoder.decode(encodedHtml, StandardCharsets.UTF_8.toString())
                        mEditor.html = decodedHtml
                    }
                }
                updateWordCount()
            }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        saveContent()
    }

    fun closeDrawer() {
        drawerLayout.closeDrawer(GravityCompat.START)
    }
}
