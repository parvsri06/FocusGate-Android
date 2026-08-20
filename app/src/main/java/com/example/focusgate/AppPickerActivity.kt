package com.example.focusgate

import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

/**
 * Searchable list of installed apps. Ticking a row saves immediately — there is no
 * "apply" step to forget about.
 */
class AppPickerActivity : AppCompatActivity() {

    private lateinit var subtitle: TextView
    private lateinit var emptyState: TextView
    private lateinit var adapter: AppAdapter

    private val blocked = HashSet<String>()
    private var allApps: List<InstalledApps.Entry> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_app_picker)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        subtitle = findViewById(R.id.pickerSubtitle)
        emptyState = findViewById(R.id.emptyState)

        blocked.addAll(Prefs.blockedPackages(this))

        findViewById<View>(R.id.backButton).setOnClickListener { finish() }

        adapter = AppAdapter()
        findViewById<RecyclerView>(R.id.appList).also {
            it.layoutManager = LinearLayoutManager(this)
            it.adapter = adapter
        }

        val search = findViewById<EditText>(R.id.searchInput)
        search.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) = applyFilter(s?.toString().orEmpty())
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        })

        updateSubtitle()
        InstalledApps.load(this) { entries ->
            if (isFinishing || isDestroyed) return@load
            allApps = entries
            applyFilter(search.text.toString())
        }
    }

    private fun applyFilter(query: String) {
        val trimmed = query.trim()
        val shown = if (trimmed.isEmpty()) {
            allApps
        } else {
            allApps.filter { it.label.contains(trimmed, ignoreCase = true) }
        }
        adapter.submit(shown)

        emptyState.isVisible = shown.isEmpty()
        if (shown.isEmpty()) {
            emptyState.setText(
                if (allApps.isEmpty()) R.string.state_loading_apps else R.string.state_no_matches
            )
        }
    }

    private fun updateSubtitle() {
        subtitle.text = when (blocked.size) {
            0 -> "Nothing gated yet"
            1 -> "1 app gated"
            else -> "${blocked.size} apps gated"
        }
    }

    private fun toggle(entry: InstalledApps.Entry): Boolean {
        val nowBlocked = blocked.add(entry.packageName)
        if (!nowBlocked) blocked.remove(entry.packageName)
        Prefs.setBlockedPackages(this, blocked)
        updateSubtitle()
        return nowBlocked
    }

    private inner class AppAdapter : RecyclerView.Adapter<AppAdapter.Holder>() {

        private var items: List<InstalledApps.Entry> = emptyList()

        fun submit(entries: List<InstalledApps.Entry>) {
            items = entries
            notifyDataSetChanged()
        }

        override fun getItemCount() = items.size

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_app, parent, false)
            return Holder(view)
        }

        override fun onBindViewHolder(holder: Holder, position: Int) = holder.bind(items[position])

        inner class Holder(view: View) : RecyclerView.ViewHolder(view) {
            private val icon: ImageView = view.findViewById(R.id.appIcon)
            private val label: TextView = view.findViewById(R.id.appLabel)
            private val packageLabel: TextView = view.findViewById(R.id.appPackage)
            private val check: CheckBox = view.findViewById(R.id.appCheck)

            fun bind(entry: InstalledApps.Entry) {
                icon.setImageDrawable(entry.icon)
                label.text = entry.label
                packageLabel.text = entry.packageName
                check.isChecked = entry.packageName in blocked
                itemView.setOnClickListener { check.isChecked = toggle(entry) }
            }
        }
    }
}
