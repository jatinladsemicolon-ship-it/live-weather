package com.jaydippatel.liveweather.presentation.tabs

import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.viewpager2.widget.ViewPager2
import com.jaydippatel.common.presentation.base.BaseFragment
import com.jaydippatel.liveweather.databinding.FragmentTabContainerBinding
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class RightDrawerFragment : BaseFragment<FragmentTabContainerBinding>() {

    private var pageChangeCallback: ViewPager2.OnPageChangeCallback? = null

    override val bindingInflater: (LayoutInflater, ViewGroup?, Boolean) -> FragmentTabContainerBinding
        get() = FragmentTabContainerBinding::inflate

    override fun onCreated(savedInstanceState: Bundle?) = with(binding) {
        viewPager.adapter = TabPagerAdapter(this@RightDrawerFragment)

        val callback = object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                tabIndicator.setCurrentPage(position)
            }
        }
        pageChangeCallback = callback
        viewPager.registerOnPageChangeCallback(callback)
        tabIndicator.onTabClicked = { position ->
            viewPager.setCurrentItem(position, true)
        }
        searchBar.setOnClickListener { openSearch(voice = false) }
        btnSearchMic.setOnClickListener { openSearch(voice = true) }
    }

    override fun onDestroyView() {
        pageChangeCallback?.let { binding.viewPager.unregisterOnPageChangeCallback(it) }
        pageChangeCallback = null
        binding.tabIndicator.onTabClicked = null
        super.onDestroyView()
    }

    private fun openSearch(voice: Boolean) {
        DrawerSearchRedirect.open(
            tab = DrawerTab.fromPosition(binding.viewPager.currentItem),
            voice = voice
        )
    }
}
