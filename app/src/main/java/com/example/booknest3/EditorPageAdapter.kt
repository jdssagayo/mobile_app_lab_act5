package com.example.booknest3

import android.graphics.Color
import android.text.Editable
import android.text.SpannableString
import android.text.TextWatcher
import android.text.style.BackgroundColorSpan
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.EditText
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.findViewTreeLifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.RecyclerView
import com.example.booknest3.network.LanguageToolApi
import com.example.booknest3.network.Match
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class EditorPageAdapter(
    private val pages: MutableList<Page>,
    private val onTextChange: () -> Unit
) : RecyclerView.Adapter<EditorPageAdapter.PageViewHolder>() {

    inner class PageViewHolder(inflater: LayoutInflater, parent: ViewGroup) :
        RecyclerView.ViewHolder(inflater.inflate(R.layout.item_editor_page, parent, false)) {

        val pageEditText: EditText = itemView.findViewById(R.id.pageEditText)
        private var textWatcher: TextWatcher? = null
        private var spellCheckJob: Job? = null

        fun bind(position: Int) {
            textWatcher?.let { pageEditText.removeTextChangedListener(it) }
            pageEditText.setText(pages[position].content)

            val newWatcher = object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}

                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}

                override fun afterTextChanged(editable: Editable?) {
                    val currentPosition = adapterPosition
                    if (currentPosition != RecyclerView.NO_POSITION) {
                        pages[currentPosition].content = editable.toString()
                        onTextChange()
                        scheduleSpellCheck(editable)
                    }
                }
            }
            pageEditText.addTextChangedListener(newWatcher)
            textWatcher = newWatcher
        }

        private fun scheduleSpellCheck(editable: Editable?) {
            spellCheckJob?.cancel()
            spellCheckJob = pageEditText.findViewTreeLifecycleOwner()?.lifecycleScope?.launch {
                delay(1500) // Wait for 1.5 seconds of inactivity
                checkSpellingAndGrammar(editable)
            }
        }

        private suspend fun checkSpellingAndGrammar(editable: Editable?) {
            val text = editable.toString()
            if (text.isBlank()) return

            try {
                val response = LanguageToolApi.retrofitService.checkText(text)
                highlightErrors(editable, response.matches)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        private fun highlightErrors(editable: Editable?, matches: List<Match>) {
            // Clear previous highlights
            val existingSpans = editable?.getSpans(0, editable.length, BackgroundColorSpan::class.java)
            existingSpans?.forEach { editable.removeSpan(it) }

            val spannableString = SpannableString.valueOf(editable)
            matches.forEach { match ->
                spannableString.setSpan(
                    BackgroundColorSpan(Color.parseColor("#30FF0000")), // Light red
                    match.offset,
                    match.offset + match.length,
                    SpannableString.SPAN_EXCLUSIVE_EXCLUSIVE
                )
            }
            pageEditText.setText(spannableString)
            pageEditText.setSelection(spannableString.length)
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PageViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return PageViewHolder(inflater, parent)
    }

    override fun onBindViewHolder(holder: PageViewHolder, position: Int) {
        holder.bind(position)
    }

    override fun getItemCount(): Int = pages.size
}
