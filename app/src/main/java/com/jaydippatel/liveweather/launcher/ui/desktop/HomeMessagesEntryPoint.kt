package com.jaydippatel.liveweather.launcher.ui.desktop

import com.jaydippatel.liveweather.smsModule.core.DefaultSmsRoleHelper
import com.jaydippatel.liveweather.smsModule.domain.usecase.ObserveConversationsUseCase
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
interface HomeMessagesEntryPoint {
    fun observeConversationsUseCase(): ObserveConversationsUseCase
    fun defaultSmsRoleHelper(): DefaultSmsRoleHelper
}
