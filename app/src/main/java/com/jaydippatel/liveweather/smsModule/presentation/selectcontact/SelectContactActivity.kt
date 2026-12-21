package com.jaydippatel.liveweather.smsModule.presentation.selectcontact

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.util.TypedValue
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.core.view.isVisible
import androidx.core.widget.doOnTextChanged
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.jaydippatel.common.extension.launchActivity
import com.jaydippatel.common.presentation.base.BaseActivity
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.ActivitySelectContactBinding
import com.jaydippatel.liveweather.presentation.common.PermissionRequiredDialog
import com.jaydippatel.liveweather.smsModule.presentation.chat.ComposeActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class SelectContactActivity : BaseActivity<ActivitySelectContactBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivitySelectContactBinding
        get() = ActivitySelectContactBinding::inflate

    private val viewModel: SelectContactViewModel by viewModels()
    private val listAdapter = SelectContactAdapter(
        onPersonClick = { viewModel.onPersonClicked(it) },
        onSendToClick = { viewModel.onSendToClicked(it) }
    )
    private val chipAdapter = SelectContactChipAdapter { viewModel.onChipClicked(it) }
    private var indexLetters: List<String> = emptyList()
    private var permissionOpensSettings = false

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        if (result[Manifest.permission.READ_CONTACTS] == true) {
            viewModel.syncContacts()
        } else {
            permissionOpensSettings = !shouldShowRequestPermissionRationale(
                Manifest.permission.READ_CONTACTS
            )
            showPermissionDialog()
        }
    }

    private val settingsLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        if (hasContactsPermission()) {
            viewModel.syncContacts()
        }
    }

    override fun onCreated(savedInstanceState: Bundle?) {
        setupViews()
        observeViewModel()
        supportFragmentManager.setFragmentResultListener(
            PermissionRequiredDialog.REQUEST_KEY,
            this
        ) { _, bundle ->
            if (!bundle.getBoolean(PermissionRequiredDialog.RESULT_CONTINUE)) return@setFragmentResultListener
            if (permissionOpensSettings) {
                openSettings()
            } else {
                requestContactsPermission()
            }
        }
        if (hasContactsPermission()) {
            viewModel.syncContacts()
        } else {
            requestContactsPermission()
        }
    }

    override fun onResume() {
        super.onResume()
        if (hasContactsPermission()) {
            viewModel.syncContacts()
        }
    }

    private fun setupViews() {
        with(binding) {
            rvContacts.adapter = listAdapter
            rvSelected.adapter = chipAdapter
            btnClose.setOnClickListener { finish() }
            btnGroup.setOnClickListener { viewModel.onGroupClicked() }
            btnNext.setOnClickListener { viewModel.onNextClicked() }
            btnDone.setOnClickListener { viewModel.onDoneClicked() }
            etSearch.doOnTextChanged { text, _, _, _ ->
                val value = text?.toString().orEmpty()
                viewModel.onQueryChanged(value)
            }
            btnKeypad.setOnClickListener {
                val isPhoneMode = etSearch.inputType == InputType.TYPE_CLASS_PHONE
                etSearch.inputType = if (isPhoneMode) {
                    InputType.TYPE_CLASS_TEXT
                } else {
                    InputType.TYPE_CLASS_PHONE
                }
                btnKeypad.setImageResource(
                    if (isPhoneMode) R.drawable.ic_contact_keypad else R.drawable.ic_sms_keyboard
                )
                etSearch.setSelection(etSearch.text?.length ?: 0)
                etSearch.requestFocus()
                val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
                imm.showSoftInput(etSearch, InputMethodManager.SHOW_IMPLICIT)
            }
            rvContacts.addOnScrollListener(object : androidx.recyclerview.widget.RecyclerView.OnScrollListener() {
                override fun onScrolled(
                    recyclerView: androidx.recyclerview.widget.RecyclerView,
                    dx: Int,
                    dy: Int
                ) {
                    val manager = recyclerView.layoutManager as? LinearLayoutManager ?: return
                    val position = manager.findFirstVisibleItemPosition()
                    if (position == androidx.recyclerview.widget.RecyclerView.NO_POSITION) return
                    val letter = when (val item = listAdapter.currentList.getOrNull(position)) {
                        is SelectContactListItem.Header ->
                            (item.section as? SelectContactSection.Letter)?.value
                        is SelectContactListItem.Person ->
                            SelectContactMapper.sectionLetter(item.contact.name)
                        is SelectContactListItem.SendTo -> "#"
                        null -> null
                    }
                    if (letter != null) highlightIndex(letter)
                }
            })
            layoutIndex.setOnTouchListener { view, event ->
                val letters = indexLetters
                if (letters.isEmpty() || view.height <= 0) return@setOnTouchListener true
                when (event.action) {
                    MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                        val index = indexForTouch(view, event.y, letters.size)
                        val letter = letters[index]
                        tvIndexBubble.isVisible = true
                        tvIndexBubble.text = letter
                        highlightIndex(letter)
                        scrollToLetter(letter)
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        tvIndexBubble.isVisible = false
                    }
                }
                true
            }
        }
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.uiState.collect { render(it) } }
                launch { viewModel.events.collect { handleEvent(it) } }
            }
        }
    }

    private fun render(state: SelectContactUiState) {
        with(binding) {
            tvTitle.text = state.title.ifBlank {
                getString(
                    if (state.showDone) {
                        R.string.sms_select_contact_title
                    } else {
                        R.string.sms_new_conversation
                    }
                )
            }
            progressContacts.isVisible = state.isLoading
            tvEmpty.isVisible = !state.isLoading && !state.hasContacts
            val showSearch = state.hasContacts
            tvTo.isVisible = showSearch
            layoutSearch.isVisible = showSearch
            btnKeypad.isVisible = showSearch
            rvContacts.isVisible = state.hasContacts
            rvSelected.isVisible = state.chips.isNotEmpty()
            btnGroup.isVisible = state.showGroup
            btnNext.isVisible = state.showNext
            btnNext.isEnabled = state.nextEnabled
            btnNext.alpha = if (state.nextEnabled) 1f else 0.5f
            btnDone.isVisible = state.showDone
            btnDone.isEnabled = state.doneEnabled
            btnDone.alpha = if (state.doneEnabled) 1f else 0.5f
            layoutIndex.isVisible = state.hasContacts && state.indexLetters.isNotEmpty()
            if (!layoutIndex.isVisible) {
                tvIndexBubble.isVisible = false
            }
            listAdapter.submitList(state.items)
            chipAdapter.submitList(state.chips)
            if (state.indexLetters != indexLetters) {
                indexLetters = state.indexLetters
                rebuildIndex(state.indexLetters)
            }
        }
    }

    private fun handleEvent(event: SelectContactEvent) {
        when (event) {
            is SelectContactEvent.OpenCompose -> {
                val number = event.number.filter { it.isDigit() || it == '+' }.ifBlank { event.number }
                startActivity(
                    ComposeActivity.createIntent(
                        context = this,
                        conversationId = number,
                        title = event.name,
                        recipientAddress = event.number
                    )
                )
                finish()
            }
            is SelectContactEvent.OpenCreateGroup -> {
                launchActivity<CreateGroupActivity> {
                    putStringArrayList(
                        CreateGroupActivity.EXTRA_NAMES,
                        ArrayList(event.people.map { it.name })
                    )
                    putStringArrayList(
                        CreateGroupActivity.EXTRA_NUMBERS,
                        ArrayList(event.people.map { it.number })
                    )
                    putStringArrayList(
                        CreateGroupActivity.EXTRA_PHOTOS,
                        ArrayList(event.people.map { it.photoUri.orEmpty() })
                    )
                }
            }
            is SelectContactEvent.ReturnSingle -> {
                setResult(
                    RESULT_OK,
                    Intent().apply {
                        putExtra(EXTRA_RESULT_NAME, event.name)
                        putExtra(EXTRA_RESULT_NUMBER, event.number)
                    }
                )
                finish()
            }
            is SelectContactEvent.ReturnMany -> {
                setResult(
                    RESULT_OK,
                    Intent().apply {
                        putStringArrayListExtra(EXTRA_RESULT_NAMES, ArrayList(event.names))
                        putStringArrayListExtra(EXTRA_RESULT_NUMBERS, ArrayList(event.numbers))
                    }
                )
                finish()
            }
            is SelectContactEvent.ShowMessage -> {
                val text = when (event.message) {
                    SelectContactViewModel.ALREADY_ADDED ->
                        getString(R.string.sms_select_contact_already_added)
                    SelectContactViewModel.NEED_TWO ->
                        getString(R.string.sms_select_contact_need_two)
                    else -> event.message
                }
                showSnackbar(text)
            }
            SelectContactEvent.ShowPermissionDenied -> {
                permissionOpensSettings = !shouldShowRequestPermissionRationale(
                    Manifest.permission.READ_CONTACTS
                )
                showPermissionDialog()
            }
        }
    }

    private fun rebuildIndex(letters: List<String>) {
        with(binding.layoutIndex) {
            removeAllViews()
            val density = resources.displayMetrics.density
            val verticalPad = (2 * density).toInt()
            val verticalMargin = (2 * density).toInt()
            val horizontalMargin = (3 * density).toInt()
            letters.forEach { letter ->
                val label = TextView(this@SelectContactActivity).apply {
                    text = letter
                    tag = letter
                    gravity = Gravity.CENTER
                    includeFontPadding = false
                    setPadding(0, verticalPad, 0, verticalPad)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                    typeface = ResourcesCompat.getFont(context, R.font.inter_medium)
                    setTextColor(ContextCompat.getColor(context, R.color.sub_text))
                    layoutParams = android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                        android.widget.LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply {
                        topMargin = verticalMargin
                        bottomMargin = verticalMargin
                        marginStart = horizontalMargin
                        marginEnd = horizontalMargin
                    }
                }
                addView(label)
            }
            if (letters.isNotEmpty()) {
                highlightIndex(letters.first())
            }
        }
    }

    private fun indexForTouch(view: View, y: Float, count: Int): Int {
        val group = view as? ViewGroup ?: return 0
        if (group.childCount == 0 || count <= 0) return 0
        val top = group.getChildAt(0).top
        val bottom = group.getChildAt(group.childCount - 1).bottom
        val span = (bottom - top).coerceAtLeast(1)
        val position = (y - top).coerceIn(0f, span.toFloat())
        return ((position / span) * count).toInt().coerceIn(0, count - 1)
    }

    private fun highlightIndex(letter: String) {
        for (index in 0 until binding.layoutIndex.childCount) {
            val child = binding.layoutIndex.getChildAt(index) as TextView
            val selected = child.text.toString().equals(letter, ignoreCase = true)
            child.setBackgroundResource(if (selected) R.drawable.bg_sms_index_pill else 0)
            child.setTextColor(
                ContextCompat.getColor(
                    this,
                    if (selected) R.color.sms_primary else R.color.sub_text
                )
            )
            child.typeface = ResourcesCompat.getFont(
                this,
                if (selected) R.font.inter_bold else R.font.inter_medium
            )
        }
    }

    private fun scrollToLetter(letter: String) {
        val items = listAdapter.currentList
        val position = items.indexOfFirst { item ->
            item is SelectContactListItem.Header &&
                (item.section as? SelectContactSection.Letter)?.value.equals(letter, ignoreCase = true)
        }
        if (position >= 0) {
            (binding.rvContacts.layoutManager as? LinearLayoutManager)
                ?.scrollToPositionWithOffset(position, 0)
        }
    }

    private fun requestContactsPermission() {
        val permissions = mutableListOf(Manifest.permission.READ_CONTACTS)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            permissions += Manifest.permission.GET_ACCOUNTS
        }
        permissionLauncher.launch(permissions.toTypedArray())
    }

    private fun showPermissionDialog() {
        if (supportFragmentManager.findFragmentByTag(PermissionRequiredDialog.TAG) != null) return
        PermissionRequiredDialog.newInstance(
            title = getString(R.string.sms_select_contact_permission_title),
            message = getString(R.string.sms_select_contact_permission_message),
            cancelLabel = getString(android.R.string.cancel),
            continueLabel = getString(
                if (permissionOpensSettings) {
                    R.string.sms_select_contact_permission_settings
                } else {
                    R.string.sms_select_contact_permission_enable
                }
            )
        ).show(supportFragmentManager, PermissionRequiredDialog.TAG)
    }

    private fun openSettings() {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            android.net.Uri.fromParts("package", packageName, null)
        )
        settingsLauncher.launch(intent)
    }

    private fun hasContactsPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.READ_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED

    companion object {
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_RETURN_RESULT = "extra_return_result"
        const val EXTRA_SELECTION_MODE = "extra_selection_mode"
        const val EXTRA_EXISTING_NUMBERS = "extra_existing_numbers"
        const val EXTRA_RESULT_NAME = "extra_result_name"
        const val EXTRA_RESULT_NUMBER = "extra_result_number"
        const val EXTRA_RESULT_NAMES = "extra_result_names"
        const val EXTRA_RESULT_NUMBERS = "extra_result_numbers"
    }
}
